package com.pluskey.app.engine

/**
 * Represents a parsed hardware key transition from ColorOS / Android system logs.
 */
enum class KeyEdge {
    DOWN,
    UP,
}

data class ParsedKeyEvent(
    val edge: KeyEdge,
    val downTimeMs: Long? = null,
    val eventTimeMs: Long? = null,
    val repeatCount: Int = 0,
    val rawLine: String = "",
)

/**
 * Parses `logcat -v uid` lines emitted by ColorOS / OxygenOS when the OnePlus Plus Key is pressed.
 *
 * Typical OnePlus 15 / ColorOS 16–17 line format:
 * `12-12 18:30:01.123  1000  2345  2456 D KEYLOG_PhoneWindowManagerExtImpl: ... KeyEvent { action=ACTION_DOWN, actionCode=0, repeatCount=0, metaState=0, flags=0x8, downTime=123456, eventTime=123456, deviceId=5, source=0x101, displayId=-1, keyCode=KEYCODE_ACTION_BUTTON_CLICK, scanCode=735 }`
 */
class LogcatKeyParser(
    matchPattern: String,
    private val requireSystemUid: Boolean = true,
) {
    private val matcher: Regex = compileSafePattern(matchPattern)

    fun parse(line: String): ParsedKeyEvent? {
        if (line.isBlank()) return null

        // Verify system UID (uid 1000 / "system") so third-party apps cannot spoof fake presses.
        if (requireSystemUid && !isFromSystemUid(line)) {
            return null
        }

        if (!matcher.containsMatchIn(line)) {
            return null
        }

        // Ignore auto-repeat frames emitted while holding down the key.
        val repeatCount = REPEAT_COUNT_REGEX.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        if (repeatCount > 0) {
            return null
        }

        val edge = when {
            ACTION_DOWN_REGEX.containsMatchIn(line) -> KeyEdge.DOWN
            ACTION_UP_REGEX.containsMatchIn(line) -> KeyEdge.UP
            else -> return null
        }

        val downTime = DOWN_TIME_REGEX.find(line)?.groupValues?.getOrNull(1)?.toLongOrNull()
        val eventTime = EVENT_TIME_REGEX.find(line)?.groupValues?.getOrNull(1)?.toLongOrNull()

        return ParsedKeyEvent(
            edge = edge,
            downTimeMs = downTime,
            eventTimeMs = eventTime,
            repeatCount = repeatCount,
            rawLine = line,
        )
    }

    companion object {
        // Matches `logcat -v uid` header: "MM-DD HH:MM:SS.mmm  1000  PID  TID ..."
        // or "MM-DD HH:MM:SS.mmm system PID TID ..."
        private val UID_HEADER_REGEX = Regex(
            """^\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d{3}\s+(\S+)\s+\d+\s+\d+\s+[VDIWEFA]\s+""",
        )

        private val ACTION_DOWN_REGEX = Regex("""\bACTION_DOWN\b""")
        private val ACTION_UP_REGEX = Regex("""\bACTION_UP\b""")
        private val DOWN_TIME_REGEX = Regex("""downTime=(\d+)""")
        private val EVENT_TIME_REGEX = Regex("""eventTime=(\d+)""")
        private val REPEAT_COUNT_REGEX = Regex("""repeatCount=(\d+)""")
        private val KEYCODE_EXTRACT_REGEX = Regex("""keyCode=(KEYCODE_[A-Z0-9_]+)""")
        private val SCANCODE_EXTRACT_REGEX = Regex("""scanCode=(\d+)""")
        private val CANDIDATE_KEY_LINE_REGEX = Regex(
            """KeyEvent|KEYLOG|KEYCODE_|scanCode=|PhoneWindowManager|OplusKey""",
            RegexOption.IGNORE_CASE,
        )

        fun isFromSystemUid(line: String): Boolean {
            val match = UID_HEADER_REGEX.find(line) ?: return false
            val uidToken = match.groupValues[1]
            return uidToken == "1000" || uidToken.equals("system", ignoreCase = true)
        }

        fun looksLikeKeyCandidate(line: String): Boolean {
            return CANDIDATE_KEY_LINE_REGEX.containsMatchIn(line)
        }

        /**
         * Extracts a stable pattern (keyCode and/or scanCode) from a captured logcat line
         * so users can one-tap adopt a new key pattern if ColorOS changes its log format.
         */
        fun extractSuggestedPattern(line: String): String {
            val keyCode = KEYCODE_EXTRACT_REGEX.find(line)?.groupValues?.getOrNull(1)
            val scanCode = SCANCODE_EXTRACT_REGEX.find(line)?.groupValues?.getOrNull(1)
            return when {
                keyCode != null && scanCode != null -> "$keyCode|scanCode=$scanCode"
                keyCode != null -> keyCode
                scanCode != null -> "scanCode=$scanCode"
                else -> line.trim().take(80)
            }
        }

        private fun compileSafePattern(pattern: String): Regex {
            val trimmed = pattern.trim()
            if (trimmed.isEmpty()) {
                return Regex("KEYCODE_ACTION_BUTTON_CLICK|scanCode=735")
            }
            return try {
                Regex(trimmed)
            } catch (_: Exception) {
                Regex(Regex.escape(trimmed))
            }
        }
    }
}
