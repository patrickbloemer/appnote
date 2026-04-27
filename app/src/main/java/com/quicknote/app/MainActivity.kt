package com.quicknote.app

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var tvEmpty: View
    private lateinit var tvLoading: View
    private lateinit var tvError: TextView
    private lateinit var btnQuickCapture: View
    private lateinit var btnRetry: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        recyclerView = findViewById(R.id.recyclerView)
        tvEmpty = findViewById(R.id.tvEmpty)
        tvLoading = findViewById(R.id.tvLoading)
        tvError = findViewById(R.id.tvError)
        btnRetry = findViewById(R.id.btnRetry)
        btnQuickCapture = findViewById(R.id.btnQuickCapture)

        recyclerView.layoutManager = LinearLayoutManager(this)

        btnQuickCapture.setOnClickListener {
            startActivity(Intent(this, QuickCaptureActivity::class.java))
            finish()
        }
        btnRetry.setOnClickListener { loadNotes() }

        loadNotes()
    }

    override fun onResume() {
        super.onResume()
        loadNotes()
    }

    private fun loadNotes() {
        recyclerView.visibility = View.GONE
        tvEmpty.visibility = View.GONE
        tvError.visibility = View.GONE
        btnRetry.visibility = View.GONE
        tvLoading.visibility = View.VISIBLE

        SupabaseRepo.getAllNotes { result ->
            tvLoading.visibility = View.GONE
            result.fold(
                onSuccess = { notes ->
                    if (notes.isEmpty()) {
                        tvEmpty.visibility = View.VISIBLE
                    } else {
                        recyclerView.visibility = View.VISIBLE
                        recyclerView.adapter = NotesAdapter(notes) { note ->
                            confirmDelete(note)
                        }
                    }
                },
                onFailure = { e ->
                    tvError.text = "Erro ao carregar: ${e.message}"
                    tvError.visibility = View.VISIBLE
                    btnRetry.visibility = View.VISIBLE
                }
            )
        }
    }

    private fun confirmDelete(note: Note) {
        AlertDialog.Builder(this)
            .setTitle("Apagar nota?")
            .setMessage(if (note.content.length > 80) note.content.take(80) + "..." else note.content)
            .setPositiveButton("Apagar") { _, _ ->
                SupabaseRepo.deleteNote(note.id) { result ->
                    result.fold(
                        onSuccess = {
                            Toast.makeText(this, "✓ Apagada", Toast.LENGTH_SHORT).show()
                            loadNotes()
                        },
                        onFailure = { e ->
                            Toast.makeText(this, "Erro: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    )
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}

class NotesAdapter(
    private val notes: List<Note>,
    private val onDelete: (Note) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_NOTE = 1
    }

    private val items: List<Any> = buildList {
        var lastDay = ""
        notes.forEach { note ->
            val day = note.dayHeader()
            if (day != lastDay) {
                add(day)
                lastDay = day
            }
            add(note)
        }
    }

    override fun getItemViewType(position: Int) =
        if (items[position] is String) TYPE_HEADER else TYPE_NOTE

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderViewHolder(inflater.inflate(R.layout.item_header, parent, false))
        } else {
            NoteViewHolder(inflater.inflate(R.layout.item_note, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is HeaderViewHolder -> holder.bind(items[position] as String)
            is NoteViewHolder -> holder.bind(items[position] as Note, onDelete)
        }
    }

    override fun getItemCount() = items.size

    class HeaderViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val tvHeader: TextView = view.findViewById(R.id.tvHeader)
        fun bind(header: String) { tvHeader.text = header }
    }

    class NoteViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val tvContent: TextView = view.findViewById(R.id.tvContent)
        private val tvTime: TextView = view.findViewById(R.id.tvTime)
        private val btnDelete: ImageButton = view.findViewById(R.id.btnDelete)

        fun bind(note: Note, onDelete: (Note) -> Unit) {
            tvContent.text = note.content
            tvTime.text = note.formattedDate()
            btnDelete.setOnClickListener { onDelete(note) }
        }
    }
}
