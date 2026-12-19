package com.nigei.bypasskey

import android.content.Context
import android.content.Intent
import android.net.Uri
import rikka.shizuku.Shizuku

object ShizukuBridge {
    private const val REQ = 5001
    var granted = false
        private set

    fun isAvailable(): Boolean = try {
        Shizuku.pingBinder()
    } catch (_: Throwable) { false }

    fun checkPermission(): Boolean = try {
        if (!isAvailable()) return false
        if (Shizuku.isPreV11()) true
        else Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) { false }

    fun requestPermission() {
        try {
            if (!isAvailable()) return
            if (Shizuku.isPreV11()) return
            Shizuku.requestPermission(REQ)
        } catch (_: Throwable) {}
    }

    fun openChromeWithUrl(ctx: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            setPackage("com.android.chrome")
        }
        try { ctx.startActivity(intent) } catch (_: Throwable) {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }

    fun shell(cmd: String): String {
        return try {
            val p = Shizuku.newProcess(arrayOf("sh", "-c", cmd), null, null)
            p.inputStream.bufferedReader().readText()
        } catch (_: Throwable) { "" }
    }
}
