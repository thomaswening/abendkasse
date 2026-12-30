# abendkasse: Implementation Roadmap
Draft | 30 December 2026 | Based on [requirements](requirements.md) v0.42

This roadmap says in which order the [first release](glossary.md#first-release) is built.
Each phase is split into slices.
A slice is one pull request that Thomas can judge in a ten-minute demo, without reading code.
How the app is built is decided in [ADR-0002](adr/0002-native-android-app-structure-and-build.md); this roadmap only orders the work.

## Principles

- **Risky foundations first.** The parts that could invalidate the rest come first: a build that proves the app has no network permission, and a PDF with its font embedded.
  Everything after them depends on both.
- **Every phase ends with something runnable.** Each slice leaves an app that installs and starts, with pictures of what changed.
- **Open decisions are resolved just before the phase that needs them.** All of them are resolved already (see [open decisions by phase](#open-decisions-by-phase)).
- **Guardrails are verified automatically on every change.** From the first slice on, CI builds the app, runs the tests and checks that the manifest has no `INTERNET` permission ([REQ-024](requirements.md#req-024)).
  Each slice adds tests for its requirements, tagged with their IDs.
- **Two requirements constrain every phase.** Item text, units and tax handling are data, not code ([REQ-003](requirements.md#req-003), [REQ-030](requirements.md#req-030)).
  The repository, its examples and its tests use invented data only ([REQ-024](requirements.md#req-024)).

## Where the project stands

Updated after each completed slice, in that slice's own pull request.
As of 30 December 2026:

| Phase | State | Finished |
|---|---|---|
| [0: Foundations](#phase-0-foundations) | done | 17 December 2026 |
| [1: Invoice PDF](#phase-1-invoice-pdf) | done | 17 December 2026 |
| [2: Profile and stored data](#phase-2-profile-and-stored-data) | done | 19 December 2026 |
| [3: Invoice flow](#phase-3-invoice-flow) | done | 22 December 2026 |
| [4: List, correction and Word export](#phase-4-list-correction-and-word-export) | slices 4.1 to 4.3 done; 4.4 waits until after v0.1.0 | |
| [5: Signed release](#phase-5-signed-release) | in progress: slices 5.1 and 5.2 built; v0.1.0 itself is the last step | |

Next: the [first release](#first-release-v010), v0.1.0.
The Word export (slice 4.4, [REQ-043](requirements.md#req-043)) comes after the release (decided by Thomas, 30 December 2026).

```mermaid
flowchart LR
  p0["Phase 0<br/>done"] --> p1["Phase 1<br/>done"]
  p1 --> p2["Phase 2<br/>done"]
  p2 --> p3["Phase 3<br/>done"]
  p3 --> p4["Phase 4<br/>slices 4.1 to 4.3<br/>done"]
  p4 --> p5["Phase 5<br/>in progress"]
  p5 --> word["Slice 4.4<br/>Word export<br/>after v0.1.0"]
  classDef done fill:#2e7d32,color:#fff
  classDef doing fill:#f9a825,color:#000
  class p0,p1,p2,p3,p4 done
  class p5 doing
```

## How each slice is reviewed (client mode)

Thomas reviews the behaviour of each slice, not its code.
Every slice's pull request opens with a demo report:

1. **Test build:** the direct link to the [APK](glossary.md#apk) of the newest commit.
   CI writes this section at the top of the description and keeps it current ([development notes](development.md#test-build-link)).
2. **Smoke test:** which build to install, then five to ten numbered steps for the phone, each with the result Thomas should see.
   The steps cover what the slice changed and the two or three edge cases a user is most likely to hit, with invented data.
   This is Thomas's main check of the behaviour.
   A step he finds wrong is fixed in the next review round.
   A gap he finds gets a step of its own.
3. **Requirements delivered**, each with the screenshots of the screens it changes and, where it touches the invoice, the generated PDF as a picture.
   CI renders both on the build machine: the screens with [Roborazzi](glossary.md#roborazzi), the PDF from invented data.
4. **What CI verified:** the checks and the tests that ran, named by requirement.
5. **What was not verified:** what only a phone or a person can check, for example how Gmail shows the attachment.
6. **What Claude decided alone:** details below the level of the requirements, such as a label or the order of fields, as a list Thomas can veto.
7. **What needs Thomas:** a question, a decision or an action, such as generating the [signing key](glossary.md#signing-key).

Every code file of a slice is in the **skip** tier of the attention table: CI vouches for it.
The demo report, and any change to a document under `docs/`, is what Thomas reads.
Thomas merges each slice himself after the demo.
A change of behaviour that the requirements do not cover goes into a requirements pull request first.

```mermaid
flowchart TD
  next(["Next slice from this roadmap"]) --> build["Claude builds the slice on a branch"]
  build --> ci{"CI green?"}
  ci -- "no" --> fix["Claude fixes the build or the tests"]
  fix --> ci
  ci -- "yes" --> report["Pull request opens with the demo report"]
  report --> demo["Thomas installs the test build,<br/>runs the smoke test and reads the demo"]
  demo --> ok{"Demo OK?"}
  ok -- "yes" --> merge["Thomas merges"]
  merge --> next
  ok -- "changes needed" --> req{"Does the change<br/>alter a requirement?"}
  req -- "no" --> build
  req -- "yes" --> reqpr["Requirements pull request,<br/>reviewed line by line"]
  reqpr --> build
```

## Phases at a glance

```mermaid
flowchart LR
  p0["Phase 0<br/>Foundations"] --> p1["Phase 1<br/>Invoice PDF"]
  p1 --> p2["Phase 2<br/>Profile and stored data"]
  p2 --> p3["Phase 3<br/>Invoice flow"]
  p3 --> p4["Phase 4<br/>List and correction"]
  p4 --> p5["Phase 5<br/>Signed release"]
  p5 --> word["Slice 4.4<br/>Word export"]
  p0 -.- m0(["First APK on the phone"])
  p3 -.- m3(["First complete invoice<br/>from a test build"])
  p5 -.- m5(["v0.1.0: Thomas's invoices<br/>from now on"])
```

## Milestone 1: the first release

### Phase 0: Foundations

The empty app and its CI.
The app has one screen: the start screen with the button "Neue Rechnung", which does nothing yet.
It is the first APK Thomas installs on his phone (decided by Thomas, 17 December 2026).
Android's app info then shows that abendkasse has no internet permission.

| Slice | Delivers | Requirements | What Thomas sees |
|---|---|---|---|
| 0.1 Empty app with CI | One Gradle module as in [Skip the Fluff](https://github.com/thomaswening/skip-the-fluff), the start screen in [Jetpack Compose](glossary.md#jetpack-compose) with its German texts kept in one place, and CI jobs for the build, the tests, the [Konsist](glossary.md#konsist) architecture tests, the manifest check and the Roborazzi screenshots. A placeholder PDF test proves the job that attaches PDFs works. | [REQ-026](requirements.md#req-026), [REQ-024](requirements.md#req-024), [REQ-009](requirements.md#req-009) (screen texts) | The start screen as a screenshot; the debug APK to install; the app info without internet permission |
| 0.2 Docs check in CI | `tools/check_docs.py` and its workflows, with the globs for Kotlin sources and tests, so that requirement tags in code and tests are checked. | none (tooling) | A green docs check on the pull request |

- Requirements: [REQ-024](requirements.md#req-024), [REQ-026](requirements.md#req-026), [REQ-009](requirements.md#req-009)
- Resolves: nothing
- Needs: nothing

[REQ-031](requirements.md#req-031) is already met: the repository is public under GPL-3.0.

### Phase 1: Invoice PDF

The invoice itself, before any screen that fills it.
A test generates the PDF from invented data on the build machine.
It checks that Noto Sans is embedded and that two runs give the same PDF ([REQ-017](requirements.md#req-017)).
That test decides the fallback of [ADR-0002](adr/0002-native-android-app-structure-and-build.md) point 5: IF the font is not embedded, THEN PDFBox for Android replaces Android's PDF drawing within this phase.
Thomas compares the rendered PDF with his [reference invoice](glossary.md#reference-invoice), which stays private.

| Slice | Delivers | Requirements | What Thomas sees |
|---|---|---|---|
| 1.1 PDF from invented data | The invoice data with its tax case, net amount, VAT rate and VAT amount; the A4 layout with header, window address, number and date, item table, the small-business note, closing line and footer; German date and amount formats. | [REQ-005](requirements.md#req-005), [REQ-008](requirements.md#req-008), [REQ-009](requirements.md#req-009) (invoice), [REQ-017](requirements.md#req-017), [REQ-018](requirements.md#req-018), [REQ-030](requirements.md#req-030) | The PDF as a picture and as a file; the test result for the embedded font |
| 1.2 Item line and fee | The item line from a template and the [gig data](glossary.md#gig-data), with both dates for a gig past midnight; the fee from an hourly rate to the minute. | [REQ-006](requirements.md#req-006), [REQ-007](requirements.md#req-007), [REQ-048](requirements.md#req-048) (calculation) | PDFs of three invented gigs: an evening gig, a gig past midnight, an hourly gig from 23:00 to 05:30 |

- Requirements: [REQ-005](requirements.md#req-005) to [REQ-009](requirements.md#req-009), [REQ-017](requirements.md#req-017), [REQ-018](requirements.md#req-018), [REQ-030](requirements.md#req-030), [REQ-048](requirements.md#req-048)
- Resolves: nothing ([OPEN-G](requirements.md#open-g) is recorded; this phase only tests its fallback)
- Needs: nothing

### Phase 2: Profile and stored data

Where the data lives, and the first screens that fill it.
The requirements put the [profile](glossary.md#profile) setup here: on first start, the app leads through it before the list ([REQ-046](requirements.md#req-046)).
An invoice can only be refused for a missing detail once a profile exists ([REQ-016](requirements.md#req-016)).
The setup also gives this phase something Thomas can see.

| Slice | Delivers | Requirements | What Thomas sees |
|---|---|---|---|
| 2.1 Profile on first start | The setup on first start, stored in [DataStore](glossary.md#datastore): name, stage name, address, contact, one of the three tax numbers, bank details. The settings with the switches, the email templates and the file-name scheme. The PDF of Phase 1 now uses the stored profile. | [REQ-046](requirements.md#req-046) (first start), [REQ-010](requirements.md#req-010), [REQ-005](requirements.md#req-005) (i), [REQ-016](requirements.md#req-016) (profile) | Screenshots of the setup, including the message for a missing tax number; an APK |
| 2.2 Database and counter | [Room](glossary.md#room) tables for invoices, issued numbers, [venues](glossary.md#venue) and [clients](glossary.md#client); the next [invoice number](glossary.md#invoice-number) per year; a test that an older database still opens. | [REQ-012](requirements.md#req-012), [REQ-030](requirements.md#req-030) (stored) | The tests by name, as a plain-English list; no new screen |
| 2.3 Backup, export, delete | Android's backup with the database and settings but without the PDF copies; export to one JSON file and import; deleting all data. | [REQ-025](requirements.md#req-025), [REQ-041](requirements.md#req-041), [REQ-042](requirements.md#req-042) (delete all) | A sample export file of invented data; the try-it path export, uninstall, reinstall, import |

- Requirements: [REQ-005](requirements.md#req-005), [REQ-010](requirements.md#req-010), [REQ-012](requirements.md#req-012), [REQ-016](requirements.md#req-016), [REQ-025](requirements.md#req-025), [REQ-030](requirements.md#req-030), [REQ-041](requirements.md#req-041), [REQ-042](requirements.md#req-042), [REQ-046](requirements.md#req-046)
- Resolves: nothing
- Needs: nothing

### Phase 3: Invoice flow

The form, the one button and everything after it, as decided in [OPEN-I](requirements.md#open-i).
At the end of this phase a test build makes a complete invoice: form, preview, save dialog, email.
The list on the start screen shows the new invoice in this phase already, because the app returns to it after saving ([REQ-046](requirements.md#req-046)).
Opening an entry comes in Phase 4.
The button that generates comes with the input checks in slice 3.2, so that the checks have their trigger; slice 3.3 adds what follows it (decided by Thomas, 19 December 2026).

After trying slice 3.3, Thomas added the drafts and the form in two parts, and put both before the email step (22 December 2026).
Drafts come first because losing input is unacceptable to him.
The form is split before the email step, so that the field for the client's email address is built once, in its final place.

After trying slice 3.6, Thomas added slice 3.7: the email address of a stored client could not be seen or changed before the editors for venues and clients (22 December 2026).
After trying slice 3.7, he found it too much for a rare case: too many questions inside an invoice.
Slice 3.8 takes the changed recipient out again and keeps the line that shows it.
It follows one rule, decided by Thomas on 22 December 2026: an invoice uses venues and clients and may create new ones, but never changes stored ones ([REQ-011](requirements.md#req-011)).

Before the editors, Thomas settled what a venue holds (22 December 2026).
Nobody owns the client or the fee of a gig, so abendkasse looks up the last time instead of storing defaults ([REQ-015](requirements.md#req-015)).
Slice 3.9 builds that, and the editors of slice 4.1 get smaller by it.

| Slice | Delivers | Requirements | What Thomas sees |
|---|---|---|---|
| 3.1 The form | Venue field with known venues, most recent first; city and client fields for a new venue; event name, date and times with their defaults; the item line, editable by tapping it; the invoice date. | [REQ-014](requirements.md#req-014), [REQ-011](requirements.md#req-011) (new venue), [REQ-013](requirements.md#req-013), [REQ-015](requirements.md#req-015) (date), [REQ-006](requirements.md#req-006) (editing) | Screenshots of the form empty, with a known venue and with a new venue |
| 3.2 Number and fee | The number field, checked while typing; flat fee or hourly rate with the calculated fee and the "keep for this venue" box; the button "Rechnung erstellen" with the input checks and the question for an item line that leaves out the gig data. Until 3.3, a passed check ends with a note that the preview and saving come next. | [REQ-038](requirements.md#req-038), [REQ-048](requirements.md#req-048) (form), [REQ-016](requirements.md#req-016), [REQ-006](requirements.md#req-006) (question) | Screenshots of each error message under its field |
| 3.3 Preview and save | The button of 3.2 leads on: the preview while its switch is on; Android's save dialog with the proposed file name; abendkasse's own copy; a cancelled save uses no number; the retention notice on the first save; the new invoice in the list. | [REQ-047](requirements.md#req-047), [REQ-019](requirements.md#req-019), [REQ-020](requirements.md#req-020), [REQ-021](requirements.md#req-021) (notice), [REQ-033](requirements.md#req-033) (rows), [REQ-027](requirements.md#req-027) | Screenshots of the preview and the list; the try-it path to save a test invoice into a Drive folder |
| 3.4 Drafts | Every entry kept at once; the section "Entwürfe" on the start screen; deleting with undo; leaving the form without a question; a gig in the future prepared as a draft; the number, date and rate of a draft finished later; drafts in the backup, the export and "Alle Daten löschen". | [REQ-051](requirements.md#req-051), [REQ-052](requirements.md#req-052), [REQ-053](requirements.md#req-053), [REQ-050](requirements.md#req-050), [REQ-025](requirements.md#req-025) (drafts), [REQ-041](requirements.md#req-041) (drafts), [REQ-042](requirements.md#req-042) (drafts) | Screenshots of the start screen with drafts and of a changed rate; the smoke test closes abendkasse in the middle of an invoice and finds everything again |
| 3.5 Form in two parts | Part 1 for the gig, part 2 for the invoice, a screen of its own for a new venue; "Weiter" checks part 1; one question that lists all notes after "Rechnung erstellen". | [REQ-014](requirements.md#req-014) (two parts), [REQ-016](requirements.md#req-016) ("Weiter", question), [REQ-006](requirements.md#req-006) (question), [REQ-052](requirements.md#req-052) (a draft opens at the part where it was left), [REQ-053](requirements.md#req-053) (changed rate in the question) | Screenshots of both parts, of the screen for a new venue and of the question with several notes |
| 3.6 Email and shortcuts | Android's email step with recipient, subject, body and the PDF attached; the client's email address, on the screen for a new venue; pre-filling from the last invoice per venue by switch; "Neue Rechnung" on a long press of the app icon. | [REQ-022](requirements.md#req-022), [REQ-023](requirements.md#req-023), [REQ-015](requirements.md#req-015) (pre-fill), [REQ-046](requirements.md#req-046) (shortcut), [REQ-001](requirements.md#req-001) | The try-it path from the gig data to an open Gmail draft, sent to Thomas himself |
| 3.7 Recipient of a stored client | The recipient of the email, shown for a stored client in the form; changing, adding or emptying it for this invoice; a tick that keeps it for the client; drafts that keep it. | [REQ-023](requirements.md#req-023), [REQ-016](requirements.md#req-016) (check) | Screenshots of part 1 with, without and with a changed address |
| 3.8 Recipient only shown | The recipient on part 1 as one plain line, for stored and new venues; no dialog and no tick any more; drafts that had a recipient of their own follow the stored client again. | [REQ-011](requirements.md#req-011) (an invoice changes nothing stored), [REQ-023](requirements.md#req-023), [REQ-016](requirements.md#req-016) (check) | Screenshots of part 1 for a stored and a new venue |
| 3.9 Client and fee from the last time | The field "Rechnung an" for a stored venue, filled in from its last invoice and changeable; the fee of the client's last invoice, with a line that names the gig it is from; no box to keep a rate, no rate and no client stored with a venue; older data and exports linked to their clients. | [REQ-011](requirements.md#req-011), [REQ-014](requirements.md#req-014) (client), [REQ-015](requirements.md#req-015) (client and fee), [REQ-048](requirements.md#req-048), [REQ-053](requirements.md#req-053), [REQ-023](requirements.md#req-023), [REQ-041](requirements.md#req-041) (older data) | Screenshots of part 1 with another client, and of a fee with the gig it is from |

- Requirements: [REQ-001](requirements.md#req-001), [REQ-006](requirements.md#req-006), [REQ-011](requirements.md#req-011), [REQ-013](requirements.md#req-013) to [REQ-016](requirements.md#req-016), [REQ-019](requirements.md#req-019) to [REQ-023](requirements.md#req-023), [REQ-027](requirements.md#req-027), [REQ-033](requirements.md#req-033), [REQ-038](requirements.md#req-038), [REQ-046](requirements.md#req-046) to [REQ-048](requirements.md#req-048), [REQ-050](requirements.md#req-050) to [REQ-053](requirements.md#req-053); for drafts also [REQ-025](requirements.md#req-025), [REQ-041](requirements.md#req-041), [REQ-042](requirements.md#req-042)
- Resolves: nothing
- Needs: nothing

### Phase 4: List, correction and Word export

What happens to an invoice after it is sent, and the upkeep of venues and clients.
The editors for venues and clients come first (decided by Thomas, 22 December 2026).
Since slice 3.8, an invoice no longer changes a stored client, so until slice 4.1 a wrong address or email could not be corrected at all.

Since slice 3.9, a [venue](glossary.md#venue) is only a name and a city, so the editors hold nothing about fees or who pays.

They also settle one gap: two venues with the same name in different cities, such as "Stadthalle" in Kiel and in Lübeck, can both be stored.

Event names stay plain text in the invoice and are not stored as things of their own (decided by Thomas, 22 December 2026).

**Before slice 4.1, Thomas and Claude talked through real cases** (decided by Thomas, 22 December 2026; done 24 December 2026).
This is a short round, because the real gigs behind slice 3.9 already settled what a venue holds.
Each case was followed through all four slices.
What it changed is in the requirements since version 0.36.

| Case | What came out of it |
|---|---|
| a wrong address or email noticed after the invoice was sent | the [client](glossary.md#client) editor also opens from an invoice (4.1); a correction takes the client as stored now (4.3) |
| a wrong fee noticed after a later invoice was already written | correcting only the latest invoice is not enough: any invoice can be corrected (4.3, [REQ-039](requirements.md#req-039)) |
| an invoice that had to be changed in Word | the Word export stays (4.4, [REQ-043](requirements.md#req-043)); travel and hotel costs are the likely reason, see below |

| Slice | Delivers | Requirements | What Thomas sees |
|---|---|---|---|
| 4.1 Venues and clients | Editing a venue (name, city) and a client (name, address, email) in editors of their own; the client's also opens from an invoice. Two venues with the same name in different cities. Deleting either while their invoices stay in the list and open drafts keep their last details. | [REQ-011](requirements.md#req-011) (editing), [REQ-042](requirements.md#req-042) (deleting), [REQ-053](requirements.md#req-053) (edited or deleted venue) | Screenshots of the edit screens; the list after deleting a venue |
| 4.2 Opening an invoice | Tapping an entry opens its PDF from abendkasse's own copy, with "send again" and "save again" below it. A missing copy, for example after a restored backup, is created again, and the screen says so. "Alle Daten löschen" also deletes the copies. | [REQ-033](requirements.md#req-033), [REQ-042](requirements.md#req-042) (copies) | Screenshots of an opened invoice and its actions |
| 4.3 Correcting an invoice | Correct and regenerate any invoice, under the same number by default or under the next one. The client's stored address can be changed on the way. | [REQ-039](requirements.md#req-039) | The PDF before and after a correction; the list in both cases |
| 4.4 Word export (after v0.1.0) | The `.docx` filled from the template, saved through the save dialog. | [REQ-043](requirements.md#req-043) | The Word file next to the PDF of the same invented invoice; the try-it path to open it in Word on the laptop |

Slice 4.3 had two questions to settle first (decided by Thomas, 26 December 2026, after trying a click dummy):

- **Wording of a correction.** Must a corrected invoice say that it replaces the first one?
  The law asks for a clear reference to the first one and prescribes no wording ([check of 25 December 2026](spikes/2026-12-25-correction-rules.md)).
  The title is "Berichtigte Rechnung", with the line "Ersetzt die Rechnung 2026-014 vom 21.12.2026." below it.
  An invoice that was never sent does without both.
- **Its date.** It starts as the day of the correction, and the [performer](glossary.md#performer) can change it.

Trying the slice added two rules (decided by Thomas, 30 December 2026): only the newest invoice in a row of corrections can be corrected.
A correction that would change nothing on the invoice is refused.

**The Word export waits until after v0.1.0** (decided by Thomas, 30 December 2026).
It is a SHOULD, and a signed release for real invoices matters more.

**After v0.1.0, travel and hotel costs are looked at again** (Thomas, 24 December 2026; moved behind the release on 30 December 2026, because the next gig has none).
They have not come up on an invoice yet, but probably will.
Until then, abendkasse has no place for them ([REQ-036](requirements.md#req-036)).

- Requirements: [REQ-011](requirements.md#req-011), [REQ-033](requirements.md#req-033), [REQ-039](requirements.md#req-039), [REQ-042](requirements.md#req-042), [REQ-043](requirements.md#req-043), [REQ-053](requirements.md#req-053)
- Resolves: nothing
- Needs: nothing

### Phase 5: Signed release

The release pipeline comes last (decided by Thomas, 17 December 2026).
Until then, every APK is a test build signed with a throwaway debug key.
Moving from a test build to the signed release means reinstalling, which loses the test data unless it is exported first ([REQ-025](requirements.md#req-025)).
So Thomas's real invoices start with v0.1.0.
In this phase, Thomas generates abendkasse's signing key, backs it up and enters it on GitHub ([ADR-0003](adr/0003-signed-releases-from-a-tag.md)).

| Slice | Delivers | Requirements | What Thomas sees |
|---|---|---|---|
| 5.1 Signed release in CI | A release job started by a version tag: it builds the APK, then signs and publishes it in a `release` environment that needs Thomas's approval. Skip the Fluff had decided on such a job but not built it. | [REQ-028](requirements.md#req-028) | Pictures of the release build on an emulator; the approval step with v0.1.0 itself |
| 5.2 README and notices | The README's privacy note, the statement that abendkasse is not tax advice, in the README and in the app, and the retention notice in the documentation. | [REQ-042](requirements.md#req-042) (note), [REQ-032](requirements.md#req-032), [REQ-021](requirements.md#req-021) (documentation) | The README; a screenshot of the notice in the app |

- Requirements: [REQ-021](requirements.md#req-021), [REQ-028](requirements.md#req-028), [REQ-032](requirements.md#req-032), [REQ-042](requirements.md#req-042)
- Resolves: nothing
- Needs: nothing

### First release (v0.1.0)

v0.1.0 is the first signed release, published on the GitHub releases page with Thomas's approval.
It covers sections 1 to 9 of the requirements for Thomas's case: one DJ under the [small-business rule](glossary.md#small-business-rule) ([REQ-002](requirements.md#req-002)).
Thomas installs it and makes his own invoices with it from then on, instead of his Word template.
Its logo and app icon are done, made with the `logo-design` skill ([pull request #31](https://github.com/thomaswening/abendkasse/pull/31), 19 December 2026).

Not in it: the Word export ([REQ-043](requirements.md#req-043)), which follows after it, everything [REQ-004](requirements.md#req-004) leaves out and section 10 lists, such as search, VAT, a rounding rule for hourly fees or a fixed Drive folder.

### After v0.1.0

Thomas's list from trying the test build (30 December 2026).
Each point gets its requirement before it is built.
Their order is not decided yet.

- **Send an invoice to WhatsApp too.** Some invoices go to the client by WhatsApp, not by email.
  Today, abendkasse only offers email apps ([REQ-022](requirements.md#req-022)).
  Until then: share the saved PDF from the phone's file app or Google Drive.
- **The performer's name below the email.** The standard text ends with "Mit freundlichen Grüßen" and no name ([REQ-022](requirements.md#req-022)).
  Until then: add the name to the email text in the settings.
- **A phone number that is easy to read.** The invoice shows the number as it was typed ([REQ-005](requirements.md#req-005)).
  Groups of digits, such as "+49 171 39200 12", are easier to type off.
  Until then: type the spaces in the profile.
- **Several stage names.** A performer can play under more than one name.
  The [profile](glossary.md#profile) holds only one.
- **A website on the invoice.** The header shows an email address and a phone number, but no website ([REQ-005](requirements.md#req-005)).
  It needs a field in the profile, in the copy each invoice keeps, in the export file and in the PDF.

### Later ideas

Taken up only if the need arises (Thomas, 22 December 2026):

- **Use an invoice as a template.** A new invoice takes everything from an earlier one except its number and its dates.
  It would be one button on an opened invoice (slice 4.2), without named templates.

## Open decisions by phase

None remain.
Every open decision in the requirements is resolved or recorded ([section 11](requirements.md#open-decisions)).
A decision that comes up while building a slice is added there first, with a **Needed by** note that names its phase.

| Decision | Needed before |
|---|---|
| none | — |
