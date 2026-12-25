package com.ricardo.dastan.data
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
interface BookRepository {
    fun loadBooks(): List<Book>; fun saveBooks(books: List<Book>)
    fun loadSettings(): ReaderSettings; fun saveSettings(s: ReaderSettings)
    fun loadBookmarks(): List<Bookmark>; fun saveBookmarks(b: List<Bookmark>)
    fun exportBackupJson(): String; fun importBackupJson(json: String): Boolean
}
data class ReaderSettings(val fontSizeSp: Float = 18f, val theme: String = "纸色", val lineHeight: Float = 1.7f)
class JsonBookRepository(context: Context) : BookRepository {
    val dir: File = context.filesDir
    private val booksFile = File(dir, "books.json")
    private val settingsFile = File(dir, "settings.json")
    private val bookmarksFile = File(dir, "bookmarks.json")
    override fun loadBooks(): List<Book> {
        if (!booksFile.exists()) return listOf(SAMPLE_BOOK)
        return runCatching { parseBooks(JSONArray(booksFile.readText())) }.getOrDefault(listOf(SAMPLE_BOOK))
            .ifEmpty { listOf(SAMPLE_BOOK) }
    }
    override fun saveBooks(books: List<Book>) { booksFile.writeText(booksToJson(books).toString()) }
    override fun loadSettings(): ReaderSettings {
        if (!settingsFile.exists()) return ReaderSettings()
        return runCatching { val o = JSONObject(settingsFile.readText())
            ReaderSettings(o.optDouble("fontSizeSp",18.0).toFloat(), o.optString("theme","纸色"),
                o.optDouble("lineHeight",1.7).toFloat()) }.getOrDefault(ReaderSettings())
    }
    override fun saveSettings(s: ReaderSettings) {
        settingsFile.writeText(settingsToJson(s).toString())
    }
    override fun loadBookmarks(): List<Bookmark> {
        if (!bookmarksFile.exists()) return emptyList()
        return runCatching { parseBookmarks(JSONArray(bookmarksFile.readText())) }.getOrDefault(emptyList())
    }
    override fun saveBookmarks(b: List<Bookmark>) { bookmarksFile.writeText(bookmarksToJson(b).toString()) }
    override fun exportBackupJson(): String = JSONObject()
        .put("app","dastan").put("version",2)
        .put("books", booksToJson(loadBooks()))
        .put("bookmarks", bookmarksToJson(loadBookmarks()))
        .put("settings", settingsToJson(loadSettings())).toString(2)
    override fun importBackupJson(json: String): Boolean = runCatching {
        val o = JSONObject(json); require(o.optString("app")=="dastan")
        saveBooks(parseBooks(o.getJSONArray("books")))
        o.optJSONArray("bookmarks")?.let { saveBookmarks(parseBookmarks(it)) }
        o.optJSONObject("settings")?.let { s -> saveSettings(ReaderSettings(
            s.optDouble("fontSizeSp",18.0).toFloat(), s.optString("theme","纸色"),
            s.optDouble("lineHeight",1.7).toFloat())) }
        true
    }.getOrDefault(false)
    private fun settingsToJson(s: ReaderSettings) = JSONObject()
        .put("fontSizeSp",s.fontSizeSp.toDouble()).put("theme",s.theme).put("lineHeight",s.lineHeight.toDouble())
    private fun booksToJson(books: List<Book>): JSONArray {
        val a = JSONArray()
        books.forEach { b -> a.put(JSONObject().put("id",b.id).put("title",b.title).put("author",b.author)
            .put("format",b.format).put("uri",b.uri).put("coverColor",b.coverColor)
            .put("progress",b.progress.toDouble()).put("lastReadAt",b.lastReadAt)
            .put("fileName",b.fileName).put("coverPath",b.coverPath)
            .put("chapterIndex",b.chapterIndex).put("scrollOffset",b.scrollOffset)) }
        return a
    }
    private fun parseBooks(a: JSONArray): List<Book> = (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        Book(o.optString("id"),o.optString("title","未命名"),o.optString("author","佚名"),
            o.optString("format","TXT"),o.optString("uri"),o.optLong("coverColor",0xFF7A4A2BL),
            o.optDouble("progress",0.0).toFloat(),o.optLong("lastReadAt",0L),
            o.optString("fileName"),o.optString("coverPath"),
            o.optInt("chapterIndex",0),o.optInt("scrollOffset",0))
    }
    private fun bookmarksToJson(list: List<Bookmark>): JSONArray {
        val a = JSONArray()
        list.forEach { b -> a.put(JSONObject().put("id",b.id).put("bookId",b.bookId)
            .put("chapterIndex",b.chapterIndex).put("scrollOffset",b.scrollOffset)
            .put("label",b.label).put("createdAt",b.createdAt)) }
        return a
    }
    private fun parseBookmarks(a: JSONArray): List<Bookmark> = (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        Bookmark(o.optString("id"),o.optString("bookId"),o.optInt("chapterIndex"),
            o.optInt("scrollOffset"),o.optString("label"),o.optLong("createdAt"))
    }
}
