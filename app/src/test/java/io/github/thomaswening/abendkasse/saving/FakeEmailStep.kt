package io.github.thomaswening.abendkasse.saving

/** [EmailStep] that opens nothing and remembers what it was asked to open. [hasEmailApp] false plays a phone without one. */
internal class FakeEmailStep(private val hasEmailApp: Boolean = true) : EmailStep {
    val opened = mutableListOf<InvoiceEmail>()

    override fun open(email: InvoiceEmail): Boolean {
        if (hasEmailApp) opened += email
        return hasEmailApp
    }
}
