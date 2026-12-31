package com.spidy.ai.apps

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.spidy.ai.access.SpidyAccessibilityService

object AppLauncher {

    private const val CHANNEL = "spidy_actions"

    private class Target(
        val names: List<String>,
        val packages: List<String>,
        val webUrl: String? = null,
        val settings: Boolean = false
    )

    private val targets = listOf(
        Target(listOf("whatsapp business", "whatsapp biz", "व्हाट्सएप बिजनेस"), listOf("com.whatsapp.w4b")),
        Target(listOf("whatsapp", "व्हाट्सएप", "व्हाट्सऐप"), listOf("com.whatsapp", "com.whatsapp.w4b")),
        Target(listOf("instagram", "insta", "इंस्टाग्राम"), listOf("com.instagram.android"), webUrl = "https://www.instagram.com"),
        Target(listOf("chrome", "क्रोम"), listOf("com.android.chrome"), webUrl = "https://www.google.com"),
        Target(listOf("youtube music", "यूट्यूब म्यूजिक"), listOf("com.google.android.apps.youtube.music"), webUrl = "https://music.youtube.com"),
        Target(listOf("youtube", "यूट्यूब"), listOf("com.google.android.youtube"), webUrl = "https://www.youtube.com"),
        Target(listOf("settings", "setting", "सेटिंग"), emptyList(), settings = true)
    )

    private val openWords = listOf("kholo", "khol", "kholna", "open", "खोलो", "खोल")
    private val fillerWords = listOf(
        "kholo", "khol", "kholna", "open", "karo", "kar", "do", "please",
        "mera", "meri", "zara", "खोलो", "खोल"
    )

    fun tryHandle(context: Context, text: String): String? {
        val q = text.lowercase().trim()
        if (listOf("tap test", "click", "screen par tap", "screen pe tap", "screen par click", "screen pe click", "tap karo", "click karo").any { q.contains(it) }) {
            return if (SpidyAccessibilityService.tapCenter()) "Tap kar diya" else "Accessibility service on nahi hai"
        }
        if (q.isEmpty()) return null
        if (openWords.none { q.contains(it) }) return null
        val cleaned = fillerWords
            .fold(q) { acc, w -> acc.replace(w, " ") }
            .replace(Regex("\\s+"), " ")
            .trim()
        return openApp(context, cleaned)
    }

    fun openApp(context: Context, name: String): String {
        if (name.isEmpty()) return "Kaunsa app kholna hai?"
        val pm = context.packageManager

        val target = targets
            .flatMap { t -> t.names.map { it to t } }
            .sortedByDescending { it.first.length }
            .firstOrNull { name.contains(it.first) }
            ?.second

        if (target != null) {
            if (target.settings) {
                return openIntent(context, Intent(Settings.ACTION_SETTINGS), "Settings")
            }
            for (pkg in target.packages) {
                val intent = pm.getLaunchIntentForPackage(pkg) ?: continue
                return openIntent(context, intent, target.names.first())
            }
            val url = target.webUrl
            if (url != null) {
                return openIntent(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)), target.names.first())
            }
            return "${target.names.first()} phone mein nahi mila"
        }

        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val match = pm.queryIntentActivities(launcher, 0).firstOrNull {
            it.loadLabel(pm).toString().lowercase().contains(name)
        } ?: return "\"$name\" naam ka app mujhe dikha hi nahi"
        val label = match.loadLabel(pm).toString()
        val intent = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            ?: return "$label abhi nahi khul sakta"
        return openIntent(context, intent, label)
    }

    private fun openIntent(context: Context, intent: Intent, label: String): String {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        // Chat screen se, ya overlay permission hone par background se seedha khulega
        if (context is Activity || Settings.canDrawOverlays(context)) {
            return try {
                context.startActivity(intent)
                "$label khol raha hoon"
            } catch (e: Exception) {
                "$label nahi khul paya: ${e.message}"
            }
        }

        // Permission nahi hai to tap wali notification
        return try {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "SPIDY actions", NotificationManager.IMPORTANCE_HIGH)
            )
            val pi = PendingIntent.getActivity(
                context, label.hashCode(), intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val n = Notification.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_send)
                .setContentTitle("$label kholo")
                .setContentText("Tap karo, $label khul jayega")
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            nm.notify(label.hashCode(), n)
            "$label ka notification bheja, usko tap karo"
        } catch (e: Exception) {
            "$label nahi khul paya: ${e.message}"
        }
    }
}
