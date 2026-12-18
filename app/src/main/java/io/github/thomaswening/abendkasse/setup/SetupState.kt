package io.github.thomaswening.abendkasse.setup

import io.github.thomaswening.abendkasse.invoice.Performer
import io.github.thomaswening.abendkasse.invoice.AccountHolderLabel
import io.github.thomaswening.abendkasse.invoice.TaxIdentifierKind

/**
 * Where the performer is in the setup of the profile
 * ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)): the [draft]
 * so far, the [step] shown, and the [problems] shown below their fields since the last tap on "Weiter".
 */
internal data class SetupState(
    val draft: PerformerDraft = PerformerDraft(),
    val step: SetupStep = SetupStep.entries.first(),
    val problems: Map<PerformerField, FieldProblem> = emptyMap(),
) {
    /** Whether [step] is the first one, which has no way back. */
    val isFirstStep: Boolean
        get() = step == SetupStep.entries.first()

    /** Whether [step] is the last one, whose button finishes the setup. */
    val isLastStep: Boolean
        get() = step == SetupStep.entries.last()

    /** After the performer typed [text] into [field]. Its problem disappears as soon as it is fixed. */
    fun afterEdited(field: PerformerField, text: String): SetupState = copy(draft = draft.with(field, text)).withProblemsRechecked()

    /** After the performer chose which kind of tax number they enter. */
    fun afterTaxIdentifierKindChosen(kind: TaxIdentifierKind): SetupState =
        copy(draft = draft.copy(taxIdentifierKind = kind)).withProblemsRechecked()

    /** After the performer chose the label the invoice puts before the account holder. */
    fun afterAccountHolderLabelChosen(label: AccountHolderLabel): SetupState =
        copy(draft = draft.copy(accountHolderLabel = label))

    /**
     * After a tap on "Weiter", or on "Fertig" on the last step: the next step, or the finished [Performer], if
     * the fields of this step are complete. Otherwise this step again, with its problems shown.
     */
    fun afterNext(): SetupProgress {
        val stepProblems = draft.problemsOn(step)
        return when {
            stepProblems.isNotEmpty() -> SetupProgress.Editing(copy(problems = stepProblems))
            isLastStep -> SetupProgress.Done(draft.toPerformer())
            else -> SetupProgress.Editing(stepped(offset = 1))
        }
    }

    /** After a tap on "Zurück": the step before, without the problems of this one. */
    fun afterBack(): SetupState = if (isFirstStep) this else stepped(offset = -1)

    private fun stepped(offset: Int): SetupState {
        val nextStep = SetupStep.entries[step.ordinal + offset]
        return SetupState(draft = draft.preparedFor(nextStep), step = nextStep)
    }

    /** Keeps only the problems still there, so a fixed field loses its message while the others keep theirs. */
    private fun withProblemsRechecked(): SetupState {
        val currentProblems = draft.problemsOn(step)
        return copy(problems = problems.filterKeys { field -> field in currentProblems }.mapValues { (field, _) -> currentProblems.getValue(field) })
    }

    companion object {
        /** The setup for editing a stored profile: [performer]'s details, from the first step. */
        fun editing(performer: Performer): SetupState = SetupState(draft = PerformerDraft.of(performer))
    }
}

/** What a tap on "Weiter" or "Fertig" leads to. */
internal sealed interface SetupProgress {
    /** The setup goes on, in [state]. */
    data class Editing(val state: SetupState) : SetupProgress

    /** The setup is finished with [performer]. */
    data class Done(val performer: Performer) : SetupProgress
}
