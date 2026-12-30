package io.github.thomaswening.abendkasse.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import org.junit.Test

/** Compose's own rule, whose default lets the app's coroutines continue on a background thread. */
private const val COMPOSE_RULE_IMPORT = "androidx.compose.ui.test.junit4.createComposeRule"

/** The one file that may use it. */
private const val APP_COMPOSE_RULE_FILE = "AppComposeRule"

/** Architecture test for the rule "every screen test uses createAppComposeRule()", which says why. */
class ComposeRuleTest {

    @Test
    fun `no test uses Compose's own rule directly`() {
        // Act and assert
        Konsist.scopeFromTest()
            .files
            .filterNot { file -> file.name == APP_COMPOSE_RULE_FILE }
            .assertFalse(additionalMessage = "Use createAppComposeRule() instead of createComposeRule().") { file ->
                file.hasImport { import -> import.name == COMPOSE_RULE_IMPORT }
            }
    }
}
