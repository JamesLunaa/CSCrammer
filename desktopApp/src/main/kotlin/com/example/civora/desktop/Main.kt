package com.example.civora.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isBackPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.example.civora.AppContainer
import com.example.civora.data.db.CivoraDatabase
import com.example.civora.data.db.DATABASE_NAME
import com.example.civora.platform.DesktopInput
import com.example.civora.platform.LocalDesktopInput
import com.example.civora.ui.App
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.awt.Dimension
import java.io.File
import javax.swing.JOptionPane

private const val APP_NAME = "CSCrammer"

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val dataDir = appDataDir()
    val lock = SingleInstanceLock.acquire(dataDir)
    if (lock == null) {
        // A second copy would share the database and settings files; DataStore can't take that.
        JOptionPane.showMessageDialog(null, "$APP_NAME is already open.", APP_NAME, JOptionPane.INFORMATION_MESSAGE)
        return
    }

    val database = Room.databaseBuilder<CivoraDatabase>(File(dataDir, DATABASE_NAME).absolutePath)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
    // Same file name as Android's preferencesDataStore("settings").
    val dataStore = PreferenceDataStoreFactory.create(produceFile = { File(dataDir, "settings.preferences_pb") })
    val container = AppContainer(database, dataStore)
    // Start seeding early; Home awaits the same idempotent call before showing content.
    CoroutineScope(SupervisorJob() + Dispatchers.Default).launch { container.seeder.ensureSeeded() }

    val icon = BitmapPainter(
        Thread.currentThread().contextClassLoader.getResourceAsStream("icon.png")!!.use(::loadImageBitmap),
    )
    val saved = WindowPrefs.load(dataDir)

    application {
        val windowState = remember { saved.toWindowState() }
        val input = remember { DesktopInput() }
        Window(
            onCloseRequest = {
                // A running mock exam or unsaved edit asks first; closing again after "Leave" works.
                if (input.mayClose()) {
                    WindowPrefs.save(dataDir, windowState)
                    exitApplication()
                }
            },
            state = windowState,
            title = APP_NAME,
            icon = icon,
            onKeyEvent = input::onKeyEvent,
        ) {
            window.minimumSize = Dimension(440, 640)
            CompositionLocalProvider(LocalDesktopInput provides input) {
                Box(
                    // Mouse "back" button acts like Esc.
                    Modifier.fillMaxSize().onPointerEvent(PointerEventType.Press) {
                        if (it.buttons.isBackPressed) input.back()
                    },
                ) {
                    App(container, maxContentWidth = 760.dp)
                }
            }
        }
    }

    database.close()
    lock.release()
}

/**
 * Where the database and settings live: %APPDATA%\CSCrammer on Windows, the XDG data dir on Linux,
 * Application Support on macOS. `-Dcscrammer.dataDir=...` overrides it (development, tests).
 */
internal fun appDataDir(): File {
    System.getProperty("cscrammer.dataDir")?.let { return File(it).apply { mkdirs() } }
    val os = System.getProperty("os.name").lowercase()
    val home = System.getProperty("user.home")
    val base = when {
        "win" in os -> System.getenv("APPDATA")?.let(::File) ?: File(home, "AppData/Roaming")
        "mac" in os -> File(home, "Library/Application Support")
        else -> System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }?.let(::File) ?: File(home, ".local/share")
    }
    return File(base, APP_NAME).apply { mkdirs() }
}
