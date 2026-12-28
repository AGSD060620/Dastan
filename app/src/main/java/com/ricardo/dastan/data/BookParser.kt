package com.ricardo.dastan.data
import android.content.Context
import android.net.Uri
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.CharBuffer
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
/**
 * Kotlin 真解析（Rust 接入前实现）：TXT 编码识别+章节切分；
 * EPUB 用 ZipInputStream 读 container/OPF/spine/toc，提取封面与正文。
 * Rust/Filament 仍为接口预留，未冒充完成。
 */
object BookParser {
    data class EpubMeta(val title: String?, val author: String?, val coverBytes: ByteArray?, val coverExt: String)

    fun bookFile(context: Context, book: Book): File? =
        if (book.fileName.isNotBlank()) File(context.filesDir, "books/${book.fileName}").takeIf { it.exists() } else null

    fun readBytes(context: Context, book: Book): ByteArray? {
        bookFile(context, book)?.let {
            if (it.length() > 256L * 1024 * 1024) return null
            return it.readBytes()
        }
        if (book.uri.isNotBlank()) return runCatching {
            context.contentResolver.openInputStream(Uri.parse(book.uri))?.use { it.readBytes() } }.getOrNull()
        return null
    }

    /** 检查容器和包文档，导入时不解压正文。 */
    fun isEpubFile(file: File): Boolean = runCatching {
        ZipFile(file).use { zip ->
            val container = zip.getEntry("META-INF/container.xml") ?: return@use false
            val xml = zip.getInputStream(container).use { it.readBytesCapped(2 * 1024 * 1024) }
                ?: return@use false
            val path = attr(Regex("""<rootfile\b[^>]*>""").find(decodeText(xml))?.value ?: "", "full-path")
                ?: return@use false
            zip.getEntry(path) != null
        }
    }.getOrDefault(false)

    fun parse(context: Context, book: Book): List<Chapter> {
        return runCatching {
            val file = bookFile(context, book)
            if (book.format == "EPUB" && file != null) {
                ZipFile(file).use { zip ->
                    val names = zip.entries().asSequence().map { it.name }.toSet()
                    parseEpubEntries(names, { name ->
                        val entry = zip.getEntry(name)
                        if (entry == null) null else {
                            require(entry.size <= 8L * 1024 * 1024) { "章节文件过大，请分卷后阅读" }
                            zip.getInputStream(entry).use { it.readBytesCapped(8 * 1024 * 1024) }
                                ?: error("章节文件过大，请分卷后阅读")
                        }
                    }, false).second
                }
            } else if (book.format == "TXT") {
                val input = file?.inputStream() ?: if (book.uri.isNotBlank())
                    context.contentResolver.openInputStream(Uri.parse(book.uri)) else null
                input?.use { parseTxtStream(it) } ?: error("书籍文件不存在，请重新导入")
            } else {
                val limit = (Runtime.getRuntime().maxMemory() / 16).coerceAtMost(24L * 1024 * 1024).toInt()
                val input = file?.inputStream() ?: if (book.uri.isNotBlank())
                    context.contentResolver.openInputStream(Uri.parse(book.uri)) else null
                val bytes = input?.use { it.readBytesCapped(limit) }
                    ?: error("文件不存在或超出当前设备可读取的大小，请重新导入或分卷后阅读")
                if (book.format == "EPUB") parseEpub(bytes).second else parseTxt(bytes)
            }
        }.getOrElse { listOf(Chapter("解析失败", "这本书解析失败：${it.message}")) }
            .ifEmpty { listOf(Chapter("正文", "这本书没有可显示的正文。")) }
    }

    // ---------- TXT ----------
    fun decodeText(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0]==0xEF.toByte() && bytes[1]==0xBB.toByte() && bytes[2]==0xBF.toByte())
            return String(bytes, 3, bytes.size-3, Charsets.UTF_8)
        if (bytes.size >= 2 && bytes[0]==0xFF.toByte() && bytes[1]==0xFE.toByte())
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        if (bytes.size >= 2 && bytes[0]==0xFE.toByte() && bytes[1]==0xFF.toByte())
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        // 严格 UTF-8 试解，失败回退 GB18030（兼容 GBK）
        val strict = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
        return runCatching { strict.decode(ByteBuffer.wrap(bytes)).toString() }
            .getOrElse { String(bytes, Charset.forName("GB18030")) }
    }
    private val chapterRegex = Regex(
        """^\s*(第[0-9零一二三四五六七八九十百千两]+[章节回卷部篇集].{0,40}|Chapter\s+\d+.{0,40}|序章|楔子|引子|尾声|后记|番外.{0,30})\s*$""",
        RegexOption.IGNORE_CASE)
    fun parseTxt(bytes: ByteArray): List<Chapter> {
        return parseTxtText(decodeText(bytes))
    }
    private fun parseTxtStream(input: InputStream): List<Chapter> {
        val buffered = input.buffered()
        buffered.mark(65540)
        val prefix = ByteArray(65536)
        var count = 0
        while (count < prefix.size) {
            val n = buffered.read(prefix, count, prefix.size - count)
            if (n < 0) break
            count += n
        }
        buffered.reset()
        val charset = when {
            count >= 2 && prefix[0] == 0xFF.toByte() && prefix[1] == 0xFE.toByte() -> Charsets.UTF_16LE
            count >= 2 && prefix[0] == 0xFE.toByte() && prefix[1] == 0xFF.toByte() -> Charsets.UTF_16BE
            else -> {
                val decoder = Charsets.UTF_8.newDecoder()
                val result = decoder.decode(ByteBuffer.wrap(prefix, 0, count), CharBuffer.allocate(count), false)
                if (result.isError) Charset.forName("GB18030") else Charsets.UTF_8
            }
        }
        val limit = (Runtime.getRuntime().maxMemory() / 24).coerceAtMost(12_000_000L)
        val text = StringBuilder()
        buffered.reader(charset).use { reader ->
            val chars = CharArray(8192)
            while (true) {
                val n = reader.read(chars)
                if (n < 0) break
                require(text.length.toLong() + n <= limit) { "书籍正文过大，请分卷后阅读" }
                text.append(chars, 0, n)
            }
        }
        return parseTxtText(text.toString().removePrefix("\uFEFF"))
    }
    private fun parseTxtText(raw: String): List<Chapter> {
        val text = raw.replace("\r\n","\n").replace('\r','\n')
        val chapters = mutableListOf<Chapter>()
        var title = "正文"; val sb = StringBuilder()
        fun flush() { val t = sb.toString().trim(); if (t.isNotEmpty() || chapters.isEmpty()) chapters += Chapter(title, t); sb.clear() }
        for (line in text.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.length in 2..50 && chapterRegex.matches(trimmed) && sb.length > 200) {
                flush(); title = trimmed
            } else if (trimmed.length in 2..50 && chapterRegex.matches(trimmed) && chapters.isEmpty() && sb.isBlank()) {
                title = trimmed
            } else sb.append(line).append('\n')
        }
        flush()
        // 无章节的长文本按约 12000 字切段，方便续读定位
        if (chapters.size == 1 && chapters[0].text.length > 20000) {
            val full = chapters[0].text; val out = mutableListOf<Chapter>(); var i = 0; var n = 1
            while (i < full.length) {
                var end = minOf(i + 12000, full.length)
                if (end < full.length) { val nl = full.lastIndexOf('\n', end); if (nl > i) end = nl }
                out += Chapter("第 $n 节", full.substring(i, end).trim()); i = end; n++
            }
            return out
        }
        return chapters
    }

    // ---------- EPUB ----------
    fun epubMeta(bytes: ByteArray): EpubMeta = runCatching { parseEpub(bytes).first }
        .getOrElse { EpubMeta(null, null, null, "jpg") }

    /**
     * 导入时只读 container/OPF/封面三项（ZipFile 按需读），绝不全量解压解析正文，
     * 大 EPUB 也不会因取封面而 OOM 闪退。任何异常都返回空元信息，导入照常进行。
     */
    fun epubMetaFromFile(file: File): EpubMeta = runCatching {
        ZipFile(file).use { zip ->
            fun entryText(name: String, cap: Int): String? {
                val e = zip.getEntry(name) ?: return null
                if (e.size > cap) return null
                return zip.getInputStream(e).use { decodeText(it.readBytesCapped(cap) ?: return null) }
            }
            val container = entryText("META-INF/container.xml", 2 * 1024 * 1024) ?: ""
            val opfPath = attr(Regex("""<rootfile\b[^>]*>""").find(container)?.value ?: "", "full-path")
                ?: zip.entries().asSequence().firstOrNull { it.name.endsWith(".opf", true) }?.name
                ?: return@use EpubMeta(null, null, null, "jpg")
            val opf = entryText(opfPath, 4 * 1024 * 1024) ?: return@use EpubMeta(null, null, null, "jpg")
            val opfDir = opfPath.substringBeforeLast('/', "")
            val manifest = mutableMapOf<String, Triple<String, String, String>>()
            Regex("""<item\s[^>]*>""").findAll(opf).forEach { m ->
                val id = attr(m.value, "id"); val href = attr(m.value, "href")
                if (id != null && href != null) manifest[id] = Triple(
                    resolvePath(opfDir, href), attr(m.value, "media-type") ?: "", attr(m.value, "properties") ?: "")
            }
            var coverId = manifest.entries.firstOrNull { it.value.third.contains("cover-image") }?.key
            if (coverId == null) {
                val meta = Regex("""<meta[^>]*name\s*=\s*["']cover["'][^>]*>""").find(opf)?.value
                if (meta != null) coverId = attr(meta, "content")
            }
            if (coverId == null) coverId = manifest.entries.firstOrNull {
                it.value.second.startsWith("image/") && (it.key.contains("cover", true) || it.value.first.contains("cover", true)) }?.key
            val coverPath = coverId?.let { manifest[it]?.first }
            val coverBytes = coverPath?.let { path ->
                val e = zip.getEntry(path) ?: return@let null
                if (e.size > 16L * 1024 * 1024) null
                else zip.getInputStream(e).use { it.readBytesCapped(16 * 1024 * 1024) }
            }
            val coverExt = coverPath?.substringAfterLast('.', "jpg")?.lowercase()
                ?.takeIf { it in listOf("jpg", "jpeg", "png", "webp", "gif") } ?: "jpg"
            EpubMeta(tagText(opf, "title"), tagText(opf, "creator"), coverBytes, coverExt)
        }
    }.getOrElse { EpubMeta(null, null, null, "jpg") }

    /** 最多读 cap 字节，超限返回 null（不把超大条目塞进内存）。 */
    private fun java.io.InputStream.readBytesCapped(cap: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        var total = 0
        while (true) {
            val n = read(buf); if (n < 0) break
            total += n; if (total > cap) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val map = LinkedHashMap<String, ByteArray>()
        var stored = 0L
        val skipExt = setOf("mp3", "mp4", "m4a", "wav", "ogg", "ttf", "otf", "woff", "woff2")
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                val name = e.name.replace('\\', '/')
                val ext = name.substringAfterLast('.', "").lowercase()
                if (!e.isDirectory && ext !in skipExt && stored < 192L * 1024 * 1024) {
                    val cap = if (ext in listOf("jpg", "jpeg", "png", "webp", "gif")) 16 * 1024 * 1024 else 48 * 1024 * 1024
                    zip.readBytesCapped(cap)?.let { data -> map[name] = data; stored += data.size }
                }
                zip.closeEntry(); e = zip.nextEntry
            }
        }
        return map
    }
    private fun resolvePath(baseDir: String, href: String): String {
        val clean = href.substringBefore('#').replace("%20"," ")
        val parts = mutableListOf<String>()
        (if (baseDir.isEmpty()) clean else "$baseDir/$clean").split('/').forEach { p ->
            when (p) { "", "." -> {}; ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex); else -> parts += p }
        }
        return parts.joinToString("/")
    }
    private fun attr(tag: String, name: String): String? =
        Regex("""$name\s*=\s*["']([^"']*)["']""").find(tag)?.groupValues?.get(1)
    private fun tagText(xml: String, local: String): String? =
        Regex("""<(?:\w+:)?$local[^>]*>(.*?)</(?:\w+:)?$local>""", RegexOption.DOT_MATCHES_ALL)
            .find(xml)?.groupValues?.get(1)?.let { stripHtml(it).trim() }?.takeIf { it.isNotEmpty() }

    fun parseEpub(bytes: ByteArray): Pair<EpubMeta, List<Chapter>> {
        val files = unzip(bytes)
        return parseEpubEntries(files.keys, { files[it] }, true)
    }
    private fun parseEpubEntries(
        names: Set<String>, read: (String) -> ByteArray?, includeCover: Boolean
    ): Pair<EpubMeta, List<Chapter>> {
        val container = read("META-INF/container.xml")?.let { decodeText(it) } ?: ""
        val opfPath = attr(Regex("""<rootfile\b[^>]*>""").find(container)?.value ?: "", "full-path")
            ?: names.firstOrNull { it.endsWith(".opf", true) }
            ?: error("EPUB 缺少 OPF")
        val opf = decodeText(read(opfPath) ?: error("OPF 不存在"))
        val opfDir = opfPath.substringBeforeLast('/', "")
        val title = tagText(opf, "title"); val author = tagText(opf, "creator")
        // manifest: id -> (href, media-type, properties)
        val manifest = mutableMapOf<String, Triple<String,String,String>>()
        Regex("""<item\s[^>]*>""").findAll(opf).forEach { m ->
            val tag = m.value; val id = attr(tag,"id"); val href = attr(tag,"href")
            if (id != null && href != null) manifest[id] = Triple(
                resolvePath(opfDir, href), attr(tag,"media-type") ?: "", attr(tag,"properties") ?: "")
        }
        // 封面：properties=cover-image，或 meta name=cover，或 id/href 含 cover 的图片
        var coverId = manifest.entries.firstOrNull { it.value.third.contains("cover-image") }?.key
        if (coverId == null) {
            val meta = Regex("""<meta[^>]*name\s*=\s*["']cover["'][^>]*>""").find(opf)?.value
            if (meta != null) coverId = attr(meta, "content")
        }
        if (coverId == null) coverId = manifest.entries.firstOrNull {
            it.value.second.startsWith("image/") && (it.key.contains("cover",true) || it.value.first.contains("cover",true)) }?.key
        val coverPath = coverId?.let { manifest[it]?.first }
        val coverBytes = if (includeCover) coverPath?.let { read(it) } else null
        val coverExt = coverPath?.substringAfterLast('.', "jpg")?.lowercase()?.takeIf { it in listOf("jpg","jpeg","png","webp","gif") } ?: "jpg"
        // toc 标题：nav.xhtml / toc.ncx 中 href -> 文本
        val tocTitles = mutableMapOf<String,String>()
        manifest.values.filter { it.first.endsWith(".ncx",true) || it.third.contains("nav") }.forEach { (path,_,_) ->
            val xml = read(path)?.let { decodeText(it) } ?: return@forEach
            val dir = path.substringBeforeLast('/', "")
            Regex("""<a\s[^>]*href\s*=\s*["']([^"']+)["'][^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
                .findAll(xml).forEach { m -> tocTitles[resolvePath(dir, m.groupValues[1])] = stripHtml(m.groupValues[2]).trim() }
            Regex("""<content\s[^>]*src\s*=\s*["']([^"']+)["']""").findAll(xml).forEach { /* ncx 顺序标题在 text 节点，简化处理 */ }
            Regex("""<navPoint.*?</navPoint>""", RegexOption.DOT_MATCHES_ALL).findAll(xml).forEach { m ->
                val src = Regex("""<content\s[^>]*src\s*=\s*["']([^"']+)["']""").find(m.value)?.groupValues?.get(1)
                val label = tagText(m.value, "text")
                if (src != null && label != null) tocTitles[resolvePath(dir, src)] = label
            }
        }
        // spine 顺序正文
        val spine = Regex("""<itemref\s[^>]*>""").findAll(opf)
            .mapNotNull { attr(it.value, "idref") }.toList()
        val chapters = mutableListOf<Chapter>()
        var totalChars = 0L
        val charLimit = (Runtime.getRuntime().maxMemory() / 24).coerceAtMost(12_000_000L)
        // 非正文章节：封面/扉页/版权/目录/导航等，跳过，避免把 titlepage.xhtml 之类当正文
        val nonContent = Regex("(?i)(^|[/_-])(titlepage|title-page|cover|copyright|toc|nav|contents|frontmatter|halftitle)([/_.-]|$)")
        for (idref in spine) {
            val item = manifest[idref] ?: continue
            if (!item.second.contains("html") && !item.first.endsWith(".xhtml",true) && !item.first.endsWith(".html",true)) continue
            if (item.third.contains("nav")) continue
            val base = item.first.substringAfterLast('/')
            if (nonContent.containsMatchIn(base) || nonContent.containsMatchIn(idref)) continue
            val html = read(item.first)?.let { decodeText(it) } ?: continue
            // 去掉纯文件名行（如 titlepage.xhtml）与图片占位残留
            val text = htmlToText(html).lines()
                .filterNot { it.trim().matches(Regex("(?i)[\\w.-]+\\.(xhtml|html|htm)")) }
                .joinToString("\n").trim()
            if (text.isBlank() || text.length < 20) continue
            totalChars += text.length
            require(totalChars <= charLimit) { "书籍正文过大，请分卷后阅读" }
            val heading = Regex("""<h[1-3][^>]*>(.*?)</h[1-3]>""", RegexOption.DOT_MATCHES_ALL)
                .find(html)?.groupValues?.get(1)?.let { stripHtml(it).trim() }
            chapters += Chapter(tocTitles[item.first]?.takeIf { it.isNotEmpty() }
                ?: heading?.takeIf { it.isNotEmpty() } ?: "第 ${chapters.size+1} 章", text)
        }
        if (chapters.isEmpty()) error("EPUB 无正文")
        return EpubMeta(title, author, coverBytes, coverExt) to chapters
    }
    fun stripHtml(s: String): String = decodeEntities(s.replace(Regex("<[^>]+>"), ""))
    fun htmlToText(html: String): String {
        var s = html
        s = s.replace(Regex("""(?is)<(script|style|head)[^>]*>.*?</\1>"""), "")
        s = s.replace(Regex("""(?i)<br\s*/?>"""), "\n")
        s = s.replace(Regex("""(?i)</(p|div|h[1-6]|li|tr|blockquote)>"""), "\n\n")
        s = s.replace(Regex("<[^>]+>"), "")
        s = decodeEntities(s)
        return s.lines().map { it.trim() }.joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n").trim()
    }
    private fun decodeEntities(s: String): String {
        var out = s.replace("&nbsp;"," ").replace("&lt;","<").replace("&gt;",">")
            .replace("&quot;","\"").replace("&apos;","'").replace("&#39;","'")
        out = Regex("""&#(\d+);""").replace(out) { m ->
            m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value }
        out = Regex("""&#x([0-9a-fA-F]+);""").replace(out) { m ->
            m.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: m.value }
        return out.replace("&amp;","&")
    }
}
