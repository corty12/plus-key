package com.pluskey.app.action

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import com.pluskey.app.model.KeyAction

/**
 * Transparent trampoline activity that wakes the screen and shows over the lock screen
 * so Plus Key can launch Google Assistant / Gemini even when the OnePlus 15 is locked.
 */
class AssistantTrampolineActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
        )

        wakeScreenBriefly()
        launchAssistantAndFinish()
    }

    private fun wakeScreenBriefly() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            @Suppress("DEPRECATION")
            val wl = pm.newWakeLock(
                PowerManager.FULL_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
                "PlusKey:AssistantWake",
            )
            wl.acquire(3_000L)
        } catch (_: Exception) {
            // Ignore wake lock errors; setTurnScreenOn handles most cases.
        }
    }

    private fun launchAssistantAndFinish() {
        val candidates = ActionExecutor.buildAssistantCandidateIntents(this)
        for (intent in candidates) {
            try {
                startActivity(intent)
                finish()
                return
            } catch (_: Exception) {
                // Try next candidate.
            }
        }

        // If no direct intent worked while locked, ask to unlock and retry.
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguard?.isKeyguardLocked == true) {
            keyguard.requestDismissKeyguard(
                this,
                object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() {
                        for (intent in candidates) {
                            try {
                                startActivity(intent)
                                break
                            } catch (_: Exception) {
                                // Try next.
                            }
                        }
                        finish()
                    }

                    override fun onDismissCancelled() {
                        finish()
                    }

                    override fun onDismissError() {
                        finish()
                    }
                },
            )
        } else {
            finish()
        }
    }

    companion object {
        fun createIntent(context: Context): Intent {
            return Intent(context, AssistantTrampolineActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION,
                )
            }
        }
    }
}
