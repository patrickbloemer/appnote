package com.quicknote.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class QuickCaptureActivity : AppCompatActivity() {

    private lateinit var editText: EditText
    private lateinit var btnSave: ImageButton
    private lateinit var btnClose: ImageButton
    private lateinit var btnList: ImageButton
    private lateinit var tvHint: TextView
    private var saving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quick_capture)

        editText = findViewById(R.id.etNote)
        btnSave = findViewById(R.id.btnSave)
        btnClose = findViewById(R.id.btnClose)
        btnList = findViewById(R.id.btnList)
        tvHint = findViewById(R.id.tvHint)

        editText.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_DONE ||
                (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            ) {
                saveAndFinish(closeApp = false)
                true
            } else {
                false
            }
        }

        btnSave.setOnClickListener { saveAndFinish(closeApp = false) }
        btnClose.setOnClickListener { finishAffinity() }
        btnList.setOnClickListener {
            val txt = editText.text.toString().trim()
            if (txt.isNotEmpty()) {
                saveAndFinish(openList = true)
            } else {
                openList()
            }
        }

        editText.post {
            editText.requestFocus()
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun openList() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(editText.windowToken, 0)
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun saveAndFinish(openList: Boolean = false, closeApp: Boolean = true) {
        if (saving) return
        val text = editText.text.toString().trim()
        if (text.isEmpty()) {
            tvHint.visibility = View.VISIBLE
            return
        }
        saving = true
        btnSave.isEnabled = false

        SupabaseRepo.insertNote(text) { result ->
            saving = false
            btnSave.isEnabled = true
            result.fold(
                onSuccess = {
                    editText.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)
                    Toast.makeText(this, "✓ Nota salva", Toast.LENGTH_SHORT).show()
                    setResult(Activity.RESULT_OK)
                    when {
                        openList -> {
                            startActivity(Intent(this, MainActivity::class.java))
                            finish()
                        }
                        closeApp -> finishAffinity()
                        else -> {
                            editText.text.clear()
                            tvHint.visibility = View.GONE
                        }
                    }
                },
                onFailure = { e ->
                    Toast.makeText(this, "Erro: ${e.message}", Toast.LENGTH_LONG).show()
                }
            )
        }
    }

    override fun onBackPressed() {
        val text = editText.text.toString().trim()
        if (text.isNotEmpty()) {
            saveAndFinish(closeApp = true)
        } else {
            super.onBackPressed()
        }
    }
}
