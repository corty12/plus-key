package com.pluskey.app.diagnostics

import com.pluskey.app.engine.LogcatKeyParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader

data class CapturedLogLine(
    val rawLine: String,
    val suggestedPattern: String,
    val isSystemUid: Boolean,
)

/**
 * Captures live system logcat key lines on demand so users can verify or update their
 * Plus Key logcat pattern on any ColorOS 17 / OnePlus build without a computer.
 */
class LogcatCaptureManager(private val scope: CoroutineScope) {

    private val _isCapturing = MutableStateFlow(false)
    val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

    private val _capturedLines = MutableStateFlow<List<CapturedLogLine>>(emptyList())
    val capturedLines: StateFlow<List<CapturedLogLine>> = _capturedLines.asStateFlow()

    private var captureJob: Job? = null

    @Volatile
    private var process: Process? = null

    fun startCapture(showAllSystemLines: Boolean = false) {
        stopCapture()
        _capturedLines.value = emptyList()
        _isCapturing.value = true

        captureJob = scope.launch(Dispatchers.IO) {
            try {
                val proc = ProcessBuilder("logcat", "-v", "uid", "-T", "1")
                    .redirectErrorStream(true)
                    .start()
                process = proc

                BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                    while (isActive) {
                        val line = reader.readLine() ?: break
                        val isSys = LogcatKeyParser.isFromSystemUid(line)
                        val isPowerOrVolume = line.contains("KEYCODE_POWER") ||
                            line.contains("KEYCODE_VOLUME_") ||
                            line.contains("keycode =26") ||
                            line.contains("keyCode=26") ||
                            line.contains("keyCode=25") ||
                            line.contains("keyCode=24")
                        val interesting = if (showAllSystemLines) {
                            isSys
                        } else {
                            LogcatKeyParser.looksLikeKeyCandidate(line) && !isPowerOrVolume
                        }
                        if (interesting) {
                            val item = CapturedLogLine(
                                rawLine = line,
                                suggestedPattern = LogcatKeyParser.extractSuggestedPattern(line),
                                isSystemUid = isSys,
                            )
                            _capturedLines.update { existing ->
                                (listOf(item) + existing).take(MAX_LINES)
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Capture stopped or failed.
            } finally {
                _isCapturing.value = false
                cleanupProcess()
            }
        }
    }

    fun stopCapture() {
        captureJob?.cancel()
        captureJob = null
        cleanupProcess()
        _isCapturing.value = false
    }

    private fun cleanupProcess() {
        try {
            process?.destroy()
        } catch (_: Exception) {
            // Ignore cleanup errors.
        } finally {
            process = null
        }
    }

    companion object {
        private const val MAX_LINES = 60
    }
}
