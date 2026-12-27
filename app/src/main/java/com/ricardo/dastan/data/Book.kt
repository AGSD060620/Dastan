package com.ricardo.dastan.data
/** 本地书籍。fileName/coverPath 为应用私有目录内相对文件名；uri 为旧版 SAF 来源。 */
data class Book(
    val id: String, val title: String, val author: String,
    val format: String, // TXT / EPUB / SAMPLE
    val uri: String = "", val coverColor: Long = 0xFF7A4A2BL,
    val progress: Float = 0f, val lastReadAt: Long = 0L,
    val fileName: String = "", val coverPath: String = "",
    val chapterIndex: Int = 0, val scrollOffset: Int = 0,
    val finished: Boolean = false, val finishedAt: Long = 0L,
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
val SAMPLE_BOOK = Book("sample","达斯坦 · 示例","佚名","SAMPLE",coverColor=0xFF5B4A68L)
const val SAMPLE_TEXT = """达斯坦，是中亚大地上流传千年的叙事诗。

它讲英雄远行，讲恋人相望，讲一条渠如何穿过石头与黄沙，把水带到人住的地方。

这是一本示例书，用来确认达斯坦的书架、阅读页、书签与备份都能工作。把你的 TXT 或 EPUB 导入藏书，它就会出现在这里，正文会被真实解析出来。"""
