package com.ultron.assistant

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class Speaker(private val c: Context) {
    private val main = Handler(Looper.getMainLooper())
    private var mp: MediaPlayer? = null
    private var tts: TextToSpeech = TextToSpeech(c) { if (it == TextToSpeech.SUCCESS) tts.language = Locale("hi", "IN") }

    fun speak(text: String, done: () -> Unit) {
        Thread {
            val sp = c.getSharedPreferences("u", 0)
            val ek = sp.getString("ek", "") ?: ""
            val vid = sp.getString("vid", "") ?: ""
            var file: File? = null
            if (ek.isNotBlank() && vid.isNotBlank() && Brain.online(c)) {
                try {
                    val con = URL("https://api.elevenlabs.io/v1/text-to-speech/$vid").openConnection() as HttpURLConnection
                    con.requestMethod = "POST"; con.doOutput = true
                    con.setRequestProperty("xi-api-key", ek)
                    con.setRequestProperty("Content-Type", "application/json")
                    con.outputStream.use {
                        it.write(JSONObject().put("text", text).put("model_id", "eleven_multilingual_v2").toString().toByteArray())
                    }
                    if (con.responseCode == 200) {
                        file = File(c.cacheDir, "tts.mp3")
                        file.outputStream().use { o -> con.inputStream.copyTo(o) }
                    }
                } catch (e: Exception) { file = null }
            }
            main.post { if (file != null) play(file, text, done) else fallback(text, done) }
        }.start()
    }

    private fun play(f: File, text: String, done: () -> Unit) {
        try {
            mp?.release()
            mp = MediaPlayer().apply {
                setDataSource(f.path)
                setOnCompletionListener { done() }
                setOnErrorListener { _, _, _ -> done(); true }
                prepare(); start()
            }
        } catch (e: Exception) { fallback(text, done) }
    }

    private fun fallback(text: String, done: () -> Unit) {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { main.post(done) }
            @Deprecated("x") override fun onError(id: String?) { main.post(done) }
        })
        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "u") == TextToSpeech.ERROR) done()
    }

    fun stop() { mp?.release(); mp = null; tts.stop() }
}
