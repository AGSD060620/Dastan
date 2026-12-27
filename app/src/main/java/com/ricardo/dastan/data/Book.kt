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
    val fileSize: Long = 0L, // 导入文件大小，重复导入比对用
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
// 示例书（依布拉音指定）：只展示书名/作者/封面，不内置正文（版权），导入自己的文件读全文。
val SAMPLE_BOOK = Book("sample","此间的少年","江南","SAMPLE",coverColor=0xFF3E5C50L)
const val SAMPLE_TEXT = """《此间的少年》· 江南

这是达斯坦的示例书，只展示封面与书目信息，不内置正文。

点藏书页右上角的 +，把你自己的 TXT 或 EPUB 导入进来（可多选），正文会被真实解析，进度、书签、摘抄都会保存在本机。"""
