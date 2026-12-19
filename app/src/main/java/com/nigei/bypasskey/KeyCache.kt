package com.nigei.bypasskey

import android.content.Context

object KeyCache {
    private const val PREF = "nigei_cache"
    fun get(ctx: Context, host: String): String? =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(host, null)
    fun put(ctx: Context, host: String, value: String) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(host, value).apply()
    }
}
