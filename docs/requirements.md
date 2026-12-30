# abendkasse: Verifiable Product Requirements
Version: 0.44 draft | 30 December 2026

**Status:**

- The requirements of the [first release](glossary.md#first-release) are complete and built in v0.1.0: a native Android app for one [performer](glossary.md#performer), Thomas, under the [small-business rule](glossary.md#small-business-rule) of §19 [UStG](glossary.md#ustg).
  What comes next is in the [roadmap](roadmap.md#where-the-project-stands).
- The passes of 22 December 2026 add [invoice drafts](glossary.md#invoice-draft) ([REQ-051](#req-051) to [REQ-053](#req-053)), prepared invoices ([REQ-050](#req-050)), the form in two parts ([REQ-014](#req-014)) and one question about all notes ([REQ-016](#req-016)).
  They also settle that nobody owns the [client](glossary.md#client) or the fee of a gig: abendkasse looks up what the last invoice had ([REQ-011](#req-011), [REQ-015](#req-015)).
- The pass of 24 December 2026 settles how stored [venues](glossary.md#venue) and [clients](glossary.md#client) are edited, told apart and deleted ([REQ-011](#req-011), [REQ-014](#req-014), [REQ-042](#req-042)).
  It also lets any invoice be corrected, not only the latest ([REQ-039](#req-039)).
- The pass of 26 December 2026 settles how a correction works: its number, its date, what it says about the invoice it replaces, and its draft ([REQ-039](#req-039)).
- No open decision blocks the first release.
  Later capabilities are listed in [section 10](#10-later-releases) without detail.
- Open decisions are collected in [section 11](#open-decisions); how the document got here is in the [revision history](#revision-history).

## Requirement conventions

**SHALL** = mandatory for the stated release; **SHOULD** = preferred, with an acceptable documented exception; **COULD** = optional or future capability.
Each requirement has a stable ID and is never renumbered.
Conditions are expressed as **WHEN … THEN …**, **IF … THEN …**, **BEFORE …**, **WHILE …** or **AFTER …**.
**WHEN** introduces every condition or event that triggers behaviour, including a case that only sometimes holds.
**IF** introduces only a fault or error the app must survive, such as invalid input or a file that is not an export of abendkasse.
No requirement uses **MAY**: a permission is a **SHALL** with a **WHEN** condition, plus a **SHALL NOT** for every other case.
An implementation technique is not a product requirement unless explicitly stated.
Items marked **OPEN** require a decision before they can be treated as acceptance criteria.
**OUT OF SCOPE** marks a capability explicitly not required for the first release.

Each requirement starts with what it requires.
A list below it gives, where they apply, its acceptance test, an example, its rationale, the evidence behind it and who decided it when.

<a id="first-release"></a>**The first release** = the MVP: the smallest version Thomas uses on his phone for his own gig invoices instead of his Word template.

<a id="performer"></a>**Performer** = the person who played the gig and issues the invoice.
Example: a DJ who invoices a club.

<a id="profile"></a>**Profile** = the performer's fixed data: name, stage name, address, contact details, tax number, bank details, and the defaults for the item text and the email.
It is entered once and pre-fills every invoice.

<a id="client"></a>**Client** = who receives and pays the invoice (*Rechnungsempfänger*), with a postal address.
Example: the company that operates a club, such as "Example Events GmbH".

<a id="venue"></a>**Venue** = where the gig took place, with a city.
Example: "Club Example, Hamburg".
A venue has no client of its own: the same venue can be invoiced to one client today and to another next month ([REQ-011](#req-011)).
Client and venue are kept apart because the invoice goes to the client while the item text names the venue: the [reference invoice](glossary.md#reference-invoice) is addressed to a club's operating company, not to the club.

<a id="gig-data"></a>**Gig data** = what changes from one invoice to the next: the venue, the client, the event name, the date, the start and end time, and the fee, either flat or from an hourly rate ([REQ-048](#req-048)).

<a id="invoice-draft"></a>**Invoice draft** (*Entwurf*) = an invoice the performer has started and not yet saved as a PDF.
It has no [invoice number](#invoice-number) of its own.
Example: the gig of last night with the fee still missing.

<a id="invoice-number"></a>**Invoice number** = the number that identifies an invoice uniquely for the performer.
abendkasse builds it from the year of the invoice date and a counter, `YYYY-NNN` ([REQ-012](#req-012)).
Example: `2026-003`.

<a id="number-range"></a>**Number range** = a series (*Nummernkreis*) of invoice numbers, each issued once.
Example: the numbers `2026-001`, `2026-002`, … form the range for 2026.

<a id="reference-invoice"></a>**The reference invoice** = Thomas's current invoice, made from a Word template (`Rechnung_TANTE_THOMAS_Frau_Holle_2026_06_14.docx`, kept privately, not in this repository).
It is a cross-check for layout and content, not a specification.
Its personal data (address, IBAN, tax number) never appears in this repository, its examples or its tests ([REQ-024](#req-024)).

<a id="reference-platforms"></a>**Reference platform** (used by every platform requirement) = Thomas's Android phone with its current Android version and the Gmail app.
"Current" means the version installed at the time of testing.
The Word export is also opened in Microsoft Word on Thomas's Windows laptop ([REQ-043](#req-043)).

## 1. Purpose and users

<a id="req-001"></a>**REQ-001 — Purpose (SHALL).**
abendkasse SHALL turn the gig data of one gig into a finished invoice PDF, store it and hand it ready to send to the app the performer chooses ([REQ-022](#req-022)), so that the performer types only the [gig data](#gig-data) and presses one button.

- **Rationale:** writing an invoice after a gig is a small task that gets postponed because of the friction of copying fixed data, counting invoice numbers and attaching files.
  The tagline states the goal: "Gig done. Invoice sent."
- **Decided:** Thomas, in the intake, 11 November 2026; 30 December 2026 (any app, not only the email).

<a id="req-002"></a>**REQ-002 — First user: a DJ under the small-business rule (SHALL).**
The first release SHALL serve a DJ who invoices clubs and event companies in Germany under the [small-business rule](glossary.md#small-business-rule).

- **Example:** Thomas, as the DJ Tante Thomas.
- **Rationale:** it is Thomas's case.
  abendkasse is built for him first.
- **Decided:** Thomas, in the intake, 11 November 2026; confirmed 17 December 2026.

<a id="req-003"></a>**REQ-003 — Later users: other performers (COULD).**
A later release COULD serve other performers (live musicians, hosts, lighting artists) and performers who charge VAT.
The first release SHALL NOT make choices that rule them out: item text, units and tax handling are data, not code ([REQ-030](#req-030)).

- **Decided:** Thomas, 17 December 2026 (kept after the move to an app for himself).

<a id="req-004"></a>**REQ-004 — Out of scope for the first release (OUT OF SCOPE).**
For the first release, the following are out of scope:

- invoices with VAT;
- several items per invoice;
- credit notes and cancellation invoices;
- searching past invoices;
- payment tracking and reminders;
- e-invoices (XRechnung, ZUGFeRD);
- a logo or custom layout;
- languages other than German on the invoice;
- any server, account or synchronisation between devices;
- any platform other than Android, in particular iOS.

Each of these except iOS is listed in [section 10](#10-later-releases) if a later release may want it.

- **Decided:** Thomas, 17 December 2026 (iOS out of scope).

## 2. Invoice content

<a id="req-005"></a>**REQ-005 — Mandatory details (SHALL).**
Every invoice SHALL contain:

- (a) the full name and address of the performer;
- (b) the full name and address of the client;
- (c) the invoice date;
- (d) the [invoice number](#invoice-number);
- (e) the type and extent of the service;
- (f) the date of the service;
- (g) the fee;
- (h) the note that the small-business exemption applies;
- (i) one of: the tax number (*Steuernummer*), the VAT ID (*USt-IdNr.*) or the small-business ID (*Kleinunternehmer-Identifikationsnummer*).

The profile SHALL offer all three kinds of number for (i).
IF the profile has none of them, THEN abendkasse SHALL refuse to generate an invoice and SHALL say which detail is missing ([REQ-016](#req-016)).
abendkasse SHALL NOT offer the personal tax ID (*Steuer-ID*) as a substitute.

- **Rationale:** for a small business, §34a UStDV requires (a), (b), (c), (e), (g), (h) and (i).
  §14 (4) UStG, which applies to every other business, also requires (d) and (f).
  The invoice number and the service date cost nothing, so they are always shown.
- **Evidence:** the [legal check](spikes/2026-12-17-legal-check.md) of 17 December 2026.
- **Decided:** Thomas, 11 November 2026; 17 December 2026 (a number of (i) mandatory, all three kinds offered).

<a id="req-006"></a>**REQ-006 — Service description (SHALL).**
The service SHALL be described by one item line built from a template in the [profile](#profile) and the [gig data](#gig-data).
BEFORE generating, the performer SHALL be able to edit the item line of this one invoice.
The edit SHALL NOT change the template.
WHEN the gig data changes after the item line was edited, THEN the form SHALL keep the edit, SHALL say below the line that it no longer matches and SHALL offer to rebuild it from the template.
WHEN the edited item line does not contain the gig date, or a start or end time that is set, written as the form shows them, THEN the form SHALL say so below the line.
This note SHALL be part of the question before generating ([REQ-016](#req-016)).

- **Example:** the default template produces "DJ-Tätigkeit am 19.09.2026, von 23:00 Uhr bis 20.09.2026 um 01:00 Uhr, „Example Night“, Club Example, Hamburg".
  Edited to "DJ-Tätigkeit am 19.09.2026, von 23:07 Uhr …" while the start field holds 23:00, the line gets the note "Die Zeile nennt nicht das Datum oder die Zeiten des Auftritts."
  Generating then first asks "Rechnung trotzdem erstellen?".
- **Rationale:** this is the reference invoice's wording.
  It states the date of the service ([REQ-005](#req-005) (f)) without a separate field.
  Some gigs need a different wording, for example a set split in two.
  Editing the line covers that on the phone; the Word export covers bigger changes ([REQ-043](#req-043)).
  A typed line can drift from the fields, for example a time typed differently from the start field.
  A note and one question catch that without refusing a split set, which names other times on purpose.
  The invoice's own service date comes from the date field, whatever the line says ([REQ-005](#req-005) (f)).
- **Decided:** Thomas, 12 November 2026 (the editable line); 19 December 2026, after trying slice 3.1 (an edit is kept and marked when the gig data changes; a note and a question before generating when the line leaves out the gig date or times); 22 December 2026 (one question for all notes, [REQ-016](#req-016)).

<a id="req-007"></a>**REQ-007 — Gigs past midnight (SHALL).**
WHEN the end time is earlier than or equal to the start time, THEN the gig SHALL be taken to end on the following day.
An end time equal to the start time SHALL thus mean a gig of 24 hours.
The item text SHALL then name both dates.
WHEN the clocks change during the gig, THEN the item text SHALL mark its start and end time as winter time ([MEZ](glossary.md#mez)) or summer time ([MESZ](glossary.md#mesz)).

- **Example:** "von 23:00 Uhr MEZ bis 29.03.2026 um 05:30 Uhr MESZ" for a gig through the night the clocks go forward.
  A gig on any other night shows no such mark.
- **Rationale:** most club gigs end after midnight.
  The reference invoice shows such a gig.
  A gig of no length cannot happen, so equal times are read as a full day rather than refused.
  The note on long gigs of [REQ-016](#req-016) catches a slip.
  On the night the clocks change, the clock times alone do not say how long the gig lasted ([REQ-048](#req-048)).
  The marks do.
  The law calls the two times *mitteleuropäische Zeit* and *mitteleuropäische Sommerzeit* (§ 4 [EinhZeitG](https://www.gesetze-im-internet.de/me_einhg/__4.html)).
  MEZ and MESZ are their usual abbreviations, not the law's.
- **Decided:** Thomas, 17 December 2026 (the marks, in the review of slice 1.2); 20 December 2026 (equal times mean 24 hours, after trying slice 3.2).

<a id="req-008"></a>**REQ-008 — Small-business note (SHALL).**
The invoice SHALL carry the note "Gemäß § 19 UStG wird keine Umsatzsteuer berechnet (Steuerbefreiung für Kleinunternehmer)."
It SHALL show the fee as the total, with no VAT line.

- **Rationale:** the note is mandatory ([REQ-005](#req-005) (h)).
  Showing VAT under the small-business rule would make the performer owe it (§14c UStG).
- **Evidence:** §34a UStDV asks for a note that the small-business exemption applies ([legal check](spikes/2026-12-17-legal-check.md)).
  The earlier note, "Gemäß § 19 UStG wird keine Umsatzsteuer ausgewiesen.", said only that no VAT is shown.
- **Decided:** Thomas, 17 December 2026 (the wording).

<a id="req-009"></a>**REQ-009 — Language (SHALL).**
The invoice SHALL be in German, with German date and amount formats.
The app's own screens SHALL be in German in the first release.
They SHALL address the performer as *du*.
Their texts SHALL be gender-neutral: a neutral word or a paraphrase first, and the gender asterisk (*Kontoinhaber\*in*) only where neither reads naturally.
Terms of the law SHALL stay as the law writes them.
Their texts SHOULD be kept in one place, so that a later release can add English.

- **Example:** `19.09.2026`, `50,00 EUR`; "Bitte gib deinen Namen ein." on a screen.
  "Bühnenname" rather than "Künstlername", "Name auf dem Konto" rather than "Kontoinhaber".
  "Kleinunternehmer" stays in the §19 note and in *Kleinunternehmer-Identifikationsnummer*.
- **Rationale:** the clients are German businesses.
  The first user is a performer in Germany.
  *du* is usual for an app on one's own phone.
  The invoice itself addresses the client as *Sie*.
  Performers are of every gender.
  The German association of the blind and partially sighted ([DBSV](https://www.dbsv.org/gendern.html)) recommends the asterisk over the colon.
  A screen reader that skips the colon pauses as if the sentence had ended.
  The colon is also harder to see.
  A changed legal term would invite doubt about what is meant.
- **Decided:** Thomas, 11 November 2026; 18 December 2026 (*du*, before slice 2.1; gender-neutral texts, in the review of slice 2.1; the asterisk instead of the colon, on the advice of the DBSV).

## 3. Fixed data

<a id="req-010"></a>**REQ-010 — Profile entered once (SHALL).**
The performer SHALL enter the [profile](#profile) once.
Every invoice SHALL be pre-filled from it.
Changing the profile SHALL change only invoices created afterwards.
An invoice corrected afterwards ([REQ-039](#req-039)) counts as one of them.

<a id="req-011"></a>**REQ-011 — Clients and venues remembered (SHALL).**
WHEN the performer creates an invoice for a new venue, THEN abendkasse SHALL ask for the venue's city and the [client](#client) of the invoice (a known client or a new one with name and address).
abendkasse SHALL remember both, each on its own: a venue SHALL NOT have a client or a fee of its own.
WHEN the performer chooses a known venue, THEN abendkasse SHALL fill in the client of the last invoice for that venue ([REQ-015](#req-015)).
The performer SHALL be able to change the client for this invoice, to another known one or to a new one.
An invoice SHALL use the stored venues and clients and SHALL be able to create new ones.
Writing an invoice SHALL NOT change a stored one.
WHEN the save is cancelled, THEN abendkasse SHALL store no new venue and no new client.
The performer SHALL be able to edit a venue (name, city) and a client (name, address, email) at any time, each in an editor of its own.
The editor of a client SHALL also open from the invoice being written.
It SHALL then change the stored client for good, without asking what the change is for, and SHALL return to the invoice, which shows the new details.
The way into it SHALL say that it changes the stored client.
As with the profile ([REQ-010](#req-010)), an edit SHALL change only invoices created afterwards.

A venue's name and city together SHALL identify it.
abendkasse SHALL store venues with the same name in different cities.
IF a new or an edited venue has the name and the city of another stored one, ignoring case, THEN abendkasse SHALL refuse it and SHALL suggest adding the district to the city.

- **Example:** fixing a typo, or a wrong venue name whose address is right.
- **Example:** "Stadthalle" in Kiel and "Stadthalle" in Lübeck are two venues.
  A second "Stadthalle" in Kiel is refused: "„Stadthalle“ in Kiel gibt es schon. Ergänze den Stadtteil, zum Beispiel Kiel-Süd."
- **Example:** a promoter takes over the "Example Night" at Club Example.
  The performer picks the club, changes "Rechnung an" to the promoter once, and the next invoice for the club suggests the promoter.
- **Rationale:** who pays and how much are facts of a gig, not of a venue: a club changes its operator, or someone rents it for one night.
  A client stored with the venue would be wrong from then on, and correcting it would be one more task.
- **Rationale:** most gigs repeat at the same few venues.
  The client's address is the field most tedious to retype.
  A field in the invoice that changes stored data needs a question about what the change is for.
  That is too much for a rare case, so lasting changes have a place of their own.
  The performer looks for that place in the invoice, where the wrong address is seen, so the invoice leads there.
- **Rationale:** two venues with the same name and city could not be told apart in a list.
- **Decided:** Thomas, 11 November 2026 (editing); 22 December 2026 (an invoice uses and creates venues and clients, and never changes stored ones, after trying slice 3.7; a venue has no client or fee of its own, before slice 3.9); 24 December 2026 (the client editor opens from an invoice, and name and city identify a venue, after a click dummy).

<a id="req-012"></a>**REQ-012 — Invoice numbers count up (SHALL).**
abendkasse SHALL number invoices with a counter per year, `YYYY-NNN`, starting at `001` each year.
`YYYY` SHALL be the year of the invoice date ([REQ-013](#req-013)) when the number is issued.
A correction that keeps its number SHALL keep it in a new year too ([REQ-039](#req-039)).
`NNN` SHALL have three digits up to `999` and as many as needed from `1000` on.
abendkasse SHALL never issue the same number twice.

- **Example:** `2026-001`, `2026-002`, … then `2027-001`.
  A gig on 31 December 2026, invoiced on 2 January 2027, gets `2027-001`.
  After `2026-999` comes `2026-1000`.
- **Rationale:** invoice numbers must be unique (§14 (4) no. 4 UStG).
  The phone is the only device that issues invoices, so a counter on it is unique without any coordination.
  A counter is what the reference invoice and most invoicing tools use.
  Separate number ranges for periods, such as years, are allowed if each invoice can be assigned to its range easily and unambiguously ([UStAE 14.5 (11)](https://usth.bundesfinanzministerium.de/usth/2023/A-Umsatzsteuergesetz/IV-Steuer-und-Vorsteuer/Paragraf-14/ae-14-5.html)).
  No date is prescribed for it: the year in the number names the range.
  The invoice date's year keeps the number and the date printed next to it in agreement.
- **Decided:** Thomas, 17 December 2026 ([OPEN-A](#open-a)); 18 December 2026 (the invoice date's year, and more digits after `999`, before slice 2.2); 26 December 2026 (a correction keeps its number in a new year).

<a id="req-038"></a>**REQ-038 — Number proposed, editable (SHALL).**
abendkasse SHALL pre-fill the next number: the highest number issued in the invoice's year plus one.
The performer SHALL be able to overwrite it.
AFTER the performer has overwritten it, abendkasse SHALL count on from that number.
abendkasse SHALL check the number while the performer types it and SHALL show any problem below the field at once.
IF a number has already been issued, or does not have the form `YYYY-NNN` of [REQ-012](#req-012), THEN abendkasse SHALL refuse it and say why.
A number the performer types lower than the highest issued one SHALL NOT change the next proposal.
In a correction, the performer SHALL choose between the invoice's own number and the next one instead of typing one ([REQ-039](#req-039)).

- **Example:** continuing from invoices written before abendkasse; or, after making `2026-004` in Word on a computer, typing `2026-005` on the phone, which then proposes `2026-006` next.
  Typing a free `2026-002` while `2026-005` is the highest issued number still leaves `2026-006` as the next proposal.
- **Rationale:** new invoices are made only on the phone.
  The override covers the rare exception without a second device that counts.
  One fixed form keeps the counting reliable.
- **Decided:** Thomas, 17 December 2026 (including the form `YYYY-NNN` only); 18 December 2026 (a lower typed number leaves the proposal, before slice 2.2).

<a id="req-039"></a>**REQ-039 — Correcting an invoice (SHALL).**
abendkasse SHALL let the performer correct any invoice and regenerate it, not only the most recent one.
The corrected invoice SHALL take the client's name and address as they are stored at that moment ([REQ-011](#req-011)).
The client's stored details SHALL be changeable on the way, in the client's own editor.
A correction SHALL NOT change any other invoice.

*The form.*
WHEN the performer taps "Korrigieren" on an opened invoice ([REQ-033](#req-033)), THEN abendkasse SHALL open the invoice form with everything the invoice holds.
The invoice date SHALL be the day of the correction, and the performer SHALL be able to change it.
abendkasse SHALL NOT ask again about a note the invoice had already ([REQ-016](#req-016)).

*The number.*
By default the corrected invoice SHALL keep its number and replace the old PDF in abendkasse's own copy ([REQ-019](#req-019)).
It SHALL keep the number even if its new date is in another year.
The performer SHALL be able to choose instead that the correction takes the next free number, which SHALL NOT be editable.
The old invoice and its PDF SHALL then be kept, and the list SHALL say which number replaced it ([REQ-033](#req-033)).
An invoice that was replaced SHALL NOT be corrected again: only the newest one in the row can be.
WHEN a replaced invoice is opened, THEN a button to the newest one SHALL take the place of "Korrigieren".
WHEN a correction still waits as a draft and its invoice has been replaced since, THEN tapping the draft SHALL open that invoice and say why.
IF the corrected PDF cannot be saved, THEN the invoice and abendkasse's copy SHALL stay as they were.
WHEN the correction keeps its number, THEN abendkasse SHALL say that it cannot replace the PDF the performer saved.
It SHALL also say that a version already sent must be kept for eight years ([REQ-021](#req-021)).

*A correction without a change.*
IF the correction would say the same as the invoice it corrects, apart from the number, the date abendkasse set and the line about what it replaces, THEN abendkasse SHALL NOT save it.
It SHALL say so above the button until the performer changes something, and SHALL point to sending or saving the invoice again ([REQ-033](#req-033)).
A date the performer picked SHALL count as a change, unless it is the date the invoice has already.
What changed outside the form SHALL count too: the performer's own details, and the address of the client as stored now.

*What the invoice says.*
A corrected invoice SHALL have the title "Berichtigte Rechnung" and below it the line "Ersetzt die Rechnung 2026-014 vom 21.12.2026.", with the number and the date of the invoice it replaces.
WHEN the correction keeps its number, THEN the form SHALL offer a box "Ich habe 2026-014 schon verschickt", ticked at first.
WHEN the performer unticks it, THEN the correction SHALL NOT add this title and line.
A title and line the invoice had already, from an earlier correction, SHALL then stay as they are.

*The draft.*
A correction left halfway SHALL be kept as an [invoice draft](#invoice-draft) that names the invoice ([REQ-052](#req-052)).
There SHALL be at most one such draft per invoice: "Korrigieren" SHALL open the one that is waiting, with its changes.
WHEN the performer has changed nothing, THEN leaving the form SHALL leave no draft behind.

- **Example:** `2026-007` to `2026-009` are written on one weekend.
  The fee on `2026-007` turns out to be wrong.
  The performer corrects `2026-007`; the other two stay as they are.
- **Example:** `2026-014` of 21 December 2026 was sent with a wrong address.
  Corrected on 26 December 2026 under the same number, it is dated 26.12.2026 and says "Ersetzt die Rechnung 2026-014 vom 21.12.2026."
  Corrected under the next number, `2026-017` says the same, and `2026-014` stays in the list with "Ersetzt durch 2026-017".
  If `2026-017` is wrong too, `2026-017` is the one to correct. `2026-014` offers "Neueste öffnen: 2026-017" instead.
- **Example:** corrected on 5 January 2027 under the same number, the invoice is `2026-014`, dated 05.01.2027.
- **Rationale:** a mistake may only be noticed after the next invoice is written.
- **Example:** the performer has a new bank account and corrects `2026-014` without typing anything in the form.
  The correction is saved, because the invoice then shows the new account.
- **Rationale:** a correction without a change would give the client a second version with nothing to look for.
- **Rationale:** two corrections of the same invoice under different numbers would both seem to count, and the client could pay twice.
- **Rationale:** a mistake noticed before sending is fixed without a gap in the numbers.
  Once the client has the invoice, a correction under the same number leaves two different documents with one number.
  abendkasse cannot know whether the invoice was sent, so the performer chooses.
- **Rationale:** a client who holds both versions must see which one counts.
  An invoice that was never sent replaces nothing for the client.
- **Rationale:** the date changes with the correction, so the number and the date together tell the two versions apart.
- **Evidence:** §31 (5) UStDV asks for a document "spezifisch und eindeutig auf die Rechnung bezogen" and prescribes no wording: the [check of the rules for corrections](spikes/2026-12-25-correction-rules.md) of 25 December 2026.
- **Decided:** Thomas, 11 November 2026 ([OPEN-C](#open-c)); 24 December 2026 (any invoice, with the client as stored now); 26 December 2026 (the wording, the box, the date, the number in a new year and one draft per invoice, after trying a click dummy); 30 December 2026 (a version already sent is kept, as §14b UStG asks, and only the newest invoice can be corrected, after trying slice 4.3; a correction without a change is refused).

```mermaid
flowchart TD
  opened["Opened invoice 2026-014"] --> tap["Korrigieren"]
  tap --> waiting{"Is a correction of it<br/>waiting as a draft?"}
  waiting -- "yes" --> form["The form with the<br/>changes made so far"]
  waiting -- "no" --> fresh["The form with everything<br/>the invoice holds"]
  form --> number{"Which number?"}
  fresh --> number
  number -- "2026-014" --> sent{"First version<br/>already sent?"}
  number -- "next one, 2026-017" --> new["Berichtigte Rechnung 2026-017,<br/>2026-014 stays in the list"]
  sent -- "yes" --> same["Berichtigte Rechnung 2026-014<br/>replaces the old one"]
  sent -- "no" --> plain["Rechnung 2026-014<br/>replaces the old one"]
```

<a id="req-013"></a>**REQ-013 — Invoice date (SHALL).**
The invoice date SHALL default to today.
The performer SHALL be able to change it.
In an [invoice draft](#invoice-draft) finished on a later day, [REQ-053](#req-053) says which date holds.

## 4. Creating an invoice

<a id="req-046"></a>**REQ-046 — Start screen and first start (SHALL).**
abendkasse SHALL open on the invoice list ([REQ-033](#req-033)) with a prominent button "Neue Rechnung".
Long-pressing the app icon SHOULD offer "Neue Rechnung" as a shortcut straight into the form.
WHEN abendkasse starts for the first time, THEN it SHALL lead the performer through a short setup of the [profile](#profile) before showing the list.
The setup SHALL NOT finish without the performer's name, address and one of the numbers of [REQ-005](#req-005) (i).
IF one of them is missing, THEN the setup SHALL say which one, below its field.
The setup SHALL refuse a postal code that is not five digits.
It SHALL refuse a tax number (*Steuernummer*) without 10 to 13 digits, not counting slashes and spaces.
It SHALL refuse a VAT ID (*USt-IdNr.*) that is not `DE` and nine digits, or whose last digit is not its check digit.
It SHALL refuse a small-business ID that is not `DE`, nine digits, a hyphen and five digits.
Each refusal SHALL show the expected form below the field.

- **Example:** a performer who has no tax number at hand cannot finish the setup.
  Below the field, abendkasse says that one of the three numbers is needed and that no invoice can be made without it.
  A postal code typed as `2009` is refused with "Die Postleitzahl hat fünf Ziffern."
- **Rationale:** the list shows what was already invoiced, and a new invoice is one tap away.
  The setup gets the mandatory details in before the first invoice needs them ([REQ-016](#req-016)).
  A setup that cannot finish without them leaves no incomplete profile behind.
- **Rationale (format checks):** a mistyped number makes the invoice wrong without anyone noticing until the client's bookkeeping or the tax office asks.
  The grouping of a tax number differs between the federal states, so only its digits are counted.
  An invoice under §19 [UStG](glossary.md#ustg) needs a business in Germany, so the postal code is a German one.
- **Decided:** Thomas, 17 December 2026 ([OPEN-I](#open-i)); 18 December 2026 (no finishing without the mandatory details, before slice 2.1; format checks, in the review of slice 2.1).

<a id="req-014"></a>**REQ-014 — Two parts, one button (SHALL).**
Creating an invoice SHALL take a form in two parts, each on its own screen:

| Part | Fields | Button |
|---|---|---|
| 1, "Auftritt" | venue, client ("Rechnung an"), event name, gig date, start and end time | "Weiter" |
| 2, "Rechnung" | fee ([REQ-048](#req-048)), item line, invoice date, invoice number | "Rechnung erstellen" |

The one button of part 2 SHALL generate, save and send ([REQ-017](#req-017), [REQ-019](#req-019), [REQ-022](#req-022)).
WHEN the performer goes back from part 2, THEN abendkasse SHALL show part 1 with everything entered.

WHEN the performer taps the venue field, THEN abendkasse SHALL list the known venues to pick from, the most recently used first, without any typing.
As the performer types, the list SHALL narrow to the venues that match.
WHEN the name of a stored venue is typed or picked, THEN the list SHALL end with an entry that creates another venue of that name.
IF several stored venues have the typed name, THEN "Weiter" SHALL ask the performer to pick one from the list.
WHEN the performer enters a new venue, THEN abendkasse SHALL ask for its city and client on a screen of its own and SHALL return to part 1 afterwards.
Part 1 SHALL then show the city and the client below the venue and SHALL let the performer change them.
WHEN the venue is a known one, THEN part 1 SHALL have the field "Rechnung an" with its client.
Tapping it SHALL list the known clients, those already invoiced for this venue first.
WHEN the performer enters a new client there, THEN abendkasse SHALL ask for the address and the email on the same screen of its own.
Changing the client SHALL NOT bring a question or a checkbox.
Part 2 SHALL show the item line ([REQ-006](#req-006)) as it will appear on the invoice, editable by tapping it.

- **Acceptance:** for a known venue, the performer fills in at most six fields (venue, event name, date, start time, end time, fee) on two screens; the client is filled in.
  After "Rechnung erstellen", the optional preview ([REQ-047](#req-047)) and the save step, the email opens with the PDF attached.
- **Rationale:** on one screen, the form held about nine fields, and up to 14 for a new venue with a new client.
  The gig and the money are separate questions, so each part holds less at once.
  A new venue or a new client is rare, so only its first invoice takes a third screen.
- **Decided:** Thomas, 17 December 2026 (the fields and the one button, [OPEN-I](#open-i)); 22 December 2026 (two parts and the screen for a new venue, after trying slice 3.3; replaces the form on one screen; the client on part 1, before slice 3.9); 24 December 2026 (several venues with the same name, after a click dummy).

```mermaid
flowchart LR
  list["Start screen"] -- "Neue Rechnung" --> p1["Part 1: Auftritt"]
  p1 -- "new venue<br/>or new client" --> v["What is missing:<br/>city, client, address"]
  v --> p1
  p1 -- "Weiter" --> p2["Part 2: Rechnung"]
  p2 -- "back" --> p1
  p2 -- "Rechnung erstellen" --> save["Preview, save, email"]
```

<a id="req-051"></a>**REQ-051 — Every entry is kept as a draft (SHALL).**
WHILE the performer fills in an invoice, abendkasse SHALL keep every entry in an [invoice draft](#invoice-draft) on the phone, without any action by the performer.
IF abendkasse ends unexpectedly, THEN at most the last unfinished input SHALL be lost.
The last unfinished input is the text of the field being typed in, or a date or time picker still open.
WHEN the performer leaves the form, THEN abendkasse SHALL keep the draft, SHALL NOT ask and SHALL say "Als Entwurf gespeichert".
WHEN the performer has entered nothing, THEN leaving the form SHALL leave no draft behind.
WHEN the invoice is saved as a PDF ([REQ-019](#req-019)), THEN its draft SHALL be gone.
WHEN the performer leaves the preview or cancels the save dialog, THEN the draft SHALL stay.

- **Acceptance:** with some fields filled in and left, the app's process is killed.
  After the next start, the draft holds the value of each of these fields.
- **Example:** a call comes in after the performer picked the venue and the times, and Android closes abendkasse in the background.
  The start screen then shows the draft with the venue and the times.
- **Rationale:** Android can close an app in the background at any time to free memory.
  Thomas called losing the input unacceptable.
  Nothing is lost by leaving the form any more, so the former question "Rechnung verwerfen?" protects nothing.
- **Decided:** Thomas, 22 December 2026, after trying slice 3.3.

```mermaid
flowchart TD
  start["Neue Rechnung"] --> form["The form, every entry kept"]
  form -- "left, or the app ends" --> draft["Draft on the start screen"]
  draft -- "tapped" --> form
  form -- "Rechnung erstellen" --> saved{"PDF saved?"}
  saved -- "no" --> form
  saved -- "yes" --> invoice["Invoice with its number,<br/>the draft is gone"]
  draft -- "deleted" --> undo{"Rückgängig tapped?"}
  undo -- "yes" --> draft
  undo -- "no" --> gone["Gone for good,<br/>no number used"]
```

<a id="req-052"></a>**REQ-052 — Several drafts, listed above the invoices (SHALL).**
abendkasse SHALL keep any number of [invoice drafts](#invoice-draft) at once.
WHILE there is a draft, the start screen SHALL show a section "Entwürfe" above the invoices, with the draft edited last on top.
Each row SHALL show the venue, the event name and the gig date, and SHALL say which of the venue and the event name is still missing.
The row of a correction SHALL show the number of the invoice instead of the gig date: "Korrektur von 2026-014 · Example Night" ([REQ-039](#req-039)).
WHEN the performer taps a draft, THEN abendkasse SHALL open it at the part of the form where it was left.
"Neue Rechnung" SHALL always start a new invoice.
The performer SHALL be able to delete a draft from its row and from the form.
A deleted draft SHALL disappear at once, without a question.
abendkasse SHALL offer "Rückgängig" in a message for a few seconds, which SHALL bring the draft back unchanged.
WHEN another draft is deleted while that message is shown, THEN one message SHALL take its place, such as "2 Entwürfe gelöscht", and its "Rückgängig" SHALL bring all of them back.
Any other message SHALL replace the one shown at once, so that messages never pile up. A deletion whose message was replaced SHALL NOT be undone any more.

- **Example:** a row "Club Example" with "Winter Night · 19.12.2026" below it, and a row "Bar Muster" with "noch ohne Veranstaltung · 20.12.2026".
- **Rationale:** two gigs in one weekend make two invoices, and one draft must not block the other.
  Undo protects against a slip without a question every time.
- **Decided:** Thomas, 22 December 2026; 26 December 2026 (the row of a correction, after trying a click dummy); 30 December 2026 (one message and one undo for several deletions, and a new message replaces the old one).

<a id="req-053"></a>**REQ-053 — A draft finished later (SHALL).**
WHEN the performer opens an [invoice draft](#invoice-draft), THEN it SHALL show what was entered, with these values:

| Value | Never changed by the performer | Changed by the performer |
|---|---|---|
| Invoice number | the next number at this moment ([REQ-038](#req-038)) | stays; refused if issued meanwhile |
| Number of a correction ([REQ-039](#req-039)) | the invoice's own | the next number at this moment, if chosen |
| Invoice date | today | stays |
| Gig date | stays | stays |
| Client | stays | stays |
| Flat fee or hourly rate | stays | stays |

A draft SHALL NOT use up or reserve an invoice number.
The client and the fee SHALL stay the ones chosen in the draft, whatever was invoiced meanwhile.
The invoice SHALL take the name and city of a known venue, the name and address of a known client, and the profile, as they are when it is generated.
WHEN the known venue or the known client was deleted meanwhile, THEN the draft SHALL keep its last details.

- **Example:** a draft started on 19 December 2026 proposes `2026-016`.
  After another invoice takes that number, the draft opened on 22 December proposes `2026-017`, dated 22.12.2026.
- **Example:** a draft for Club Example suggests 250,00 EUR, "Wie am 05.12.2026, Example Night".
  Another invoice for the club then has 300,00 EUR.
  The draft still has 250,00 EUR, and the line below still names the gig it is from.
- **Rationale:** a number reserved by a draft that is then deleted would leave a gap.
  The invoice is dated the day it is written.
  An amount never changes without the performer.
  A corrected address, by contrast, is meant for every invoice still to come.
- **Decided:** Thomas, 22 December 2026.

<a id="req-050"></a>**REQ-050 — Invoices prepared before the gig (SHALL).**
The performer SHALL be able to fill in an [invoice draft](#invoice-draft) for a gig in the future.
WHILE the gig date lies in the future, abendkasse SHALL say below the field from which day on the invoice can be generated, and SHALL refuse to generate it ([REQ-016](#req-016)).

- **Example:** on Wednesday, 23 December 2026, the performer fills in the gig of Saturday, 26 December.
  The draft waits on the start screen.
  On the night of the gig, only the fields that changed and "Rechnung erstellen" are left.
- **Rationale:** the gig data are often known days ahead.
  Drafts already wait in a list, take their number last and follow today's date, so preparing needs nothing else.
- **Decided:** Thomas, 19 December 2026 (the idea, for later, while reviewing slice 3.2); 22 December 2026 (in the first release, through drafts; without the note on a venue's changed rate, before slice 3.9).

<a id="req-015"></a>**REQ-015 — Sensible defaults (SHOULD).**
The gig date SHOULD default to today WHEN the invoice is started at or after 18:00, and to yesterday otherwise.
Everything else comes from the last time: abendkasse looks it up in the invoices and stores no defaults for a venue or a client.

| Field | Taken from | Switch in the profile |
|---|---|---|
| Client | the last invoice for the venue | none, always filled in |
| Fee, flat or hourly, with its kind | the last invoice for the same client at the same venue, otherwise the client's last invoice anywhere, otherwise empty | on at first |
| Start and end time | the last invoice for the venue | off at first |
| Event name | the last invoice for the venue | off at first |

WHEN the performer picks a known venue, THEN abendkasse SHOULD pre-fill the client, the times and the event name.
WHEN the client is set or changed, THEN abendkasse SHOULD pre-fill the fee.
The last invoice is the one with the highest number; a draft never counts.
Below a fee it has filled in, abendkasse SHALL say which gig it is from: the date and the event name, and the venue if it was another one.
The performer SHALL be able to overwrite every value for this invoice.
That invoice SHALL then be the last time for the next one, whatever its fee was.
WHEN the performer changes the venue or the client, THEN abendkasse SHALL keep every value the performer entered and SHALL replace only what it had filled in.
WHILE a fee typed before the venue or the client differs from the one abendkasse would pre-fill, it SHALL show a note below the fee that names the last one, until the performer types the fee again.

```mermaid
flowchart TD
  venue["Venue picked"] --> client["Client of the last invoice<br/>for this venue"]
  client --> kept{"Does the performer<br/>change the client?"}
  kept -- "yes" --> other["The chosen client"]
  kept -- "no" --> both
  other --> both{"An invoice for this client<br/>at this venue?"}
  both -- "yes" --> feeHere["Its fee"]
  both -- "no" --> any{"An invoice for this client<br/>anywhere?"}
  any -- "yes" --> feeThere["The fee of the last one,<br/>its venue named"]
  any -- "no" --> empty["Fee empty"]
```

- **Example:** the last invoice for Club Example went to Example Events GmbH, 500,00 EUR for New Year's Eve.
  In January, the performer picks Club Example.
  The client is filled in, and the fee too, with "Wie am 31.12.2026, Silvesterparty" below it.
  The performer sees that this was a special night and types 250.

- **Example:** the last invoice for Club Example was over 250,00 EUR.
  The performer types 300 and then picks Club Example.
  The fee stays 300, with the note "Zuletzt 250,00 EUR (05.09.2026, Example Night). Stimmt das Honorar?" below it.
- **Rationale:** Thomas writes invoices (i) right after the gig, often after midnight, (ii) the next day, or (iii) on any later day.
  For a gig that starts in the evening, the default is right in cases (i) and (ii).
  Case (iii) takes one change of the date.
- **Rationale:** the fee rarely changes for one client at one venue.
  Times and event names change more often, so they are pre-filled only if the performer wants it.
- **Rationale:** a typed fee is a decision, so a proposal never replaces it unseen.
- **Rationale:** looking up the last time needs no box to tick and no default to maintain.
  After a special night the suggestion is wrong once, and a wrong fee looks plausible.
  So the line below the fee names the gig it is from.
  Thomas accepts that a rate meant for one gig is suggested again.
- **Decided:** Thomas, 11 November 2026 (the three cases); 17 December 2026 (the switches and their first values; [OPEN-I](#open-i)); 22 December 2026 (a typed fee stays, with a note; the highest number is the last invoice; before slice 3.6); 22 December 2026 (client and fee from the last time, with the line that names the gig, before slice 3.9; replaces the rule that a rate not kept for the venue is never proposed).

<a id="req-047"></a>**REQ-047 — Preview before saving (SHALL).**
WHILE the preview switch in the profile is on, abendkasse SHALL show the PDF after the button of [REQ-014](#req-014) and SHALL go on to saving and sending only after the performer confirms.
WHILE it is off, abendkasse SHALL go straight to the save step.
The switch SHALL be on after installation.

- **Rationale:** the performer checks the first invoices as PDFs and switches the preview off once they trust them.
- **Decided:** Thomas, 17 December 2026 ([OPEN-I](#open-i)).

<a id="req-048"></a>**REQ-048 — Flat fee or hourly rate (SHALL).**
For each invoice, the fee SHALL be either a flat fee or an hourly rate times the gig's length.
The length SHALL be taken from the start and end time to the minute, without any rounding.
The length SHALL be the time that passes between start and end, also on a night when the clocks change.
The item line SHALL still show the clock times.
WHILE an hourly rate and both times are entered, the form SHALL show the calculated fee.
The rate SHALL be pre-filled from the last time like a flat fee ([REQ-015](#req-015)); abendkasse SHALL NOT keep a rate for a venue.
The performer SHALL always be able to choose the other kind of fee for this one gig.
The invoice SHALL show only the total, not the hours or the rate.

- **Example:** a rate of 50,00 EUR from 23:00 to 05:30 gives 6,5 h and 325,00 EUR; the invoice shows 325,00 EUR.
- **Example:** on the night the clocks go forward, 23:00 to 05:30 lasts 5,5 h and gives 275,00 EUR.
  On the night they go back, it lasts 7,5 h and gives 375,00 EUR.
  The item line says "von 23:00 Uhr bis … um 05:30 Uhr" either way.
- **Rationale:** some clubs pay by the hour, others a flat fee.
  How the minutes past the booked end are counted is agreed with the booker before the gig, not by a fixed rule.
  So the performer enters the end time to bill, for example 05:30 after playing until 05:20, and abendkasse calculates exactly.
  A change of the clocks changes neither what the performer plays nor what the club owes, so the fee follows the time played.
- **Decided:** Thomas, 17 December 2026; the length across a change of the clocks in the review of slice 1.2, the same day; 22 December 2026 (no rate is kept for a venue, before slice 3.9; replaces the checkbox to keep it).
- **Note:** a rounding rule in the app is a later COULD ([REQ-049](#req-049)).

<a id="req-016"></a>**REQ-016 — Input checks (SHALL).**
BEFORE generating, abendkasse SHALL refuse an empty required field, a fee or hourly rate of zero or less, a gig date in the future, an invoice date in the future or before the gig date, a new client's postal code that is not five digits, and a new client's email address that cannot be one ([REQ-023](#req-023)), each with a message that names the field.
"Weiter" ([REQ-014](#req-014)) SHALL check the fields of part 1 in the same way, except that it SHALL let a gig date in the future pass ([REQ-050](#req-050)).
The screen for a new venue or a new client SHALL check its own fields before it returns to part 1.
The editors of a stored venue and a stored client ([REQ-011](#req-011)) SHALL make the same checks before they save.
The required fields SHALL be the venue, the client, the event name, the start and end time, the fee or hourly rate, and the invoice number; for a new venue also its city, and for a new client also its street, postal code and city.
IF the profile lacks a mandatory detail of [REQ-005](#req-005), THEN abendkasse SHALL refuse to generate and SHALL say which one.
abendkasse SHALL show a note below a new client's street that holds no digit, and below the end time of a gig longer than 12 hours.
A note SHALL NOT block generating.

WHEN the performer taps "Rechnung erstellen" while the invoice has a note, THEN abendkasse SHALL ask once "Rechnung trotzdem erstellen?" and SHALL list every such note in that one question.
The notes are those on the street, on the long gig, on an item line that leaves out gig data ([REQ-006](#req-006)) and on a fee typed before the venue or the client that differs from the last one ([REQ-015](#req-015)).
"Trotzdem erstellen" SHALL generate the invoice.
"Prüfen" SHALL lead to the first field with a note.
WHEN the performer has confirmed the notes of an invoice, THEN abendkasse SHALL ask again for that invoice only about a note that is new or says something else.

- **Example:** an empty event name is refused with "Bitte gib den Namen der Veranstaltung ein." below the field.
  A gig from 22:00 to 21:00 shows "Stimmen Beginn und Ende? Der Auftritt dauert 23 Std." below the end time.
  "Rechnung erstellen" then asks, naming the 23 hours.
  After "Trotzdem erstellen" and a cancelled save, a second tap does not ask again.
- **Rationale:** an invoice missing a mandatory detail may be rejected by the client's bookkeeping.
  The performer then has to write a corrected one.
  The item line, the file name and the email use the event name, so an empty one would leave "…" in the invoice.
  The clients are businesses in Germany, so their postal code has five digits, as the performer's has ([REQ-046](#req-046)).
  A street without a house number is usually a slip, but some addresses have none ("Am Markt"), so it is only noted.
  A slip in the time picker can give a very long gig, which an hourly rate bills in full; a real gig of more than 12 hours is rare, so it is only noted.
  A note on part 1 is out of sight on part 2, so the question repeats it before the invoice is made.
  One question for all notes is read; several in a row are clicked away.
  A setting to switch the question off was weighed and left out: it would also silence a slip that bills far too much.
  An invoice is written on the day it is dated, on the night of the gig at the earliest.
  A date in the future or before the gig is a slip of the date picker.
- **Decided:** Thomas, 19 December 2026 (the event name is required, before slice 3.2; a future invoice date refused, after trying slice 3.2); 20 December 2026 (an invoice date before the gig date and a client's postal code not of five digits refused; notes for a street without a number and a gig over 12 hours; equal times no longer refused, see [REQ-007](#req-007)); 22 December 2026 ("Weiter" checks part 1; one question for all notes, without a setting to switch it off; the note on a typed fee and the check of an email address, before slice 3.6; the client required for every venue and no note on a changed rate, before slice 3.9).
- **Note:** a client abroad, whose postal code has another form, is not supported yet.

## 5. PDF and Word document

<a id="req-017"></a>**REQ-017 — PDF generated on the phone (SHALL).**
abendkasse SHALL generate the invoice as a PDF on the phone, without sending any data to a server.
The PDF SHALL embed its fonts.

- **Acceptance:** the PDF generated twice from the same input is identical except for its creation timestamp and document ID.
- **Note:** how the PDF is drawn is recorded in [ADR-0002](adr/0002-native-android-app-structure-and-build.md) ([OPEN-G](#open-g)).

<a id="req-018"></a>**REQ-018 — Layout (SHALL).**
The PDF SHALL follow the reference invoice's layout on one A4 page:

- the performer's details in the header;
- the client's address in the window position of a DIN 5008 envelope;
- invoice number and date;
- on a corrected invoice, the title "Berichtigte Rechnung" and below it the invoice it replaces ([REQ-039](#req-039));
- one item table with the total;
- the small-business note and a closing line;
- the bank details and tax number in the footer.

The bank details SHALL name the account holder with the label the performer chose in the [profile](#profile): *Kontoinhaber\*in*, *Kontoinhaberin* or *Kontoinhaber*.

- **Rationale:** the label names a person ([REQ-009](#req-009)).
  The performer knows which form fits the account's owner.
- **Decided:** Thomas, 18 December 2026 (label chosen in the profile, in the review of slice 2.1).

<a id="req-043"></a>**REQ-043 — Word document on demand (SHOULD).**
For any invoice in the list ([REQ-033](#req-033)), the performer SHOULD be able to save a Word document (`.docx`) with the same content as its PDF and a close layout.
The PDF SHALL stay the invoice that is sent and archived.

- **Example:** a detail needs changing that the item line cannot hold.
  The performer exports the `.docx`, edits it in Word on the computer and exports a new PDF there.
- **Rationale:** this is the workaround for working on a computer, in place of a desktop app ([REQ-044](#req-044)).
  Making it only on demand keeps fewer copies that can drift from the PDF.
- **Decided:** Thomas, 11 November 2026 (an editable export); 17 December 2026 (SHOULD for the first release, on demand, a close rather than identical layout; [ADR-0002](adr/0002-native-android-app-structure-and-build.md)); 30 December 2026 (after v0.1.0: Thomas wants to write real invoices with the first release sooner).
- **Exception:** v0.1.0 comes without it.
  Until a later release adds it, a detail that the item line cannot hold cannot be changed on a computer.
- **Note:** an edited copy can drift from abendkasse's own copy under the same number.
  abendkasse does not know about edits made in Word.

## 6. Saving and archive

<a id="req-019"></a>**REQ-019 — The PDF is saved before it is sent (SHALL).**
WHEN the performer presses the button of [REQ-014](#req-014), THEN abendkasse SHALL open Android's save dialog for the PDF before the invoice can be sent ([REQ-022](#req-022)).
The performer SHALL choose the place in that dialog each time, for example a folder in Google Drive.
abendkasse SHALL also keep its own copy of every PDF it generated.
WHEN the performer cancels the save dialog, THEN abendkasse SHALL return to the form and SHALL NOT use up the invoice number.

- **Rationale:** the PDFs saved where the performer chose are the archive.
  A PDF that was only sent can be lost with the message.
  Saving through the dialog reaches Google Drive without abendkasse signing in to anything ([REQ-024](#req-024)).
  abendkasse's own copy lets the list re-send and export an invoice offline ([REQ-033](#req-033)).
- **Decided:** Thomas, 17 December 2026 (the dialog each time; abendkasse's own copy).
- **Note:** Android's save dialog usually opens where the last file was saved, so the choice is often one tap.
  Saving into a fixed Drive folder without the dialog is a later COULD ([REQ-040](#req-040)).

<a id="req-020"></a>**REQ-020 — File name (SHALL).**
The performer SHALL choose the file-name scheme in the profile, from these presets:

| Preset | Example |
|---|---|
| Invoice, number, venue (default) | `Rechnung_2026-003_Club-Example.pdf` |
| Stage name, number, venue | `Tante-Example_2026-003_Club-Example.pdf` |
| Own pattern | `{Nummer}_{Datum}_{Veranstaltungsort}.pdf` |

The save dialog ([REQ-019](#req-019)) SHALL propose this name.
An own pattern SHALL use the placeholders `{Nummer}`, `{Datum}`, `{Veranstaltung}`, `{Veranstaltungsort}` and `{Stadt}`, named as in the item line's template ([REQ-006](#req-006)).
It SHALL contain `{Nummer}`; abendkasse SHALL refuse one that does not.
The stage-name preset SHALL use the legal name where no stage name is set.
Umlauts, `ß` and characters not allowed in file names SHALL be replaced: `ä` → `ae`, `ö` → `oe`, `ü` → `ue` (capitals likewise, `Ä` → `Ae`), `ß` → `ss`, other accented letters by their base letter (`é` → `e`), spaces by `-`.
The name of an invoice that says it replaces another ([REQ-039](#req-039)) SHALL end in `_berichtigt`, whichever scheme is chosen: `Rechnung_2026-003_Club-Example_berichtigt.pdf`.

- **Example:** "Großer Saal Köln" → `Grosser-Saal-Koeln`.
- **Rationale:** a number in every name makes each file easy to find in the archive.
  One set of placeholder names for the item line, the file name and the email means the performer learns them once.
- **Decided:** Thomas, 11 November 2026 (the presets and the default; [OPEN-D](#open-d)); 18 December 2026 (the placeholder names of the item line, before slice 2.1); 26 December 2026 (`_berichtigt`, after trying a click dummy).

<a id="req-021"></a>**REQ-021 — Retention is the performer's (SHALL).**
abendkasse SHALL tell the performer, in its documentation and once when the first invoice is saved, that invoices must be kept for eight years (§14b UStG).
It SHALL say that abendkasse's own copy is not an archive.

- **Rationale:** abendkasse's own copy is lost when the app is uninstalled or its data deleted.
  The PDFs saved where the performer chose are the archive.

<a id="req-033"></a>**REQ-033 — Invoice list (SHALL).**
abendkasse SHALL list the invoices it generated, newest first, with number, date, venue and fee.
Invoice drafts SHALL be listed apart from them ([REQ-052](#req-052)).
WHEN the performer taps an invoice in the list, THEN abendkasse SHALL open its PDF from abendkasse's own copy ([REQ-019](#req-019)).
From there, the performer SHALL be able to send the invoice, whether or not it was sent before, and save it again.
Once the Word export is built, it SHALL start from there too ([REQ-043](#req-043)).
Every invoice SHALL also be correctable from there ([REQ-039](#req-039)).
An invoice replaced by one with another number SHALL stay in the list and SHALL name that number: "Ersetzt durch 2026-017".
WHEN it is opened, THEN a line above the page SHALL name the number and the date of the invoice that replaced it.
Sending SHALL offer the email and the other apps of [REQ-022](#req-022).
The email SHALL go to the client's address as it is stored at that moment ([REQ-023](#req-023)).
Saving again SHALL open Android's save dialog and SHALL NOT use a number.
IF abendkasse's own copy is missing, THEN abendkasse SHALL create the PDF again from the stored invoice, keep it as its copy and say so above the page.
It SHALL also say that the PDF the performer saved or sent is the one that counts.

- **Example:** after a change of phone, Android's backup brings back the list but not the PDFs ([REQ-025](#req-025)).
  The performer taps `2026-014`.
  It opens with the line "Die PDF-Kopie fehlte. abendkasse hat sie aus den gespeicherten Daten neu erstellt. Maßgeblich bleibt die PDF, die du gespeichert oder gesendet hast."
  The next time, it opens without that line.
- **Rationale:** a list entry that can be seen is expected to open.
  Looking at the invoice also comes before re-sending it or exporting it as Word.
- **Rationale:** the stored invoice holds everything the PDF shows, so a new one has the same number, date, addresses and amount.
  A later version of abendkasse may draw it differently or word a fixed text differently, so the performer is told.
- **Decided:** Thomas, 17 December 2026 (a simple list in the first release; search later, [REQ-045](#req-045)); opening an invoice by tapping it, after trying the click dummy; 24 December 2026 (every invoice can be corrected; a missing copy is created again and said so, before slice 4.2); 26 December 2026 (how a replaced invoice is marked, after trying a click dummy); 30 December 2026 (another app as well as the email, after trying a click dummy).

## 7. Sending

<a id="req-022"></a>**REQ-022 — Send by email or with another app (SHALL).**
AFTER the PDF is saved, abendkasse SHALL let the performer choose: send it by email, share it with another app, or send it later.
WHEN the performer chooses another app, THEN abendkasse SHALL open Android's share menu with the PDF and without a text.
WHEN the performer chooses the email, THEN abendkasse SHALL open an email with the PDF attached, a subject and a body text pre-filled from templates in the profile.
Android SHALL let the performer pick the email app; with "Always", the email opens directly in that app afterwards.
The performer SHALL be able to edit both templates in the profile, with placeholders for the invoice number, event name, gig date and venue: `{Nummer}`, `{Veranstaltung}`, `{Datum}` and `{Veranstaltungsort}`, named as in the item line's template ([REQ-006](#req-006)).
The performer SHALL review and send it.
abendkasse SHALL NOT send anything itself.

- **Example:** the default subject "Rechnung {Nummer} – {Veranstaltung}, {Datum}" gives "Rechnung 2026-003 – Example Night, 19.09.2026".
- **Example:** the performer knows the organiser well and shares the PDF with WhatsApp, with a line written there.
  A large club in another city gets the email with its formal text.
- **Rationale:** which app fits depends on how well the performer knows the recipient, so abendkasse asks each time.
  A message to someone they know is personal and written on the spot, so abendkasse adds no text.
  Android's share menu offers every app that takes a PDF, so no app needs support of its own.
- **Rationale:** an invoice may be written before it is due to be sent.
  It then waits in the list ([REQ-033](#req-033)).
- **Rationale:** sending stays under the performer's control.
  abendkasse needs no email account.
  The chooser keeps working if the performer changes email apps.
- **Decided:** Thomas, 17 December 2026 (Android's email step with the app chooser; [OPEN-B](#open-b)); 18 December 2026 (the placeholder names); 30 December 2026 (the choice after saving and any other app, after trying a click dummy).

<a id="req-023"></a>**REQ-023 — Client email address (SHOULD).**
abendkasse SHOULD store an optional email address per client.
WHEN it is set, THEN abendkasse SHOULD pre-fill it as the recipient.
Part 1 of the form ([REQ-014](#req-014)) SHALL show the recipient of the chosen client below that client, or that there is none.
WHILE the client, its address or the city of a new venue is missing, it SHALL show neither.
The performer SHALL be able to enter the address of a new client together with its name and postal address.
The form SHALL only show the address of a stored client ([REQ-011](#req-011)).
A [draft](#invoice-draft) SHALL follow the stored client's address.
abendkasse SHALL refuse an address that cannot be one: without an "@", or without a dot in the part after it.

- **Example:** "buchhaltung@club" is refused with "Eine E-Mail-Adresse sieht so aus: name@beispiel.de."
- **Example:** Example Events GmbH has "buchhaltung@example.com", so part 1 shows "E-Mail: buchhaltung@example.com" on each of its invoices, whichever venue they are for.
  A client without an address gives "Keine E-Mail-Adresse".
- **Example:** one invoice is to go to "kasse@example.org" instead.
  The performer changes the recipient in the email app, just before sending.
- **Rationale:** the recipient is then one tap less.
  Not every client gives an email address for invoices, so the field stays optional.
  A mistyped address would send the invoice nowhere, or to nobody who notices.
  Another recipient for a single invoice is rare, and the email app already lets the performer change it.
- **Decided:** Thomas, 17 December 2026; 22 December 2026 (an address that cannot be one is refused, before slice 3.6; the form shows the recipient and does not change it, after trying slice 3.7; replaces the changed recipient and its tick).

## 8. Data and privacy

<a id="req-024"></a>**REQ-024 — No network, no tracking (SHALL).**
All profile, client, venue and invoice data SHALL stay on the phone, except where the performer sends or saves it themselves ([REQ-019](#req-019), [REQ-022](#req-022)) and in the phone's own backup ([REQ-025](#req-025)).
abendkasse SHALL NOT have permission to use the network.
It SHALL contain no analytics or tracking.
The repository, its examples and its tests SHALL use invented data only.

- **Acceptance:** the [merged manifest](glossary.md#merged-manifest) of every [APK](glossary.md#apk), the app's manifest together with those of all its libraries, asks for no internet permission.
  A CI check fails the build otherwise ([ADR-0002](adr/0002-native-android-app-structure-and-build.md), point 8).
  Android's app info cannot show this: it lists only the permissions a user can allow or refuse, never the internet permission.
- **Rationale:** invoices hold the performer's bank details, tax number and address.
  Without the permission, the app cannot send data even by mistake.
- **Decided:** Thomas, in the intake, 11 November 2026 (no server).
- **Note:** the email step and the save dialog belong to the email app and the place the performer chose.
  Android's backup belongs to the performer's Google account.
  Neither is abendkasse sending data.

<a id="req-025"></a>**REQ-025 — Backup of the fixed data (SHALL).**
abendkasse SHALL let Android's automatic backup include the profile, the clients, the venues and the record of issued numbers.
It SHALL also include the data of each issued invoice: its number, its dates, its copies of the [performer](#performer) and the [client](#client), the [gig data](#gig-data), the fee and the amounts.
It SHALL also include the [invoice drafts](#invoice-draft).
abendkasse's own copies of the PDFs SHALL NOT be part of it.
abendkasse SHOULD also export the same data to one file and import it again.

- **Rationale:** losing the record of issued numbers risks a duplicate invoice number.
  Losing the profile and clients brings back the friction abendkasse removes.
  The automatic backup needs no action from the performer.
  The export file is the fallback when a restore fails.
  The PDFs stay out because the archive is where the performer saved them.
  The invoice data is small and keeps the invoice list ([REQ-033](#req-033)), the pre-filling ([REQ-015](#req-015)) and corrections ([REQ-039](#req-039)) working after a change of phone.
- **Decided:** Thomas, 17 December 2026; the invoice data, 18 December 2026 (before slice 2.3); the drafts, 22 December 2026.

<a id="req-041"></a>**REQ-041 — Moving to a new phone (SHALL).**
WHEN abendkasse is installed on a new phone, THEN it SHALL take over the data of [REQ-025](#req-025) from Android's backup or from an imported file.
The counter SHALL continue from the highest number issued.
abendkasse SHALL offer the import on the first step of the setup ([REQ-046](#req-046)) and in the settings.
A successful import from the setup SHALL end the setup.
WHEN a client, a venue, an invoice, an [invoice draft](#invoice-draft) or an issued number is stored, THEN abendkasse SHALL refuse the import, change nothing and say that all data must be deleted first ([REQ-042](#req-042)).
WHEN the performer imports a file while only a profile is stored, THEN abendkasse SHALL ask before the file's profile replaces it.
IF the file is not an export of abendkasse, THEN abendkasse SHALL refuse it and change nothing.
WHEN the file is from an older version of abendkasse, THEN each invoice SHALL be linked to its client: the stored one with the name and address on the invoice, otherwise the one its venue had.
An update of abendkasse SHALL link the invoices on the phone in the same way.

- **Example:** on the new phone, the performer typed the profile in the setup before remembering the export file.
  The import from the settings asks, then replaces the profile and brings in the clients, venues, invoices and issued numbers.
- **Rationale:** a performer replacing a phone wants to carry on without retyping anything.
  Importing into an app that already holds invoices has no use case.
  Mixing two sets of issued numbers could hide a number issued twice.
- **Decided:** Thomas, 11 November 2026; simplified to one phone, 17 December 2026; where the import is offered and when it is refused, 18 December 2026 (before slice 2.3); refused while a draft is stored, 22 December 2026; invoices linked to their clients, 22 December 2026 (before slice 3.9).

<a id="req-042"></a>**REQ-042 — Data protection (SHALL).**
The performer SHALL be able to delete a client or venue from its list.
It SHALL disappear at once, without a question.
abendkasse SHALL offer "Rückgängig" in a message for a few seconds, which SHALL bring it back unchanged, with its link to its invoices and drafts.
Several venues or several clients deleted in a row SHALL share one message and one "Rückgängig", as drafts do ([REQ-052](#req-052)).
Invoices already issued SHALL be kept in the list, because the law requires keeping them ([REQ-021](#req-021)).
The performer SHALL be able to delete all of abendkasse's data on the phone.
Deleting all data SHALL also delete the record of issued numbers, the [invoice drafts](#invoice-draft) and abendkasse's own copies of the PDFs ([REQ-019](#req-019)).
WHEN the performer deletes all data, THEN abendkasse SHALL ask first.
The question SHALL name the consequence: the counter starts again at `001` and can propose a number a client already has ([REQ-012](#req-012)).
It SHALL also say how to set the counter by hand: type the right number on the next invoice, and abendkasse counts on from it ([REQ-038](#req-038)).
The README SHALL contain a short privacy note: abendkasse keeps data only on the phone, has no network permission and collects nothing.
The note SHALL also say that the phone's backup goes to the performer's Google account.

- **Example:** `2026-001` to `2026-014` are issued.
  After deleting all data, the next invoice is proposed `2026-001`; the performer types `2026-015` instead, and the invoice after it is proposed `2026-016`.
- **Rationale:** the [GDPR](glossary.md#gdpr) (*DSGVO*) applies to the performer, who stores clients' names and addresses, sometimes those of private persons.
  abendkasse keeps that easy to honour.
  The record of issued numbers holds only years and counters, no names, addresses or amounts.
  Deleting all data deletes it too: a choice to keep it served a rare case and left only numbers behind, which then blocked an import from the setup ([REQ-041](#req-041)).
  The privacy note tells anyone who installs abendkasse from GitHub what it does with their data.
- **Decided:** Thomas, 11 November 2026; README note instead of a website notice, 17 December 2026; the question about the issued numbers, 18 December 2026 (before slice 2.3, and the hint at typing a different number); deleting always takes the issued numbers, 19 December 2026 (review of PR 27); it takes the drafts too, 22 December 2026; a client or venue is deleted from its list with "Rückgängig", 24 December 2026; 30 December 2026 (one undo for several deletions).

## 9. Platform, installation and distribution

<a id="req-026"></a>**REQ-026 — Native Android app (SHALL).**
abendkasse SHALL be a native Android app.

- **Rationale:** the app is for Thomas, who writes invoices on his phone.
  A native app stores its data reliably, saves files and hands them to Gmail through Android's own steps.
  A web app's storage can be cleared by the browser, and its sending path differed per platform ([spike](spikes/2026-11-12-share-and-pdf.md)).
  How it is built is recorded in [ADR-0002](adr/0002-native-android-app-structure-and-build.md).
- **Decided:** Thomas, 17 December 2026 (replaces the web app decided in the intake on 11 November 2026).

<a id="req-027"></a>**REQ-027 — Works offline (SHALL).**
abendkasse SHALL create, save and hand over an invoice without a network connection.

- **Rationale:** an invoice is often written backstage or on the way home.
- **Note:** saving into Google Drive and sending the email complete once the phone is online again; that is Drive's and Gmail's part.

<a id="req-028"></a>**REQ-028 — Free distribution through GitHub releases (SHALL).**
Each release SHALL publish a signed installation file for Android ([APK](glossary.md#apk)) on the repository's GitHub releases page.
Building and signing SHALL run in CI and SHALL need Thomas's approval for each release.
Distribution SHALL cost nothing.

- **Rationale:** Thomas installs and updates by tapping the APK on the release page.
  No app store account is needed.
- **Decided:** Thomas, 17 December 2026 (as decided for [Skip the Fluff](https://github.com/thomaswening/skip-the-fluff), Thomas's other Android app; replaces hosting on GitHub Pages).
  How the key is kept and what starts a release is in [ADR-0003](adr/0003-signed-releases-from-a-tag.md).

<a id="req-029"></a>**REQ-029 — Platform differences behind one interface, withdrawn (SHALL).**
Withdrawn by Thomas on 17 December 2026: with one platform, there are no platform differences to hide.

<a id="req-030"></a>**REQ-030 — Tax handling as data (SHALL).**
The invoice data SHALL record the tax case (first release: small-business rule only), the net amount, the VAT rate and the VAT amount, even though the first release fixes the rate at zero.

- **Acceptance:** adding VAT in a later release changes the PDF layout and the input screen, not the stored data model.
- **Rationale:** the small-business limits since 2025 (€25,000 turnover in the previous year, €100,000 in the current one, counting all self-employed turnover) mean many DJs charge VAT.
  Thomas may pass them himself.
- **Decided:** Thomas, in the intake, 11 November 2026; kept 17 December 2026.

<a id="req-031"></a>**REQ-031 — Open source (SHALL).**
abendkasse SHALL be published under GPL-3.0 in the public repository [thomaswening/abendkasse](https://github.com/thomaswening/abendkasse).

- **Decided:** Thomas, 11 November 2026 ([OPEN-H](#open-h)).

<a id="req-032"></a>**REQ-032 — No tax advice (SHALL).**
The README and the app SHALL state that abendkasse is not tax advice.
They SHALL state that the performer is responsible for the correctness of the invoices.

## 10. Later releases

Listed so that the first release leaves room for them.
Not detailed until a release takes them on.

<a id="req-049"></a>**REQ-049 — Rounding rule for hourly fees (COULD).**
A later release COULD round the length of an hourly gig by a rule, for example to the next half hour, set in the profile and overridable per venue and per gig.

- **Decided:** Thomas, 17 December 2026 (later, once the usual rule with bookers is clear).

<a id="req-045"></a>**REQ-045 — Searching past invoices (COULD).**
A later release COULD search and filter the invoice list ([REQ-033](#req-033)).

- **Note:** idea from the intake: each PDF embeds its invoice data (as a PDF attachment or metadata), so that the archive can be read back without a separate database.

<a id="req-034"></a>**REQ-034 — VAT (COULD).**
A later release COULD issue invoices with VAT for performers outside the small-business rule ([REQ-030](#req-030)).

<a id="req-035"></a>**REQ-035 — Logo and custom look (COULD).**
A later release COULD add a logo, colours and a choice of fonts.

<a id="req-036"></a>**REQ-036 — More items per invoice (COULD).**
A later release COULD add items besides the fee.

- **Example:** the common extras for DJs: travel costs (flat or per kilometre), accommodation, equipment hire, extra time, a deposit deducted, and several gigs for one client on one invoice.
- **Note:** the first release's data model already holds a list of items.

<a id="req-037"></a>**REQ-037 — Cancellation invoices (COULD).**
A later release COULD issue a cancellation invoice (*Stornorechnung*) that refers to a wrong invoice.

<a id="req-040"></a>**REQ-040 — Fixed folder (COULD).**
A later release COULD save each PDF into a fixed folder, on the phone or in Google Drive, without the save dialog ([REQ-019](#req-019)).

- **Rationale:** the PDFs usually go to the same folder, so the dialog costs a step each time.
- **Note:** Android lets the performer choose a folder on the phone once.
  It does not allow the Downloads folder itself, only a folder inside it.
- **Note:** whether Google Drive offers its folders this way is not known.
  If it does not, a Drive folder needs a sign-in with Google, a registered app there and the network permission that [REQ-024](#req-024) rules out.
- **Decided:** Thomas, 17 December 2026 (the dialog in the first release instead); 30 December 2026 (a folder on the phone too, to be investigated at some point; the dialog stays for now).

<a id="req-044"></a>**REQ-044 — Desktop version (COULD).**
A later release COULD run abendkasse on a computer.

- **Rationale:** until then, the Word export is the workaround on a computer ([REQ-043](#req-043)).
- **Decided:** Thomas, 17 December 2026.

<a id="open-decisions"></a>
## 11. Deferred capabilities and unresolved decisions

An open decision is resolved immediately before the work that depends on it, not in advance.
Several are better settled with evidence from a spike than by argument.
One settled early on a guess is worse than one settled late on a measurement.
The roadmap names, per phase, which decisions that phase needs; a phase is not complete until they are recorded here.
Each open decision therefore carries a **Needed by** note saying what it blocks.

A settled decision stays in this section, marked **Resolved** or **Recorded**.
It states the question, what holds now, who decided it and when, and why.
How it got there is in the [revision history](#revision-history) and in git.

<a id="open-a"></a>**OPEN-A — Invoice numbers.** [REQ-012](#req-012), [REQ-038](#req-038), [REQ-041](#req-041).
How do invoice numbers stay unique?

- **Resolved** (Thomas, 17 December 2026): a counter per year on the phone, pre-filled and editable, counting on from any number the performer types.
- **Rationale:** the phone is the only device that issues invoices, so a counter there cannot collide.
  The timestamp scheme of v0.6 existed only for several devices without a server.

<a id="open-b"></a>**OPEN-B — How the PDF reaches the email.** [REQ-022](#req-022).
How does the PDF get into the performer's email as an attachment?

- **Resolved** (Thomas, 17 December 2026): Android's email step, with recipient, subject, body and the PDF attached, through the app chooser.
- **Rationale:** on Android this is the standard way to hand a file to an email app.
  The browser route measured in the [share and PDF spike](spikes/2026-11-12-share-and-pdf.md) and proposed in [ADR-0001](adr/0001-share-on-phones-gmail-compose-on-computers.md) is rejected with the move to a native app ([REQ-026](#req-026)).

<a id="open-c"></a>**OPEN-C — Correcting an invoice already generated.** [REQ-039](#req-039).
Does a correction keep the invoice's number?

- **Resolved** (Thomas, 11 November 2026): by default it keeps the number; the performer can choose the next number instead.
- **Rationale:** keeping the number avoids gaps for a mistake found before sending.
  Only the performer knows whether the invoice has been sent.

<a id="open-d"></a>**OPEN-D — File naming.** [REQ-020](#req-020).
How are the PDFs named?

- **Resolved** (Thomas, 11 November 2026): the performer chooses from presets, default `Rechnung_<number>_<venue>.pdf`, every preset containing the number.
  The own pattern uses the item line's placeholder names (Thomas, 18 December 2026).
- **Rationale:** performers name files differently.
  The number in every name makes each file easy to find.

<a id="open-e"></a>**OPEN-E — Test devices.** [Reference platform](#reference-platforms).
Which devices and email programs does Thomas test on?

- **Resolved** (Thomas, 17 December 2026): his Android phone with the Gmail app; Word on his Windows laptop for the Word export.
- **Rationale:** these are the devices Thomas uses for invoices.

<a id="open-f"></a>**OPEN-F — Legal check of the mandatory details.** [REQ-005](#req-005), [REQ-008](#req-008), [REQ-012](#req-012), [REQ-021](#req-021).
Do the cited legal texts, as in force now, say what these requirements assume?

- **Candidates:** the texts to check: the mandatory details in §14 (4) UStG and §34a UStDV, the retention period in §14b UStG and the limits in §19 UStG, each as in force on 1 January 2025.
- **Resolved** (Thomas, 17 December 2026): the [legal check](spikes/2026-12-17-legal-check.md) confirms the requirements with two exceptions.
  A tax number, VAT ID or small-business ID is mandatory ([REQ-005](#req-005)).
  The small-business note names the exemption ([REQ-008](#req-008)).
- **Rationale:** Claude read the current texts and wrote the table; Thomas checked it and decided.

<a id="open-g"></a>**OPEN-G — PDF generation on the phone.** [REQ-017](#req-017), [REQ-018](#req-018), [REQ-043](#req-043).
How does abendkasse draw the PDF, and the Word document from the same content?

- **Recorded** (accepted by Thomas, 17 December 2026; [ADR-0002](adr/0002-native-android-app-structure-and-build.md)): Android's built-in PDF drawing with embedded Noto Sans, PDFBox for Android as the fallback; the Word file filled from a `.docx` template.
- **Rationale:** one A4 page with a table needs no library; a template needs no Word library on the phone.

<a id="open-h"></a>**OPEN-H — Licence.** [REQ-031](#req-031).
MIT or GPL-3.0?

- **Resolved** (Thomas, 11 November 2026): GPL-3.0.
- **Rationale:** distributed forks stay open source, so nobody can turn abendkasse into a closed paid app.
  Thomas's project Tante uses the same licence.

<a id="open-i"></a>**OPEN-I — The invoice flow on the phone.** [REQ-014](#req-014), [REQ-015](#req-015), [REQ-046](#req-046), [REQ-047](#req-047).
How should creating an invoice feel on the phone: screens, defaults, shortcuts?

- **Resolved** (Thomas, 17 December 2026): the list as start screen with a button "Neue Rechnung" and a setup on first start ([REQ-046](#req-046)); one form with venue suggestions and the item line, in two parts since 22 December 2026 ([REQ-014](#req-014)); pre-fill by one switch per field, fee only at first ([REQ-015](#req-015)); a preview that can be switched off, on at first ([REQ-047](#req-047)).
- **Rationale:** the list is where re-sending starts; the switches let the flow be tightened once the performer trusts it.

<a id="revision-history"></a>
## 12. Revision history

Each requirement and open decision states what holds now, with who decided and when.
This table says which pass changed what.
Git has every earlier wording.

| Version | Date | Pass | Changes |
|---|---|---|---|
| 0.1 | 11 Nov 2026 | Intake | First draft from the intake conversation. [REQ-001](#req-001) to [REQ-037](#req-037); [OPEN-A](#open-a) to [OPEN-H](#open-h). |
| 0.2 | 11 Nov 2026 | 1 | Per-device [number ranges](#number-range): rewrote [REQ-012](#req-012), added [REQ-038](#req-038) and [REQ-039](#req-039), changed [REQ-025](#req-025). Tax number shown when present ([REQ-005](#req-005)). German screens ([REQ-009](#req-009)). File-name presets ([REQ-020](#req-020)). GPL-3.0 ([REQ-031](#req-031)). Typical extra items listed ([REQ-036](#req-036)). Added [REQ-040](#req-040). Resolved [OPEN-C](#open-c), [OPEN-D](#open-d), [OPEN-H](#open-h); [OPEN-A](#open-a) and [OPEN-E](#open-e) in part; widened [OPEN-F](#open-f). |
| 0.3 | 11 Nov 2026 | 1, while planning the sending spike | Resolved [OPEN-E](#open-e): test devices and email programs; Apple platforms untested. |
| 0.4 | 11 Nov 2026 | Review of PR 1 | Editable clients and venues ([REQ-011](#req-011)). Precise date default ([REQ-015](#req-015)). Folder changeable; Firefox added to the reference platforms ([REQ-019](#req-019)). `ß` and accents in file names ([REQ-020](#req-020)). No third-party requests ([REQ-024](#req-024)). Added [REQ-041](#req-041) (moving to a new device), [REQ-042](#req-042) (data protection), [REQ-043](#req-043) (editable export, later). Letters assigned automatically ([OPEN-A](#open-a)). Widened [OPEN-F](#open-f). |
| 0.5 | 12 Nov 2026 | Second review of PR 1 | Item line editable per invoice ([REQ-006](#req-006)). Setup flow for further devices written out, with its one remaining gap ([OPEN-A](#open-a)). |
| 0.6 | 12 Nov 2026 | Second review of PR 1 | Timestamp and counter schemes replace per-device letters: rewrote [REQ-012](#req-012), [REQ-038](#req-038), [REQ-041](#req-041), the defined terms [invoice number](#invoice-number) and [number range](#number-range). Simplified [REQ-025](#req-025) and [REQ-039](#req-039). Resolved [OPEN-A](#open-a). |
| 0.7 | 12 Nov 2026 | Format | Brought to the new entry layout (claude-config PR 39): each requirement and open decision is a statement and a labelled list, one sentence per source line. Open decisions are phrased as questions. No requirement changed in substance. |
| 0.8 | 13 Nov 2026 | Share and PDF spike | Resolved [OPEN-B](#open-b) as proposed in [ADR-0001](adr/0001-share-on-phones-gmail-compose-on-computers.md). Acceptance per kind of device ([REQ-014](#req-014)). Second copy as a download ([REQ-019](#req-019)). Email program chosen in the profile ([REQ-022](#req-022)). Note on the sending step ([REQ-024](#req-024)). |
| 0.9 | 17 Dec 2026 | 3: native Android app for Thomas | Native Android app replaces the web app ([REQ-026](#req-026)); iOS out of scope ([REQ-004](#req-004)); desktop later ([REQ-044](#req-044), new). Counter only, editable ([REQ-012](#req-012), [REQ-038](#req-038)). Save dialog each time plus abendkasse's own copy ([REQ-019](#req-019), [REQ-021](#req-021)). Invoice list in the first release ([REQ-033](#req-033), moved from later releases); search later ([REQ-045](#req-045), new). Word export SHOULD, on demand ([REQ-043](#req-043)). Android's email step with the app chooser ([REQ-022](#req-022), [REQ-023](#req-023)). No network permission ([REQ-024](#req-024)). Android backup plus export file ([REQ-025](#req-025), [REQ-041](#req-041)). README privacy note instead of a website notice ([REQ-042](#req-042)). Releases as signed APKs ([REQ-028](#req-028)). Withdrew [REQ-029](#req-029). Fixed Drive folder later ([REQ-040](#req-040)). Resolved [OPEN-A](#open-a), [OPEN-B](#open-b) and [OPEN-E](#open-e) anew; method for [OPEN-F](#open-f); [OPEN-G](#open-g) recast for Android; added [OPEN-I](#open-i). |
| 0.10 | 17 Dec 2026 | Phone flow | Start screen and first start ([REQ-046](#req-046), new). Form with venue suggestions and the item line ([REQ-014](#req-014)). Pre-fill by one switch per field, fee only at first ([REQ-015](#req-015)). Switchable preview, on at first ([REQ-047](#req-047), new). A cancelled save uses no number ([REQ-019](#req-019)). Editable email templates ([REQ-022](#req-022)). Known venues listed without typing ([REQ-014](#req-014)). Number checked while typing, in the form `YYYY-NNN` ([REQ-038](#req-038)). Flat fee or hourly rate per venue ([REQ-048](#req-048), new; [REQ-011](#req-011), [REQ-016](#req-016)); rounding rule later ([REQ-049](#req-049), new). Resolved [OPEN-I](#open-i). |
| 0.11 | 17 Dec 2026 | Design | Recorded [OPEN-G](#open-g) in [ADR-0002](adr/0002-native-android-app-structure-and-build.md). Word file with the same content and a close layout ([REQ-043](#req-043)). |
| 0.12 | 17 Dec 2026 | Legal check | Resolved [OPEN-F](#open-f) with the [legal check](spikes/2026-12-17-legal-check.md). Tax number, VAT ID or small-business ID mandatory ([REQ-005](#req-005)). Note names the exemption ([REQ-008](#req-008)). |
| 0.13 | 17 Dec 2026 | Click dummy | Tapping an invoice in the list opens its PDF, with the actions below it ([REQ-033](#req-033)). |
| 0.14 | 17 Dec 2026 | Slice 0.1 | [REQ-024](#req-024)'s acceptance checks the merged manifest in CI. Android's app info does not list the internet permission. |
| 0.15 | 17 Dec 2026 | Slice 0.2 | Editorial: the first use of *merged manifest* links the glossary, as the docs check asks. No requirement changed. |
| 0.16 | 17 Dec 2026 | Slice 1.2 | An hourly fee follows the time that passes, also on a night when the clocks change ([REQ-048](#req-048)). The item text marks MEZ and MESZ on such a night ([REQ-007](#req-007)). |
| 0.17 | 18 Dec 2026 | Before slice 2.1 | The screens address the performer as *du* ([REQ-009](#req-009)). The setup cannot finish without name, address and a tax number, and says which is missing ([REQ-046](#req-046)). The file-name pattern and the email templates use the item line's placeholder names, `{Nummer}`, `{Datum}`, `{Veranstaltung}`, `{Veranstaltungsort}`, `{Stadt}` ([REQ-020](#req-020), [REQ-022](#req-022), [OPEN-D](#open-d)). |
| 0.18 | 18 Dec 2026 | Review of slice 2.1 | The screens are gender-neutral; terms of the law stay ([REQ-009](#req-009)). The setup checks the form of the postal code and of the three numbers ([REQ-046](#req-046)). The performer chooses the account holder's label on the invoice ([REQ-018](#req-018)). |
| 0.19 | 18 Dec 2026 | After slice 2.1 | The screens use the gender asterisk instead of the colon (*Kontoinhaber\*in*), as the DBSV recommends ([REQ-009](#req-009), [REQ-018](#req-018)). |
| 0.20 | 18 Dec 2026 | Before slice 2.2 | The number's year is the invoice date's year; after `999` the counter takes four digits ([REQ-012](#req-012), with the source). A lower typed number leaves the next proposal at the highest plus one ([REQ-038](#req-038)). |
| 0.21 | 18 Dec 2026 | Before slice 2.3 | Deleting all data asks whether the record of issued numbers is deleted too, and names the consequence for the counter ([REQ-042](#req-042)). |
| 0.22 | 18 Dec 2026 | Before slice 2.3 | The backup and the export include the invoice data, not the PDFs ([REQ-025](#req-025)). The import is offered in the setup and the settings; it is refused while clients, venues, invoices or issued numbers are stored, and replaces a profile only after asking ([REQ-041](#req-041)). The delete question says that a different number can be typed ([REQ-042](#req-042)). |
| 0.23 | 19 Dec 2026 | Review of PR 27 | Deleting all data always deletes the record of issued numbers; the question warns about the counter and says how to set it by hand ([REQ-042](#req-042)). |
| 0.24 | 19 Dec 2026 | Trying slice 3.1 | An edited item line is kept and marked when the gig data changes. A line that leaves out the gig date or a set time gets a note, and generating asks once ([REQ-006](#req-006)). |
| 0.25 | 19 Dec 2026 | Before slice 3.2 | The required fields are listed; the event name is one of them ([REQ-016](#req-016)). The box to keep a rate for the venue shows while the rate differs from the venue's, also for a venue without one ([REQ-048](#req-048)). Invoices prepared before the gig are a later COULD ([REQ-050](#req-050), new). |
| 0.26 | 19 Dec 2026 | Trying slice 3.2 | An end time equal to the start time and an invoice date in the future are refused ([REQ-016](#req-016)). |
| 0.27 | 20 Dec 2026 | Trying slice 3.2 | An invoice date before the gig date is refused ([REQ-016](#req-016)). |
| 0.28 | 20 Dec 2026 | Trying slice 3.2 | An end time equal to the start time means 24 hours, no longer refused ([REQ-007](#req-007)). A new client's postal code has five digits. Notes below a street without a number and below a gig over 12 hours ([REQ-016](#req-016)). |
| 0.29 | 20 Dec 2026 | New document rules | **IF** only for faults and errors; a normal choice or state is **WHEN** ([REQ-006](#req-006), [REQ-019](#req-019), [REQ-041](#req-041)). No **MAY** (none was used). |
| 0.30 | 22 Dec 2026 | Drafts and form split, after trying slice 3.3 | Every entry is kept as an [invoice draft](#invoice-draft) ([REQ-051](#req-051), new), several are listed above the invoices ([REQ-052](#req-052), new), and a draft finished later has fixed rules for number, date and rate ([REQ-053](#req-053), new; [REQ-013](#req-013), [REQ-048](#req-048)). Invoices prepared before the gig move into the first release ([REQ-050](#req-050), from later releases). The form has two parts, a new venue its own screen ([REQ-014](#req-014), [OPEN-I](#open-i)); "Weiter" checks part 1 ([REQ-016](#req-016)). One question lists all notes ([REQ-016](#req-016), [REQ-006](#req-006)). Drafts are in the backup and the export, block an import and go with all data ([REQ-025](#req-025), [REQ-041](#req-041), [REQ-042](#req-042)). Editorial: Status cut to four bullets; **WHERE** replaced by **WHEN** ([REQ-015](#req-015), [REQ-023](#req-023), [REQ-048](#req-048)); [REQ-017](#req-017) no longer calls [OPEN-G](#open-g) open. |
| 0.31 | 22 Dec 2026 | Building slice 3.5 | The example quotes the note below the item line in its new wording, since the date and the times are now on part 1 ([REQ-006](#req-006)). No requirement changed in substance. |
| 0.32 | 22 Dec 2026 | Before slice 3.6 | The last invoice for a venue is the one with the highest number. A rate that was not kept for the venue is not proposed. A fee typed before the venue stays, with a note that names the venue's fee ([REQ-015](#req-015)); the question about the notes lists it ([REQ-016](#req-016)). A client's email address that cannot be one is refused ([REQ-023](#req-023), [REQ-016](#req-016)). |
| 0.33 | 22 Dec 2026 | Before slice 3.7 | The form shows the recipient of the email for a stored client and lets the performer change, add or empty it. The recipient belongs to the invoice; a tick keeps it for the client. A draft keeps its changed recipient ([REQ-023](#req-023)). The check of an email address covers it ([REQ-016](#req-016)). |
| 0.34 | 22 Dec 2026 | After trying slice 3.7 | An invoice uses venues and clients and creates new ones, but never changes stored ones; lasting changes belong in their own editors ([REQ-011](#req-011)). The changed recipient and its tick are gone: the form only shows the recipient, for new venues too ([REQ-023](#req-023), [REQ-016](#req-016)). |
| 0.35 | 22 Dec 2026 | Before slice 3.9 | Nobody owns the client or the fee of a gig: a venue has no client and no rate of its own. The client comes from the last invoice for the venue and can be changed on part 1; the fee comes from the last invoice for the client, with a line that names the gig it is from ([REQ-011](#req-011), [REQ-014](#req-014), [REQ-015](#req-015)). Gone: the box to keep a rate ([REQ-048](#req-048)) and the note on a changed rate in a draft ([REQ-053](#req-053), [REQ-016](#req-016)). The recipient follows the chosen client ([REQ-023](#req-023)). Older data is linked by name and address ([REQ-041](#req-041)). |
| 0.36 | 24 Dec 2026 | Before slice 4.1 | The client editor also opens from an invoice. Name and city identify a venue, so several can share a name ([REQ-011](#req-011), [REQ-014](#req-014)). The editors make the checks of the form ([REQ-016](#req-016)). A venue or client is deleted from its list, with "Rückgängig" ([REQ-042](#req-042)). Any invoice can be corrected and takes the client as stored now ([REQ-039](#req-039), [REQ-033](#req-033)). |
| 0.37 | 24 Dec 2026 | Slice 4.2 | A missing copy of the PDF is created again from the stored invoice, and the screen says so; what sending and saving again do ([REQ-033](#req-033)). Deleting all data names the PDF copies, which the app had left behind ([REQ-042](#req-042)). |
| 0.38 | 26 Dec 2026 | Slice 4.3 | How a correction works: what it says about the invoice it replaces, its date, its number in a new year and its one draft per invoice ([REQ-039](#req-039)); how a replaced invoice is marked ([REQ-033](#req-033)); the end `_berichtigt` of the file name ([REQ-020](#req-020)). [REQ-010](#req-010), [REQ-012](#req-012), [REQ-018](#req-018), [REQ-038](#req-038), [REQ-052](#req-052) and [REQ-053](#req-053) say what holds for a correction. |
| 0.39 | 30 Dec 2026 | Trying slice 4.3 | A correction says that a version already sent must be kept for eight years. A replaced invoice cannot be corrected again and leads to the newest one ([REQ-039](#req-039)). |
| 0.40 | 30 Dec 2026 | Trying slice 4.3 | Messages never pile up: a new one replaces the one shown, and several deletions of a kind share one "Rückgängig" ([REQ-042](#req-042), [REQ-052](#req-052)). |
| 0.41 | 30 Dec 2026 | Trying slice 4.3 | A correction that would change nothing on the invoice is refused ([REQ-039](#req-039)). |
| 0.42 | 30 Dec 2026 | Before the first release | The Word export comes after v0.1.0 ([REQ-043](#req-043)). How a release is signed and started is in [ADR-0003](adr/0003-signed-releases-from-a-tag.md); corrected: Skip the Fluff has decided on such releases but not built them yet ([REQ-028](#req-028)). |
| 0.43 | 30 Dec 2026 | First release | v0.1.0 is out. No requirement changes. |
| 0.44 | 30 Dec 2026 | Slice 6.1 | After saving, the performer chooses between the email, any other app and sending later ([REQ-022](#req-022)); an opened invoice offers the same ([REQ-033](#req-033)). [REQ-001](#req-001), [REQ-019](#req-019) and [REQ-047](#req-047) speak of sending instead of the email. A fixed folder on the phone joins the one in Google Drive as a later possibility ([REQ-040](#req-040)). |
