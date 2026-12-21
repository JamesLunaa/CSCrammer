package com.example.civora.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/** A plain key press (no Ctrl/Alt/Meta), so shortcuts never steal system or app chords. */
internal val KeyEvent.isPlainKeyDown: Boolean
    get() = type == KeyEventType.KeyDown && !isCtrlPressed && !isAltPressed && !isMetaPressed

/** 1–4 or A–D picks a choice (number row or keypad). */
internal fun KeyEvent.choiceIndex(): Int? = if (!isPlainKeyDown) null else when (key) {
    Key.One, Key.NumPad1, Key.A -> 0
    Key.Two, Key.NumPad2, Key.B -> 1
    Key.Three, Key.NumPad3, Key.C -> 2
    Key.Four, Key.NumPad4, Key.D -> 3
    else -> null
}

internal val KeyEvent.isConfirm: Boolean
    get() = isPlainKeyDown && (key == Key.Enter || key == Key.NumPadEnter)
