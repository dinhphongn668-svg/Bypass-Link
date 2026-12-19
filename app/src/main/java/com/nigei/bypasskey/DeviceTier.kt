package com.nigei.bypasskey

import android.app.ActivityManager
import android.content.Context

enum class DeviceTier { LOW, MID, HIGH }

data class AutomationConfig(
    val tickMs: Long,
    val pageLoadTimeout: Long,
    val stepTimeout: Long,
    val enableCache: Boolean,
    val maxConcurrentJs: Int
)

object DeviceTierDetector {
    fun detect(ctx: Context): DeviceTier {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val totalMb = mi.totalMem / (1024 * 1024)
        val cores = Runtime.getRuntime().availableProcessors()
        return when {
            totalMb < 2500 || cores <= 2 -> DeviceTier.LOW
            totalMb < 4500 || cores <= 4 -> DeviceTier.MID
            else -> DeviceTier.HIGH
        }
    }
}

fun configFor(tier: DeviceTier) = when (tier) {
    DeviceTier.LOW  -> AutomationConfig(400, 8000, 2500, true, 2)
    DeviceTier.MID  -> AutomationConfig(250, 6000, 2000, true, 3)
    DeviceTier.HIGH -> AutomationConfig(120, 5000, 1500, false, 4)
}
