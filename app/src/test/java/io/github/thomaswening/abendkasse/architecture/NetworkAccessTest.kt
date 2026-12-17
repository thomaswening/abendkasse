package io.github.thomaswening.abendkasse.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import org.junit.Test

/** Packages and libraries through which code reaches the network. */
private val NETWORK_PACKAGES = listOf(
    "java.net.",
    "javax.net.",
    "android.webkit.",
    "okhttp3.",
    "retrofit2.",
    "io.ktor.client.",
)

/**
 * Architecture test for the rule "nothing uses the network"
 * ([REQ-024](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-024),
 * [ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 1).
 * The manifest check in app/build.gradle.kts makes sure Android would refuse anyway.
 */
class NetworkAccessTest {

    @Test
    fun `no production file imports a network package`() {
        // Act and assert
        Konsist.scopeFromProduction()
            .files
            .assertFalse(additionalMessage = "abendkasse must not use the network (REQ-024).") { file ->
                file.imports.any { import -> NETWORK_PACKAGES.any(import.name::startsWith) }
            }
    }
}
