package com.example.civora.platform

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEvent

// elapsedRealtime keeps counting during deep sleep, so a mock exam timer stays honest with the screen off.
actual fun monotonicMillis(): Long = SystemClock.elapsedRealtime()

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = BackHandler(enabled, onBack)

@Composable
actual fun NavigationBackFallback(canGoBack: Boolean, onBack: () -> Unit) = Unit

@Composable
actual fun KeyShortcuts(handler: (KeyEvent) -> Boolean) = Unit

@Composable
actual fun VerticalScrollbar(state: ScrollState, modifier: Modifier) = Unit

@Composable
actual fun VerticalScrollbar(state: LazyListState, modifier: Modifier) = Unit

@Composable
actual fun VerticalScrollbar(state: LazyGridState, modifier: Modifier) = Unit
