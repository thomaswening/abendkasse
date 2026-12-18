package io.github.thomaswening.abendkasse.profile

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.thomaswening.abendkasse.invoice.AccountHolderLabel
import io.github.thomaswening.abendkasse.invoice.BankAccount
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import io.github.thomaswening.abendkasse.invoice.Performer
import io.github.thomaswening.abendkasse.invoice.PostalAddress
import io.github.thomaswening.abendkasse.invoice.TaxIdentifier
import io.github.thomaswening.abendkasse.invoice.TaxIdentifierKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The file name of the profile's store in the app's own folder. Android's automatic backup will include it
 * ([REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025)).
 */
private const val PROFILE_STORE_NAME = "profile"

/** The one store of the profile on the phone. */
internal val Context.profileDataStore: DataStore<Preferences> by preferencesDataStore(name = PROFILE_STORE_NAME)

/** How the file-name scheme is stored. The names never change, because stored profiles use them. */
private enum class StoredFileNameScheme { NUMBER_AND_VENUE, STAGE_NAME_NUMBER_AND_VENUE, OWN }

/** The keys of the stored profile. Their names never change, because stored profiles use them. */
private object Keys {
    val NAME = stringPreferencesKey("performer.name")
    val STAGE_NAME = stringPreferencesKey("performer.stageName")
    val STREET = stringPreferencesKey("performer.street")
    val POSTAL_CODE = stringPreferencesKey("performer.postalCode")
    val CITY = stringPreferencesKey("performer.city")
    val EMAIL = stringPreferencesKey("performer.email")
    val PHONE = stringPreferencesKey("performer.phone")
    val TAX_KIND = stringPreferencesKey("performer.taxIdentifier.kind")
    val TAX_VALUE = stringPreferencesKey("performer.taxIdentifier.value")
    val ACCOUNT_HOLDER = stringPreferencesKey("performer.bank.holder")
    val IBAN = stringPreferencesKey("performer.bank.iban")
    val BIC = stringPreferencesKey("performer.bank.bic")
    val BANK_NAME = stringPreferencesKey("performer.bank.name")
    val HOLDER_LABEL = stringPreferencesKey("performer.bank.holderLabel")
    val ITEM_LINE_TEMPLATE = stringPreferencesKey("itemLineTemplate")
    val EMAIL_SUBJECT = stringPreferencesKey("email.subject")
    val EMAIL_BODY = stringPreferencesKey("email.body")
    val FILE_NAME_SCHEME = stringPreferencesKey("fileName.scheme")
    val FILE_NAME_PATTERN = stringPreferencesKey("fileName.pattern")
    val IS_PREVIEW_ON = booleanPreferencesKey("switch.preview")
    val PREFILLS_FEE = booleanPreferencesKey("switch.prefill.fee")
    val PREFILLS_TIMES = booleanPreferencesKey("switch.prefill.times")
    val PREFILLS_EVENT_NAME = booleanPreferencesKey("switch.prefill.eventName")
}

/**
 * The [Profile], kept in [DataStore](https://github.com/thomaswening/abendkasse/blob/main/docs/glossary.md#datastore)
 * ([ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 3).
 */
internal class ProfileStore(private val dataStore: DataStore<Preferences>) {

    /** The stored profile, and every later version of it; `null` until the setup on first start has saved one. */
    val profile: Flow<Profile?> = dataStore.data.map { preferences -> preferences.toProfile() }

    /** Stores [profile] in place of the one stored before. */
    suspend fun save(profile: Profile) {
        dataStore.edit { preferences -> preferences.store(profile) }
    }
}

private fun MutablePreferences.store(profile: Profile) {
    storePerformer(profile.performer)
    this[Keys.ITEM_LINE_TEMPLATE] = profile.itemLineTemplate.text
    this[Keys.EMAIL_SUBJECT] = profile.emailTemplates.subject
    this[Keys.EMAIL_BODY] = profile.emailTemplates.body
    storeFileNameScheme(profile.fileNameScheme)
    this[Keys.IS_PREVIEW_ON] = profile.switches.isPreviewOn
    this[Keys.PREFILLS_FEE] = profile.switches.prefillsFee
    this[Keys.PREFILLS_TIMES] = profile.switches.prefillsTimes
    this[Keys.PREFILLS_EVENT_NAME] = profile.switches.prefillsEventName
}

private fun MutablePreferences.storePerformer(performer: Performer) {
    this[Keys.NAME] = performer.name
    this[Keys.STAGE_NAME] = performer.stageName
    this[Keys.STREET] = performer.address.street
    this[Keys.POSTAL_CODE] = performer.address.postalCode
    this[Keys.CITY] = performer.address.city
    this[Keys.EMAIL] = performer.email
    this[Keys.PHONE] = performer.phone
    this[Keys.TAX_KIND] = performer.taxIdentifier.kind.name
    this[Keys.TAX_VALUE] = performer.taxIdentifier.value
    this[Keys.ACCOUNT_HOLDER] = performer.bankAccount.holder
    this[Keys.IBAN] = performer.bankAccount.iban
    this[Keys.BIC] = performer.bankAccount.bic
    this[Keys.BANK_NAME] = performer.bankAccount.bankName
    this[Keys.HOLDER_LABEL] = performer.bankAccount.holderLabel.name
}

private fun MutablePreferences.storeFileNameScheme(scheme: FileNameScheme) {
    val (storedScheme, pattern) = when (scheme) {
        FileNameScheme.NumberAndVenue -> StoredFileNameScheme.NUMBER_AND_VENUE to ""
        FileNameScheme.StageNameNumberAndVenue -> StoredFileNameScheme.STAGE_NAME_NUMBER_AND_VENUE to ""
        is FileNameScheme.Own -> StoredFileNameScheme.OWN to scheme.pattern
    }
    this[Keys.FILE_NAME_SCHEME] = storedScheme.name
    this[Keys.FILE_NAME_PATTERN] = pattern
}

/** The stored profile, or `null` if none was saved: the setup always saves the performer's name. */
private fun Preferences.toProfile(): Profile? {
    if (this[Keys.NAME] == null) return null
    return Profile(
        performer = toPerformer(),
        itemLineTemplate = ItemLineTemplate(text(Keys.ITEM_LINE_TEMPLATE)),
        emailTemplates = EmailTemplates(subject = text(Keys.EMAIL_SUBJECT), body = text(Keys.EMAIL_BODY)),
        fileNameScheme = toFileNameScheme(),
        switches = ProfileSwitches(
            isPreviewOn = flag(Keys.IS_PREVIEW_ON),
            prefillsFee = flag(Keys.PREFILLS_FEE),
            prefillsTimes = flag(Keys.PREFILLS_TIMES),
            prefillsEventName = flag(Keys.PREFILLS_EVENT_NAME),
        ),
    )
}

private fun Preferences.toPerformer(): Performer = Performer(
    name = text(Keys.NAME),
    stageName = text(Keys.STAGE_NAME),
    address = PostalAddress(street = text(Keys.STREET), postalCode = text(Keys.POSTAL_CODE), city = text(Keys.CITY)),
    email = text(Keys.EMAIL),
    phone = text(Keys.PHONE),
    taxIdentifier = TaxIdentifier(TaxIdentifierKind.valueOf(text(Keys.TAX_KIND)), text(Keys.TAX_VALUE)),
    bankAccount = BankAccount(
        holder = text(Keys.ACCOUNT_HOLDER),
        iban = text(Keys.IBAN),
        bic = text(Keys.BIC),
        bankName = text(Keys.BANK_NAME),
        // Profiles saved by the first test builds of slice 2.1 have no label yet. They get the neutral one.
        holderLabel = this[Keys.HOLDER_LABEL]?.let(AccountHolderLabel::valueOf) ?: AccountHolderLabel.NEUTRAL,
    ),
)

private fun Preferences.toFileNameScheme(): FileNameScheme = when (StoredFileNameScheme.valueOf(text(Keys.FILE_NAME_SCHEME))) {
    StoredFileNameScheme.NUMBER_AND_VENUE -> FileNameScheme.NumberAndVenue
    StoredFileNameScheme.STAGE_NAME_NUMBER_AND_VENUE -> FileNameScheme.StageNameNumberAndVenue
    StoredFileNameScheme.OWN -> FileNameScheme.Own(text(Keys.FILE_NAME_PATTERN))
}

/** A stored text. Every key is written whenever a profile is saved, so a missing one is a broken store. */
private fun Preferences.text(key: Preferences.Key<String>): String =
    checkNotNull(this[key]) { "The stored profile has no ${key.name}." }

private fun Preferences.flag(key: Preferences.Key<Boolean>): Boolean =
    checkNotNull(this[key]) { "The stored profile has no ${key.name}." }
