package com.ultron.assistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val sp = getSharedPreferences("u", 0)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 80, 40, 40) }
        fun label(t: String) = TextView(this).apply { text = t; setPadding(0, 20, 0, 0) }.also { root.addView(it) }
        fun field(t: String, key: String, def: String = "", pw: Boolean = false): EditText {
            label(t)
            return EditText(this).apply {
                setText(sp.getString(key, def))
                if (pw) transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()
            }.also { root.addView(it) }
        }
        fun btn(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() } }.also { root.addView(it) }

        root.addView(TextView(this).apply { text = "Ultron Assistant"; textSize = 24f })
        val gk = field("Gemini API key", "gk", pw = true)
        val ek = field("ElevenLabs API key", "ek", pw = true)
        val vid = field("ElevenLabs Voice ID", "vid", "hA0RyxVmITMttngSpcOF")
        val sw = Switch(this).apply { text = "Calls khud uthao"; isChecked = sp.getBoolean("auto", false) }
        root.addView(sw)

        btn("Save + Ultron start karo") {
            sp.edit().putString("gk", gk.text.toString().trim()).putString("ek", ek.text.toString().trim())
                .putString("vid", vid.text.toString().trim()).putBoolean("auto", sw.isChecked).apply()
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS,
                Manifest.permission.READ_PHONE_STATE, Manifest.permission.ANSWER_PHONE_CALLS,
                Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS), 1)
            ContextCompat.startForegroundService(this, Intent(this, UltronService::class.java))
            Toast.makeText(this, "Ultron chalu. Bolein: Hey Ultron", Toast.LENGTH_LONG).show()
        }
        btn("1) Accessibility ON karein (phone control)") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        btn("2) 'Display over other apps' allow karein") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        btn("Ultron band karo") { stopService(Intent(this, UltronService::class.java)) }
        setContentView(ScrollView(this).apply { addView(root) })
    }
}
