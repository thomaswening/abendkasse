package io.github.thomaswening.abendkasse.profile

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.thomaswening.abendkasse.invoice.EVENING_GIG
import io.github.thomaswening.abendkasse.invoice.EVENING_GIG_INVOICE
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.INVENTED_CLIENT
import io.github.thomaswening.abendkasse.invoice.INVENTED_PROFILE
import io.github.thomaswening.abendkasse.invoice.Invoice
import io.github.thomaswening.abendkasse.invoice.InvoiceFonts
import io.github.thomaswening.abendkasse.invoice.InvoicePdfWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File

/** The store file of this test, apart from the app's own profile. */
private const val TEST_STORE_FILE = "profile-store-pdf-test.preferences_pb"

/**
 * The invoice PDF drawn from a profile that went through the phone's DataStore and back
 * ([REQ-010](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-010),
 * [REQ-017](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-017),
 * [ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 3).
 */
@RunWith(AndroidJUnit4::class)
class ProfileStorePdfTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val writer = InvoicePdfWriter(InvoiceFonts.fromAssets(context.assets))
    private val storeScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val storeFile = File(context.filesDir, TEST_STORE_FILE).also(File::delete)

    @After
    fun closeStore() {
        storeScope.cancel()
        storeFile.delete()
    }

    /** [REQ-010](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-010) */
    @Test
    fun storedProfile_givesTheSamePdfAsTheProfileItWasSavedFrom() {
        // Arrange
        val store = ProfileStore(PreferenceDataStoreFactory.create(scope = storeScope, produceFile = { storeFile }))
        runBlocking { store.save(INVENTED_PROFILE) }

        // Act
        val storedProfile = checkNotNull(runBlocking { store.profile.first() })

        // Assert
        assertArrayEquals(pdfOf(EVENING_GIG_INVOICE), pdfOf(eveningGigInvoiceFrom(storedProfile)))
    }

    private fun eveningGigInvoiceFrom(profile: Profile): Invoice = profile.invoiceFor(
        number = EVENING_GIG_INVOICE.number,
        invoiceDate = EVENING_GIG_INVOICE.invoiceDate,
        gig = EVENING_GIG,
        client = INVENTED_CLIENT,
        fee = Fee.Flat(cents = EVENING_GIG_INVOICE.amounts.netCents),
    )

    private fun pdfOf(invoice: Invoice): ByteArray =
        ByteArrayOutputStream().also { output -> writer.write(invoice, output) }.toByteArray()
}
