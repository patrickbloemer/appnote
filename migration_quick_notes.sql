-- =============================================================
-- LifeOS · QuickNote — MIGRATION
-- Cria tabela quick_notes com RLS aberto pra authenticated/anon
-- (mesma estratégia das outras tabelas do LifeOS).
-- Idempotente: pode rodar de novo sem quebrar.
-- =============================================================

create table if not exists public.quick_notes (
  id uuid primary key default gen_random_uuid(),
  content text not null,
  created_at timestamptz not null default now()
);

create index if not exists quick_notes_created_at_idx
  on public.quick_notes (created_at desc);

-- realtime publication
do $$
begin
  if not exists (
    select 1 from pg_publication_tables
    where pubname='supabase_realtime' and schemaname='public' and tablename='quick_notes'
  ) then
    alter publication supabase_realtime add table public.quick_notes;
  end if;
end $$;

-- RLS
alter table public.quick_notes enable row level security;

drop policy if exists "quick_notes anon all" on public.quick_notes;
drop policy if exists "quick_notes auth all" on public.quick_notes;

-- O app Android não autentica (usa publishable key como anon), então liberamos pra anon.
-- A tabela é privada-por-uso (single-user). Se quiser endurecer, troque pra authenticated
-- e implemente login no app.
create policy "quick_notes anon all"
  on public.quick_notes
  for all
  to anon
  using (true)
  with check (true);

create policy "quick_notes auth all"
  on public.quick_notes
  for all
  to authenticated
  using (true)
  with check (true);
