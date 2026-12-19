package com.nigei.bypasskey

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

object PermissionGate {
    fun hasOverlay(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Settings.canDrawOverlays(ctx) else true

    fun requestOverlay(ctx: Context) {
        val i = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
            .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        ctx.startActivity(i)
    }

    fun hasNotification(ctx: Context): Boolean =
        ctx.getSharedPreferences("perm", Context.MODE_PRIVATE).getBoolean("notif_asked", false)

    fun markAsked(ctx: Context) {
        ctx.getSharedPreferences("perm", Context.MODE_PRIVATE).edit().putBoolean("notif_asked", true).apply()
    }

    fun missing(ctx: Context): List<String> {
        val out = mutableListOf<String>()
        if (!hasOverlay(ctx)) out.add("overlay")
        if (!hasNotification(ctx)) out.add("notification")
        return out
    }
}
