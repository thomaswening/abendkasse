package io.github.thomaswening.abendkasse.guide

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.thomaswening.abendkasse.components.createAppComposeRule
import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.database.KnownClient
import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.database.ListedInvoice
import io.github.thomaswening.abendkasse.database.StoredInvoice
import io.github.thomaswening.abendkasse.form.ClientAddressField
import io.github.thomaswening.abendkasse.form.InvoiceFormScreen
import io.github.thomaswening.abendkasse.form.InvoiceFormState
import io.github.thomaswening.abendkasse.form.Remembered
import io.github.thomaswening.abendkasse.form.toCorrectionForm
import io.github.thomaswening.abendkasse.form.toInvoiceToIssue
import io.github.thomaswening.abendkasse.invoice.EVENING_GIG
import io.github.thomaswening.abendkasse.invoice.EVENING_GIG_INVOICE
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.INVENTED_CLIENT
import io.github.thomaswening.abendkasse.invoice.INVENTED_PERFORMER
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.IssuedNumbers
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import io.github.thomaswening.abendkasse.setup.PerformerDraft
import io.github.thomaswening.abendkasse.sending.SendOccasion
import io.github.thomaswening.abendkasse.sending.SendSheet
import io.github.thomaswening.abendkasse.setup.SetupScreen
import io.github.thomaswening.abendkasse.setup.SetupState
import io.github.thomaswening.abendkasse.setup.SetupStep
import io.github.thomaswening.abendkasse.shell.AbendkasseTheme
import io.github.thomaswening.abendkasse.start.StartScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Next to the other screenshots, so that CI collects these too. tools/renew-guide-pictures.sh takes them from there. */
private const val PICTURE_FOLDER = "build/outputs/roborazzi/guide"

private const val MORNING_HOUR = 10
private const val CLIENT_EMAIL = "buchhaltung@example.com"
private const val FEE_IN_EUR = "200"
private const val CORRECTED_FEE_IN_EUR = "230"

private val INVOICE_DAY = EVENING_GIG_INVOICE.invoiceDate
private val NOTHING_REMEMBERED = Remembered()
private val NOTHING_ISSUED = IssuedNumbers(emptySet())
private val FIRST_NUMBER = InvoiceNumber(2026, 1)

/** The form as the tutorial fills it in: the first invoice ever, on the morning of [INVOICE_DAY]. */
private val TUTORIAL_FORM = InvoiceFormState.startingAt(INVOICE_DAY.atTime(MORNING_HOUR, 0), ItemLineTemplate.DEFAULT)
    .afterVenueTyped(EVENING_GIG.venueName, NOTHING_REMEMBERED)
    .afterVenueCityTyped(EVENING_GIG.city, NOTHING_REMEMBERED)
    .afterClientTyped(INVENTED_CLIENT.name, NOTHING_REMEMBERED)
    .afterClientAddressTyped(ClientAddressField.STREET, INVENTED_CLIENT.address.street)
    .afterClientAddressTyped(ClientAddressField.POSTAL_CODE, INVENTED_CLIENT.address.postalCode)
    .afterClientAddressTyped(ClientAddressField.CITY, INVENTED_CLIENT.address.city)
    .afterClientEmailTyped(CLIENT_EMAIL)
    .afterEventNameTyped(EVENING_GIG.eventName)
    .afterGigDatePicked(EVENING_GIG.date)
    .afterStartPicked(EVENING_GIG.start)
    .afterEndPicked(EVENING_GIG.end)
    .afterFeeTyped(FEE_IN_EUR)

private val TUTORIAL_VENUE = KnownVenue(id = 1, name = EVENING_GIG.venueName, city = EVENING_GIG.city)
private val TUTORIAL_CLIENT = KnownClient(id = 1, client = INVENTED_CLIENT, email = CLIENT_EMAIL)

/** The correction of the tutorial's invoice, with another fee. */
private val CORRECTION_FORM = StoredInvoice(
    invoice = EVENING_GIG_INVOICE,
    gig = EVENING_GIG,
    fee = Fee.Flat(cents = EVENING_GIG_INVOICE.amounts.netCents),
    venueId = TUTORIAL_VENUE.id,
    clientId = TUTORIAL_CLIENT.id,
)
    .toCorrectionForm(
        ItemLineTemplate.DEFAULT,
        Remembered(venues = listOf(TUTORIAL_VENUE), clients = listOf(TUTORIAL_CLIENT)),
        INVOICE_DAY.plusDays(1),
    )
    .afterFeeTyped(CORRECTED_FEE_IN_EUR)

/**
 * Draws the pictures of the user documentation in docs/user/, all of one invented gig: the one of [EVENING_GIG_INVOICE],
 * whose PDF the invoice PDF test draws. The pictures compare nothing. How to renew them:
 * https://github.com/thomaswening/abendkasse/blob/main/docs/development.md#guide-pictures
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class GuidePicturesTest {

    @get:Rule
    val composeRule = createAppComposeRule()

    @Test
    fun `the tutorial's form gives the invoice whose PDF the tutorial shows`() {
        // Act
        val toIssue = TUTORIAL_FORM.toInvoiceToIssue(INVENTED_PERFORMER, NOTHING_ISSUED)

        // Assert
        assertEquals(EVENING_GIG_INVOICE, toIssue.invoice)
    }

    @Test
    fun `picture of the first start, with the import`() = drawSetup("setup-empty", SetupState())

    @Test
    fun `picture of the setup's name and address`() = drawSetup("setup-name", filledSetupAt(SetupStep.NAME_AND_ADDRESS))

    @Test
    fun `picture of the setup's bank details`() = drawSetup("setup-bank", filledSetupAt(SetupStep.BANK_ACCOUNT))

    @Test
    fun `picture of the new venue`() = drawForm("new-venue", TUTORIAL_FORM.afterDetailsOpened())

    @Test
    fun `picture of the gig`() = drawForm("gig", TUTORIAL_FORM)

    @Test
    fun `picture of the fee and the number`() = drawForm("fee", TUTORIAL_FORM.at(FormPart.INVOICE))

    @Test
    fun `picture of the start screen with the first invoice`() = draw("start") { StartScreenWithFirstInvoice() }

    @Test
    fun `picture of the choice how to send`() {
        composeRule.setContent {
            AbendkasseTheme {
                StartScreenWithFirstInvoice()
                SendSheet(
                    number = EVENING_GIG_INVOICE.number,
                    occasion = SendOccasion.SAVED,
                    recipient = CLIENT_EMAIL,
                    onEmail = {},
                    onShare = {},
                    onClose = {},
                )
            }
        }
        composeRule.waitForIdle()
        captureScreenRoboImage("$PICTURE_FOLDER/send.png")
    }

    @Test
    fun `picture of the correction's number`() =
        drawForm("correction", CORRECTION_FORM.at(FormPart.INVOICE), IssuedNumbers(setOf(FIRST_NUMBER)))

    @Composable
    private fun StartScreenWithFirstInvoice() = StartScreen(
        invoices = listOf(ListedInvoice(FIRST_NUMBER, INVOICE_DAY, EVENING_GIG.venueName, EVENING_GIG_INVOICE.amounts.netCents)),
        onNewInvoice = {},
        onOpenSettings = {},
    )

    private fun filledSetupAt(step: SetupStep) = SetupState(draft = PerformerDraft.of(INVENTED_PERFORMER), step = step)

    private fun drawSetup(name: String, state: SetupState) = draw(name) {
        SetupScreen(onDone = {}, initialState = state, onImport = {})
    }

    private fun drawForm(name: String, state: InvoiceFormState, issuedNumbers: IssuedNumbers = NOTHING_ISSUED) = draw(name) {
        InvoiceFormScreen(
            state = state,
            remembered = NOTHING_REMEMBERED,
            issuedNumbers = issuedNumbers,
            today = state.invoiceDate,
            onChange = {},
            onGenerate = {},
            onBack = {},
            onEditClient = {},
            onDelete = {},
        )
    }

    private fun draw(name: String, screen: @Composable () -> Unit) {
        composeRule.setContent { AbendkasseTheme { screen() } }
        composeRule.onRoot().captureRoboImage("$PICTURE_FOLDER/$name.png")
    }
}
