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
| Build the release APK, without a signature | `./gradlew assembleRelease` |
| Unit tests and screenshots | `./gradlew testDebugUnitTest -PtestScope=unit` |
| Architecture tests | `./gradlew testDebugUnitTest -PtestScope=architecture` |
| Every test that runs without a phone | `./gradlew testDebugUnitTest` |
| Invoice PDF test on a connected phone or emulator | `./tools/run-invoice-pdf-test.sh` |
| Install the test build on a connected phone | `./gradlew installDebug` |
| Tests of the build workflow's scripts | `python -m unittest discover -s tools -p "test_*.py"` |
| Renew the pictures of the user documentation from CI | `./tools/renew-guide-pictures.sh` |
| Docs check, with the code globs of `docs-check.yml` | `python tools/check_docs.py . --base origin/main` |

The screenshots land in `app/build/outputs/roborazzi/`, the PDFs in `app/build/outputs/invoice-pdf/`.

The test build is called `io.github.thomaswening.abendkasse.debug`.
It is signed with the debug key committed in `app/debug.keystore`, so every build, from CI or a computer, installs over the previous one.
Its own ID lets it sit next to the signed [release](#release-workflow), with data of its own.
On the home screen it is told apart by its name, "abendkasse debug", and an orange icon.
The release is called "abendkasse" and has the dark blue one.
A phone that tints its app icons to match the wallpaper shows both in the same colour. There, only the name differs.

### Version of a test build

**Every build from CI has a higher version than the one before, and Android refuses to go back** (decided by Thomas, 22 December 2026).

| Built by | Version shown | `versionCode`, by which Android compares |
|---|---|---|
| CI run 123 of the [build workflow](#build-workflow) | `0.1.0-debug.123` | 123 |
| a computer | `0.1.0-debug` | 1 |
| the [release workflow](#release-workflow) | `0.1.0` | 1000, calculated from the version |

| On the phone now | Installing CI run 122 | Installing CI run 123 | Installing a computer's build |
|---|---|---|---|
| **CI run 123** | refused: `INSTALL_FAILED_VERSION_DOWNGRADE` | installs | installs only with `./gradlew installDebug`, which allows it |
| **a computer's build** | installs | installs | installs |

CI passes its run number to Gradle as `-PbuildNumber=123`.
A rerun keeps the run's number, so it is not a new version.
To go back to an older CI build, uninstall the test build first, which deletes its data.

## Build workflow

`.github/workflows/build.yml` runs on every pull request and on every push to `main`.
Its jobs run side by side, except that `invoice-pdf` waits for a short job that decides [whether it is needed](#when-the-invoice-pdf-test-runs).
A red job blocks nothing by itself, but Thomas merges only a green pull request.
A new push to a pull request cancels the run still going for its older commit.
Runs on `main` are never cancelled.

```mermaid
flowchart LR
  trigger["pull request<br/>or push to main"] --> apk["apk<br/>build + manifest check"]
  trigger --> releasebuild["release-build<br/>build + manifest check"]
  trigger --> unit["unit-tests<br/>tests + screenshots"]
  trigger --> arch["architecture-tests<br/>Konsist"]
  trigger --> needed{"invoice-pdf-needed:<br/>push to main, or a file<br/>the PDF depends on?"}
  needed -- "yes" --> pdf["invoice-pdf<br/>emulator"]
  needed -- "no" --> skipped["invoice-pdf skipped"]
  apk --> a1(["abendkasse-debug.apk"])
  apk -->|"pull requests"| link["Test build section<br/>in the description"]
  apk --> release["test-build-release<br/>APK for Obtainium"]
  unit --> a2(["screenshots,<br/>export-sample"])
  pdf --> a3(["invoice-pdf:<br/>PDFs, pictures, font lists"])
```

The rounded boxes are the files each job attaches to the run, under "Artifacts" on the run's summary page.
The APK is attached as the file itself, not a zip, and kept for 90 days.
On a pull request, job `apk` also writes the [test-build link](#test-build-link) into the description.
Job `release-build` builds the release APK without a signature and keeps nothing.
It shows a broken release build on the pull request, not only when a release is due.
After job `apk`, job `test-build-release` publishes the APK as the [test-build release](#test-build-release).

### Manifest check

**The [merged manifest](glossary.md#merged-manifest) of every APK asks for no internet permission** ([REQ-024](requirements.md#req-024)).

Without the permission, Android refuses every network connection of the app, even one a library makes by mistake.
The merged manifest is checked, not `app/src/main/AndroidManifest.xml`, because a library can add the permission to it.

The Gradle task `checkDebugManifestHasNoInternet`, or `checkReleaseManifestHasNoInternet` for a release, runs before any APK is packaged: in jobs `apk`, `release-build` and `invoice-pdf` and in `installDebug` on a computer.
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

Every screen test uses `createAppComposeRule()`, not Compose's own `createComposeRule()`.
With Compose's own rule, work that comes back from the database or a file continued on a background thread.
Now and then that failed a test with a `CalledFromWrongThreadException`, although the app was fine.
An [architecture test](#architecture-tests) keeps it that way.

**When it fails:** download the `unit-test-reports` artifact and open `index.html`.
Each failed test is named as a sentence that says what should have happened.

A text field in a dialog of the platform's width never settles in Robolectric: the test fails after a minute with `Compose did not get idle`.
Give such a dialog its own width with `usePlatformDefaultWidth = false`.

On Windows, `ProfileStoreTest` skips the test "a changed [profile](glossary.md#profile) replaces the one saved before".
[DataStore](glossary.md#datastore) saves by writing a new file and renaming it over the old one, which Windows refuses while the old file exists.
CI runs on Linux, where the test runs; on the phone, Android does the same.

### Database

The invoices, the issued numbers, the [invoice drafts](glossary.md#invoice-draft), the [venues](glossary.md#venue) and the [clients](glossary.md#client) live in a [Room](glossary.md#room) database ([ADR-0002](adr/0002-native-android-app-structure-and-build.md), point 3).
Its tests run in job `unit-tests`, on a database in memory or in Robolectric's own folder, never on a phone.
Each invoice keeps its own copy of the [performer](glossary.md#performer) and the client, so a later change to the [profile](glossary.md#profile) or a client leaves it as it was ([REQ-010](requirements.md#req-010), [REQ-011](requirements.md#req-011)).

```mermaid
erDiagram
  clients |o--o{ invoices : "goes to (cleared when the client is deleted)"
  venues |o--o{ invoices : "written for (cleared when the venue is deleted)"
  venues |o--o{ drafts : "picked in (cleared when the venue is deleted)"
  clients |o--o{ drafts : "picked in (cleared when the client is deleted)"
  issued_numbers ||--o| invoices : "numbers"
  issued_numbers {
    int year PK
    int sequence PK
  }
  invoices {
    int numberYear PK
    int numberSequence PK
    text invoiceDate
    text performer_copy "name, address, tax number, bank"
    text client_copy "name, address"
    text gig "event, venue, city, date, times"
    text fee "flat or hourly, cents"
    int amounts "tax case, net, VAT rate, VAT"
    text replaces "number and date it names, else null"
    int replacedBy "number that replaced it, else null"
  }
  drafts {
    int id PK
    int editedAtMillis "orders the list"
    text venue_and_client "last details, or as typed"
    text gig "event, date, times"
    text fee "as typed, with the suggested one and its gig"
    text prefilled "client, event, times and fee from the last invoice"
    text changed_by_hand "item line, invoice date, number, else null"
    text clientEmail "the client's address, or as typed for a new one"
    text part "screen it was left at"
    text confirmedNotes "not asked about again"
    text correction "invoice it corrects, number kept, sent, else null"
  }
```

A venue and a client are not linked to each other: only an invoice says who paid for a gig at a venue ([REQ-011](requirements.md#req-011)).
The form finds the client and the fee of the last time in the invoices ([REQ-015](requirements.md#req-015)); no table stores a default.
Version 7 introduced the link from an invoice to its client.
Its migration links each older invoice to the stored client with the name and address on the invoice, otherwise to the client its venue had until then ([REQ-041](requirements.md#req-041)).
The import does the same for an older export file.

Version 8 introduced corrections ([REQ-039](requirements.md#req-039)).
A correction under the same number changes the row of the invoice.
One under the next number is a row of its own, and the old row gets `replacedBy`.
`replaces` is only what the invoice prints, so correcting an invoice again never loses which number replaced which.
An invoice with a `replacedBy` is refused as the one to correct, so the numbers form a single row that ends at the newest invoice.
The database does not check these links: an invoice is only ever deleted together with all the others.

The pair of year and counter is the key of `issued_numbers`, so the database itself refuses a number issued twice ([REQ-012](requirements.md#req-012)).

A draft stores what the performer entered, as typed, after every entry ([REQ-051](requirements.md#req-051)).
It also stores what abendkasse pre-filled from the last invoice, and which gig the fee is from ([REQ-015](requirements.md#req-015)), so that a draft opened later still tells a typed value from a pre-filled one.
It stores the email address typed for a new client, or the last one of a stored client ([REQ-023](requirements.md#req-023)).
A new venue and a new client are stored only when the invoice is issued, in the same transaction, so a cancelled save stores nothing.
Issuing never changes a stored client ([REQ-011](requirements.md#req-011)).
Only the editors change or delete a stored venue or client.
A deletion first copies the present details into the drafts that use it, because the database then clears their link.
It has no number: the number, the invoice date and the item line stay empty in the table until the performer changes them ([REQ-053](requirements.md#req-053)).
It also stores the part of the form it was left at ([REQ-052](requirements.md#req-052)) and the notes the performer has confirmed ([REQ-016](requirements.md#req-016)).
Neither counts as an edit, so a draft keeps its place in the list when only they change.
Issuing the invoice deletes its draft in the same transaction, so neither can be left without the other.

| Rule | Test | Reported | Accepted |
|---|---|---|---|
| The next number is the highest issued in the invoice date's year plus one ([REQ-012](requirements.md#req-012), [REQ-038](requirements.md#req-038)) | `InvoiceArchiveTest` | `2026-002` proposed after `2026-005` was typed | `2026-006`; `2027-001` for an invoice dated 2 January 2027 |
| A number is issued once, with its invoice, or not at all | `InvoiceArchiveTest` | a second invoice under `2026-002` stored | `NumberAlreadyIssued`, and the first invoice unchanged |
| An invoice is read back as it was issued ([REQ-030](requirements.md#req-030)) | `InvoiceArchiveTest` | any field changed | the same tax case, amounts, gig and fee |
| The invoice form lists the venue of the most recently numbered invoice first, venues without an invoice last ([REQ-014](requirements.md#req-014)) | `KnownVenuesTest` | `Bar Example` (`2025-090`) before `Club Example` (`2026-001`) | `Club Example`, then `Bar Example` |
| The past invoices come with the highest number first, each with its venue, client and fee ([REQ-015](requirements.md#req-015)) | `KnownVenuesTest` | `2026-003`, issued after `2026-007`, as the first | `2026-007`, then `2026-003` |
| The form suggests the client of the venue's last invoice, and the fee of the client's last one, at this venue if there is one ([REQ-015](requirements.md#req-015)) | `RememberedTest`, `LastTimeTest` | the fee of another client at the same venue | the client's own fee, with the gig it is from |
| A draft goes with its invoice, and only then ([REQ-051](requirements.md#req-051)) | `DraftsTest` | the draft still listed after its invoice is issued, or gone after a refused number | the draft gone with the issued invoice |
| An invoice leaves a stored client as it was; a new client is stored only with its invoice ([REQ-011](requirements.md#req-011)) | `InvoiceArchiveTest`, `SaveFlowTest` | the client's address changed by an invoice, or a new client stored after a cancelled save | the new client with its address once the invoice is issued |
| A deleted venue or client leaves its invoices in the list and its last details in the drafts; "Rückgängig" links them again ([REQ-042](requirements.md#req-042), [REQ-053](requirements.md#req-053)) | `KnownVenuesTest` | a draft without a venue name after the deletion, or an invoice still unlinked after "Rückgängig" | the draft with "Club Example, Hamburg"; the invoice linked to the venue under its former id |
| A form comes back from its draft as it was left ([REQ-051](requirements.md#req-051), [REQ-053](requirements.md#req-053)) | `DraftMappingTest` | any field changed | the same form at the same part; the invoice date is today if it was never changed |
| A correction under the same number takes the place of its invoice and uses no number; one under the next number leaves the old invoice as it was, marked as replaced ([REQ-039](requirements.md#req-039)) | `InvoiceArchiveTest`, `CorrectionFlowTest` | two rows for `2026-002`, or `2026-002` changed after a correction under `2026-003` | one row for `2026-002`; or both rows, the old one with "Ersetzt durch 2026-003" |
| A correction that cannot be saved leaves the invoice and abendkasse's copy as they were ([REQ-039](requirements.md#req-039)) | `InvoiceSavingTest` | the new PDF as the copy of an invoice whose data is still the old one | the old invoice with the old copy |
| A correction nothing was changed in is no draft; there is one draft per invoice ([REQ-039](requirements.md#req-039)) | `CorrectionTest`, `CorrectionFlowTest` | a second draft after "Korrigieren" was tapped again | the draft that was waiting |
| A database of every older version still opens with its data | `AbendkasseDatabaseTest` | `Migration didn't properly handle`, `A migration from 1 to 2 was required but not found` | the invoice and the draft of the older version read back unchanged, each invoice linked to its client |

**When a change to the tables is needed:**

1. Raise `version` in `AbendkasseDatabase` and add a migration from the old version to `MIGRATIONS`.
   Android before version 14 cannot drop a column: copy the table without it, as `LINK_CLIENT_TO_INVOICES` does.
2. Build once: Room writes the new version's tables to `app/schemas/` as `<version>.json`. Commit the file. Never change an older one.
3. Add a test to `AbendkasseDatabaseTest` with rows as the old version wrote them, and check that the current version reads them back.

**When it fails:**

- `AbendkasseDatabaseTest`: the tables changed without a new version, or the migration loses or changes data. Follow the steps above.
- `Cannot find the schema file in the assets folder`: the version's `.json` file is missing from `app/schemas/`. Build once and commit it.
  The test build (not the release) carries these files as assets, because Robolectric reads only the app's assets.
- `DraftMappingTest`: a new field of the form is not stored in the draft. Add its column to `DraftContent`, with a migration, and map it in `form/DraftMapping.kt` and `backup/ExportFile.kt`.
- `InvoiceArchiveTest`: the counter or the copy of an invoice broke. The test's name says which rule.

On Windows, `AbendkasseDatabaseTest` opens the older database by its full path with a driver.
Room's test helper otherwise compares file names by `/` and fails there; on Linux both ways work.

### Sending and shortcut

abendkasse hands a saved invoice to the app the performer chooses and sends nothing itself ([REQ-022](requirements.md#req-022)).

- **Which copy.** The PDF handed over is abendkasse's own copy of the PDF, under the name proposed for the saved file.
- **From the list.** An opened invoice offers the same choice, except "Später senden" ([REQ-033](requirements.md#req-033)).
  A missing or damaged copy is drawn again from the stored invoice when the invoice is opened, so there is always a PDF to send.
- **Who may read it.** A `FileProvider` shares only the folder of these copies (`app/src/main/res/xml/shared_files.xml`), one file at a time, with the app the performer picks.
- **By email.** Only email apps are offered, in Android's own chooser, because abendkasse's own would have no "Always".
  The request names no file type: with `application/pdf`, Android 16 found no email app although Gmail was installed.
  Robolectric does not notice this, so a change to this step needs a try on an emulator or a phone.
- **With another app.** Android's share menu offers every app that takes a PDF.
  It opens each time and has no "Always", which would tie every later invoice to one app.

The shortcut "Neue Rechnung" ([REQ-046](requirements.md#req-046)) is published each time abendkasse starts, not declared in the manifest.
A declared one has to name the application ID, which differs between the test build and the release.

| Rule | Test | Reported | Accepted |
|---|---|---|---|
| The email holds the recipient, the filled templates and the PDF ([REQ-022](requirements.md#req-022), [REQ-023](requirements.md#req-023)) | `InvoiceEmailTest`, `EmailTemplatesTest` | a missing attachment, `{Nummer}` left in the subject | "Rechnung 2026-003 – Example Night, 19.09.2026" |
| The share menu gets the PDF, without a text, and asks each time ([REQ-022](requirements.md#req-022)) | `InvoiceShareTest` | only email apps offered, a text beside the PDF | every app that takes a PDF |
| After a save the performer chooses, and nothing opens before that ([REQ-022](requirements.md#req-022)) | `SaveFlowTest`, `SendSheetTest` | an email that opens by itself, a choice after a cancelled save | one app opened per choice, none after "Später senden" |
| The note on keeping invoices comes after the choice, not over it ([REQ-021](requirements.md#req-021)) | `SaveFlowTest` | both at once | the note once the choice is made |
| An invoice opens from its own copy; a missing or damaged one is drawn again and kept, and the screen says so ([REQ-033](requirements.md#req-033)) | `InvoiceOpeningTest`, `OpenedInvoiceScreenTest` | an invoice that does not open, or a new PDF without the note | the kept PDF without a note; a new one with it |
| Sending or saving again uses no number and changes nothing stored | `OpenedInvoiceFlowTest` | a second invoice in the list | the same list, the email to the client's present address |
| The shortcut never loses an entry | `DraftFlowTest` | the invoice being written gone | it stays as a draft |

On Windows, `InvoiceEmailTest` skips the test that shares a real file.
`FileProvider` compares paths by `/` and refuses every file there.
CI runs on Linux, where the test runs.

### Backup, export and delete

Android's automatic backup keeps two files of abendkasse, and nothing else ([REQ-025](requirements.md#req-025), [ADR-0002](adr/0002-native-android-app-structure-and-build.md), point 4):

| File | What it holds |
|---|---|
| `databases/abendkasse.db` | the [Room](glossary.md#room) database: clients, venues, issued numbers, invoice data, invoice drafts |
| `files/datastore/profile.preferences_pb` | the [profile](glossary.md#profile) in [DataStore](glossary.md#datastore) |

Two rules files in `app/src/main/res/xml/` name them, because Android reads a different file before and after Android 12:

| Android | Rules file | Sections |
|---|---|---|
| 10 and 11 | `backup_rules.xml` | one, for the backup to the Google account and a transfer to a new phone |
| 12 and later | `data_extraction_rules.xml` | `cloud-backup` for the Google account, `device-transfer` for a new phone |

Because the rules name files instead of leaving some out, abendkasse's own PDF copies are never part of the backup.
The database writes every change into its one file (journal mode `TRUNCATE`), so the backup never misses changes that sit in a second file.

The export file is one JSON file of the same data, saved through Android's save dialog ([REQ-025](requirements.md#req-025)).
Its import refuses to mix data: it works only while no client, venue, invoice, draft or issued number is stored, and asks before it replaces a profile ([REQ-041](requirements.md#req-041)).

```mermaid
flowchart LR
  phone["abendkasse on the phone<br/>database + profile"] -- "automatic, daily" --> google[("Google account backup")]
  phone -- "Daten exportieren" --> file[["abendkasse-export-DATE.json<br/>anywhere the performer saves it"]]
  google -- "restore on install" --> newphone["abendkasse on a new phone"]
  file -- "Daten aus Datei übernehmen" --> newphone
```

| Rule | Test | Reported | Accepted |
|---|---|---|---|
| Every rules section names exactly the database and the profile's store | `BackupRulesTest` | a section without one of the two, or with a folder or another file | the two files, by the names the code uses |
| The two files are where the code writes them | `BackupRulesTest` | the profile or the database written under another name | the file exists after a write |
| The database has no write-ahead log next to it | `BackupRulesTest` | `abendkasse.db-wal` after a write | no such file |
| An export imported into an empty app gives back the same data, and the counter continues | `StoredDataTest` | a field lost on the way, `2026-001` proposed after `2026-014` | the same export file again, `2026-015` |
| An import is refused while data is stored, and changes nothing then | `StoredDataTest` | `Imported` with an issued number, a client or a draft stored | `DataExists`, the data as before |
| A file that is not abendkasse's export, of a later version or damaged changes nothing | `StoredDataTest` | data stored from such a file | `NotAnExport` or `NewerVersion`, nothing stored |
| An export of an older version is still taken over ([REQ-041](requirements.md#req-041)) | `StoredDataTest` | `NotAnExport` for a file of version 1, which has no drafts, of version 2, whose drafts have no part, of version 3, whose drafts have no email address, of version 5, whose drafts can have a recipient of their own, of version 6, whose venues name a client and a rate, or of version 7, which has no corrections | `Imported`, drafts of version 2 at part 1, drafts of version 5 with the stored client's address, every invoice linked to its client |
| No PDF copy outlives its invoice: deleting all data and an import clear them, a refused import does not ([REQ-042](requirements.md#req-042)) | `StoredDataTest` | an old copy that opens for an imported invoice with the same number | no copy left; the copies as before after a refused import |
| Deleting all data deletes everything, the issued numbers included, and an import works afterwards ([REQ-042](requirements.md#req-042)) | `StoredDataTest` | a row or the profile left behind, the import refused | nothing stored, `2026-001` proposed, `Imported` |

**When the database's tables change**, the export file does not change by itself: its fields have their own names, mapped in `backup/ExportFile.kt`.
Map the new column there.
If the file's layout must change too, raise `EXPORT_VERSION` and let the import read the older layout, with a test that imports a file of the older version.

**When it fails:**

- `BackupRulesTest`: a rules file or a file name in the code changed. Both rules files name the same two files, by the names in `AbendkasseDatabase.kt` and `ProfileStore.kt`.
- `StoredDataTest`: the test's name says which rule broke.
  The test "sample export file of invented data" writes the demo's sample to `app/build/outputs/export-sample/` and compares nothing.

### Architecture tests

**The code follows the dependency rules** (job `architecture-tests`).
[Konsist](glossary.md#konsist) reads the Kotlin sources and checks each rule.

| Rule | Reported | Accepted |
|---|---|---|
| Nothing uses the network ([REQ-024](requirements.md#req-024)) | an import from `java.net`, `javax.net`, `android.webkit`, `okhttp3`, `retrofit2` or `io.ktor.client` | `android.net.Uri`, which names a file and opens no connection |
| Screen texts live in `strings.xml` ([REQ-009](requirements.md#req-009)) | `Text("Neue Rechnung")`, `text = "Neue Rechnung"` | `Text(stringResource(R.string.start_new_invoice))` |
| Screen tests use the project's Compose rule ([why](#unit-tests-and-screenshots)) | a test that imports `createComposeRule` | `createAppComposeRule()` |

**When it fails:** the message names the rule and the file.
Move the text into `app/src/main/res/values/strings.xml`, remove the network import, or use `createAppComposeRule()`.

### Invoice PDF

**The invoice PDF tests pass on an Android emulator, and the PDFs they write are attached to the run** (job `invoice-pdf`).

The PDF is drawn with Android's `PdfDocument`, which Robolectric cannot run.
So these tests run on an emulator, started by the job, or on a connected phone.
`tools/run-invoice-pdf-test.sh` installs the test build and its tests, runs them and pulls six PDFs from the emulator, one per invented [gig](glossary.md#gig-data), one corrected invoice and one for a [profile](glossary.md#profile) with only the details the setup requires:

| PDF | Gig | Shows |
|---|---|---|
| `evening-gig.pdf` | 14.08.2026, 20:00 to 23:00, flat fee of 200,00 EUR | an item line with one date |
| `past-midnight-gig.pdf` | 19.09.2026, 23:00 to 01:00, flat fee of 250,00 EUR | an item line with both dates ([REQ-007](requirements.md#req-007)) |
| `hourly-gig.pdf` | 10.10.2026, 23:00 to 05:30, 50,00 EUR an hour | the fee of 325,00 EUR, without the rate ([REQ-048](requirements.md#req-048)) |
| `clocks-forward-gig.pdf` | 28.03.2026, 23:00 to 05:30 through the night the clocks go forward, 50,00 EUR an hour | the start marked as winter time and the end as summer time ([REQ-007](requirements.md#req-007)) and the fee of 275,00 EUR for the 5,5 hours played ([REQ-048](requirements.md#req-048)) |
| `required-details-only.pdf` | the gig past midnight, for a [performer](glossary.md#performer) without stage name, email, phone, BIC and bank name | the legal name in the header and no empty separators or labels ([REQ-046](requirements.md#req-046)) |
| `corrected-gig.pdf` | the gig past midnight, corrected on 05.10.2026 under its own number: the client moved, and the fee is 230,00 EUR | the title "Berichtigte Rechnung" and the line about the invoice it replaces, clear of the salutation ([REQ-039](requirements.md#req-039)) |

The job then renders each page as a picture with `pdftoppm`, named like its PDF (`hourly-gig.png`).
It lists each PDF's fonts with `pdffonts` in a file such as `hourly-gig-fonts.txt`, where the column `emb` says whether each font is embedded.
What sits where on the page, the item line and the fee are tested without an emulator, in `InvoiceLayoutTest`, `ItemLineTemplateTest`, `GigTest` and `FeeTest` (job `unit-tests`).
`ProfileStorePdfTest` saves the invented profile in DataStore on the emulator, reads it back and checks that the PDF drawn from it is the same, byte for byte, as the one drawn from the profile before saving.

```mermaid
flowchart LR
  gigs["Four invented gigs and a profile<br/>(test data)"] --> line["Item line from the template,<br/>fee from the gig"]
  line --> layout["Layout:<br/>what goes where"]
  layout --> writer["PdfDocument<br/>with Noto Sans"]
  writer --> tests["InvoicePdfWriterTest<br/>on the emulator"]
  writer --> pdf(["evening-gig.pdf<br/>past-midnight-gig.pdf<br/>hourly-gig.pdf<br/>clocks-forward-gig.pdf<br/>required-details-only.pdf<br/>corrected-gig.pdf"])
  pdf --> png(["a .png per PDF"])
  pdf --> fonts(["a -fonts.txt per PDF"])
```

Each rule is one test in `InvoicePdfWriterTest`:

| Rule | Reported | Accepted |
|---|---|---|
| Each of the five invoices is one A4 page ([REQ-018](requirements.md#req-018)) | a second page, or another page size | one page of 595 × 842 points |
| Every font is Noto Sans ([REQ-017](requirements.md#req-017)) | a font of another name; a Type 3 font, whose letters are drawn as pictures | `AAAAAA+NotoSans-Bold` and `BAAAAA+NotoSans-Regular`: the prefix marks a subset, the letters the invoice uses |
| Every font is embedded ([REQ-017](requirements.md#req-017)) | a font without its font file | one font file per font |
| Two runs give the same PDF ([REQ-017](requirements.md#req-017)) | any other difference | a different creation date, modification date or document ID. Android writes none of the three today, so both PDFs are the same byte for byte |

Android's `PdfDocument` embeds the fonts that abendkasse ships in `app/src/main/assets/fonts`, as subsets.
It did not embed Roboto, the phone's own font, in a test: it drew Roboto as a Type 3 font instead.
So the invoice is drawn only with the shipped fonts.
The fallback of [ADR-0002](adr/0002-native-android-app-structure-and-build.md), point 5, PDFBox for Android, is not needed (tested 17 December 2026, Android 16 emulator).

**When it fails:**

- `invoicePdf_usesOnlyNotoSans` or `invoicePdf_embedsEveryFontItUses`: some text is drawn without the fonts of `InvoiceFonts`, so Android falls back to a font of the phone. Draw it with the invoice's text paints.
- `invoicePdf_isTheSameOnASecondRun_exceptTimestampsAndId`: something on the page changes from run to run, such as the current time. If a new Android version writes a new timestamp or ID, add it to `VARYING_PARTS` in the test, and nothing else.
- `The invoice PDF test failed. Its report is above.`: read the test's report in the job's log, just above the message.
- `adb: error: failed to stat remote object`: the tests passed but did not write the PDF the message names. Check its file name in `InvoicePdfWriterTest` and in `PDF_NAMES` in the script.
- The emulator does not start: rerun the job. Emulators on GitHub's machines fail now and then.

To run it on a computer with a phone and an emulator connected, name the emulator first, for example `ANDROID_SERIAL=emulator-5554 ./tools/run-invoice-pdf-test.sh`.
Otherwise the script installs the test build on every connected device.

### When the invoice PDF test runs

**The [invoice PDF test](#invoice-pdf) runs on every push to `main`, and on a pull request only if it changes a file the PDF depends on** (job `invoice-pdf-needed`, through `tools/invoice_pdf_affected.py`).

The test needs an emulator, which makes it the slowest job: about two and a half minutes on 22 December 2026.
Most pull requests cannot change the PDF.
Decided by Thomas, 22 December 2026.

The script compares the changed files with its list `PATHS_THE_PDF_DEPENDS_ON`.
A skipped test shows as "Skipped" among the pull request's checks, not as passed.

| Changed file | Test on the pull request |
|---|---|
| code in the packages `invoice` or `profile`, their invented test data, the tests in `app/src/androidTest` | runs |
| a font in `app/src/main/assets/fonts` | runs |
| a Gradle file, such as a library's version in `gradle/libs.versions.toml` | runs |
| `build.yml` or a script the job uses | runs |
| the form, the start screen, the database, a screen text | skipped |
| a document | skipped |

The list can miss a file.
The run on `main` finds such a break, but only after the merge.
**When code in `invoice` or `profile` starts to use another package or a new asset, add its path to the list.**

**When it fails:**

- `test_every_listed_path_exists_so_that_a_rename_is_noticed`, in job `apk`: a listed file or folder was moved or deleted. Correct the list.
- The job `invoice-pdf-needed` itself is red: the invoice PDF test did not run. The log shows git's error. Rerun the job.
- The invoice PDF test is red on `main` after it was skipped on the pull request: fix the PDF, and add the file that broke it to the list.

**Running it locally:** `python tools/invoice_pdf_affected.py` compares the last commit with the one before it.
The tests run with `python -m unittest discover -s tools -p "test_*.py"`.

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

### Test-build link

**The description of each pull request starts with one section "Test build", for its newest commit** (job `apk`, through `tools/pr_build_status.py`).

Thomas tries each pull request on his phone.
The section puts the APK one tap away, instead of behind the run's page and its artifacts.

Job `apk` calls the script three times: when it starts, after the APK is uploaded and when a step fails.
The script replaces the text between `<!-- test-build:start -->` and `<!-- test-build:end -->` and leaves the rest of the description alone, the "Smoke test" section included.
A description without the markers gets the section at the top.
The script edits the description and never posts a comment, so an update sends no notification.
It runs only for pull requests from this repository: a fork's run may not change the description.
A newer push cancels the older run, so an older run cannot overwrite a newer status.
A failure of the script fails job `apk`.

```mermaid
flowchart LR
  start["job apk starts"] --> building["⏳ Building abc1234 …"]
  building --> build{"build and<br/>manifest check"}
  build -- "pass" --> ready["✅ abendkasse-debug.apk<br/>from abc1234, built 19 December 2026, 10:42 UTC"]
  build -- "fail" --> failed["❌ The build of abc1234 failed"]
```

| Description before | Status | Description after |
|---|---|---|
| no test-build section | building | the section added at the top, the text below unchanged |
| a section saying "Building" | ready | the section with the APK link, the text around it unchanged |
| a section with an APK link | failed | the section saying "failed" with a link to the run |
| empty | building | only the section |
| `finished` given as the status | | refused: the status must be `building`, `ready` or `failed` |

The section's status follows job `apk` only.
A red unit test or invoice PDF test in another job leaves it at ✅: check the run's checks before merging.

**When it fails:** the step "Mark the test build as …" or "Link the test build" shows `gh`'s error.
`HTTP 403` means the job lacks `pull-requests: write`.
`HTTP 404` means the pull request number is wrong.
If the section looks wrong, delete it from the description by hand: the next run writes a new one.
A failure of the step "Test the workflow's scripts" names the broken test.

**Running it locally:** the tests run with `python -m unittest discover -s tools -p "test_*.py"`.
The script itself needs a pull request and a `gh` login.
Run it only against a test pull request, for example `GITHUB_REPOSITORY=thomaswening/abendkasse python tools/pr_build_status.py building --pr 99 --commit abc1234 --run-url https://example.com`.

### Test-build release

**The [pre-release](glossary.md#pre-release) `test-build` holds the APK of the newest build, and only that one** (job `test-build-release`).

Thomas's phone finds new builds by itself this way: [Obtainium](glossary.md#obtainium) watches GitHub releases, but cannot see the files attached to a workflow run.
Decided by Thomas, 22 December 2026.

The job runs after job `apk` succeeds, on every pull request from this repository and on every push to `main`.
It creates the pre-release if it does not exist, deletes the old APK, uploads the new one and sets the title and the notes.
The title is exactly the APK's [version](#version-of-a-test-build), such as `0.1.0-debug.123`: Obtainium compares it with the version installed on the phone.
The notes name the pull request and the commit.
It has a separate job because it may write to the repository, which the job that runs Gradle and its plugins may not.

```mermaid
flowchart LR
  build["job apk<br/>pull request or main"] --> ok{"APK built?"}
  ok -- "no" --> keep["pre-release unchanged"]
  ok -- "yes" --> replace["APK in pre-release<br/>test-build replaced"]
  replace --> check["Obtainium sees<br/>another version"]
  check --> tap["Thomas taps Update"]
```

| Build | Pre-release |
|---|---|
| a push to a pull request | its APK replaces the one before, whichever pull request that came from |
| a merge to `main` | the APK of `main` replaces the one before |
| a rerun of the newest run | replaced by an APK of the same version, so Obtainium offers no update |
| a rerun of an older run | replaced by an older version, which Obtainium offers and Android refuses |
| the manifest check fails | unchanged |
| a unit test fails, the APK is built | replaced: like the [test-build link](#test-build-link), it follows job `apk` only |
| a pull request from a fork | unchanged |

**The newest build wins.**
Read the notes in Obtainium before an update when several pull requests are open.
A build with an older version of the [database](#database) than the one on the phone cannot open it: Room has no way back.
Its higher [version](#version-of-a-test-build) does not prevent this: a newer build can come from a branch without the newest tables.
Then install a build that has them, or uninstall the test build, which deletes its data.

**Setting up the phone, once:**

1. Install [Obtainium](https://github.com/ImranR98/Obtainium/releases).
2. Add the app with the address `https://github.com/thomaswening/abendkasse`. Before adding it, set:
   - "Include prereleases" on;
   - "Version source" to "Version from release title";
   - "Filter Release Titles by Regular Expression" to `-debug`. Without it, Obtainium takes a real release for the newest build, because it was published later than `test-build`.
3. In Obtainium's settings, set the background checking interval to 15 minutes, the shortest it offers. Leave "Enable background silent installs" off, so that no build is installed without a tap.

**When it fails:** the pull request's own "Test build" link still works.

- `HTTP 403`: the job lacks `contents: write`.
- `Artifact not found`: the APK's name in job `apk` and `APK_NAME` in this job differ.
- The job shows as "Cancelled": a newer build was waiting for the pre-release too and took its place. Nothing to do.
- The pre-release has no APK: a run was cancelled between deleting the old APK and uploading the new one. The next build fills it, or rerun the job.
- Obtainium says "Could not find a suitable release": "Include prereleases" is off. The test build is a pre-release.
- Obtainium offers no update although the pre-release has a newer version: "Version source" is not "Version from release title". The release tag and the publish date never change.
- Obtainium offers `0.1.0` without `-debug` for the test build: the title filter of step 2 is missing.
- The title is empty or the step "Read the APK's version" fails: Gradle's `output-metadata.json` next to the APK has changed its layout. Correct the path in that step.
- If the pre-release itself looks wrong, delete it and its tag `test-build` on GitHub. The next build creates both again.

The tag stays on the commit it was created from.
Only the notes say which commit the APK was built from.

**The signed release gets an entry of its own**, with the same address and Obtainium's defaults: "Include prereleases" stays off, so the test build never shows up there.
Its title is exactly the version too, such as `0.1.0`.

## Release workflow

`.github/workflows/release.yml` publishes a signed [release](glossary.md#apk) when a tag such as `v0.1.0` is pushed ([ADR-0003](adr/0003-signed-releases-from-a-tag.md)).
A failure publishes nothing and changes no earlier release.

| Job | Does | Sees the [signing key](glossary.md#signing-key) |
|---|---|---|
| `build` | checks the tag, builds the APK without a signature | no |
| `publish` | waits for Thomas's approval, signs, checks the fingerprint, creates the release with `abendkasse-0.1.0.apk` | yes |

**Making a release:**

1. A pull request sets `versionName` in `app/build.gradle.kts` to the new version. Thomas merges it. For v0.1.0 it is set already.
2. Wait until the [build workflow](#build-workflow) is green on `main`.
3. Put the tag on `main` and push it:

   ```powershell
   git fetch origin
   git tag v0.1.0 origin/main
   git push origin v0.1.0
   ```

4. On the repository's "Actions" page, Thomas opens the run "release" and approves it with "Review deployments".

### What it checks

| Rule | Accepted | Refused |
|---|---|---|
| The tagged commit is on `main`: only merged changes are released. | the newest commit of `main` | a commit of an open pull request |
| The tag is `v` and the APK's version: what the app shows is what the release page says. | `v0.1.0` with `versionName = "0.1.0"` | `v0.2.0` with `versionName = "0.1.0"` |
| The merged manifest asks for no internet permission. | [manifest check](#manifest-check) | [manifest check](#manifest-check) |
| The signed APK has abendkasse's own fingerprint: Android refuses an update signed with another key. | the fingerprint in `release.yml` | any other; `tools/sign-release.sh` then deletes the APK |

### When a release fails

Delete the tag, fix the cause and set the tag again: `git push --delete origin v0.1.0`, then `git tag --delete v0.1.0`.
Never do this once the release is published. Then the fix is a new version.

- "is not on main": the tag sits on the wrong commit.
- "app/build.gradle.kts has versionName …": the version was not raised, or the tag has a typo.
- `RELEASE_CERTIFICATE_SHA256 is not a SHA-256 fingerprint`: the value in `release.yml` is missing or cut off.
- "keystore password was incorrect" or "failed to decrypt": the secret `RELEASE_KEYSTORE_PASSWORD` is wrong.
- "Signed with the wrong key": the secret `RELEASE_KEYSTORE_BASE64` holds another keystore. Never adjust the fingerprint to make it pass: the installed app would refuse the release.
- `HTTP 403` when publishing: the job lacks `contents: write`.
- The run waits: nobody has approved it. After 30 days GitHub gives up.

### Trying the signing locally

`tools/sign-release.sh` signs with any keystore, so it is tried with a throwaway key, never with the real one:

```bash
keytool -genkeypair -storetype PKCS12 -keystore throwaway.p12 -alias throwaway -keyalg RSA -keysize 4096 -dname "CN=throwaway" -storepass throwaway123
keytool -list -v -keystore throwaway.p12 -storepass throwaway123   # shows the SHA256 fingerprint
RELEASE_KEYSTORE_FILE=throwaway.p12 RELEASE_KEYSTORE_PASSWORD=throwaway123 RELEASE_KEY_ALIAS=throwaway \
  RELEASE_CERTIFICATE_SHA256=<the fingerprint> \
  ./tools/sign-release.sh app/build/outputs/apk/release/abendkasse-release-unsigned.apk abendkasse-throwaway.apk
```

### The environment `release`

Set up once, under the repository's "Settings", then "Environments".

| Setting | Value |
|---|---|
| Required reviewers | Thomas |
| Deployment branches and tags | only tags `v*` |
| Secret `RELEASE_KEYSTORE_BASE64` | the keystore file, base64-encoded |
| Secret `RELEASE_KEYSTORE_PASSWORD` | its password |
| Secret `RELEASE_KEY_ALIAS` | `abendkasse` |

## Logo export

`tools/export_logo.py` makes the app icon, the README header and the social preview from the master drawings in `branding/`.
It runs by hand, never in CI.
Run it after changing a master, then commit the masters and every file it wrote together.
No file it writes is edited by hand.

| Master in `branding/` | What it is |
|---|---|
| `mark.svg` | the hand with the door stamp and the rubber stamp, full colour, on the 108 × 108 adaptive-icon canvas |
| `mark-simple.svg` | the same with fewer, thicker shapes, for 32 px and below |
| `mark-mono.svg` | one colour, the stamp cut out of the hand: the themed icon |

| File it writes | From |
|---|---|
| `app/src/main/res/drawable/ic_launcher_foreground.xml` | `mark.svg` |
| `app/src/main/res/drawable/ic_launcher_monochrome.xml` | `mark-mono.svg` |
| `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` | the three layers above |
| `app/src/main/res/values/ic_launcher_background.xml` | the background colour in the script |
| `app/src/debug/res/values/ic_launcher_background.xml` | the test build's background colour in the script |
| `branding/generated/lockup-light.svg`, `lockup-dark.svg` | `mark.svg`, the background colour and the name in Noto Sans Bold |
| `branding/generated/social-preview.svg`, `social-preview.png` | the dark lockup on the background colour, 1280 × 640 |

GitHub does not read the social preview from the repository.
After it changes, upload `social-preview.png` by hand: the repository's Settings, General, Social preview.

The trademark clearance check of the mark and the name is in [branding/clearance.md](../branding/clearance.md).

**Rule: a master is plain shapes on the 108 × 108 canvas.**
Android's vector drawables know paths and groups that move, turn and scale.
They know no text, filters, gradients, masks, clipping or embedded pictures.
The script stops before writing anything when a master breaks the rule, and names the file and the element.

| Master contains | Result |
|---|---|
| `<path>` and `<g transform="translate(...) rotate(...) scale(...)">` | accepted |
| `<text>` | reported: `mark.svg: <text> is not allowed in a master` |
| `<linearGradient>`, `<filter>`, `<mask>`, `<clipPath>`, `<image>`, `<use>` | reported the same way |
| `transform="matrix(...)"` or `skewX(...)` | reported: Android has no matrix on a group |
| `transform="scale(...) translate(...)"` | reported: `must list translate, rotate, scale in that order`, the only order Android applies |
| a `viewBox` other than `0 0 108 108` | reported |
| `resvg` not on the path | reported: `resvg was not found`, exit code 2, nothing written |

**When it fails:** change the master as the message says, then run the script again.

**To run it:** `python tools/export_logo.py`.
It needs Python 3 with `fontTools` (`pip install fonttools`) and [resvg](https://github.com/linebender/resvg), which draws the social preview as a picture (Windows: `winget install linebender.resvg`, then open a new terminal).
It prints each file it wrote.

## Writing documentation

The rules for all documents are in Thomas's claude-config, skill `project-docs`.
This project's own choices, decided by Thomas on 30 December 2026:

- **User documentation is in English**, like the project documents.
  It lives in `docs/user/`: `tutorials/` for learning the app, `how-to/` for single tasks.
- **The app's texts are quoted in German**, exactly as on the screen, with their meaning in brackets: "Tap **Weiter** (next)."
- **User pages do not link the glossary.** It explains words for people who build the app.
  A user page explains a word itself, where it first uses it.
  The [docs check](#docs-check) asks for the link all the same, so `<!-- glossary-ignore: venue -->` exempts the word in that paragraph or list item.
- **User pages say nothing about law or tax** beyond what the app and the README say.

### Guide pictures

**Every picture in `docs/user/images/` is drawn by a test, from invented data.**
`GuidePicturesTest` draws the screens as they look for one invented gig, the one of the sample invoice 2026-001.
The [invoice PDF test](#invoice-pdf) draws that invoice.
So all pictures of the tutorial tell one story, and nobody takes screenshots by hand.

**Renew them when a slice changes a screen the pictures show:** push, wait for CI and run `./tools/renew-guide-pictures.sh` on the branch.
The script downloads the pictures of the branch's newest green build and copies them into `docs/user/images/`.
If the build skipped the invoice PDF test, it takes the invoice from the newest build of `main`.
Look at the changed pictures, compare the text of the guides, then commit both.
The script needs a `gh` login.

```mermaid
flowchart LR
  screen["a slice changes a screen"] --> ci["CI draws the pictures<br/>GuidePicturesTest, invoice PDF test"]
  ci --> script["tools/renew-guide-pictures.sh"]
  script --> images["docs/user/images/"]
  images --> look{"Do the guides<br/>still fit?"}
  look -- "yes" --> commit["commit"]
  look -- "no" --> text["change the text"]
  text --> commit
```

Nothing reports an outdated picture: the test compares only the data, not the pictures.

| Case | Result |
|---|---|
| the tutorial's form no longer gives the invoice the PDF shows | `GuidePicturesTest` fails |
| a screen looks different | nothing fails; renew the pictures |
| the branch has no green build | the script stops and says so |

**When it fails:** `no valid artifacts found` means that the build is older than 90 days, when GitHub deletes its files, or older than the picture test.
Push again or name a newer build: `./tools/renew-guide-pictures.sh <run-id>`.

## Docs check

`tools/check_docs.py` checks the documents, and the requirement IDs and `docs/` links in the Kotlin code and tests, on every pull request (`.github/workflows/docs-check.yml`) and on `main` every Monday (`.github/workflows/docs-weekly.yml`).
It is a copy from Thomas's claude-config, whose `skills/project-docs/references/docs-check.md` documents every rule and fix for the version that `head -1 tools/check_docs.py` names.

### Weekly external-link check

Every Monday at 06:00 UTC, `docs-weekly.yml` runs `tools/check_docs.py --main` on `main`.
Then [lychee](https://github.com/lycheeverse/lychee) follows every external link in `README.md` and `docs/`.
A failure blocks nothing.
It opens the issue "Weekly docs check failed", or comments on the one still open.

**Rule: every external link answers with a success status within 60 seconds, unless [lychee.toml](../lychee.toml) excludes it.**
Cited pages move or vanish without anyone changing the repository.
Some sites refuse automated requests although the page is there.
Those are excluded by pattern in `lychee.toml`, each with the reason and the date it was checked by hand.

| Link | Result | Why |
|---|---|---|
| a page that answers 200, also after a redirect | accepted | |
| a page that answers 404, or a host that stays unreachable | reported | the link is broken |
| `https://github.com/…` | accepted | the workflow passes a token, so GitHub's limit for anonymous requests does not apply |
| a host that times out or answers 5xx once | reported that week | a lasting breakage must still be found |
| a page that keeps refusing GitHub's servers but opens in a browser | excluded | the refusal says nothing about the link |

Two sites are excluded, both checked by hand on 30 December 2026:

| Site | Answers GitHub with | Cited for |
|---|---|---|
| one page of the finance ministry's VAT handbook on §14 [UStG](glossary.md#ustg) | 503, every time | [REQ-012](requirements.md#req-012) |
| gesetze-im-internet.de, the law texts | a timeout in three of four runs, at any time of day | the legal rules of the invoice |

So nothing reports a law page that moves.
Open these links by hand when a requirement that cites them changes.
