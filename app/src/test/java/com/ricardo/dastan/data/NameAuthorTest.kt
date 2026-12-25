package com.ricardo.dastan.data
import org.junit.Assert.assertEquals
import org.junit.Test

class NameAuthorTest {
    @Test fun titleDashAuthor() =
        assertEquals("此间的少年" to "江南", parseNameAuthor("此间的少年 - 江南"))
    @Test fun authorDashBracketTitle() =
        assertEquals("龙族" to "江南", parseNameAuthor("江南 - 《龙族》"))
    @Test fun bracketTitleAuthor() =
        assertEquals("平凡的世界" to "路遥", parseNameAuthor("《平凡的世界》路遥"))
    @Test fun bracketTitleDashAuthor() =
        assertEquals("罪与罚" to "陀思妥耶夫斯基", parseNameAuthor("《罪与罚》 - 陀思妥耶夫斯基"))
    @Test fun bracketOnlyAnonymous() =
        assertEquals("佚名书" to "佚名", parseNameAuthor("《佚名书》"))
    @Test fun plainTitleAnonymous() =
        assertEquals("无名之书" to "佚名", parseNameAuthor("无名之书"))
    @Test fun emDashAndSpaces() =
        assertEquals("源氏物语" to "紫式部", parseNameAuthor("  源氏物语 — 紫式部  "))
    @Test fun empty() = assertEquals("" to "佚名", parseNameAuthor("  "))
}
