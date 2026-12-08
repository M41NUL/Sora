// File: Utils.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Shared Compose helpers

package com.sora.browser.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

fun Modifier.blockTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent().changes.forEach { it.consume() }
        }
    }
}
