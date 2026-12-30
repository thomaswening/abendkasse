# abendkasse: Glossary

This glossary explains the terms a reader of abendkasse's documents may not know.
Each entry is tagged by where the term comes from:

- *domain*: German tax and invoicing law, found in tax guides;
- *engineering*: software engineering, found in programming references;
- *project*: coined by abendkasse, or used by abendkasse in a sense of its own.

A document links a term on its first use, e.g. `[share sheet](glossary.md#share-sheet)`.
Anchors never change: a renamed term keeps its old anchor.
Where [requirements.md](requirements.md) defines a term bindingly, the entry here is a one-line gloss and the requirements' wording governs.

Fixed labels after an entry relate it to others: **Kind of** names the broader term, **See also** related terms, **Not to be confused with** a look-alike with another meaning, **Defined in** the document whose wording governs.

<a id="adr"></a>**ADR** (architecture decision record) *(engineering)*: a short document that records one design decision, its context and the alternatives weighed.
Example: a record "Generate the PDF with pdf-lib" that names the libraries compared and why one won.

<a id="apk"></a>**APK** (Android package) *(engineering)*: the file that installs an app on Android, as an `.msi` does on Windows.
A release of abendkasse is one signed APK on the GitHub releases page.

<a id="client"></a>**client** (*Rechnungsempfänger*) *(project)*: who receives and pays the invoice.
Example: the company that operates a club.

- Not to be confused with: [venue](#venue)
- Defined in: [requirements.md](requirements.md#client)

<a id="datastore"></a>**DataStore** *(engineering)*: Android's store for settings and small typed data, comparable to .NET's `ApplicationSettingsBase`.
abendkasse keeps the profile and the switches in it.

<a id="ddg"></a>**DDG** (*Digitale-Dienste-Gesetz*) *(domain)*: the German Digital Services Act.
Its §5 says which websites must carry a legal notice (*Impressum*) naming who runs them.
Example: a shop website must; whether a free open-source project page must is checked in [OPEN-F](requirements.md#open-f).

<a id="file-system-access-api"></a>**File System Access API** *(engineering)*: a browser interface that lets a web app read and write files in a folder the user picked once.
Like a .NET program holding a path from a `FolderBrowserDialog`, except the browser asks the user for permission.
Example: abendkasse saves every invoice into `Rechnungen/2026/` without a save dialog.
Available in desktop Chrome and Edge, not in Firefox, Safari or on phones.

- See also: [progressive web app](#pwa)

<a id="first-release"></a>**first release** (MVP) *(project)*: the smallest version of abendkasse that Thomas uses instead of his Word template.

- Defined in: [requirements.md](requirements.md#first-release)

<a id="gdpr"></a>**GDPR** (DSGVO) *(domain)*: the EU General Data Protection Regulation.
It governs how personal data, such as a name, an address or an IP address, may be stored and used.
Example: a performer keeping a private client's address for an invoice may do so, because the law requires keeping invoices.

<a id="gig-data"></a>**gig data** *(project)*: what changes from one invoice to the next: venue, client, event name, date, start and end time, fee.

- See also: [profile](#profile)
- Defined in: [requirements.md](requirements.md#gig-data)

<a id="invoice-draft"></a>**invoice draft** (*Entwurf*) *(project)*: an invoice that is started and not yet saved as a PDF.
It has no [invoice number](#invoice-number) of its own.
Example: last night's gig with the fee still missing.

- Defined in: [requirements.md](requirements.md#invoice-draft)

<a id="invoice-number"></a>**invoice number** *(project)*: the number that identifies an invoice uniquely for the performer.
The year of the invoice date and a counter that starts again each year.
Example: `2026-003`.

- Defined in: [requirements.md](requirements.md#invoice-number)

<a id="jetpack-compose"></a>**Jetpack Compose** *(engineering)*: Android's toolkit for drawing screens in Kotlin code, roughly what XAML does in markup.

<a id="konsist"></a>**Konsist** *(engineering)*: a library that reads Kotlin source code in a test and checks rules about it, comparable to ArchUnitNET in .NET.
Example: a test that fails if any file imports `java.net`.

<a id="merged-manifest"></a>**merged manifest** *(engineering)*: the app's manifest after the build has merged in the manifests of every library, as it goes into the [APK](#apk).
The manifest lists, among other things, the permissions the app asks for.
Example: a library that needs the network adds `INTERNET` to the merged manifest, though the app's own manifest does not have it.

<a id="mesz"></a>**MESZ** (*mitteleuropäische Sommerzeit*) *(domain)*: Germany's summer time, two hours ahead of UTC (§ 4 EinhZeitG).
It runs from the last Sunday in March at 02:00 to the last Sunday in October at 03:00.

- See also: [MEZ](#mez)

<a id="mez"></a>**MEZ** (*mitteleuropäische Zeit*) *(domain)*: Germany's legal time outside summer time, one hour ahead of UTC (§ 4 EinhZeitG).
On the night it returns, the hour from 02:00 to 03:00 happens twice.

- See also: [MESZ](#mesz)

<a id="number-range"></a>**number range** (Nummernkreis) *(domain)*: a series of invoice numbers, each issued once.
German law allows any number of them, for example one per year.
Example: `2026-001`, `2026-002`, … is the range for 2026.

- See also: [invoice number](#invoice-number)
- Defined in: [requirements.md](requirements.md#number-range)

<a id="obtainium"></a>**Obtainium** *(engineering)*: a free Android app that lists other apps, watches their release pages and installs an update on a tap.
Example: it offers the new test build of abendkasse soon after CI has built it.

- See also: [pre-release](#pre-release)
- Defined in: [Obtainium's repository](https://github.com/ImranR98/Obtainium).

<a id="performer"></a>**performer** *(project)*: the person who played the gig and issues the invoice.
Example: a DJ who invoices a club.

- Defined in: [requirements.md](requirements.md#performer)

<a id="pre-release"></a>**pre-release** *(engineering)*: a GitHub release marked as not ready for use, which GitHub never shows as the latest release.
Example: the pre-release `test-build` holds the newest test build.

- Not to be confused with: [first release](#first-release).

<a id="profile"></a>**profile** *(project)*: the performer's fixed data that pre-fills every invoice: name, address, tax number, bank details, text templates.

- See also: [gig data](#gig-data)
- Defined in: [requirements.md](requirements.md#profile)

<a id="pwa"></a>**progressive web app** (PWA) *(engineering)*: a website that a browser can install like an app, with its own icon and window, that keeps working offline.
Example: abendkasse, opened once from GitHub Pages and added to the phone's home screen.

<a id="reference-invoice"></a>**reference invoice** *(project)*: Thomas's current invoice from a Word template, kept privately.
A cross-check for layout and content, not a specification.

- Defined in: [requirements.md](requirements.md#reference-invoice)

<a id="robolectric"></a>**Robolectric** *(engineering)*: a library that simulates Android on the build machine, so that tests of Android code run without a phone.
It does not have all of Android: drawing a PDF, for example, needs a phone or an emulator.

<a id="roborazzi"></a>**Roborazzi** *(engineering)*: a library that draws a screen inside [Robolectric](#robolectric) and saves it as a picture.
abendkasse uses the pictures as the screenshots of each pull request's demo report.

<a id="room"></a>**Room** *(engineering)*: Android's library for an SQLite database on the phone, comparable to Entity Framework Core.
abendkasse keeps invoices, venues and clients in it.

<a id="share-sheet"></a>**share sheet** *(engineering)*: the operating system's "Share" panel, which hands a file or text to another app the user picks.
Example: on Android, tapping "Share" and picking Gmail opens a new email with the PDF attached.

- See also: [Web Share API](#web-share-api)

<a id="signing-key"></a>**signing key** *(engineering)*: the secret key that signs every release of an Android app.
Android installs an update only if it is signed with the same key as the installed app.
Example: whoever loses abendkasse's key can never update the installed app again.

- See also: [APK](#apk)

<a id="small-business-rule"></a>**small-business rule** (*Kleinunternehmerregelung*, §19 UStG) *(domain)*: the German rule that a business with small turnover charges no VAT.
Since 1 January 2025 it applies while the turnover was at most €25,000 in the previous year and stays at most €100,000 in the current year.
The invoice must then say that no VAT is charged.
Example: a DJ with €8,000 a year from gigs and no other self-employed income.

- See also: [UStG](#ustg)

<a id="ustg"></a>**UStG** (*Umsatzsteuergesetz*), **UStDV** (*Umsatzsteuer-Durchführungsverordnung*) *(domain)*: the German VAT act and its implementing ordinance. §14 UStG lists what an invoice must contain, §14b how long it is kept, §19 the [small-business rule](#small-business-rule). §34a UStDV lists the shorter set of details for a small business's invoice.

<a id="venue"></a>**venue** *(project)*: where the gig took place, with a city.
It has no [client](#client) of its own: each invoice says who pays.
Example: "Club Example, Hamburg".

- Not to be confused with: [client](#client)
- Defined in: [requirements.md](requirements.md#venue)

<a id="web-share-api"></a>**Web Share API** *(engineering)*: a browser interface that opens the [share sheet](#share-sheet) from a web app, with files, a title and a text.
Example: `navigator.share({ files: [pdf], title: "Rechnung 2026-003", text: "…" })`.
Supported on Android and iOS.
Desktop support varies.

- See also: [File System Access API](#file-system-access-api)
