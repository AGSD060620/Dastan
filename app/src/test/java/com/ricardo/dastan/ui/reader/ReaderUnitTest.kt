package com.ricardo.dastan.ui.reader

import com.ricardo.dastan.data.readingProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderUnitTest {
    @Test fun readingProgressClampsAndHandlesEmptyPages() {
        assertEquals(1.0f, readingProgress(2, 3), 0.001f)
        assertEquals(1.0f, readingProgress(99, 3), 0.001f)
        assertEquals(0f, readingProgress(0, 0), 0.001f)
        assertEquals(0f, readingProgress(0, -1), 0.001f)
    }
}
