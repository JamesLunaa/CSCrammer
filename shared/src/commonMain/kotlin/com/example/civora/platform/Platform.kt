package com.example.civora.platform

import androidx.compose.runtime.Composable

/** Milliseconds from a clock that never jumps (wall-clock changes don't affect it). Used for exam timers. */
expect fun monotonicMillis(): Long

/** Intercepts system back (Android back gesture; desktop wiring comes with the desktop shell). */
@Composable
expect fun PlatformBackHandler(enabled: Boolean = true, onBack: () -> Unit)
