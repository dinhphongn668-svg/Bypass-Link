package com.nigei.bypasskey

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

object IntentLauncher {
    fun pickBest(list: List<String>): String? {
        if (list.isEmpty()) return null
        val cleaned = list.map { it.trim() }.filter { it.isNotBlank() && !LinkChain.isJunk(it) }
        if (cleaned.isEmpty()) return null
        cleaned.firstOrNull { LinkChain.isDirect(it) }?.let { return it }
        return cleaned.filter { it.startsWith("http") }.maxByOrNull { it.length } ?: cleaned.first()
    }

    fun open(ctx: Context, url: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage("com.android.chrome")
            }
            try { ctx.startActivity(intent); true }
            catch (_: ActivityNotFoundException) {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                true
            }
        } catch (_: Exception) { false }
    }
}
