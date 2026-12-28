package com.ricardo.dastan.data

/** Page-based reading progress: last page is 1.0, empty book is 0. */
fun readingProgress(pageIndex: Int, totalPages: Int): Float {
    if (totalPages <= 0) return 0f
    return ((pageIndex + 1).toFloat() / totalPages).coerceIn(0f, 1f)
}
