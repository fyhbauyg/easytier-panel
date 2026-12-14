package com.congge.easytierpanel.data

/** Pure version comparison used by the GitHub release checker and JVM tests. */
object UpdateVersion {
    fun normalize(raw: String): String = raw.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')

    /** 2.10.0 > 2.9.9; missing segments count as zero. Non-numeric suffixes are ignored per segment. */
    fun newer(latest: String, current: String): Boolean {
        val a = normalize(latest).split('.').map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val b = normalize(current).split('.').map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
