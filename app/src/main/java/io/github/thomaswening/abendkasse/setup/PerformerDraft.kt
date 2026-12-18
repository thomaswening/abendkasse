package io.github.thomaswening.abendkasse.setup

import io.github.thomaswening.abendkasse.invoice.AccountHolderLabel
import io.github.thomaswening.abendkasse.invoice.BankAccount
import io.github.thomaswening.abendkasse.invoice.Performer
import io.github.thomaswening.abendkasse.invoice.PostalAddress
import io.github.thomaswening.abendkasse.invoice.TaxIdentifier
import io.github.thomaswening.abendkasse.invoice.TaxIdentifierKind
import io.github.thomaswening.abendkasse.profile.formatIban
import io.github.thomaswening.abendkasse.profile.isValidIban
import io.github.thomaswening.abendkasse.profile.isValidPostalCode
import io.github.thomaswening.abendkasse.profile.isValidTaxIdentifier
import io.github.thomaswening.abendkasse.profile.normalisedTaxIdentifier

/** The steps of the setup on first start, in order, each one screen. Decided by Thomas, 18 December 2026. */
internal enum class SetupStep {
    NAME_AND_ADDRESS,
    CONTACT,
    TAX_NUMBER,
    BANK_ACCOUNT,
}

/** A text field of the setup, on its [step]. A [isRequired] field cannot be left empty. */
internal enum class PerformerField(val step: SetupStep, val isRequired: Boolean) {
    NAME(SetupStep.NAME_AND_ADDRESS, isRequired = true),
    STAGE_NAME(SetupStep.NAME_AND_ADDRESS, isRequired = false),
    STREET(SetupStep.NAME_AND_ADDRESS, isRequired = true),
    POSTAL_CODE(SetupStep.NAME_AND_ADDRESS, isRequired = true),
    CITY(SetupStep.NAME_AND_ADDRESS, isRequired = true),
    EMAIL(SetupStep.CONTACT, isRequired = false),
    PHONE(SetupStep.CONTACT, isRequired = false),
    TAX_NUMBER(SetupStep.TAX_NUMBER, isRequired = true),
    ACCOUNT_HOLDER(SetupStep.BANK_ACCOUNT, isRequired = true),
    IBAN(SetupStep.BANK_ACCOUNT, isRequired = true),
    BIC(SetupStep.BANK_ACCOUNT, isRequired = false),
    BANK_NAME(SetupStep.BANK_ACCOUNT, isRequired = false),
}

/** Why the setup refuses a field. */
internal enum class FieldProblem {
    MISSING,

    /** An IBAN whose check digits do not fit, such as one with a typo. */
    INVALID_IBAN,

    /** A postal code or tax number without the form of its kind, such as a digit too few. */
    MALFORMED,
}

/**
 * The performer's details as typed so far, possibly incomplete. Name, address and one of the three tax numbers
 * are required ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046),
 * [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (a) and (i)),
 * and so are the account holder and the IBAN, because the invoice asks the client to pay into that account.
 */
internal data class PerformerDraft(
    val texts: Map<PerformerField, String> = emptyMap(),
    val taxIdentifierKind: TaxIdentifierKind = TaxIdentifierKind.TAX_NUMBER,
    val accountHolderLabel: AccountHolderLabel = AccountHolderLabel.NEUTRAL,
) {
    /** The text typed into [field] so far. */
    fun textOf(field: PerformerField): String = texts[field].orEmpty()

    /** This draft with [text] in [field]. */
    fun with(field: PerformerField, text: String): PerformerDraft = copy(texts = texts + (field to text))

    /** What is wrong with the fields of [step], by field; empty if the step is complete. */
    fun problemsOn(step: SetupStep): Map<PerformerField, FieldProblem> =
        PerformerField.entries.filter { field -> field.step == step }.mapNotNull { field ->
            problemWith(field)?.let { problem -> field to problem }
        }.toMap()

    /**
     * This draft on entering [step]: the bank step proposes the performer's name as the account holder, because
     * it usually is.
     */
    fun preparedFor(step: SetupStep): PerformerDraft =
        if (step == SetupStep.BANK_ACCOUNT && textOf(PerformerField.ACCOUNT_HOLDER).isBlank()) {
            with(PerformerField.ACCOUNT_HOLDER, textOf(PerformerField.NAME))
        } else {
            this
        }

    /** The performer of this draft. Throws [IllegalStateException] if a step still has a problem. */
    fun toPerformer(): Performer {
        val problems = SetupStep.entries.flatMap { step -> problemsOn(step).keys }
        check(problems.isEmpty()) { "The performer is incomplete: $problems." }
        return Performer(
            name = trimmed(PerformerField.NAME),
            stageName = trimmed(PerformerField.STAGE_NAME),
            address = PostalAddress(
                street = trimmed(PerformerField.STREET),
                postalCode = trimmed(PerformerField.POSTAL_CODE),
                city = trimmed(PerformerField.CITY),
            ),
            email = trimmed(PerformerField.EMAIL),
            phone = trimmed(PerformerField.PHONE),
            taxIdentifier = TaxIdentifier(
                taxIdentifierKind,
                normalisedTaxIdentifier(taxIdentifierKind, textOf(PerformerField.TAX_NUMBER)),
            ),
            bankAccount = BankAccount(
                holder = trimmed(PerformerField.ACCOUNT_HOLDER),
                iban = formatIban(textOf(PerformerField.IBAN)),
                bic = trimmed(PerformerField.BIC),
                bankName = trimmed(PerformerField.BANK_NAME),
                holderLabel = accountHolderLabel,
            ),
        )
    }

    private fun problemWith(field: PerformerField): FieldProblem? {
        val text = textOf(field)
        return when {
            field.isRequired && text.isBlank() -> FieldProblem.MISSING
            field == PerformerField.IBAN && !isValidIban(text) -> FieldProblem.INVALID_IBAN
            field == PerformerField.POSTAL_CODE && !isValidPostalCode(text) -> FieldProblem.MALFORMED
            field == PerformerField.TAX_NUMBER && !isValidTaxIdentifier(taxIdentifierKind, text) -> FieldProblem.MALFORMED
            else -> null
        }
    }

    private fun trimmed(field: PerformerField): String = textOf(field).trim()

    companion object {
        /** The draft that shows [performer]'s stored details, for editing the profile. */
        fun of(performer: Performer): PerformerDraft = PerformerDraft(
            texts = mapOf(
                PerformerField.NAME to performer.name,
                PerformerField.STAGE_NAME to performer.stageName,
                PerformerField.STREET to performer.address.street,
                PerformerField.POSTAL_CODE to performer.address.postalCode,
                PerformerField.CITY to performer.address.city,
                PerformerField.EMAIL to performer.email,
                PerformerField.PHONE to performer.phone,
                PerformerField.TAX_NUMBER to performer.taxIdentifier.value,
                PerformerField.ACCOUNT_HOLDER to performer.bankAccount.holder,
                PerformerField.IBAN to performer.bankAccount.iban,
                PerformerField.BIC to performer.bankAccount.bic,
                PerformerField.BANK_NAME to performer.bankAccount.bankName,
            ),
            taxIdentifierKind = performer.taxIdentifier.kind,
            accountHolderLabel = performer.bankAccount.holderLabel,
        )
    }
}
