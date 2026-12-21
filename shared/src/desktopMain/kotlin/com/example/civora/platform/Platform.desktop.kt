package com.example.civora.platform

import androidx.compose.runtime.Composable

actual fun monotonicMillis(): Long = System.nanoTime() / 1_000_000

// TODO(W3): route Esc / mouse back / window close here.
@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit
