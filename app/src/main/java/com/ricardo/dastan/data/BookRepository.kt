package com.ricardo.dastan.data
import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
interface BookRepository {
    fun loadBooks(): List<Book>; fun saveBooks(books: List<Book>)
    fun loadSettings(): ReaderSettings; fun saveSettings(s: ReaderSettings)
    fun loadBookmarks(): List<Bookmark>; fun saveBookmarks(b: List<Bookmark>)
    fun loadExcerpts(): List<Excerpt>; fun saveExcerpts(e: List<Excerpt>)
    fun loadReadSeconds(): Long; fun addReadSeconds(delta: Long): Long
    fun exportBackupJson(): String; fun importBackupJson(json: String): Boolean
}
data class ReaderSettings(
    val fontSizeSp: Float = 18f, val theme: String = "夜间", val lineHeight: Float = 1.7f,
    val nickname: String = "Ricardo", val avatarPath: String = "",
    val systemTheme: Boolean = true, val autoParseName: Boolean = true,
    val txtAutoCover: Boolean = true, val autoBackup: Boolean = false,
    val autoBackupUri: String = "", val systemFontCompat: Boolean = true,
    // 阅读页「更多」
    val paragraphSpacing: Float = 1f, val pageMode: String = "滚动",
    val volumeKeyPage: Boolean = false, val keepScreenOn: Boolean = false,
    val showTimeBattery: Boolean = true, val immersive: Boolean = false,
    val clickAnim: Boolean = true, val pullBookmark: Boolean = false,
    val fullscreenNext: Boolean = false, val bgMask: Float = 0.35f,
    val bgFollow: Boolean = false, val bgImagePath: String = "",
    val showStatusBar: Boolean = true, val showNavBar: Boolean = true,
    val lockPortrait: Boolean = false, val zhMode: String = "原文",
    val horizontalMarginDp: Float = 26f,
    val libraryGridMode: Boolean = false,
    val themeMode: String = "跟随系统",
)
class JsonBookRepository(context: Context) : BookRepository {
    private val assets = context.applicationContext.assets
    val dir: File = context.filesDir
    private val booksFile = File(dir, "books.json")
    private val settingsFile = File(dir, "settings.json")
    private val bookmarksFile = File(dir, "bookmarks.json")
    private val excerptsFile = File(dir, "excerpts.json")
    private val statsFile = File(dir, "stats.json")
    override fun loadBooks(): List<Book> {
        val stored = if (booksFile.exists() || File(booksFile.path + ".bak").exists()) {
            runCatching {
                AtomicFile(booksFile).openRead().bufferedReader(Charsets.UTF_8).use {
                    parseBooks(JSONArray(it.readText()))
                }
            }.getOrElse { return emptyList() }
        } else null
        // 旧版示例只迁移一次。用户删除全部藏书后不会重新添加。
        if (stored != null && stored.none { it.format == "SAMPLE" }) return stored
        val remaining = stored.orEmpty().filterNot { it.format == "SAMPLE" }
        val existing = remaining.any { it.title == "此间的少年" && it.author == "江南" }
        val initial = if (existing) remaining else {
            val bundled = runCatching {
                val bookDir = File(dir, "books").apply { mkdirs() }
                val coverDir = File(dir, "covers").apply { mkdirs() }
                val fileName = "bundled-cijian.epub"
                val cover = "bundled-cijian.jpg"
                File(bookDir, fileName).writeBytes(android.util.Base64.decode(assets.open("cijian.epub.b64").bufferedReader().use{it.readText()}, android.util.Base64.DEFAULT))
                File(coverDir, cover).writeBytes(android.util.Base64.decode(assets.open("cijian-cover.jpg.b64").bufferedReader().use{it.readText()}, android.util.Base64.DEFAULT))
                Book("bundled-cijian", "此间的少年", "江南", "EPUB",
                    coverColor = 0xFF527348L, fileName = fileName, coverPath = cover)
            }.getOrNull()
            remaining + listOfNotNull(bundled)
        }
        runCatching { commitBooks(initial) }
        return initial
    }
    fun commitBooks(books: List<Book>) {
        val file = AtomicFile(booksFile)
        val stream = file.startWrite()
        try {
            stream.write(booksToJson(books).toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }
    override fun saveBooks(books: List<Book>) { runCatching { commitBooks(books) } }
    override fun loadSettings(): ReaderSettings {
        if (!settingsFile.exists()) return ReaderSettings()
        return runCatching { parseSettings(JSONObject(settingsFile.readText())) }.getOrDefault(ReaderSettings())
    }
    override fun saveSettings(s: ReaderSettings) { runCatching { settingsFile.writeText(settingsToJson(s).toString()) } }
    override fun loadBookmarks(): List<Bookmark> {
        if (!bookmarksFile.exists()) return emptyList()
        return runCatching { parseBookmarks(JSONArray(bookmarksFile.readText())) }.getOrDefault(emptyList())
    }
    override fun saveBookmarks(b: List<Bookmark>) { runCatching { bookmarksFile.writeText(bookmarksToJson(b).toString()) } }
    override fun loadExcerpts(): List<Excerpt> {
        if (!excerptsFile.exists()) return emptyList()
        return runCatching { parseExcerpts(JSONArray(excerptsFile.readText())) }.getOrDefault(emptyList())
    }
    override fun saveExcerpts(e: List<Excerpt>) { runCatching { excerptsFile.writeText(excerptsToJson(e).toString()) } }
    override fun loadReadSeconds(): Long {
        if (!statsFile.exists()) return 0L
        return runCatching { JSONObject(statsFile.readText()).optLong("totalReadSeconds", 0L) }.getOrDefault(0L)
    }
    override fun addReadSeconds(delta: Long): Long {
        val total = loadReadSeconds() + delta.coerceAtLeast(0L)
        runCatching { statsFile.writeText(JSONObject().put("totalReadSeconds", total).toString()) }
        return total
    }
    override fun exportBackupJson(): String = JSONObject()
        .put("app","dastan").put("version",3)
        .put("books", booksToJson(loadBooks()))
        .put("bookmarks", bookmarksToJson(loadBookmarks()))
        .put("excerpts", excerptsToJson(loadExcerpts()))
        .put("totalReadSeconds", loadReadSeconds())
        .put("settings", settingsToJson(loadSettings())).toString(2)
    override fun importBackupJson(json: String): Boolean = runCatching {
        val o = JSONObject(json); require(o.optString("app")=="dastan")
        saveBooks(parseBooks(o.getJSONArray("books")))
        o.optJSONArray("bookmarks")?.let { saveBookmarks(parseBookmarks(it)) }
        o.optJSONArray("excerpts")?.let { saveExcerpts(parseExcerpts(it)) }
        if (o.has("totalReadSeconds")) statsFile.writeText(
            JSONObject().put("totalReadSeconds", o.optLong("totalReadSeconds", 0L)).toString())
        o.optJSONObject("settings")?.let { saveSettings(parseSettings(it)) }
        true
    }.getOrDefault(false)
    private fun parseSettings(o: JSONObject) = ReaderSettings(
        o.optDouble("fontSizeSp",18.0).toFloat(), o.optString("theme","夜间"),
        o.optDouble("lineHeight",1.7).toFloat(),
        o.optString("nickname","Ricardo").ifBlank { "Ricardo" }, o.optString("avatarPath"),
        o.optBoolean("systemTheme",true), o.optBoolean("autoParseName",true),
        o.optBoolean("txtAutoCover",true), o.optBoolean("autoBackup",false),
        o.optString("autoBackupUri"), o.optBoolean("systemFontCompat",true),
        o.optDouble("paragraphSpacing",1.0).toFloat(), o.optString("pageMode","滚动"),
        o.optBoolean("volumeKeyPage",false), o.optBoolean("keepScreenOn",false),
        o.optBoolean("showTimeBattery",true), o.optBoolean("immersive",false),
        o.optBoolean("clickAnim",true), o.optBoolean("pullBookmark",false),
        o.optBoolean("fullscreenNext",false), o.optDouble("bgMask",0.35).toFloat(),
        o.optBoolean("bgFollow",false), o.optString("bgImagePath"),
        o.optBoolean("showStatusBar",true), o.optBoolean("showNavBar",true),
        o.optBoolean("lockPortrait",false), o.optString("zhMode","原文"),
        o.optDouble("horizontalMarginDp",26.0).toFloat().coerceIn(12f, 48f),
        o.optBoolean("libraryGridMode",false),
        o.optString("themeMode","跟随系统"))
    private fun settingsToJson(s: ReaderSettings) = JSONObject()
        .put("fontSizeSp",s.fontSizeSp.toDouble()).put("theme",s.theme).put("lineHeight",s.lineHeight.toDouble())
        .put("nickname",s.nickname).put("avatarPath",s.avatarPath)
        .put("systemTheme",s.systemTheme).put("autoParseName",s.autoParseName)
        .put("txtAutoCover",s.txtAutoCover).put("autoBackup",s.autoBackup)
        .put("autoBackupUri",s.autoBackupUri).put("systemFontCompat",s.systemFontCompat)
        .put("paragraphSpacing",s.paragraphSpacing.toDouble()).put("pageMode",s.pageMode)
        .put("volumeKeyPage",s.volumeKeyPage).put("keepScreenOn",s.keepScreenOn)
        .put("showTimeBattery",s.showTimeBattery).put("immersive",s.immersive)
        .put("clickAnim",s.clickAnim).put("pullBookmark",s.pullBookmark)
        .put("fullscreenNext",s.fullscreenNext).put("bgMask",s.bgMask.toDouble())
        .put("bgFollow",s.bgFollow).put("bgImagePath",s.bgImagePath)
        .put("showStatusBar",s.showStatusBar).put("showNavBar",s.showNavBar)
        .put("lockPortrait",s.lockPortrait).put("zhMode",s.zhMode)
        .put("horizontalMarginDp",s.horizontalMarginDp.toDouble())
        .put("libraryGridMode",s.libraryGridMode)
        .put("themeMode",s.themeMode)
    private fun booksToJson(books: List<Book>): JSONArray {
        val a = JSONArray()
        books.forEach { b -> a.put(JSONObject().put("id",b.id).put("title",b.title).put("author",b.author)
            .put("format",b.format).put("uri",b.uri).put("coverColor",b.coverColor)
            .put("progress",b.progress.toDouble()).put("lastReadAt",b.lastReadAt)
            .put("fileName",b.fileName).put("coverPath",b.coverPath)
            .put("chapterIndex",b.chapterIndex).put("scrollOffset",b.scrollOffset)
            .put("finished",b.finished).put("finishedAt",b.finishedAt).put("fileSize",b.fileSize)) }
        return a
    }
    private fun parseBooks(a: JSONArray): List<Book> = (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        Book(o.optString("id"),o.optString("title","未命名"),o.optString("author","佚名"),
            o.optString("format","TXT"),o.optString("uri"),o.optLong("coverColor",0xFF7A4A2BL),
            o.optDouble("progress",0.0).toFloat(),o.optLong("lastReadAt",0L),
            o.optString("fileName"),o.optString("coverPath"),
            o.optInt("chapterIndex",0),o.optInt("scrollOffset",0),
            o.optBoolean("finished",false),o.optLong("finishedAt",0L),o.optLong("fileSize",0L))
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
    private fun excerptsToJson(list: List<Excerpt>): JSONArray {
        val a = JSONArray()
        list.forEach { e -> a.put(JSONObject().put("id",e.id).put("bookId",e.bookId)
            .put("bookTitle",e.bookTitle).put("chapterTitle",e.chapterTitle)
            .put("text",e.text).put("createdAt",e.createdAt).put("note",e.note)) }
        return a
    }
    private fun parseExcerpts(a: JSONArray): List<Excerpt> = (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        Excerpt(o.optString("id"),o.optString("bookId"),o.optString("bookTitle"),
            o.optString("chapterTitle"),o.optString("text"),o.optLong("createdAt"),o.optString("note"))
    }
}
