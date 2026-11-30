package com.ultron.assistant

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.telephony.TelephonyManager
import android.telecom.TelecomManager

class CallReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.getStringExtra(TelephonyManager.EXTRA_STATE) != TelephonyManager.EXTRA_STATE_RINGING) return
        if (!c.getSharedPreferences("u", 0).getBoolean("auto", false)) return
        try {
            (c.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).acceptRingingCall()
            val am = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.mode = AudioManager.MODE_IN_CALL; am.isSpeakerphoneOn = true
        } catch (e: Exception) {}
    }
}
