package com.example.civora.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.example.civora.data.db.AttemptEntity
import com.example.civora.data.db.BookmarkEntity
import com.example.civora.data.db.CivoraDatabase
import com.example.civora.data.db.SessionEntity
import com.example.civora.data.prefs.AppPreferences
import com.example.civora.data.repo.ProgressRepository
import com.example.civora.data.repo.QuestionRepository
import com.example.civora.data.seed.QuestionSeeder
import com.example.civora.domain.QuestionDraft
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

/** Desktop twin of the instrumented SeedingTest: Room on the bundled SQLite driver, CSV from Compose resources. */
class DesktopSeedingTest {
    private lateinit var dir: File
    private lateinit var db: CivoraDatabase
    private lateinit var prefs: AppPreferences
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Before
    fun setUp() {
        dir = createTempDirectory("civora-test").toFile()
        db = Room.databaseBuilder<CivoraDatabase>(File(dir, "test.db").absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        prefs = AppPreferences(PreferenceDataStoreFactory.create(scope = scope) { File(dir, "settings.preferences_pb") })
    }

    @After
    fun tearDown() {
        db.close()
        scope.cancel()
        dir.deleteRecursively()
    }

    private fun seeder() = QuestionSeeder(db, prefs) { QuestionSeeder.readBundledCsv() }

    @Test
    fun freshInstallSeedsAllQuestions() = runBlocking {
        seeder().ensureSeeded()
        assertEquals(2500, db.questionDao().count())
        assertEquals(QuestionSeeder.DATA_VERSION, prefs.dataVersion())
    }

    @Test
    fun reseedKeepsProgress() = runBlocking {
        seeder().ensureSeeded()
        val sessionId = db.sessionDao().insert(SessionEntity(mode = "quick", filtersJson = "{}", startedAt = 0, total = 1))
        db.attemptDao().insert(AttemptEntity(sessionId = sessionId, questionId = 1, chosen = "A", isCorrect = false, answeredAt = 0, timeMs = 0))
        db.bookmarkDao().insert(BookmarkEntity(questionId = 2, createdAt = 0))

        prefs.setDataVersion(0) // simulate an older bundled data version
        seeder().ensureSeeded()

        assertEquals(2500, db.questionDao().count())
        assertEquals(1, db.attemptDao().forSession(sessionId).size)
        assertEquals(listOf(2), db.bookmarkDao().ids().first())
        assertEquals(listOf(1), db.questionDao().mistakes().first().map { it.id })
    }

    @Test
    fun reseedKeepsCustomQuestions() = runBlocking {
        seeder().ensureSeeded()
        val repo = QuestionRepository(db.questionDao(), db.bookmarkDao())
        val draft = QuestionDraft(text = "Mine?", choices = listOf("w", "x", "y", "z"), answerIndex = 2)
        val first = repo.saveCustom(draft, null)
        val second = repo.saveCustom(draft, null)
        assertEquals(QuestionSeeder.CUSTOM_ID_START, first)
        assertEquals(QuestionSeeder.CUSTOM_ID_START + 1, second)

        prefs.setDataVersion(0)
        seeder().ensureSeeded()

        assertEquals(2502, db.questionDao().count())
        assertEquals(listOf(second, first), repo.custom.first().map { it.id })
        assertEquals(2, repo.question(first)?.answerIndex)

        repo.deleteCustom(first)
        assertEquals(listOf(second), repo.custom.first().map { it.id })
    }

    @Test
    fun resetProgressClearsHistoryButKeepsQuestions() = runBlocking {
        seeder().ensureSeeded()
        val progress = ProgressRepository(db)
        val sessionId = progress.startSession("quick", "{}", 1)
        progress.recordAttempt(sessionId, 1, "B", true, 10)
        db.bookmarkDao().insert(BookmarkEntity(questionId = 3, createdAt = 0))

        progress.resetProgress()

        assertEquals(2500, db.questionDao().count())
        assertEquals(0, progress.overall.first().answered)
        assertEquals(emptyList<Int>(), db.bookmarkDao().ids().first())
        assertEquals(0, progress.history.first().size)
    }
}
