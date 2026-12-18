package io.github.thomaswening.abendkasse.setup

import io.github.thomaswening.abendkasse.invoice.AccountHolderLabel
import io.github.thomaswening.abendkasse.invoice.INVENTED_PERFORMER
import io.github.thomaswening.abendkasse.invoice.TaxIdentifierKind
import org.junit.Assert.assertEquals
import org.junit.Test

/** Every detail of the invented performer, as if typed into the setup. */
private val COMPLETE_DRAFT = PerformerDraft.of(INVENTED_PERFORMER)

/** The invented performer's details without a tax number. */
private val DRAFT_WITHOUT_TAX_NUMBER = COMPLETE_DRAFT.with(PerformerField.TAX_NUMBER, "")

/** The invented performer's name and address only, as after the first step. */
private val NAME_AND_ADDRESS_DRAFT = PerformerDraft()
    .with(PerformerField.NAME, "Max Mustermann")
    .with(PerformerField.STREET, "Musterstraße 12")
    .with(PerformerField.POSTAL_CODE, "20095")
    .with(PerformerField.CITY, "Hamburg")

/** Tests of [SetupState]: the setup on first start, step by step ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)). */
class SetupStateTest {

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046), [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (a) */
    @Test
    fun `an empty first step names every missing detail of name and address`() {
        // Act
        val progress = SetupState().afterNext()

        // Assert
        assertEquals(missing(PerformerField.NAME, PerformerField.STREET, PerformerField.POSTAL_CODE, PerformerField.CITY), problemsOf(progress))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a complete first step leads to the contact step`() {
        // Act
        val progress = SetupState(draft = NAME_AND_ADDRESS_DRAFT).afterNext()

        // Assert
        assertEquals(SetupStep.CONTACT, stepOf(progress))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `the contact step may stay empty`() {
        // Act
        val progress = SetupState(draft = NAME_AND_ADDRESS_DRAFT, step = SetupStep.CONTACT).afterNext()

        // Assert
        assertEquals(SetupStep.TAX_NUMBER, stepOf(progress))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046), [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (i) */
    @Test
    fun `the setup does not go on without a tax number and says so`() {
        // Act
        val progress = SetupState(draft = DRAFT_WITHOUT_TAX_NUMBER, step = SetupStep.TAX_NUMBER).afterNext()

        // Assert
        assertEquals(missing(PerformerField.TAX_NUMBER), problemsOf(progress))
    }

    /** [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (i) */
    @Test
    fun `a VAT ID is accepted in place of a tax number`() {
        // Arrange
        val state = SetupState(draft = DRAFT_WITHOUT_TAX_NUMBER, step = SetupStep.TAX_NUMBER)
            .afterTaxIdentifierKindChosen(TaxIdentifierKind.VAT_ID)
            .afterEdited(PerformerField.TAX_NUMBER, "DE123456788")

        // Act
        val progress = state.afterNext()

        // Assert
        assertEquals(SetupStep.BANK_ACCOUNT, stepOf(progress))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a postal code of four digits is refused as malformed`() {
        // Arrange
        val state = SetupState(draft = COMPLETE_DRAFT, step = SetupStep.NAME_AND_ADDRESS).afterEdited(PerformerField.POSTAL_CODE, "2009")

        // Act
        val progress = state.afterNext()

        // Assert
        assertEquals(mapOf(PerformerField.POSTAL_CODE to FieldProblem.MALFORMED), problemsOf(progress))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a tax number with a digit too few is refused as malformed`() {
        // Arrange
        val state = SetupState(draft = COMPLETE_DRAFT, step = SetupStep.TAX_NUMBER).afterEdited(PerformerField.TAX_NUMBER, "12/345/6789")

        // Act
        val progress = state.afterNext()

        // Assert
        assertEquals(mapOf(PerformerField.TAX_NUMBER to FieldProblem.MALFORMED), problemsOf(progress))
    }

    /** [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018) */
    @Test
    fun `the chosen account holder label goes into the performer`() {
        // Arrange
        val state = SetupState(draft = COMPLETE_DRAFT, step = SetupStep.BANK_ACCOUNT).afterAccountHolderLabelChosen(AccountHolderLabel.FEMININE)

        // Act
        val progress = state.afterNext()

        // Assert
        assertEquals(AccountHolderLabel.FEMININE, (progress as SetupProgress.Done).performer.bankAccount.holderLabel)
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `the bank step proposes the performer's name as the account holder`() {
        // Act
        val progress = SetupState(draft = NAME_AND_ADDRESS_DRAFT.with(PerformerField.TAX_NUMBER, "12/345/67890"), step = SetupStep.TAX_NUMBER).afterNext()

        // Assert
        assertEquals("Max Mustermann", (progress as SetupProgress.Editing).state.draft.textOf(PerformerField.ACCOUNT_HOLDER))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `an IBAN with a typo is refused`() {
        // Arrange
        val state = SetupState(draft = COMPLETE_DRAFT, step = SetupStep.BANK_ACCOUNT).afterEdited(PerformerField.IBAN, "DE89 3704 0044 0532 0130 01")

        // Act
        val progress = state.afterNext()

        // Assert
        assertEquals(mapOf(PerformerField.IBAN to FieldProblem.INVALID_IBAN), problemsOf(progress))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046), [REQ-010](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-010) */
    @Test
    fun `the last step finishes the setup with the performer`() {
        // Act
        val progress = SetupState(draft = COMPLETE_DRAFT, step = SetupStep.BANK_ACCOUNT).afterNext()

        // Assert
        assertEquals(SetupProgress.Done(INVENTED_PERFORMER), progress)
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a fixed field loses its message at once`() {
        // Arrange
        val refused = (SetupState(draft = DRAFT_WITHOUT_TAX_NUMBER, step = SetupStep.TAX_NUMBER).afterNext() as SetupProgress.Editing).state

        // Act
        val fixed = refused.afterEdited(PerformerField.TAX_NUMBER, "12/345/67890")

        // Assert
        assertEquals(emptyMap<PerformerField, FieldProblem>(), fixed.problems)
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `going back keeps what was typed`() {
        // Act
        val state = SetupState(draft = COMPLETE_DRAFT, step = SetupStep.CONTACT).afterBack()

        // Assert
        assertEquals(SetupState(draft = COMPLETE_DRAFT, step = SetupStep.NAME_AND_ADDRESS), state)
    }

    /** [REQ-010](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-010) */
    @Test
    fun `editing a stored profile starts from its details`() {
        // Act
        val progress = SetupState.editing(INVENTED_PERFORMER).copy(step = SetupStep.BANK_ACCOUNT).afterNext()

        // Assert
        assertEquals(SetupProgress.Done(INVENTED_PERFORMER), progress)
    }

    private fun missing(vararg fields: PerformerField): Map<PerformerField, FieldProblem> =
        fields.associateWith { FieldProblem.MISSING }

    private fun problemsOf(progress: SetupProgress): Map<PerformerField, FieldProblem> =
        (progress as SetupProgress.Editing).state.problems

    private fun stepOf(progress: SetupProgress): SetupStep = (progress as SetupProgress.Editing).state.step
}
