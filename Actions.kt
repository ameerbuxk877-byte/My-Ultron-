package com.ultron.assistant

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telecom.TelecomManager
import java.text.SimpleDateFormat
import java.util.*

object Actions {
    private fun start(c: Context, i: Intent) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        (UltronAccessibility.inst ?: c).startActivity(i)
    }

    fun handle(c: Context, raw: String): String? {
        val q = raw.lowercase().trim()
        val a = UltronAccessibility.inst

        if (Regex("(call|phone).*(utha|uthao|answer|receive|le lo)|(utha|uthao|answer).*(call|phone)").containsMatchIn(q)) return answer(c)

        Regex("^(?:remember|yaad rakho)[:,\\s]+(.+)").find(q)?.let { Brain.addFact(c, it.groupValues[1]); return "Theek hai, yaad rakh liya." }
        if (Regex("kya yaad|what do you remember").containsMatchIn(q)) {
            val f = Brain.facts(c)
            return if (f.isEmpty()) "Abhi kuch yaad nahi hai." else "Mujhe yaad hai: " + f.joinToString(", ")
        }
        if (Regex("^(time|waqt|kitne baje)|what time").containsMatchIn(q)) return "Abhi " + SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()) + " hue hain."

        // Phone control
        fun g(act: Int, ok: String) = if (a == null) "Pehle Accessibility ON karein." else { a.performGlobalAction(act); ok }
        when {
            Regex("^(go )?back$|^wapas|^peeche").containsMatchIn(q) -> return g(AccessibilityService.GLOBAL_ACTION_BACK, "Wapas.")
            Regex("^(go )?home|home screen|ghar").containsMatchIn(q) -> return g(AccessibilityService.GLOBAL_ACTION_HOME, "Home.")
            Regex("recent").containsMatchIn(q) -> return g(AccessibilityService.GLOBAL_ACTION_RECENTS, "Recent apps.")
            Regex("notification").containsMatchIn(q) -> return g(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS, "Notifications.")
            Regex("screenshot").containsMatchIn(q) && Build.VERSION.SDK_INT >= 28 -> return g(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT, "Screenshot le liya.")
            Regex("scroll down|neeche").containsMatchIn(q) -> return if (a == null) "Pehle Accessibility ON karein." else { a.swipe(true); "Neeche." }
            Regex("scroll up|upar").containsMatchIn(q) -> return if (a == null) "Pehle Accessibility ON karein." else { a.swipe(false); "Upar." }
        }
        Regex("^(?:click|tap|dabao|press)\\s+(.+)").find(q)?.let {
            return if (a == null) "Pehle Accessibility ON karein." else if (a.clickText(it.groupValues[1])) "Dabaya." else "Screen par '${it.groupValues[1]}' nahi mila."
        }
        Regex("^(?:type|likho)\\s+(.+)", RegexOption.IGNORE_CASE).find(raw.trim())?.let {
            return if (a == null) "Pehle Accessibility ON karein." else if (a.typeText(it.groupValues[1])) "Likh diya." else "Koi text box select nahi hai."
        }

        // Open app
        val open = Regex("^(?:open|kholo|launch)\\s+(.+)").find(q) ?: Regex("^(.+?)\\s+(?:open|kholo|khol do|open karo|open kro)$").find(q)
        if (open != null) return openApp(c, open.groupValues[1].trim())

        // Songs
        val song = Regex("^(?:play|chalao|bajao|lagao)\\s+(.+)").find(q)
            ?: Regex("^(.+?)\\s+(?:chalao|bajao|lagao|laga do|suna do|sunao|play karo)$").find(q)
        if (song != null) {
            val n = song.groupValues[1].replace(Regex("\\b(ka|ki|ke|ek|mujhe|koi|gana|gaana|song)\\b"), " ").trim()
            val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode("$n song")))
                .setPackage("com.google.android.youtube")
            return try { start(c, i); "$n YouTube par khol raha hoon." } catch (e: Exception) {
                start(c, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode("$n song")))); "$n khol raha hoon."
            }
        }

        // Call a contact
        val call = Regex("^(?:call|phone)\\s+(.+)").find(q) ?: Regex("^(.+?)\\s+(?:ko\\s+)?(?:call|phone)\\s*(?:karo|kro|lagao|kar do)$").find(q)
        if (call != null) return callContact(c, call.groupValues[1].trim())

        return null
    }

    private fun openApp(c: Context, name: String): String {
        val pm = c.packageManager
        val list = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        val hit = list.firstOrNull { it.loadLabel(pm).toString().lowercase() == name }
            ?: list.firstOrNull { it.loadLabel(pm).toString().lowercase().contains(name) }
            ?: return "$name naam ki app nahi mili."
        val i = pm.getLaunchIntentForPackage(hit.activityInfo.packageName) ?: return "App khul nahi saki."
        start(c, i)
        return hit.loadLabel(pm).toString() + " khol di."
    }

    private fun answer(c: Context): String = try {
        if (c.checkSelfPermission(android.Manifest.permission.ANSWER_PHONE_CALLS) != PackageManager.PERMISSION_GRANTED) "Call permission allow karein."
        else { (c.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).acceptRingingCall(); "Call utha li." }
    } catch (e: Exception) { "Call nahi utha saka." }

    private fun callContact(c: Context, name: String): String {
        if (c.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return "Contacts permission allow karein."
        c.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?", arrayOf("%$name%"), null)?.use {
            if (it.moveToFirst()) {
                return try { start(c, Intent(Intent.ACTION_CALL, Uri.parse("tel:" + it.getString(0)))); "$name ko call laga raha hoon." }
                catch (e: SecurityException) { "Call permission allow karein." }
            }
        }
        return "$name contacts mein nahi mila."
    }
}
