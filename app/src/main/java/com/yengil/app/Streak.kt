package com.yengil.app

object Streak {
    /** Bugundan orqaga ketma-ket nechta kun ilova ochilgan. */
    fun current(days: Set<Long>, today: Long): Int {
        var d = if (today in days) today else today - 1
        var n = 0
        while (d in days) { n++; d-- }
        return n
    }
    fun parse(s: String): Set<Long> = s.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
    fun format(days: Set<Long>, today: Long): String = days.filter { it > today - 120 }.sorted().joinToString(",")
}
