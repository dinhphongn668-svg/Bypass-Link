package com.nigei.bypasskey

object LinkQueue {
    private val q = ArrayDeque<String>()
    fun add(u: String) { if (u.isNotBlank()) q.addLast(u.trim()) }
    fun next(): String? = q.removeFirstOrNull()
    fun isEmpty() = q.isEmpty()
    fun clear() = q.clear()
}
