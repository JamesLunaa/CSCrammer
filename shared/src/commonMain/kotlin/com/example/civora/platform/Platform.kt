package com.example.civora.platform

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEvent

/** Milliseconds from a clock that never jumps (wall-clock changes don't affect it). Used for exam timers. */
expect fun monotonicMillis(): Long

/**
 * A guard on going back: Android's back gesture, or Esc and closing the window on desktop.
 * Used where leaving would lose work (mock exam, unsaved edits).
 */
@Composable
expect fun PlatformBackHandler(enabled: Boolean = true, onBack: () -> Unit)

/**
 * Plain "go back one screen". Android's system back already pops the NavHost, so this only
 * matters on desktop (Esc). Guards registered with [PlatformBackHandler] take priority.
 */
@Composable
expect fun NavigationBackFallback(canGoBack: Boolean, onBack: () -> Unit)

/** Hardware-keyboard shortcuts for the current screen (desktop). Return true when the event was used. */
@Composable
expect fun KeyShortcuts(handler: (KeyEvent) -> Boolean)

/** Draggable scrollbars on desktop; nothing on touch screens. Place inside a Box over the scrolling content. */
@Composable
expect fun VerticalScrollbar(state: ScrollState, modifier: Modifier = Modifier)

@Composable
expect fun VerticalScrollbar(state: LazyListState, modifier: Modifier = Modifier)

@Composable
expect fun VerticalScrollbar(state: LazyGridState, modifier: Modifier = Modifier)
