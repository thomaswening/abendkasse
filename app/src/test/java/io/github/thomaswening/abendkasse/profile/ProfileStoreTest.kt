package io.github.thomaswening.abendkasse.profile

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.github.thomaswening.abendkasse.invoice.INVENTED_PROFILE
import io.github.thomaswening.abendkasse.invoice.AccountHolderLabel
import io.github.thomaswening.abendkasse.invoice.TaxIdentifier
import io.github.thomaswening.abendkasse.invoice.TaxIdentifierKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** A profile that differs from the default in every part the store keeps. */
private val CHANGED_PROFILE = INVENTED_PROFILE.copy(
    performer = INVENTED_PROFILE.performer.copy(
        taxIdentifier = TaxIdentifier(TaxIdentifierKind.SMALL_BUSINESS_ID, "DE123456789-00001"),
        bankAccount = INVENTED_PROFILE.performer.bankAccount.copy(holderLabel = AccountHolderLabel.MASCULINE),
    ),
    emailTemplates = EmailTemplates(subject = "Rechnung {Nummer}", body = "Hallo"),
    fileNameScheme = FileNameScheme.Own("{Nummer}_{Stadt}"),
    switches = ProfileSwitches(isPreviewOn = false, prefillsFee = false, prefillsTimes = true, prefillsEventName = true),
)

private val IS_WINDOWS = System.getProperty("os.name").startsWith("Windows")

/** Tests of [ProfileStore], on a store file in a temporary folder ([ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 3). */
class ProfileStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a new store has no profile`() = runTest {
        // Arrange
        val store = storeIn(backgroundScope)

        // Act
        val profile = store.profile.first()

        // Assert
        assertNull(profile)
    }

    /** [REQ-010](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-010) */
    @Test
    fun `a saved profile is read back as it was`() = runTest {
        // Arrange
        val store = storeIn(backgroundScope)

        // Act
        store.save(INVENTED_PROFILE)

        // Assert
        assertEquals(INVENTED_PROFILE, store.profile.first())
    }

    /** [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018), [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `a profile that differs from the default everywhere is read back as it was`() = runTest {
        // Arrange
        val store = storeIn(backgroundScope)

        // Act
        store.save(CHANGED_PROFILE)

        // Assert
        assertEquals(CHANGED_PROFILE, store.profile.first())
    }

    /** [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (i), [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020), [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022), [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-047](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-047) */
    @Test
    fun `a changed profile replaces the one saved before`() = runTest {
        // Arrange
        // On Windows, DataStore cannot rename its new file over the old one, so a second save fails there. CI runs
        // on Linux, and the phone runs Android, where it works.
        assumeFalse(IS_WINDOWS)
        val store = storeIn(backgroundScope)
        store.save(INVENTED_PROFILE)

        // Act
        store.save(CHANGED_PROFILE)

        // Assert
        assertEquals(CHANGED_PROFILE, store.profile.first())
    }

    private fun storeIn(scope: CoroutineScope): ProfileStore = ProfileStore(
        PreferenceDataStoreFactory.create(scope = scope, produceFile = { folder.root.resolve("profile.preferences_pb") }),
    )
}
