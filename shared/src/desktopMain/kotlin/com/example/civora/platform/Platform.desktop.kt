package com.example.civora.platform

import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.VerticalScrollbar as FoundationScrollbar

actual fun monotonicMillis(): Long = System.nanoTime() / 1_000_000

/**
 * Routes the window's keyboard and close events to whatever the current screens registered:
 * shortcuts first, then Esc as back (guards before plain navigation). The desktop shell creates
 * one per window and provides it through [LocalDesktopInput].
 */
class DesktopInput {
    internal class Handler<T>(var enabled: Boolean, var action: T)

    private val guards = mutableListOf<Handler<() -> Unit>>()
    private val fallbacks = mutableListOf<Handler<() -> Unit>>()
    private val shortcuts = mutableListOf<Handler<(KeyEvent) -> Boolean>>()

    /** Feed unconsumed window key events here. Returns true when something used the event. */
    fun onKeyEvent(event: KeyEvent): Boolean {
        if (shortcuts.lastOrNull { it.enabled }?.action?.invoke(event) == true) return true
        if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) return back()
        return false
    }

    /** One step back: the newest active guard, else plain navigation. */
    fun back(): Boolean {
        guards.lastOrNull { it.enabled }?.let { it.action(); return true }
        fallbacks.lastOrNull { it.enabled }?.let { it.action(); return true }
        return false
    }

    /**
     * The window is about to close. If a guard is active (mock exam running, unsaved edits) it gets
     * the event instead, which shows its confirmation, and this returns false: don't close yet.
     */
    fun mayClose(): Boolean {
        val guard = guards.lastOrNull { it.enabled } ?: return true
        guard.action()
        return false
    }

    internal fun <T> register(list: MutableList<Handler<T>>, handler: Handler<T>): () -> Unit {
        list += handler
        return { list -= handler }
    }

    internal val guardList get() = guards
    internal val fallbackList get() = fallbacks
    internal val shortcutList get() = shortcuts
}

val LocalDesktopInput = staticCompositionLocalOf<DesktopInput?> { null }

/** Registers once per composition (keeps its place in the order) and keeps enabled/action current. */
@Composable
private fun <T> Register(list: (DesktopInput) -> MutableList<DesktopInput.Handler<T>>, enabled: Boolean, action: T) {
    val input = LocalDesktopInput.current ?: return
    val handler = remember { DesktopInput.Handler(enabled, action) }
    SideEffect {
        handler.enabled = enabled
        handler.action = action
    }
    DisposableEffect(input) {
        val unregister = input.register(list(input), handler)
        onDispose(unregister)
    }
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) =
    Register({ it.guardList }, enabled, onBack)

@Composable
actual fun NavigationBackFallback(canGoBack: Boolean, onBack: () -> Unit) =
    Register({ it.fallbackList }, canGoBack, onBack)

@Composable
actual fun KeyShortcuts(handler: (KeyEvent) -> Boolean) =
    Register({ it.shortcutList }, true, handler)

@Composable
private fun scrollbarStyle(): ScrollbarStyle {
    val base = LocalScrollbarStyle.current
    val color = MaterialTheme.colorScheme.onSurface
    return base.copy(
        thickness = 8.dp,
        shape = RoundedCornerShape(4.dp),
        unhoverColor = color.copy(alpha = 0.22f),
        hoverColor = color.copy(alpha = 0.45f),
    )
}

@Composable
actual fun VerticalScrollbar(state: ScrollState, modifier: Modifier) =
    FoundationScrollbar(rememberScrollbarAdapter(state), modifier, style = scrollbarStyle())

@Composable
actual fun VerticalScrollbar(state: LazyListState, modifier: Modifier) =
    FoundationScrollbar(rememberScrollbarAdapter(state), modifier, style = scrollbarStyle())

@Composable
actual fun VerticalScrollbar(state: LazyGridState, modifier: Modifier) =
    FoundationScrollbar(rememberScrollbarAdapter(state), modifier, style = scrollbarStyle())
