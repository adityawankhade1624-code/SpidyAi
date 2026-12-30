package com.spidy.ai.apps

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

object AppLauncher {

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

    // Agar text app kholne ka command hai to reply text dega, warna null (Gemini ko jaane dega)
    fun tryHandle(context: Context, text: String): String? {
        val q = text.lowercase().trim()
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
                launch(context, Intent(Settings.ACTION_SETTINGS))
                return "Settings khol raha hoon"
            }
            for (pkg in target.packages) {
                val intent = pm.getLaunchIntentForPackage(pkg)
                if (intent != null) {
                    launch(context, intent)
                    return "${target.names.first()} khol raha hoon"
                }
            }
            val url = target.webUrl
            if (url != null) {
                launch(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                return "App nahi mila, browser mein khol raha hoon"
            }
            return "${target.names.first()} app is phone mein nahi mila"
        }

        // Baaki sab installed apps: label ke naam se dhoondho
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val match = pm.queryIntentActivities(launcher, 0).firstOrNull {
            it.loadLabel(pm).toString().lowercase().contains(name)
        } ?: return "Ye app phone mein nahi mila"
        val intent = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            ?: return "Ye app abhi nahi khul sakta"
        launch(context, intent)
        return "${match.loadLabel(pm)} khol raha hoon"
    }

    private fun launch(context: Context, intent: Intent) {
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        if (context !is Activity && android.provider.Settings.canDrawOverlays(context)) {
            return try {
                context.startActivity(intent)
                "$label khol raha hoon"
            } catch (e: Exception) {
                "$label nahi khul paya: ${e.message}"
            }
        })
        }, 2500)
    }
}
