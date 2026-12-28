package com.ricardo.dastan.data
/** 本地书籍。fileName/coverPath 为应用私有目录内相对文件名；uri 为旧版 SAF 来源。 */
data class Book(
    val id: String, val title: String, val author: String,
    val format: String, // TXT / EPUB
    val uri: String = "", val coverColor: Long = 0xFF7A4A2BL,
    val progress: Float = 0f, val lastReadAt: Long = 0L,
    val fileName: String = "", val coverPath: String = "",
    val chapterIndex: Int = 0, val scrollOffset: Int = 0,
    val finished: Boolean = false, val finishedAt: Long = 0L,
    val fileSize: Long = 0L,
)
data class Bookmark(
    val id: String, val bookId: String, val chapterIndex: Int,
    val scrollOffset: Int, val label: String, val createdAt: Long,
)
data class Excerpt(
    val id: String, val bookId: String, val bookTitle: String,
    val chapterTitle: String, val text: String, val createdAt: Long,
    val note: String = "",
)
data class Chapter(val title: String, val text: String)
val SAMPLE_BOOK = Book("sample","此间的少年","江南","SAMPLE",coverColor=0xFF3E5C50L)
