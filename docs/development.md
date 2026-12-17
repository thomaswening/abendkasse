# abendkasse: Development
Draft | 17 December 2026

How to build and test abendkasse, and what each CI check wants when it fails.
How the app is built is decided in [ADR-0002](adr/0002-native-android-app-structure-and-build.md).

## Building and testing locally

You need Microsoft OpenJDK 21 and the Android SDK, as for Skip the Fluff.
The SDK's folder goes into `local.properties` (`sdk.dir=...`), which Android Studio writes and Git ignores.

| What | Command |
|---|---|
| Build the debug [APK](glossary.md#apk) and check its manifest | `./gradlew assembleDebug` |
| Unit tests and screenshots | `./gradlew testDebugUnitTest -PtestScope=unit` |
| Architecture tests | `./gradlew testDebugUnitTest -PtestScope=architecture` |
| Every test that runs without a phone | `./gradlew testDebugUnitTest` |
| Invoice PDF test on a connected phone or emulator | `./tools/run-invoice-pdf-test.sh` |
| Install the test build on a connected phone | `./gradlew installDebug` |

The screenshots land in `app/build/outputs/roborazzi/`, the PDF in `app/build/outputs/invoice-pdf/`.

The test build is called `io.github.thomaswening.abendkasse.debug`.
It is signed with the debug key committed in `app/debug.keystore`, so every build, from CI or a computer, installs over the previous one.
Its own ID lets it sit next to the signed release later.

## Build workflow

`.github/workflows/build.yml` runs on every pull request and on every push to `main`.
Its four jobs run side by side.
A red job blocks nothing by itself, but Thomas merges only a green pull request.

```mermaid
flowchart LR
  trigger["pull request<br/>or push to main"] --> apk["apk<br/>build + manifest check"]
  trigger --> unit["unit-tests<br/>tests + screenshots"]
  trigger --> arch["architecture-tests<br/>Konsist"]
  trigger --> pdf["invoice-pdf<br/>emulator"]
  apk --> a1(["debug-apk"])
  unit --> a2(["screenshots"])
  pdf --> a3(["invoice-pdf:<br/>PDF + picture"])
```

The rounded boxes are the files each job attaches to the run, under "Artifacts" on the run's summary page.

### Manifest check

**The [merged manifest](glossary.md#merged-manifest) of every APK asks for no internet permission** ([REQ-024](requirements.md#req-024)).

Without the permission, Android refuses every network connection of the app, even one a library makes by mistake.
The merged manifest is checked, not `app/src/main/AndroidManifest.xml`, because a library can add the permission to it.

The Gradle task `checkDebugManifestHasNoInternet` runs before any APK is packaged: in job `apk`, in job `invoice-pdf` and in `installDebug` on a computer.
It reads every `uses-permission` in the merged manifest and fails with:

```text
The merged manifest <path> asks for [android.permission.INTERNET]. abendkasse must not have
permission to use the network (REQ-024). Remove the permission, or the library that adds it.
```

| Case | Reported | Accepted |
|---|---|---|
| The app's own manifest asks for it | `<uses-permission android:name="android.permission.INTERNET" />` | no such line |
| A new library brings it in | the same line in the merged manifest | the library removed, or the permission removed with `tools:node="remove"` after asking Thomas |
| AndroidX's own signature permission | | `...DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`: only apps with abendkasse's own key may use it, and it has nothing to do with the network |

**When it fails:** the message names the permission.
If no change of yours added it, a library you added or updated did: look in `app/build/outputs/logs/manifest-merger-debug-report.txt` for the line that brought it in.

### Unit tests and screenshots

**Every unit test passes** (job `unit-tests`).
The tests run on the build machine with [Robolectric](glossary.md#robolectric), which simulates a Pixel 7 without a phone.
The screenshot tests draw each screen with [Roborazzi](glossary.md#roborazzi) and save it as a picture for the demo report.
They compare nothing, so a changed screen never fails them.

**When it fails:** download the `unit-test-reports` artifact and open `index.html`.
Each failed test is named as a sentence that says what should have happened.

### Architecture tests

**The production code follows the dependency rules** (job `architecture-tests`).
[Konsist](glossary.md#konsist) reads the Kotlin sources and checks each rule.

| Rule | Reported | Accepted |
|---|---|---|
| Nothing uses the network ([REQ-024](requirements.md#req-024)) | an import from `java.net`, `javax.net`, `android.webkit`, `okhttp3`, `retrofit2` or `io.ktor.client` | `android.net.Uri`, which names a file and opens no connection |
| Screen texts live in `strings.xml` ([REQ-009](requirements.md#req-009)) | `Text("Neue Rechnung")`, `text = "Neue Rechnung"` | `Text(stringResource(R.string.start_new_invoice))` |

**When it fails:** the message names the rule and the file.
Move the text into `app/src/main/res/values/strings.xml`, or remove the network import.

### Invoice PDF

**The invoice PDF test passes on an Android emulator, and the PDF it writes is attached to the run** (job `invoice-pdf`).

The PDF is drawn with Android's `PdfDocument`, which Robolectric cannot run.
So this test runs on an emulator, started by the job, or on a connected phone.
`tools/run-invoice-pdf-test.sh` installs the test build and its tests, runs them and pulls the PDF from the emulator.
The job then renders the PDF's first page as a picture with `pdftoppm`.
In slice 0.1 the PDF is a placeholder of invented text. Phase 1 replaces it with the real invoice.

**When it fails:**

- `The invoice PDF test failed. Its report is above.`: read the test's report in the job's log, just above the message.
- `adb: error: failed to stat remote object`: the test passed but wrote no PDF. Check the file name in the test and in the script.
- The emulator does not start: rerun the job. Emulators on GitHub's machines fail now and then.

### Download retry

**A job that fails only because a download failed runs Gradle once more, a minute later** (every job, through `tools/gradle-with-retry.sh`).

GitHub's machines share their network addresses.
When all of them together download too much, Maven Central answers "Too Many Requests" ([Sonatype's explanation](https://central.sonatype.org/faq/429-error/)).
The job then fails before any test runs.
This happened in two of the first ten runs.

The script runs the Gradle command it is given.
If it fails, the script looks for one of Gradle's download messages in the output: `Could not GET`, `Could not HEAD`, `Could not download`, `Too Many Requests`, `could not resolve plugin artifact`, `Read timed out` or `Connection reset`.
If one is there, it prints `A download failed. Running Gradle once more in 60 seconds.` as a warning on the run's summary page, waits and runs the command again.

| Case | Runs again | Fails at once |
|---|---|---|
| Maven Central answers 429 | `Could not GET '...'. Received status code 429` | |
| A plugin cannot be found | `could not resolve plugin artifact '...'` | |
| A test fails | | `StartScreenTest > the button says Neue Rechnung FAILED` |
| The manifest check fails | | `The merged manifest ... asks for [android.permission.INTERNET]` |

**When it fails anyway:** the second run failed too.
If its message is a download message again, rerun the job later from the run's page ("Re-run failed jobs").
