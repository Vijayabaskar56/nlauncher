package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.backup.BackupFile
import com.vijayabaskar.nlauncher.backup.BackupRead
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class TagMigrationTest {
    @Test
    fun appTagsMoveToResultKeys() {
        val migrated = TagMigration.migrate(
            LauncherSettings(appTags = mapOf("com.a/.Main#0" to listOf("work", "chat"), "com.b/.Main#0" to listOf("home"))),
        )

        assertEquals(
            mapOf("1:app:com.a/.Main#0" to listOf("work", "chat"), "1:app:com.b/.Main#0" to listOf("home")),
            migrated.resultTags,
        )
        assertTrue(migrated.appTags.isEmpty())
    }

    @Test
    fun favouriteAppsMoveToResultKeysInOrder() {
        val migrated = TagMigration.migrate(LauncherSettings(favoriteApps = listOf("app/two", "app/one")))

        assertEquals(listOf("1:app:app/two", "1:app:app/one"), migrated.favoriteResults)
        assertTrue(migrated.favoriteApps.isEmpty())
    }

    @Test
    fun migratedEntriesJoinWhatTheNewFieldsAlreadyHold() {
        val migrated = TagMigration.migrate(
            LauncherSettings(
                appTags = mapOf("a" to listOf("Work", "travel")),
                favoriteApps = listOf("a", "b"),
                resultTags = mapOf("1:app:a" to listOf("work"), "1:contact:x" to listOf("family")),
                favoriteResults = listOf("1:contact:x", "1:app:b"),
            ),
        )

        // Tags that differ only in case are one tag; the one already stored keeps its spelling.
        assertEquals(mapOf("1:app:a" to listOf("work", "travel"), "1:contact:x" to listOf("family")), migrated.resultTags)
        assertEquals(listOf("1:contact:x", "1:app:b", "1:app:a"), migrated.favoriteResults)
    }

    @Test
    fun blankIdsAndTagsAreDropped() {
        val migrated = TagMigration.migrate(
            LauncherSettings(appTags = mapOf("" to listOf("x"), "a" to listOf(" ", "")), favoriteApps = listOf("", " ")),
        )

        assertTrue(migrated.resultTags.isEmpty())
        assertTrue(migrated.favoriteResults.isEmpty())
    }

    @Test
    fun migratingTwiceChangesNothing() {
        val once = TagMigration.migrate(LauncherSettings(appTags = mapOf("a" to listOf("work")), favoriteApps = listOf("a")))

        assertSame(once, TagMigration.migrate(once))
    }

    @Test
    fun hiddenAppsAndEverythingElseStay() {
        val settings = LauncherSettings(hiddenApps = setOf("c"), learnFromUsage = false, appTags = mapOf("a" to listOf("w")))

        val migrated = TagMigration.migrate(settings)

        assertEquals(setOf("c"), migrated.hiddenApps)
        assertEquals(false, migrated.learnFromUsage)
    }

    @Test
    fun anOlderBackupRestoresItsTagsAndFavourites() = runTest {
        // Written by a build that keyed tags and favourites by app id.
        val olderBackup = """
            {"format":"nlauncher-backup","formatVersion":1,"createdAtMs":1,"appVersion":"0.4",
             "settings":{"theme":{"mode":"Dark"},"favoriteApps":["app/one","app/two"],
                         "appTags":{"app/one":["work"],"app/three":["chat","work"]}}}
        """.trimIndent().encodeToByteArray()
        val backup = (BackupFile.decode(olderBackup) as? BackupRead.Read)?.backup ?: return@runTest fail("backup refused")
        assertEquals(2, backup.counts.favorites)
        assertEquals(2, backup.counts.taggedItems)
        assertEquals(0, backup.leftOutEntries)

        // A confirmed restore writes the imported settings through the repository.
        val repository = repository()
        repository.update { backup.settings }

        val restored = repository.settings.first()
        assertEquals(listOf("1:app:app/one", "1:app:app/two"), restored.favoriteResults)
        assertEquals(mapOf("1:app:app/one" to listOf("work"), "1:app:app/three" to listOf("chat", "work")), restored.resultTags)
        assertTrue(restored.favoriteApps.isEmpty())
        assertTrue(restored.appTags.isEmpty())
        // What is written is already migrated, so the next read has nothing left to move.
        val written = SettingsJson.decode(file.readText())
        assertTrue(written.appTags.isEmpty())
        assertEquals(restored.favoriteResults, written.favoriteResults)
    }

    @Test
    fun aStoredFileFromAnOlderBuildReadsMigrated() = runTest {
        file.writeText("""{"favoriteApps":["a"],"appTags":{"a":["work"]},"home":{"tiles":[]}}""")

        val read = repository().settings.first()

        assertEquals(listOf("1:app:a"), read.favoriteResults)
        assertEquals(mapOf("1:app:a" to listOf("work")), read.resultTags)
    }

    @Test
    fun anEditBeforeTheFirstWriteIsNotUndoneByTheOldFields() = runTest {
        file.writeText("""{"favoriteApps":["a","b"],"home":{"tiles":[]}}""")
        val repository = repository()

        repository.update { current -> current.copy(favoriteResults = current.favoriteResults - "1:app:a") }

        assertEquals(listOf("1:app:b"), repository.settings.first().favoriteResults)
    }

    private val directory: File = Files.createTempDirectory("tag-migration-test").toFile()
    private val file = File(directory, "settings.json")

    private fun TestScope.repository() = DataStoreSettingsRepository(
        createSettingsDataStore(scope = backgroundScope, produceFile = { file }),
    )
}
