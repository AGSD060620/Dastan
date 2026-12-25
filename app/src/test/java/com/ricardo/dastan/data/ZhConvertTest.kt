package com.ricardo.dastan.data
import org.junit.Assert.assertEquals
import org.junit.Test

class ZhConvertTest {
    @Test fun traditionalToSimplified() {
        assertEquals("书门爱这里么头发国", ZhConvert.convert("書門愛這裡麼頭髮國", "简体"))
    }
    @Test fun simplifiedToTraditional() {
        assertEquals("書門愛這裏麼頭髮國", ZhConvert.convert("书门爱这里么头发国", "繁体"))
    }
    @Test fun originalPassthrough() {
        assertEquals("書门abc123", ZhConvert.convert("書门abc123", "原文"))
        assertEquals("書门", ZhConvert.convert("書门", "未知模式"))
    }
    @Test fun emptyAndNonChinese() {
        assertEquals("", ZhConvert.convert("", "简体"))
        assertEquals("Hello, 世界! 😀", ZhConvert.convert("Hello, 世界! 😀", "繁体"))
    }
    @Test fun supplementaryPlaneNotCorrupting() {
        // 补充平面字后常用字仍正确转换（对齐 bug 回归）
        assertEquals("𠀀书门", ZhConvert.convert("𠀀書門", "简体"))
    }
}
