package io.github.thomaswening.abendkasse.backup

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.annotation.XmlRes
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.database.AbendkasseDatabase
import io.github.thomaswening.abendkasse.database.DATABASE_FILE
import io.github.thomaswening.abendkasse.database.INVENTED_CLIENT_ROW
import io.github.thomaswening.abendkasse.profile.PROFILE_STORE_FILE
import io.github.thomaswening.abendkasse.profile.profileDataStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.xmlpull.v1.XmlPullParser
import java.io.File

/** A file the backup rules name: the domain Android looks in, and the path within it. */
private data class BackupPath(val domain: String, val path: String)

/** Exactly the database and the profile's store: the backup keeps these two and nothing else. */
private val KEPT_FILES = listOf(BackupPath("database", DATABASE_FILE), BackupPath("file", PROFILE_STORE_FILE))

/**
 * Tests of what Android's backup keeps, read from the rules in `res/xml`
 * ([REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025),
 * [ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 4).
 * The backup itself runs only on a phone; these tests check that the rules name the files abendkasse really writes.
 */
@RunWith(RobolectricTestRunner::class)
class BackupRulesTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    /** [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025) */
    @Test
    fun `the app lets Android back it up`() {
        // Act
        val flags = context.applicationInfo.flags

        // Assert
        assertNotEquals(0, flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }

    /** [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025) */
    @Test
    fun `the backup of Android 10 and 11 keeps the database and the profile only`() {
        // Act
        val kept = includedPaths(R.xml.backup_rules, section = "full-backup-content")

        // Assert
        assertEquals(KEPT_FILES, kept)
    }

    /** [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025) */
    @Test
    fun `the backup to the Google account keeps the database and the profile only`() {
        // Act
        val kept = includedPaths(R.xml.data_extraction_rules, section = "cloud-backup")

        // Assert
        assertEquals(KEPT_FILES, kept)
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `the transfer to a new phone keeps the database and the profile only`() {
        // Act
        val kept = includedPaths(R.xml.data_extraction_rules, section = "device-transfer")

        // Assert
        assertEquals(KEPT_FILES, kept)
    }

    /** [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025) */
    @Test
    fun `the profile is written to the file the backup keeps`() = runTest {
        // Act
        context.profileDataStore.edit { preferences -> preferences[stringPreferencesKey("performer.name")] = "Alex Beispiel" }

        // Assert
        assertTrue(File(context.filesDir, PROFILE_STORE_FILE).exists())
    }

    /** [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025) */
    @Test
    fun `the database is written to the file the backup keeps`() = runTest {
        // Arrange
        val database = AbendkasseDatabase.open(context)

        // Act
        database.clients().insert(INVENTED_CLIENT_ROW)

        // Assert
        database.close()
        assertTrue(context.getDatabasePath(DATABASE_FILE).exists())
    }

    /** [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025) */
    @Test
    fun `the database keeps no changes in a log file the backup would miss`() = runTest {
        // Arrange
        val database = AbendkasseDatabase.open(context)

        // Act
        database.clients().insert(INVENTED_CLIENT_ROW)

        // Assert
        assertFalse(File(context.getDatabasePath(DATABASE_FILE).path + WRITE_AHEAD_LOG_SUFFIX).exists())
        database.close()
    }

    /** The `include` elements of [section] in the rules file [rules], in their order. */
    private fun includedPaths(@XmlRes rules: Int, section: String): List<BackupPath> =
        startTags(context.resources.getXml(rules))
            .dropWhile { tag -> tag.name != section }
            .drop(1)
            .takeWhile { tag -> tag.name == INCLUDE_TAG }
            .map { tag -> BackupPath(requireNotNull(tag.domain), requireNotNull(tag.path)) }
}

/** SQLite's write-ahead log, the file next to the database that its default journal mode writes first. */
private const val WRITE_AHEAD_LOG_SUFFIX = "-wal"

private const val INCLUDE_TAG = "include"

/** An element's opening tag in a rules file, with the two attributes an `include` has. */
private data class StartTag(val name: String, val domain: String?, val path: String?)

private fun startTags(parser: XmlPullParser): List<StartTag> {
    val tags = mutableListOf<StartTag>()
    while (parser.next() != XmlPullParser.END_DOCUMENT) {
        if (parser.eventType == XmlPullParser.START_TAG) {
            tags += StartTag(parser.name, parser.getAttributeValue(null, "domain"), parser.getAttributeValue(null, "path"))
        }
    }
    return tags
}
