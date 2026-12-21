package com.example.civora

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.example.civora.data.db.CivoraDatabase
import com.example.civora.data.db.DATABASE_NAME
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

// Same DataStore file ("settings") and database name as 1.1, so upgrades keep progress.
private val Context.dataStore by preferencesDataStore(name = "settings")

class CivoraApp : Application() {
    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        val database = Room.databaseBuilder(this, CivoraDatabase::class.java, DATABASE_NAME).build()
        container = AppContainer(database, dataStore)
        // Start seeding early; Home awaits the same idempotent call before showing content.
        appScope.launch { container.seeder.ensureSeeded() }
    }
}
