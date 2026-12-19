package com.example.hokm.ui

/**
 * Pure, testable tracker for Android double-back-to-exit behavior on the Main Menu.
 *
 * - 1st press: returns [BackExitAction.SHOW_WARNING]
 * - 2nd press within [windowMs] (default 2000ms): returns [BackExitAction.EXIT_APP]
 * - Press after [windowMs] has elapsed: resets and returns [BackExitAction.SHOW_WARNING]
 */
class DoubleBackExitTracker(
    private val windowMs: Long = DEFAULT_EXIT_WINDOW_MS
) {
    companion object {
        const val DEFAULT_EXIT_WINDOW_MS = 2_000L
        const val EXIT_WARNING_MESSAGE = "برای خروج، یک بار دیگر دکمه بازگشت را بزنید"
    }

    enum class BackExitAction {
        SHOW_WARNING,
        EXIT_APP
    }

    private var lastPressAtMs: Long? = null

    fun onBackPressed(nowMs: Long = System.currentTimeMillis()): BackExitAction {
        val previous = lastPressAtMs
        return if (previous != null && nowMs >= previous && (nowMs - previous) <= windowMs) {
            lastPressAtMs = null
            BackExitAction.EXIT_APP
        } else {
            lastPressAtMs = nowMs
            BackExitAction.SHOW_WARNING
        }
    }

    fun reset() {
        lastPressAtMs = null
    }
}
