package com.ultron.assistant

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.*
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class UltronService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var rec: SpeechRecognizer? = null
    private lateinit var speaker: Speaker
    private var awaiting = false
    private var speaking = false
    private var alive = true
    private val wake = Regex("(hey |hi |ok )?(ultron|altron|ultran|ultra on|alt ron|oltron)")

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val ch = "u"
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(NotificationChannel(ch, "Ultron", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, ch).setContentTitle("Ultron sun raha hai")
            .setContentText("Bolein: Hey Ultron").setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        else startForeground(1, n)
        if (!::speaker.isInitialized) speaker = Speaker(this)
        alive = true
        main.post { if (rec == null) setup(); listen() }
        return START_STICKY
    }

    private fun setup() {
        rec = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(r: Bundle?) {
                    val t = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (t.isNullOrBlank()) again() else process(t)
                }
                override fun onError(e: Int) { again() }
                override fun onReadyForSpeech(p: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(p: Bundle?) {}
                override fun onEvent(t: Int, p: Bundle?) {}
            })
        }
    }

    private fun again() { if (alive && !speaking) main.postDelayed({ listen() }, 600) }

    private fun listen() {
        if (!alive || speaking) return
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
        try { rec?.startListening(i) } catch (e: Exception) { again() }
    }

    private fun process(text: String) {
        val t = text.lowercase().trim()
        val m = wake.find(t)
        when {
            m != null -> {
                val cmd = t.substring(m.range.last + 1).trim(' ', ',', '.')
                if (cmd.isBlank()) { awaiting = true; say("Ji, boliye") } else run(cmd)
            }
            awaiting -> { awaiting = false; run(t) }
            else -> again()
        }
    }

    private fun run(cmd: String) {
        Thread {
            val reply = Actions.handle(this, cmd) ?: Brain.ask(this, cmd)
            main.post { say(reply) }
        }.start()
    }

    private fun say(t: String) {
        speaking = true
        rec?.cancel()
        speaker.speak(t) { speaking = false; again() }
    }

    override fun onDestroy() { alive = false; rec?.destroy(); speaker.stop(); super.onDestroy() }
}
