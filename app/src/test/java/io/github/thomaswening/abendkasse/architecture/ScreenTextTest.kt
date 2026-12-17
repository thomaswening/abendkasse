package io.github.thomaswening.abendkasse.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import org.junit.Test

/** A Compose text written into the code, `Text("…")` or `text = "…"`, instead of read from strings.xml. */
private val LITERAL_SCREEN_TEXT = Regex("""\bText\(\s*"|\btext\s*=\s*"""")

/**
 * Architecture test for the rule "the screens' texts are kept in one place", app/src/main/res/values/strings.xml
 * ([REQ-009](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-009)).
 */
class ScreenTextTest {

    @Test
    fun `no production file writes a screen text into the code`() {
        // Act and assert
        Konsist.scopeFromProduction()
            .files
            .assertFalse(additionalMessage = "Screen texts belong in strings.xml (REQ-009).") { file ->
                LITERAL_SCREEN_TEXT.containsMatchIn(file.text)
            }
    }
}
