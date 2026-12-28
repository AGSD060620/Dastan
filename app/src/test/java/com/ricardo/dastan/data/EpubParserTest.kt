package com.ricardo.dastan.data
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class EpubParserTest {
    private fun epub(files: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            files.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name)); zip.write(bytes); zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
    private fun sampleEpub(): ByteArray {
        val container = """<?xml version="1.0"?><container><rootfiles>
            <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
            </rootfiles></container>"""
        val opf = """<?xml version="1.0"?><package><metadata>
            <dc:title>此间的少年</dc:title><dc:creator>江南</dc:creator>
            <meta name="cover" content="cover-img"/></metadata>
            <manifest>
            <item id="cover-img" href="images/cover.jpg" media-type="image/jpeg"/>
            <item id="titlepage" href="titlepage.xhtml" media-type="application/xhtml+xml"/>
            <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
            <item id="c1" href="chapter1.xhtml" media-type="application/xhtml+xml"/>
            <item id="c2" href="chapter2.xhtml" media-type="application/xhtml+xml"/>
            </manifest>
            <spine><itemref idref="titlepage"/><itemref idref="nav"/>
            <itemref idref="c1"/><itemref idref="c2"/></spine></package>"""
        val nav = """<html><body><nav><ol>
            <li><a href="chapter1.xhtml">第一章 相逢</a></li>
            <li><a href="chapter2.xhtml">第二章 郭靖</a></li></ol></nav></body></html>"""
        val c1 = """<html><head><title>x</title><style>p{}</style></head><body>
            <h1>第一章 相逢</h1><p>汴京大学的学生生活，&amp; 故事就这样开始了，足够长的正文内容在这里。</p>
            <p>第二段&nbsp;文字，&#x4E2D;&#25991;实体也要解出来，继续凑够长度。</p></body></html>"""
        val c2 = """<html><body><h2>第二章 郭靖</h2>
            <p>郭靖走进教室，足够长的正文内容在这里继续展开叙述。</p></body></html>"""
        return epub(mapOf(
            "mimetype" to "application/epub+zip".toByteArray(),
            "META-INF/container.xml" to container.toByteArray(),
            "OEBPS/content.opf" to opf.toByteArray(),
            "OEBPS/nav.xhtml" to nav.toByteArray(),
            "OEBPS/titlepage.xhtml" to "<html><body>titlepage.xhtml</body></html>".toByteArray(),
            "OEBPS/chapter1.xhtml" to c1.toByteArray(),
            "OEBPS/chapter2.xhtml" to c2.toByteArray(),
            "OEBPS/images/cover.jpg" to byteArrayOf(1,2,3,4),
        ))
    }
    @Test fun metaAndChapters() {
        val (meta, chapters) = BookParser.parseEpub(sampleEpub())
        assertEquals("此间的少年", meta.title); assertEquals("江南", meta.author)
        assertArrayEquals(byteArrayOf(1,2,3,4), meta.coverBytes); assertEquals("jpg", meta.coverExt)
        assertEquals(listOf("第一章 相逢","第二章 郭靖"), chapters.map { it.title })
    }
    @Test fun titlepageSkippedAndEntitiesDecoded() {
        val (_, chapters) = BookParser.parseEpub(sampleEpub())
        assertFalse(chapters.any { it.text.contains("titlepage.xhtml") })
        assertTrue(chapters[0].text.contains("& 故事"))
        assertTrue(chapters[0].text.contains("中文实体"))
        assertFalse(chapters[0].text.contains("<p>"))
    }
    @Test fun missingOpfThrows() {
        val bad = epub(mapOf("mimetype" to "application/epub+zip".toByteArray()))
        assertThrows(Exception::class.java) { BookParser.parseEpub(bad) }
        // epubMeta 兜底不抛
        assertNull(BookParser.epubMeta(bad).title)
    }
    @Test fun notAZipThrows() {
        assertThrows(Exception::class.java) { BookParser.parseEpub("不是epub".toByteArray()) }
    }
    @Test fun htmlToTextBasics() {
        val t = BookParser.htmlToText("<p>甲</p><p>乙<br/>丙</p><script>var x=1;</script>")
        assertTrue(t.contains("甲")); assertTrue(t.contains("丙")); assertFalse(t.contains("var x"))
    }
    @Test fun bundledBookHasMetadataAndReadableChapters() {
        // 从工作目录逐级向上找 assets，兼容 CI 仓库根 / app/ / 其他工作目录
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        var asset: File? = null
        while (dir != null && asset == null) {
            asset = listOf(
                File(dir, "app/src/main/assets/cijian.epub.b64"),
                File(dir, "src/main/assets/cijian.epub.b64"),
            ).firstOrNull { it.exists() }
            dir = dir.parentFile
        }
        assertNotNull("cijian.epub.b64 not found from ${System.getProperty("user.dir")}", asset)
        val bytes = java.util.Base64.getMimeDecoder().decode(asset!!.readText().trim())
        val file = File.createTempFile("cijian", ".epub").apply { writeBytes(bytes) }
        assertTrue(BookParser.isEpubFile(file))
        val (meta, chapters) = BookParser.parseEpub(bytes)
        assertEquals("此间的少年", meta.title)
        assertEquals("江南", meta.author)
        assertTrue((meta.coverBytes?.size ?: 0) > 0)
        assertTrue(chapters.isNotEmpty())
        assertTrue(chapters.any { it.text.length > 100 })
    }
    @Test fun invalidFileIsRejectedAtImport() {
        val file = File.createTempFile("invalid-book", ".epub")
        try {
            file.writeBytes(epub(mapOf("mimetype" to "application/epub+zip".toByteArray())))
            assertFalse(BookParser.isEpubFile(file))
        } finally {
            file.delete()
        }
    }
}
