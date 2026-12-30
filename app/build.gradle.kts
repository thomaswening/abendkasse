import com.android.build.api.artifact.SingleArtifact
import javax.xml.parsers.DocumentBuilderFactory

// The one Gradle module: the whole app ([ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 1).
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// The APK carries the app's name, abendkasse-debug.apk, not Gradle's module name app-debug.apk.
base {
    archivesName = "abendkasse"
}

// The number of the CI run that builds the test build (-PbuildNumber=123), or null on a computer
// (https://github.com/thomaswening/abendkasse/blob/main/docs/development.md#version-of-a-test-build).
val ciBuildNumber = providers.gradleProperty("buildNumber").orNull?.toInt()

android {
    namespace = "io.github.thomaswening.abendkasse"
    compileSdk = 36

    defaultConfig {
        // The app's identity together with the signing key. It never changes
        // ([ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 1).
        applicationId = "io.github.thomaswening.abendkasse"
        minSdk = 29 // Android 10 ([ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 9)
        targetSdk = 36
        // The version of the next release. The release tag must match it
        // (https://github.com/thomaswening/abendkasse/blob/main/docs/development.md#release-workflow).
        versionName = "0.1.0"
        versionCode = versionCodeOf(versionName!!)
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // One debug key for every computer and every CI run, committed in app/debug.keystore, so that a
        // test build from CI installs over the previous one. A debug key is not secret: the debug build
        // has its own application ID, so it can never update a release.
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            // Its own ID lets a test build sit next to an installed release instead of replacing it.
            applicationIdSuffix = ".debug"
            versionNameSuffix = if (ciBuildNumber == null) "-debug" else "-debug.$ciBuildNumber"
        }
    }

    // The release build has no signing config on purpose: Gradle and its plugins never see the signing key
    // ([ADR-0003](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0003-signed-releases-from-a-tag.md), point 2).

    buildFeatures {
        compose = true
    }

    installation {
        // A build from a computer has versionCode 1, below every CI build. Without -d ("allow downgrade"),
        // installDebug could not install it over a CI build.
        installOptions += "-d"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Invented test data that the unit tests and the emulator tests share, such as the invented invoice.
    sourceSets {
        getByName("test").java.srcDir("src/sharedTest/java")
        getByName("androidTest").java.srcDir("src/sharedTest/java")
        // The committed tables of every database version, from which the tests create an older database. They go
        // into the test build's assets because Robolectric reads only the app's assets, not the tests' own.
        getByName("debug").assets.srcDir("$projectDir/schemas")
    }

    testOptions {
        // Robolectric renders the screens with the app's real resources (Roborazzi screenshots).
        unitTests.isIncludeAndroidResources = true
    }
}

// Each version of the database's tables is written to app/schemas and committed, so that a test can open an
// older database and check that it still works ([ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), Consequences).
room {
    schemaDirectory("$projectDir/schemas")
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    // The profile and the switches ([ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 3).
    implementation(libs.androidx.datastore.preferences)
    // Invoices, issued numbers, venues and clients ([ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 3).
    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)
    // The export file, one JSON file of the stored data ([ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 4).
    implementation(libs.kotlinx.serialization.json)

    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.junit)
    testImplementation(libs.konsist)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}

/** The package of the Konsist architecture tests, which CI runs as a job of their own. */
val architectureTestPackage = "io.github.thomaswening.abendkasse.architecture"

// -PtestScope=unit runs every test except the architecture tests, -PtestScope=architecture only those.
// Without the property, every test runs.
val testScope = providers.gradleProperty("testScope").orNull
tasks.withType<Test>().configureEach {
    when (testScope) {
        "unit" -> filter.excludeTestsMatching("$architectureTestPackage.*")
        "architecture" -> filter.includeTestsMatching("$architectureTestPackage.*")
        null -> Unit
        else -> throw GradleException("testScope must be 'unit' or 'architecture', not '$testScope'")
    }
}

/** The versionCode of a test build from a computer, below that of every build from CI. */
val computerBuildVersionCode = 1

// Android refuses to install a test build over one with a higher versionCode, so an older CI build cannot
// replace a newer one, whose database it might not be able to open. A test build never takes the release's
// versionCode, which would be above the CI run numbers.
androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        variant.outputs.forEach { output -> output.versionCode.set(ciBuildNumber ?: computerBuildVersionCode) }
    }
}

// Every APK's merged manifest is checked for the internet permission before the APK is built
// ([REQ-024](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-024), [ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 8).
// The merged manifest includes what the libraries add, so a new library cannot bring the permission in unnoticed.
androidComponents {
    onVariants { variant ->
        val variantName = variant.name.replaceFirstChar(Char::uppercase)
        val manifestCheck = tasks.register<CheckNoInternetPermission>("check${variantName}ManifestHasNoInternet") {
            mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            report.set(layout.buildDirectory.file("reports/manifest-check/${variant.name}.txt"))
        }
        // On the packaging task, not on assemble: installDebug packages an APK without running assemble.
        tasks.matching { task -> task.name == "package$variantName" }.configureEach { dependsOn(manifestCheck) }
        tasks.named("check") { dependsOn(manifestCheck) }
    }
}

/** Fails if the merged manifest asks for a permission that lets the app use the network. */
abstract class CheckNoInternetPermission : DefaultTask() {
    @get:InputFile
    abstract val mergedManifest: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val manifestFile = mergedManifest.get().asFile
        val networkPermissions = requestedPermissions(manifestFile).filter { it in NETWORK_PERMISSIONS }
        if (networkPermissions.isNotEmpty()) {
            throw GradleException(
                "The merged manifest $manifestFile asks for $networkPermissions. abendkasse must not have " +
                    "permission to use the network (REQ-024). Remove the permission, or the library that adds it.",
            )
        }
        report.get().asFile.writeText("No network permission in $manifestFile\n")
    }

    private fun requestedPermissions(manifestFile: File): List<String> {
        val document = DocumentBuilderFactory.newInstance()
            .apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(manifestFile)
        val permissionTags = listOf("uses-permission", "uses-permission-sdk-23")
        return permissionTags.flatMap { tag ->
            val elements = document.getElementsByTagName(tag)
            (0 until elements.length).map { index ->
                elements.item(index).attributes.getNamedItemNS(ANDROID_NAMESPACE, "name").nodeValue
            }
        }
    }

    private companion object {
        const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
        val NETWORK_PERMISSIONS = setOf("android.permission.INTERNET")
    }
}

/**
 * Android's versionCode for a release's versionName: major × 1,000,000 + minor × 1,000 + patch, such as
 * 0.2.1 → 2,001. It rises with every release, so every release installs over the one before
 * ([REQ-028](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-028)).
 */
fun versionCodeOf(versionName: String): Int {
    val parts = versionName.split(".").map(String::toInt)
    require(parts.size == 3) { "versionName '$versionName' is not major.minor.patch" }
    val (major, minor, patch) = parts
    require(minor < 1_000 && patch < 1_000) { "minor and patch must stay below 1,000: $versionName" }
    return major * 1_000_000 + minor * 1_000 + patch
}
