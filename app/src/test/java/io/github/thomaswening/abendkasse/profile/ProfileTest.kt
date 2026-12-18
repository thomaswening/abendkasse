package io.github.thomaswening.abendkasse.profile

import io.github.thomaswening.abendkasse.invoice.EVENING_GIG
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.INVENTED_CLIENT
import io.github.thomaswening.abendkasse.invoice.INVENTED_PERFORMER
import io.github.thomaswening.abendkasse.invoice.INVENTED_PROFILE
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

private val INVOICE_DATE = LocalDate.of(2026, 8, 17)
private val FLAT_FEE = Fee.Flat(cents = 20_000)
private val OWN_TEMPLATE = ItemLineTemplate("Live-Set am {Datum} im {Veranstaltungsort}")

/** Tests of [Profile]: what an invoice takes from the profile. */
class ProfileTest {

    /** [REQ-010](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-010) */
    @Test
    fun `an invoice names the profile's performer`() {
        // Act
        val invoice = INVENTED_PROFILE.invoiceFor("2026-001", INVOICE_DATE, EVENING_GIG, INVENTED_CLIENT, FLAT_FEE)

        // Assert
        assertEquals(INVENTED_PERFORMER, invoice.performer)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006), [REQ-003](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-003) */
    @Test
    fun `an invoice's item line follows the profile's template`() {
        // Arrange
        val profile = INVENTED_PROFILE.copy(itemLineTemplate = OWN_TEMPLATE)

        // Act
        val invoice = profile.invoiceFor("2026-001", INVOICE_DATE, EVENING_GIG, INVENTED_CLIENT, FLAT_FEE)

        // Assert
        assertEquals("Live-Set am 14.08.2026 im Bar Example", invoice.itemDescription)
    }

    /** [REQ-047](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-047), [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a new profile has the preview on and pre-fills only the fee`() {
        // Act
        val profile = Profile.withDefaults(INVENTED_PERFORMER)

        // Assert
        assertEquals(
            ProfileSwitches(isPreviewOn = true, prefillsFee = true, prefillsTimes = false, prefillsEventName = false),
            profile.switches,
        )
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `a new profile names files by invoice, number and venue`() {
        // Act
        val profile = Profile.withDefaults(INVENTED_PERFORMER)

        // Assert
        assertEquals(FileNameScheme.NumberAndVenue, profile.fileNameScheme)
    }
}
