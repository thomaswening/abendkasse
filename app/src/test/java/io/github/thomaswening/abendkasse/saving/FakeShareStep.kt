package io.github.thomaswening.abendkasse.saving

import java.io.File

/** [ShareStep] that opens nothing and remembers the PDFs it was asked to share, with their names. */
internal class FakeShareStep : ShareStep {
    val shared = mutableListOf<Pair<File, String>>()

    override fun open(pdf: File, name: String) {
        shared += pdf to name
    }
}
