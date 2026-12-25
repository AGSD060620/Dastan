package com.ricardo.dastan.data
import org.junit.Assert.*
import org.junit.Test
import java.nio.charset.Charset

class TxtParserTest {
    private fun body(n: Int) = "这是正文内容，用来撑过章节切分的最小长度。".repeat(n)

    @Test fun utf8Plain() {
        val ch = BookParser.parseTxt("第一章 相逢\n${body(30)}".toByteArray(Charsets.UTF_8))
        assertEquals(1, ch.size); assertEquals("第一章 相逢", ch[0].title)
        assertTrue(ch[0].text.contains("正文内容"))
    }
    @Test fun utf8BomStripped() {
        val bytes = byteArrayOf(0xEF.toByte(),0xBB.toByte(),0xBF.toByte()) +
            "序章\n${body(30)}".toByteArray(Charsets.UTF_8)
        val ch = BookParser.parseTxt(bytes)
        assertEquals("序章", ch[0].title); assertFalse(ch[0].text.contains('\uFEFF'))
    }
    @Test fun utf16LeBom() {
        val bytes = byteArrayOf(0xFF.toByte(),0xFE.toByte()) +
            "第一章 开始\n${body(30)}".toByteArray(Charsets.UTF_16LE)
        assertEquals("第一章 开始", BookParser.parseTxt(bytes)[0].title)
    }
    @Test fun utf16BeBom() {
        val bytes = byteArrayOf(0xFE.toByte(),0xFF.toByte()) +
            "第一章 开始\n${body(30)}".toByteArray(Charsets.UTF_16BE)
        assertEquals("第一章 开始", BookParser.parseTxt(bytes)[0].title)
    }
    @Test fun gbkFallback() {
        val bytes = "第一章 相逢\n${body(30)}".toByteArray(Charset.forName("GBK"))
        val ch = BookParser.parseTxt(bytes)
        assertEquals("第一章 相逢", ch[0].title); assertTrue(ch[0].text.contains("正文"))
    }
    @Test fun multipleChapters() {
        val text = "第一章 相逢\n${body(30)}\n第二章 郭靖\n${body(30)}\n第三章 乔峰\n${body(30)}"
        val ch = BookParser.parseTxt(text.toByteArray(Charsets.UTF_8))
        assertEquals(listOf("第一章 相逢","第二章 郭靖","第三章 乔峰"), ch.map { it.title })
    }
    @Test fun chineseNumeralAndChapterEnglish() {
        val text = "第十二回 大闹\n${body(30)}\nChapter 13 Return\n${body(30)}"
        val ch = BookParser.parseTxt(text.toByteArray(Charsets.UTF_8))
        assertEquals(listOf("第十二回 大闹","Chapter 13 Return"), ch.map { it.title })
    }
    @Test fun crlfNormalized() {
        val text = "第一章 相逢\r\n${body(30)}\r\n第二章 续\r\n${body(30)}"
        val ch = BookParser.parseTxt(text.toByteArray(Charsets.UTF_8))
        assertEquals(2, ch.size); assertFalse(ch[0].text.contains('\r'))
    }
    @Test fun chapterLikeLineInsideShortBodyNotSplit() {
        // 正文不足200字时出现的章节样行不切分，避免误切
        val text = "第一章 相逢\n短短一句。\n第二章 假的\n${body(30)}"
        val ch = BookParser.parseTxt(text.toByteArray(Charsets.UTF_8))
        assertEquals(1, ch.size); assertTrue(ch[0].text.contains("第二章 假的"))
    }
    @Test fun noChapterLongTextAutoSplit() {
        val ch = BookParser.parseTxt(body(2000).toByteArray(Charsets.UTF_8))
        assertTrue(ch.size >= 3); assertEquals("第 1 节", ch[0].title)
    }
    @Test fun emptyAndBlank() {
        assertEquals(1, BookParser.parseTxt(ByteArray(0)).size)
        assertEquals("", BookParser.parseTxt("   \n  ".toByteArray()).first().text)
    }
    @Test fun prefaceBeforeFirstChapterKept() {
        val text = "${body(30)}\n第一章 相逢\n${body(30)}"
        val ch = BookParser.parseTxt(text.toByteArray(Charsets.UTF_8))
        assertEquals(2, ch.size); assertEquals("正文", ch[0].title)
    }
}
