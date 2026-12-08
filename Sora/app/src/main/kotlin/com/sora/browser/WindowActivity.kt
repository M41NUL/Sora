// File: WindowActivity.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Extra Sora window (separate task) used by "Open in new window"

package com.sora.browser

class WindowActivity : MainActivity() {
    override val secondaryWindow: Boolean = true
}
