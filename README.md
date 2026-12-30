<h1>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="branding/generated/lockup-dark.svg">
    <img alt="abendkasse" src="branding/generated/lockup-light.svg" height="80">
  </picture>
</h1>

Gig done. Invoice sent.

abendkasse writes invoices for DJs after the gig.
You type in only what changes ([venue](docs/glossary.md#venue), event, date, times, fee) and press one button.
abendkasse fills in everything else, generates the PDF, saves it with your other invoices and hands it to your email, WhatsApp or any other app.
You review and send.

It is a free Android app, for Android 10 and later.
No app store, no account, no server: abendkasse has no permission to use the internet, so your data stays on your phone until you send or save an invoice.

**New here? Start with [Your first invoice](docs/user/tutorials/first-invoice.md).**
It takes you from installing the app to sending the invoice, with pictures.
You need to know nothing about GitHub or programming.

Guides for single tasks:

- [Install and update abendkasse](docs/user/how-to/install-and-update.md)
- [Correct an invoice](docs/user/how-to/correct-an-invoice.md)
- [Move to a new phone](docs/user/how-to/move-to-a-new-phone.md)
- [Send an invoice by WhatsApp](docs/user/how-to/send-by-whatsapp.md)

## Is it for you?

abendkasse works for you if all of these are true:

- You are self-employed **in Germany** and get paid for gigs as a DJ.
- You charge no VAT because you use the [small-business rule](docs/glossary.md#small-business-rule) (*Kleinunternehmer*, §19 [UStG](docs/glossary.md#ustg)).
- Your [client](docs/glossary.md#client) has an address in Germany.

What it cannot do today:

| Not possible | Why | Planned |
|---|---|---|
| travel or hotel costs as a line of their own | an invoice has one item, the gig | yes |
| the app's screens in English | they are in German | yes |
| invoices in English | the invoice goes to clients in Germany | only if someone needs it |
| invoices with VAT | the invoice always says that you charge none | not decided |
| e-invoices (XRechnung, ZUGFeRD) | the invoice is a PDF | not decided |
| DJs or clients in Austria, Switzerland or any other country | other countries have their own rules for invoices; abendkasse knows only the German ones and accepts only German postal codes | no |

"Planned" is no promise of a date.
The order of what comes next is in the [roadmap](docs/roadmap.md#milestone-2-everyday-use).

## Status

The [first release](docs/glossary.md#first-release), [0.1.0](https://github.com/thomaswening/abendkasse/releases/tag/v0.1.0), is out since 30 December 2026.
abendkasse takes the [performer](docs/glossary.md#performer)'s details once, keeps an unfinished invoice as a [draft](docs/requirements.md#invoice-draft), turns a gig into an invoice PDF, saves it where you choose and hands it to your email or any other app.
Earlier invoices can be opened, sent, saved again and corrected.
It was built for its author, a DJ who uses it for real invoices.
Sending with any app, such as WhatsApp, is newer than 0.1.0 and comes with the next release.
What is built next is in the [roadmap](docs/roadmap.md#where-the-project-stands).

To install it, download the signed [APK](docs/glossary.md#apk) from the [releases page](https://github.com/thomaswening/abendkasse/releases/latest).
[Install and update abendkasse](docs/user/how-to/install-and-update.md) shows how.
Every release is signed with the same [key](docs/glossary.md#signing-key), whose certificate has this SHA-256 fingerprint:

```text
4D:0F:8D:A8:74:68:CA:1F:9B:1E:15:0D:1E:C6:92:96:A3:52:E6:92:24:16:C8:86:C4:2D:68:61:7A:EF:DC:B5
```

- [Requirements](docs/requirements.md): what abendkasse must do, and the decisions behind it.
- [Roadmap](docs/roadmap.md): what is built next, slice by slice.
- [Glossary](docs/glossary.md): the terms these documents use.
- [Development](docs/development.md): how to build and test the app, and what each CI check wants.

## Your data

abendkasse keeps your data only on your phone.
It has no permission to use the internet and collects nothing.
If your phone's backup is on, Android copies the data, without the PDFs, to your Google account.

## Your invoices

abendkasse is not tax advice.
You are responsible for the correctness of your invoices.

You must keep invoices for eight years (§14b [UStG](docs/glossary.md#ustg)).
Your archive is the PDFs you save, for example in Google Drive.
abendkasse's own copy is not an archive: it is lost when you uninstall the app or delete its data.

## How it is built

abendkasse is engineered by its author and written with Claude, Anthropic's AI model.
The author is responsible for the requirements, the design decisions and the rules the work follows.
Claude writes the Kotlin code within them.

- **Requirements first.** What the app does is [written down](docs/requirements.md) before it is built, with an example and a reason.
- **Decisions on record.** Each important technical choice has a [record](docs/adr/README.md) of why it was made and what was rejected.
- **Checked on every change.** Automated tests run on every change. The build fails if the app asks for access to the internet.
- **Tried on a phone.** The author tries new features on a phone, following written steps with the expected results.

## Licence

[GPL-3.0](LICENSE).
