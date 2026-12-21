package com.example.civora.platform

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

// elapsedRealtime keeps counting during deep sleep, so a mock exam timer stays honest with the screen off.
actual fun monotonicMillis(): Long = SystemClock.elapsedRealtime()

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = BackHandler(enabled, onBack)
