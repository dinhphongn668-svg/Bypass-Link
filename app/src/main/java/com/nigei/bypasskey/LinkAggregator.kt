package com.nigei.bypasskey

object LinkAggregator {
    private val found = mutableListOf<Pair<String, String>>()

    fun add(source: String, value: String) {
        if (value.isBlank()) return
        if (found.none { it.second == value }) found.add(source to value)
    }

    fun all(): List<Pair<String, String>> = found.toList()
    fun clear() = found.clear()

    fun best(): String? {
        return found.map { it.second }
            .firstOrNull { Regex("\\.(apk|zip|rar)|mediafire|drive\\.google|mega\\.nz|dropbox").containsMatchIn(it) }
            ?: found.firstOrNull()?.second
    }
}
