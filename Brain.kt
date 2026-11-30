package com.ultron.assistant

import android.content.Context
import android.net.ConnectivityManager
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Brain {
    fun online(c: Context): Boolean =
        (c.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).activeNetwork != null

    fun facts(c: Context): List<String> {
        val a = JSONArray(c.getSharedPreferences("u", 0).getString("facts", "[]"))
        return (0 until a.length()).map { a.getString(it) }
    }
    fun addFact(c: Context, f: String) {
        val a = JSONArray(facts(c)); a.put(f)
        c.getSharedPreferences("u", 0).edit().putString("facts", a.toString()).apply()
    }
    private fun history(c: Context) = JSONArray(c.getSharedPreferences("u", 0).getString("hist", "[]"))
    private fun addHist(c: Context, role: String, t: String) {
        val h = history(c)
        h.put(JSONObject().put("role", role).put("parts", JSONArray().put(JSONObject().put("text", t))))
        val out = JSONArray()
        for (i in maxOf(0, h.length() - 20) until h.length()) out.put(h.get(i))
        c.getSharedPreferences("u", 0).edit().putString("hist", out.toString()).apply()
    }

    fun ask(c: Context, q: String): String {
        val key = c.getSharedPreferences("u", 0).getString("gk", "") ?: ""
        if (key.isBlank() || !online(c)) return "Internet ya Gemini key nahi hai. Offline mein main sirf commands kar sakta hoon."
        addHist(c, "user", q)
        val sys = "Aap Ultron hain, ek madadgar Roman Urdu/Hindi voice assistant. Jawab chhota dein (1-3 jumle). " +
            "User ke baare mein yaad: " + facts(c).joinToString("; ") +
            ". Nayi zaroori baat par aakhir mein nayi line par [YAAD: ...] likhein."
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sys))))
            .put("contents", history(c))
        return try {
            val con = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent")
                .openConnection() as HttpURLConnection
            con.requestMethod = "POST"; con.doOutput = true
            con.setRequestProperty("Content-Type", "application/json")
            con.setRequestProperty("x-goog-api-key", key)
            con.outputStream.use { it.write(body.toString().toByteArray()) }
            val resp = (if (con.responseCode < 400) con.inputStream else con.errorStream).bufferedReader().readText()
            if (con.responseCode >= 400) return "Gemini error ${con.responseCode}"
            var t = JSONObject(resp).getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
            Regex("\\[YAAD:\\s*(.+?)]").find(t)?.let { addFact(c, it.groupValues[1]); t = t.replace(it.value, "").trim() }
            addHist(c, "model", t)
            t
        } catch (e: Exception) { "Network masla: " + e.message }
    }
}
