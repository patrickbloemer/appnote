# QuickNote v2.0

App Android pra capturar ideias e ir parar no LifeOS (Supabase).

## Mudanças em v2.0

- **100% Supabase** — adeus SQLite local. Toda nota cai direto em `public.quick_notes`.
- **Captura como tela principal** — abrir o app abre direto o input com teclado aberto.
- **Lista é secundária** — botão de lista no header da captura (ícone de barras) leva pra ela.
- **Delete por tap único** — botão `×` em cada nota da lista, abre confirmação. (Antes era long-press.)
- **Loading + error states** — operações de rede agora têm feedback. Falha exibe botão "tentar de novo".

## Setup Supabase

1. Roda `migration_quick_notes.sql` no SQL editor do Supabase. Cria a tabela com RLS liberado pra `anon`.
2. As credenciais já estão hardcoded em `SupabaseRepo.kt`:
   - URL: `drwpnihxjpmdlywchcyf.supabase.co`
   - Key publishable: a mesma do LifeOS
3. Build no Android Studio (ou via GitHub Actions, se configurado) e instala.

## Fluxo do app

```
ABRIR APP
    │
    ▼
┌─────────────────────────────────────┐
│  QuickCaptureActivity (launcher)    │
│  ─ teclado aberto                   │
│  ─ campo focado                     │
│  ─ ENTER salva e fecha              │
│  ─ ÷ icon (lista) → MainActivity    │
│  ─ × icon (close) → fecha o app     │
└─────────────────────────────────────┘
            │ (lista)
            ▼
┌─────────────────────────────────────┐
│  MainActivity                       │
│  ─ lista de notas, agrupadas por    │
│    Hoje / Ontem / DD de mês         │
│  ─ × em cada nota → confirma apagar │
│  ─ FAB + → volta pra captura        │
└─────────────────────────────────────┘
```

## Como abrir o app rapidamente

Opção testada: **Bixby Routines** (S23 FE) com gatilho de duplo pressionar do botão lateral.

1. Configurações → Recursos avançados → Bixby Routines → **+**
2. SE: Botão Liga/Desliga → Pressionar duas vezes
3. ENTÃO: Abrir app → QuickNote
4. Salvar

Outras opções: atalho na home, ícone na lockscreen, widget de tela inicial.

## Integração com o LifeOS web

Tabela `quick_notes` é compartilhada com o dashboard. Aqui no app, o foco é **capturar** rápido. No LifeOS web (próxima etapa), uma seção do dashboard vai exibir essas notas — provavelmente em `index.html` da home, num card lateral.

Pra verificar: depois de salvar uma nota, dá pra ver no SQL editor:
```sql
select * from public.quick_notes order by created_at desc limit 10;
```
