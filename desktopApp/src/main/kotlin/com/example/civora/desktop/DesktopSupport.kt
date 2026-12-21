package com.example.civora.desktop

import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.util.Properties

/** An OS file lock in the data dir; the OS drops it if the app crashes. */
internal class SingleInstanceLock private constructor(private val channel: FileChannel, private val lock: FileLock) {
    fun release() {
        runCatching { lock.release() }
        runCatching { channel.close() }
    }

    companion object {
        fun acquire(dataDir: File): SingleInstanceLock? {
            val channel = RandomAccessFile(File(dataDir, ".lock"), "rw").channel
            val lock = runCatching { channel.tryLock() }.getOrNull()
            if (lock == null) {
                channel.close()
                return null
            }
            return SingleInstanceLock(channel, lock)
        }
    }
}

/** Window size, position and maximized state, kept in `window.properties` between runs. */
internal data class WindowPrefs(
    val width: Int = 1000,
    val height: Int = 780,
    val x: Int? = null,
    val y: Int? = null,
    val maximized: Boolean = false,
) {
    fun toWindowState(): WindowState {
        val position = if (x != null && y != null && isOnScreen(x, y, width, height)) {
            WindowPosition(x.dp, y.dp)
        } else {
            WindowPosition(Alignment.Center)
        }
        return WindowState(
            placement = if (maximized) WindowPlacement.Maximized else WindowPlacement.Floating,
            position = position,
            size = DpSize(width.dp, height.dp),
        )
    }

    companion object {
        private const val FILE = "window.properties"

        fun load(dataDir: File): WindowPrefs = runCatching {
            val p = Properties().apply { File(dataDir, FILE).inputStream().use(::load) }
            WindowPrefs(
                width = p.getProperty("width").toInt().coerceAtLeast(440),
                height = p.getProperty("height").toInt().coerceAtLeast(640),
                x = p.getProperty("x")?.toIntOrNull(),
                y = p.getProperty("y")?.toIntOrNull(),
                maximized = p.getProperty("maximized").toBoolean(),
            )
        }.getOrDefault(WindowPrefs())

        fun save(dataDir: File, state: WindowState) {
            runCatching {
                // Keep the last floating bounds when maximized, so un-maximizing next time restores them.
                val previous = load(dataDir)
                val maximized = state.placement == WindowPlacement.Maximized
                val prefs = if (maximized) {
                    previous.copy(maximized = true)
                } else {
                    val pos = state.position
                    WindowPrefs(
                        width = state.size.width.value.toInt(),
                        height = state.size.height.value.toInt(),
                        x = if (pos.isSpecified) pos.x.value.toInt() else null,
                        y = if (pos.isSpecified) pos.y.value.toInt() else null,
                        maximized = false,
                    )
                }
                val p = Properties()
                p["width"] = prefs.width.toString()
                p["height"] = prefs.height.toString()
                prefs.x?.let { p["x"] = it.toString() }
                prefs.y?.let { p["y"] = it.toString() }
                p["maximized"] = prefs.maximized.toString()
                File(dataDir, FILE).outputStream().use { p.store(it, "CSCrammer window") }
            }
        }

        /** A saved position can point at a monitor that's gone; then centre instead. */
        private fun isOnScreen(x: Int, y: Int, w: Int, h: Int): Boolean = runCatching {
            val window = Rectangle(x, y, w, h)
            GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.any { device ->
                val bounds = device.defaultConfiguration.bounds
                val visible = bounds.intersection(window)
                !visible.isEmpty && visible.width >= 100 && visible.height >= 60
            }
        }.getOrDefault(false)
    }
}
