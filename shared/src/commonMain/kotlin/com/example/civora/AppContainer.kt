package com.example.civora

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.example.civora.data.db.CivoraDatabase
import com.example.civora.data.prefs.AppPreferences
import com.example.civora.data.repo.ProgressRepository
import com.example.civora.data.repo.QuestionRepository
import com.example.civora.data.seed.QuestionSeeder

/**
 * App-wide dependencies. Each platform shell builds the database and DataStore in its own storage
 * location and hands them in; everything above them is shared.
 */
class AppContainer(
    val database: CivoraDatabase,
    dataStore: DataStore<Preferences>,
) {
    val preferences = AppPreferences(dataStore)
    val seeder = QuestionSeeder(database, preferences) { QuestionSeeder.readBundledCsv() }
    val questions = QuestionRepository(database.questionDao(), database.bookmarkDao())
    val progress = ProgressRepository(database)
}
