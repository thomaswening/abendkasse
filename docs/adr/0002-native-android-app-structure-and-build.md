# ADR-0002: How abendkasse is built: Kotlin and Compose, Room, Android's PDF drawing, a Word template (resolves OPEN-G)

- **Status:** Accepted (decided by Thomas, 17 December 2026)
- **Date:** 2026-12-17

## Context

abendkasse is a native Android app for Thomas ([REQ-026](../requirements.md#req-026)).
This record decides what it is built with, where it keeps its data and how it makes the invoice files.

The requirements behind it:

- the PDF is generated on the phone, with embedded fonts, in the [reference invoice](../glossary.md#reference-invoice)'s layout ([REQ-017](../requirements.md#req-017), [REQ-018](../requirements.md#req-018)); how is [OPEN-G](../requirements.md#open-g);
- a Word file on demand, with the same content ([REQ-043](../requirements.md#req-043));
- Android's save dialog and its email step ([REQ-019](../requirements.md#req-019), [REQ-022](../requirements.md#req-022));
- no network permission at all ([REQ-024](../requirements.md#req-024));
- Android's automatic backup of the fixed data, without the PDF copies ([REQ-025](../requirements.md#req-025));
- signed releases on GitHub, as in [Skip the Fluff](https://github.com/thomaswening/skip-the-fluff), Thomas's other Android app ([REQ-028](../requirements.md#req-028)).

Thomas does not review abendkasse's code: he reviews requirements, decisions and the app's behaviour.
So the build must also produce evidence he can judge without reading Kotlin: pictures of the screens and the invoice itself.

Skip the Fluff settled the language, the build, the minimum Android version and the release once ([its decision records](https://github.com/thomaswening/skip-the-fluff/tree/main/docs/adr)).
This record reuses those choices where they fit.

## Decision

**abendkasse is written in Kotlin with [Jetpack Compose](../glossary.md#jetpack-compose), keeps its data in [Room](../glossary.md#room) and [DataStore](../glossary.md#datastore), draws the PDF with Android's built-in PDF drawing and fills the Word file from a template. It runs on Android 10 and later. Every pull request shows the changed screens and the invoice PDF as pictures.**

```mermaid
flowchart LR
  form["Form<br/>(Compose)"] --> invoice["Invoice data"]
  invoice --> db[("Room database<br/>invoices, venues, clients")]
  invoice --> pdf["PDF<br/>(Android's PdfDocument)"]
  invoice --> docx["Word file<br/>(.docx template)"]
  pdf --> save["Android save dialog<br/>e.g. Google Drive"]
  pdf --> mail["Android email step<br/>e.g. Gmail"]
  db -.-> backup["Android automatic backup<br/>(database and settings only)"]
```

1. **Kotlin, Gradle, one module, as in Skip the Fluff.** As its [record on structure and build](https://github.com/thomaswening/skip-the-fluff/blob/main/docs/adr/0006-structure-and-build.md) describes: one Gradle module `app/`, one package per building block under `io.github.thomaswening.abendkasse`, library versions in `gradle/libs.versions.toml`, built on Microsoft OpenJDK 21.
   Architecture tests with [Konsist](../glossary.md#konsist) check the few dependency rules, above all that nothing uses the network.
   The application ID `io.github.thomaswening.abendkasse` never changes.
2. **Screens in Jetpack Compose.** Compose describes screens in Kotlin code, roughly what XAML does in markup.
   It is Google's recommended way to build Android screens.
3. **Data in Room, settings in DataStore.** Room is Android's SQLite library, comparable to Entity Framework Core.
   It holds the invoices, the record of issued numbers, [venues](../glossary.md#venue) and [clients](../glossary.md#client).
   DataStore holds the [profile](../glossary.md#profile) and the switches of [REQ-015](../requirements.md#req-015) and [REQ-047](../requirements.md#req-047).
   The invoice data records the tax case, net amount, VAT rate and VAT amount ([REQ-030](../requirements.md#req-030)), and for an hourly fee the rate and the hours ([REQ-048](../requirements.md#req-048)).
4. **Backup by Android.** Android's automatic backup includes the database and DataStore.
   It excludes abendkasse's own PDF copies ([REQ-025](../requirements.md#req-025)).
   The export file of [REQ-025](../requirements.md#req-025) is one JSON file of the same data.
5. **The PDF is drawn with Android's built-in `PdfDocument`.** abendkasse draws text and lines on an A4 page, like drawing with `System.Drawing` on a page that is saved as a PDF.
   It uses the Noto Sans font from the share and PDF spike, embedded in the PDF.
   IF a test shows that the font is not embedded, THEN PDFBox for Android replaces it, under this record.
6. **The Word file is filled from a `.docx` template.** A `.docx` file is a zip of XML files.
   abendkasse ships a template built to look like the PDF and replaces its placeholders in the XML, without a library.
   The Word file has the same content as the PDF; its layout is close but not identical ([REQ-043](../requirements.md#req-043) is reworded so).
7. **Save and send through Android.** Saving opens Android's save dialog (the Storage Access Framework, `ACTION_CREATE_DOCUMENT`).
   Sending opens Android's send step (`ACTION_SEND`) with recipient, subject, body and the PDF attached, handed over through a `FileProvider`.
   Both are like `Process.Start` with a verb: Android picks the app.
8. **No network permission.** The manifest declares no `INTERNET` permission.
   A CI check fails the build if the [merged manifest](../glossary.md#merged-manifest) of the [APK](../glossary.md#apk) contains it ([REQ-024](../requirements.md#req-024)).
9. **Android 10 and later.** `minSdk` is 29, as in Skip the Fluff's [record on the minimum Android version](https://github.com/thomaswening/skip-the-fluff/blob/main/docs/adr/0004-minimum-android-10.md).
10. **Pictures as evidence in every pull request.** CI renders the changed Compose screens to images on the build machine, without a phone, using [Roborazzi](../glossary.md#roborazzi) screenshot tests.
    A test generates the invoice PDF from invented data.
    Both are attached to the CI run and shown in the pull request's demo report.
11. **Releases as in Skip the Fluff.** A GitHub Actions job builds and signs the APK when a release is created, in a `release` environment that needs Thomas's approval.
    abendkasse has its own signing key, generated and backed up by Thomas as in Skip the Fluff's [record on its signing key](https://github.com/thomaswening/skip-the-fluff/blob/main/docs/adr/0005-signing-key.md).

The requirements change with this record (version 0.11): [OPEN-G](../requirements.md#open-g) is recorded, and [REQ-043](../requirements.md#req-043) says "the same content and a close layout".

## Alternatives considered

- **XML layouts (Android views):** the older way to draw screens, closest to XAML.
  Most tutorials still show it, but Google recommends Compose.
  Compose screens are also easier to render to pictures on the build machine.
- **.NET for Android or Flutter:** one language Thomas knows, or one codebase for a later desktop version ([REQ-044](../requirements.md#req-044)).
  Set aside because Thomas does not review the code.
  Skip the Fluff also has a working Kotlin build and release already.
  A desktop version can later reuse the Compose screens through Compose Multiplatform.
- **A PDF library from the start (PDFBox for Android, OpenPDF):** more control, but one more dependency to keep up to date.
  Android's built-in drawing is enough for one page with a table; the library stays the fallback of point 5.
- **A Word library (docx4j, Apache POI):** heavy and slow on a phone.
  The template needs no library, at the cost of a second layout to keep close to the PDF's.
- **One layout engine for both PDF and Word, for identical output:** would need converting Word to PDF on the phone.
  Thomas accepted a close layout instead (17 December 2026).
- **Only DataStore, no database:** enough for settings, but invoices and venues are lists that grow and are searched later ([REQ-045](../requirements.md#req-045)).
- **Android 13 and later:** slightly simpler, but a spare or older phone could not install the app.

## Consequences

- Easier: the build, structure and release follow Skip the Fluff, so most of its CI and documentation can be copied.
- Easier: Thomas judges each pull request from pictures of the screens and the real invoice PDF, not from code.
- Easier: no network permission makes [REQ-024](../requirements.md#req-024) checkable by machine.
- Harder: the PDF and the Word file are two layouts. A change to one needs the same change to the other.
- Harder: Room needs a migration for each change to the stored data. A test checks that an older database still opens.
- Follow-up (the [first release](../glossary.md#first-release)'s first phase): set up the empty app with this structure, the CI jobs (build, tests, architecture tests, the manifest check, screenshots, the PDF test) and the docs check's source and test globs.
- Follow-up: Thomas generates abendkasse's signing key before the first release.
