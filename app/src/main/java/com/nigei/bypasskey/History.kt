package com.nigei.bypasskey

import android.content.Context

object History {
    private const val P = "history"
    fun save(ctx: Context, site: String, value: String) {
        val sp = ctx.getSharedPreferences(P, Context.MODE_PRIVATE)
        val cur = sp.getString(site, "") ?: ""
        sp.edit().putString(site, (cur + "\n" + value).takeLast(2000)).apply()
    }
    fun get(ctx: Context, site: String): String =
        ctx.getSharedPreferences(P, Context.MODE_PRIVATE).getString(site, "") ?: ""
}
