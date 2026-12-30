<h1>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="branding/generated/lockup-dark.svg">
    <img alt="abendkasse" src="branding/generated/lockup-light.svg" height="80">
  </picture>
</h1>

Gig done. Invoice sent.

abendkasse writes invoices for DJs after the gig.
You type in only what changes ([venue](docs/glossary.md#venue), event, date, times, fee) and press one button.
abendkasse fills in everything else, generates the PDF, saves it with your other invoices and opens your email with the PDF attached.
You review and send.

It is a free Android app, for Android 10 and later.
No app store, no account, no server: abendkasse has no permission to use the internet, so your data stays on your phone until you send or save an invoice.

## Status

The [first release](docs/glossary.md#first-release), [0.1.0](https://github.com/thomaswening/abendkasse/releases/tag/v0.1.0), is out since 30 December 2026.
abendkasse takes the [performer](docs/glossary.md#performer)'s details once, keeps an unfinished invoice as a [draft](docs/requirements.md#invoice-draft), turns a gig into an invoice PDF, saves it where you choose and opens your email with it attached.
Earlier invoices can be opened, sent, saved again and corrected.
It serves one German performer under the [small-business rule](docs/glossary.md#small-business-rule) (§19 UStG): its author, a DJ.
Sending by WhatsApp comes next ([where the project stands](docs/roadmap.md#where-the-project-stands)).

To install it, download the signed [APK](docs/glossary.md#apk) from the [releases page](https://github.com/thomaswening/abendkasse/releases/latest).
Every release is signed with the same [key](docs/glossary.md#signing-key), whose certificate has this SHA-256 fingerprint:

```text
4D:0F:8D:A8:74:68:CA:1F:9B:1E:15:0D:1E:C6:92:96:A3:52:E6:92:24:16:C8:86:C4:2D:68:61:7A:EF:DC:B5
```

- [Requirements](docs/requirements.md): what abendkasse must do, and the decisions behind it.
- [Roadmap](docs/roadmap.md): what is built next, slice by slice.
- [Glossary](docs/glossary.md): the terms these documents use.
- [Development](docs/development.md): how to build and test the app, and what each CI check wants.

This project is worked in client mode: its author decides the requirements and checks the behaviour, Claude writes the code. <!-- glossary-ignore: client -->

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

## Licence

[GPL-3.0](LICENSE).
