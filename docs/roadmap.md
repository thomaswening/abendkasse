# abendkasse: Implementation Roadmap
Draft | 30 December 2026 | Based on [requirements](requirements.md) v0.44

This roadmap says what is built next, and in which order.
The [first release](glossary.md#first-release), v0.1.0, is out since 30 December 2026.
The work is split into slices.
A slice is one pull request that Thomas can judge in a ten-minute demo, without reading code.
How the app is built is decided in [ADR-0002](adr/0002-native-android-app-structure-and-build.md); this roadmap only orders the work.

## Principles

- **Every slice ends with something runnable.** Each slice leaves an app that installs and starts, with pictures of what changed.
- **Open decisions are resolved just before the slice that needs them** (see [open decisions](#open-decisions)).
- **Guardrails are verified automatically on every change.** From the first slice on, CI builds the app, runs the tests and checks that the manifest has no `INTERNET` permission ([REQ-024](requirements.md#req-024)).
  Each slice adds tests for its requirements, tagged with their IDs.
- **Two requirements constrain every slice.** Item text, units and tax handling are data, not code ([REQ-003](requirements.md#req-003), [REQ-030](requirements.md#req-030)).
  The repository, its examples and its tests use invented data only ([REQ-024](requirements.md#req-024)).

## Where the project stands

Updated after each completed slice, in that slice's own pull request.
As of 30 December 2026:

| Milestone | State | Finished |
|---|---|---|
| [1: The first release](#milestone-1-the-first-release) | done: [v0.1.0](https://github.com/thomaswening/abendkasse/releases/tag/v0.1.0) | 30 December 2026 |
| [2: Everyday use](#milestone-2-everyday-use) | in progress: slices 6.1 and 6.2 done | |

Next: slice 6.3, the details on the invoice and in the email (Claude's proposal).

## How each slice is reviewed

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
7. **What needs Thomas:** a question, a decision or an action.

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

## Milestone 2: everyday use

What Thomas noticed while trying the test build and setting up his [profile](glossary.md#profile) in v0.1.0 (30 December 2026).
Each slice gets its requirement before it is built.
A slice that changes where the [performer](glossary.md#performer) does something is tried as a click dummy first.

### Phase 6: Everyday use

Thomas decided on 30 December 2026 that 6.2 comes first and 6.1 second.
The order of the others is Claude's proposal.

| Slice | Delivers | Why | Until then |
|---|---|---|---|
| 6.2 User documentation (done, 30 December 2026) | A [tutorial](user/tutorials/first-invoice.md) with pictures that leads to the first invoice. How-to guides for single tasks: [installing and updating](user/how-to/install-and-update.md), [correcting an invoice](user/how-to/correct-an-invoice.md), [moving to a new phone](user/how-to/move-to-a-new-phone.md), [sending by WhatsApp](user/how-to/send-by-whatsapp.md). | v0.1.0 is public, and all documents so far were for building the app, none for using it. | |
| 6.1 Send with any app (done, 30 December 2026) | After saving, the performer chooses: by email, with another app such as WhatsApp, or later. An opened invoice offers the same ([REQ-022](requirements.md#req-022), [REQ-033](requirements.md#req-033)). | Thomas sends invoices by WhatsApp to people he knows and by email to those he does not. The slice was planned for WhatsApp only. Android's share menu covers every app. | |
| 6.3 Profile details | The performer's name below the email. A phone number in groups of digits, such as "+49 171 39200 12". A website in the invoice's header. An IBAN shown in groups of four while it is typed. | The email ends with "Mit freundlichen Grüßen" and no name. A number without spaces is hard to type off ([REQ-005](requirements.md#req-005)). The invoice groups the IBAN already, the field does so only after saving. | add the name to the email text in the settings; type the spaces in the profile |
| 6.4 Review at the end of the setup | A first step that says which invoices abendkasse is for. A last step that shows everything typed in, before the setup ends ([REQ-046](requirements.md#req-046)). | A typing mistake in the name, the address or the phone number would reach every invoice. A mistyped IBAN is refused already. | check the profile in the settings |
| 6.5 Colours | Colours of abendkasse's own, taken from its icon, instead of Android's standard ones. | The screens look tidy but lifeless. | |
| 6.6 Logo and stage names | A logo on the invoice ([REQ-035](requirements.md#req-035)). Several stage names. | A performer can play under more than one name. The two belong together if each name has its own logo. | change the stage name in the profile |
| 6.7 Travel and hotel costs | A place for them on the invoice ([REQ-036](requirements.md#req-036)). | They will probably come up. Moves forward as soon as a gig has them. | |
| 6.8 English in the app | The screens in English as well as German ([REQ-009](requirements.md#req-009)). The invoice stays in German. | Some performers in Germany do not speak German well. Late in the order, so that the texts of the slices before it are translated once. | |
| 6.9 Word export | The `.docx` filled from the template ([REQ-043](requirements.md#req-043)), planned as slice 4.4 before. | It is a way out for what abendkasse cannot do. Slice 6.7 may make it unnecessary. | |

Before slice 6.6, Thomas is asked for real cases: whether each stage name has its own logo, email address or bank details.

**Outside the app: choosing a test build.**
The [test-build release](development.md#test-build-release) holds only the newest build.
With two pull requests open, the one built last replaces the other, and Android refuses to go back to a lower version.
Building a chosen branch again on demand would give it the highest version, so [Obtainium](glossary.md#obtainium) would offer it.
Not decided yet.

### Later ideas

Taken up only if the need arises:

- **A fixed folder for the PDFs** (Thomas, 30 December 2026), without the save dialog each time ([REQ-040](requirements.md#req-040)).
  To be investigated at some point; the save dialog stays for now.
  A folder on the phone is possible.
  Whether Google Drive offers one has to be tried on a phone.
- **A guided tour in the app** (Thomas, 30 December 2026).
  The tutorial of slice 6.2 comes first. It shows where someone new gets stuck.
- **Invoices in English** (Thomas, 30 December 2026), for a [client](glossary.md#client) in Germany who works in English.
  The law does not ask for German, but the tax office can ask for a translation ([§87 (2) AO](https://www.gesetze-im-internet.de/ao_1977/__87.html)).
  The note on the [small-business rule](glossary.md#small-business-rule) and the legal terms would need a checked translation.
- **Use an invoice as a template** (Thomas, 22 December 2026). A new invoice takes everything from an earlier one except its number and its dates.
  It would be one button on an opened invoice (slice 4.2), without named templates.

## Milestone 1: the first release

Built from 17 to 30 December 2026 in six phases.
What the app does is in the [requirements](requirements.md).
The plan of each phase, slice by slice, is in the [roadmap as of v0.1.0](https://github.com/thomaswening/abendkasse/blob/v0.1.0/docs/roadmap.md).

| Phase | Delivered | Finished |
|---|---|---|
| 0: Foundations | the empty app, its build and its checks | 17 December 2026 |
| 1: Invoice PDF | the PDF with its embedded font, the item line and the fee | 17 December 2026 |
| 2: Profile and stored data | the setup, the settings, the database, backup, export and deletion | 19 December 2026 |
| 3: Invoice flow | the form, the preview, saving, drafts and the email | 22 December 2026 |
| 4: List and correction | the editors for [venues](glossary.md#venue) and [clients](glossary.md#client), opening and correcting an invoice | 30 December 2026 |
| 5: Signed release | the release workflow ([ADR-0003](adr/0003-signed-releases-from-a-tag.md)), the README and the notices | 30 December 2026 |

## Open decisions

None block milestone 2.
Every open decision in the requirements is resolved or recorded ([section 11](requirements.md#open-decisions)).
A decision that comes up while building a slice is added there first, with a **Needed by** note that names its slice.
