package com.quicknote.app

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Note model — id é uuid (string) vindo do Supabase.
 */
data class Note(
    val id: String,
    val content: String,
    val createdAt: Long
) {
    fun formattedDate(): String {
        val sdf = SimpleDateFormat("dd MMM, HH:mm", Locale("pt", "BR"))
        return sdf.format(Date(createdAt))
    }

    fun dayHeader(): String {
        val now = Calendar.getInstance()
        val noteDate = Calendar.getInstance().apply { timeInMillis = createdAt }

        return when {
            isSameDay(now, noteDate) -> "Hoje"
            isYesterday(now, noteDate) -> "Ontem"
            else -> {
                val sdf = SimpleDateFormat("dd 'de' MMMM", Locale("pt", "BR"))
                sdf.format(Date(createdAt))
            }
        }
    }

    private fun isSameDay(c1: Calendar, c2: Calendar): Boolean {
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
                c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }

    private fun isYesterday(today: Calendar, other: Calendar): Boolean {
        val yesterday = Calendar.getInstance().apply {
            timeInMillis = today.timeInMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return isSameDay(yesterday, other)
    }
}

/**
 * Cliente Supabase mínimo (REST direto, sem SDK).
 * - insertNote(content, callback)
 * - getAllNotes(callback)
 * - deleteNote(id, callback)
 *
 * Todas as operações rodam em thread de IO; callbacks são entregues na main.
 */
object SupabaseRepo {

    private const val URL = "https://drwpnihxjpmdlywchcyf.supabase.co"
    private const val KEY = "sb_publishable_PsQTeR5U86oZtb-Qvq2myw_3yPa7bsN"
    private const val TABLE = "quick_notes"

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** Parser de timestamptz do Postgres: ex. 2026-04-27T13:45:21.123456+00:00 */
    private fun parseTs(s: String): Long {
        // Supabase devolve em ISO-8601 com timezone offset.
        // SimpleDateFormat de Android tem suporte limitado a frações; normalizo antes.
        val cleaned = s
            .replace(Regex("\\.\\d+"), "")  // remove frações de segundo
            .replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2") // +00:00 -> +0000
            .replace(Regex("Z$"), "+0000")
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return try {
            sdf.parse(cleaned)?.time ?: System.currentTimeMillis()
        } catch (_: ParseException) {
            System.currentTimeMillis()
        }
    }

    private fun openConn(path: String, method: String): HttpURLConnection {
        val u = URL("$URL/rest/v1/$path")
        val c = u.openConnection() as HttpURLConnection
        c.requestMethod = method
        c.setRequestProperty("apikey", KEY)
        c.setRequestProperty("Authorization", "Bearer $KEY")
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("Accept", "application/json")
        c.connectTimeout = 10000
        c.readTimeout = 10000
        return c
    }

    private fun readBody(c: HttpURLConnection): String {
        val stream = if (c.responseCode in 200..299) c.inputStream else c.errorStream
        return BufferedReader(InputStreamReader(stream ?: return "")).use { it.readText() }
    }

    fun getAllNotes(cb: (Result<List<Note>>) -> Unit) {
        executor.execute {
            try {
                // ?select=*&order=created_at.desc&limit=500
                val c = openConn("$TABLE?select=*&order=created_at.desc&limit=500", "GET")
                val body = readBody(c)
                if (c.responseCode !in 200..299) {
                    main.post { cb(Result.failure(Exception("HTTP ${c.responseCode}: $body"))) }
                    return@execute
                }
                val arr = JSONArray(body)
                val notes = mutableListOf<Note>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    notes.add(
                        Note(
                            id = o.getString("id"),
                            content = o.optString("content", ""),
                            createdAt = parseTs(o.getString("created_at"))
                        )
                    )
                }
                main.post { cb(Result.success(notes)) }
            } catch (e: Exception) {
                main.post { cb(Result.failure(e)) }
            }
        }
    }

    fun insertNote(content: String, cb: (Result<Note>) -> Unit) {
        executor.execute {
            try {
                val c = openConn(TABLE, "POST")
                c.doOutput = true
                c.setRequestProperty("Prefer", "return=representation")
                val payload = JSONObject().put("content", content).toString()
                OutputStreamWriter(c.outputStream).use { it.write(payload) }
                val body = readBody(c)
                if (c.responseCode !in 200..299) {
                    main.post { cb(Result.failure(Exception("HTTP ${c.responseCode}: $body"))) }
                    return@execute
                }
                val arr = JSONArray(body)
                if (arr.length() == 0) {
                    main.post { cb(Result.failure(Exception("resposta vazia"))) }
                    return@execute
                }
                val o = arr.getJSONObject(0)
                val n = Note(
                    id = o.getString("id"),
                    content = o.optString("content", ""),
                    createdAt = parseTs(o.getString("created_at"))
                )
                main.post { cb(Result.success(n)) }
            } catch (e: Exception) {
                main.post { cb(Result.failure(e)) }
            }
        }
    }

    fun deleteNote(id: String, cb: (Result<Unit>) -> Unit) {
        executor.execute {
            try {
                val c = openConn("$TABLE?id=eq.$id", "DELETE")
                val body = readBody(c)
                if (c.responseCode !in 200..299) {
                    main.post { cb(Result.failure(Exception("HTTP ${c.responseCode}: $body"))) }
                    return@execute
                }
                main.post { cb(Result.success(Unit)) }
            } catch (e: Exception) {
                main.post { cb(Result.failure(e)) }
            }
        }
    }
}
