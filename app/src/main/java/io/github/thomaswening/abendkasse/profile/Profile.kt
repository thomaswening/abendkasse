package io.github.thomaswening.abendkasse.profile

import io.github.thomaswening.abendkasse.invoice.Client
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.Gig
import io.github.thomaswening.abendkasse.invoice.Invoice
import io.github.thomaswening.abendkasse.invoice.InvoiceAmounts
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import io.github.thomaswening.abendkasse.invoice.Performer
import java.time.LocalDate

/**
 * The performer's fixed data, entered once, which pre-fills every invoice
 * ([profile](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#profile),
 * [REQ-010](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-010)).
 */
internal data class Profile(
    val performer: Performer,
    val itemLineTemplate: ItemLineTemplate,
    val emailTemplates: EmailTemplates,
    val fileNameScheme: FileNameScheme,
    val switches: ProfileSwitches,
) {
    /**
     * The invoice for [gig], pre-filled from this profile: its performer and its item line's template
     * ([REQ-010](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-010),
     * [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006)).
     * The invoice keeps a copy of the performer, so a later change of the profile leaves it as it is.
     * The service date is the day the gig starts.
     */
    fun invoiceFor(number: String, invoiceDate: LocalDate, gig: Gig, client: Client, fee: Fee): Invoice = Invoice(
        number = number,
        invoiceDate = invoiceDate,
        serviceDate = gig.date,
        performer = performer,
        client = client,
        itemDescription = itemLineTemplate.fill(gig),
        amounts = InvoiceAmounts.smallBusiness(fee.centsFor(gig)),
    )

    companion object {
        /** The profile the setup on first start creates: the [performer] with every default. */
        fun withDefaults(performer: Performer): Profile = Profile(
            performer = performer,
            itemLineTemplate = ItemLineTemplate.DEFAULT,
            emailTemplates = EmailTemplates.DEFAULT,
            fileNameScheme = FileNameScheme.NumberAndVenue,
            switches = ProfileSwitches(),
        )
    }
}

/**
 * The profile's switches. Their defaults are the values after installation: the preview on
 * ([REQ-047](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-047)), and of the
 * pre-filling from a venue's last invoice only the fee
 * ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
 */
internal data class ProfileSwitches(
    val isPreviewOn: Boolean = true,
    val prefillsFee: Boolean = true,
    val prefillsTimes: Boolean = false,
    val prefillsEventName: Boolean = false,
)
