package com.pluskey.app.engine

import com.pluskey.app.model.PlusKeyConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogcatKeyParserTest {

    private val parser = LogcatKeyParser(
        matchPattern = PlusKeyConfig.DEFAULT_KEY_MATCH_PATTERN,
        requireSystemUid = true,
    )

    @Test
    fun parsesColorOsActionDownFromSystemUid() {
        val line = "12-12 18:30:01.123  1000  2345  2456 D KEYLOG_PhoneWindowManagerExtImpl: " +
            "KeyEvent { action=ACTION_DOWN, actionCode=0, repeatCount=0, metaState=0, flags=0x8, " +
            "downTime=50000, eventTime=50000, keyCode=KEYCODE_ACTION_BUTTON_CLICK, scanCode=735 }"

        val parsed = parser.parse(line)
        assertNotNull(parsed)
        assertEquals(KeyEdge.DOWN, parsed!!.edge)
        assertEquals(50000L, parsed.downTimeMs)
        assertEquals(50000L, parsed.eventTimeMs)
    }

    @Test
    fun parsesColorOsActionUpFromNamedSystemUid() {
        val line = "12-12 18:30:01.623 system  2345  2456 D KEYLOG_PhoneWindowManagerExtImpl: " +
            "KeyEvent { action=ACTION_UP, repeatCount=0, downTime=50000, eventTime=50500, " +
            "keyCode=KEYCODE_ACTION_BUTTON_CLICK, scanCode=735 }"

        val parsed = parser.parse(line)
        assertNotNull(parsed)
        assertEquals(KeyEdge.UP, parsed!!.edge)
        assertEquals(50000L, parsed.downTimeMs)
        assertEquals(50500L, parsed.eventTimeMs)
    }

    @Test
    fun rejectsSpoofedThirdPartyAppUid() {
        val spoofedLine = "12-12 18:30:01.123 10294  9999  9999 D EvilApp: " +
            "KeyEvent { action=ACTION_DOWN, keyCode=KEYCODE_ACTION_BUTTON_CLICK, scanCode=735 }"

        assertNull(parser.parse(spoofedLine))
    }

    @Test
    fun ignoresAutoRepeatKeyEvents() {
        val repeatLine = "12-12 18:30:01.400  1000  2345  2456 D KEYLOG_PhoneWindowManagerExtImpl: " +
            "KeyEvent { action=ACTION_DOWN, repeatCount=1, downTime=50000, eventTime=50400, " +
            "keyCode=KEYCODE_ACTION_BUTTON_CLICK, scanCode=735 }"

        assertNull(parser.parse(repeatLine))
    }

    @Test
    fun matchesScanCodeFallbackEvenIfKeyCodeRenamed() {
        val renamedLine = "12-12 18:30:01.123  1000  2345  2456 D KEYLOG_OplusKeyEventUtil: " +
            "KeyEvent { action=ACTION_UP, downTime=100, eventTime=180, keyCode=KEYCODE_UNKNOWN, scanCode=735 }"

        val parsed = parser.parse(renamedLine)
        assertNotNull(parsed)
        assertEquals(KeyEdge.UP, parsed!!.edge)
    }

    @Test
    fun extractsCleanSuggestedPatternFromLogLine() {
        val line = "12-12 18:30:01.123  1000  2345  2456 D KEYLOG_PhoneWindowManagerExtImpl: " +
            "KeyEvent { action=ACTION_UP, keyCode=KEYCODE_ACTION_BUTTON_CLICK, scanCode=735 }"

        assertEquals(
            "KEYCODE_ACTION_BUTTON_CLICK|scanCode=735",
            LogcatKeyParser.extractSuggestedPattern(line),
        )
        assertTrue(LogcatKeyParser.looksLikeKeyCandidate(line))
        assertFalse(LogcatKeyParser.looksLikeKeyCandidate("12-12 18:30:01.123 1000 1 2 I Battery: 80%"))
    }
}
