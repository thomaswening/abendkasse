# Your first invoice

This tutorial takes you from an empty phone to your first invoice, sent by email.
You enter your own details once.
After that, an invoice needs only the gig and the fee.

The app is in German.
This page names every button as you see it and says in brackets what it means.
The pictures show an invented DJ, Max Mustermann, who played at the invented Bar Example.

## Before you start

First check that abendkasse writes the kind of invoice you need: [Is it for you?](../../../README.md#is-it-for-you)

Then have these at hand:

- an Android phone with Android 10 or later, and an email app on it
- your tax number (*Steuernummer*), as it stands on letters from your tax office
- your IBAN
- a gig you have played and want to invoice: its date, start, end and fee, and the name and address the invoice goes to

Nothing leaves your phone until you save or send the invoice yourself.

## Step 1: Install the app

1. On your phone, open the [download page](https://github.com/thomaswening/abendkasse/releases/latest).
2. Under **Assets**, tap the file whose name ends in `.apk`. It is the app.
3. Open the downloaded file and tap **Installieren** (install).

Android will probably warn you first, because the app does not come from the Play Store.
[Install and update abendkasse](../how-to/install-and-update.md) explains the warning and shows what to tap.

## Step 2: Enter your details

Open abendkasse.
It asks for your details in four steps.
**Weiter** (next) takes you to the next step, **Zurück** (back) to the one before.
Fields marked *freiwillig* are optional.

1. **Name und Anschrift** (name and address): your name, your stage name if you have one, and your address.
2. **Kontakt** (contact): your email address and phone number. Both are optional and appear at the top of the invoice.
3. **Steuernummer** (tax number): choose which kind of number you have, then type it in. Your personal *Steuer-ID* is not one of them.
4. **Bankverbindung** (bank details): the account your fee is paid into. Your name is filled in already. Type in your IBAN.

Check your name, address and phone number once more.
They will be on every invoice.
Then tap **Fertig** (done).

<img src="../images/setup-name.png" alt="Step 1 of 4: name, stage name, street, postal code and town are filled in" width="240"> <img src="../images/setup-bank.png" alt="Step 4 of 4: name on the account, IBAN, BIC and bank are filled in" width="240">

You now see the start screen.
It says *Noch keine Rechnungen* (no invoices yet).

## Step 3: Enter the gig

1. Tap **Neue Rechnung** (new invoice).
2. In **Veranstaltungsort** (venue), type the name of the place you played at. <!-- glossary-ignore: venue -->
3. abendkasse does not know this place yet. Tap **Stadt und Rechnungsadresse eingeben** (enter city and invoice address).
4. Type in the city.
5. In **Rechnung an** (invoice to), type the name of the company or person who pays you. The fields for the address appear below it.
6. Fill in the address. If you know their email address, add it too. It will then be filled in when you send the invoice.
7. Tap **Übernehmen** (apply).

<!-- glossary-ignore: venue -->
<img src="../images/new-venue.png" alt="The new venue: its city, and the name, address and email address the invoice goes to" width="240">

You are back at the gig.

1. In **Veranstaltung** (event), type the name of the night.
2. Tap **Datum des Auftritts** (date of the gig) and pick the day. If you played past midnight, pick the day you started.
3. Tap **Beginn** (start) and **Ende** (end) and pick the times.
4. Tap **Weiter**.

<!-- glossary-ignore: venue -->
<img src="../images/gig.png" alt="Part 1 of 2: venue, event, date, start and end of the gig are filled in" width="240">

Next time you play there, you pick the place from a list.
abendkasse then knows the city and the address.

## Step 4: Enter the fee

1. Type your fee into **Honorar in EUR** (fee in euros). If you are paid by the hour, tap **Stundensatz** (hourly rate) first and type in the rate.
2. Read the **Positionszeile** (item line). This sentence will be on the invoice. abendkasse wrote it from what you entered.
3. Look at the **Rechnungsnummer** (invoice number). abendkasse starts each year at 001. Have you written other invoices this year? Then type in your next free number, such as `2026-008`. abendkasse counts on from there. <!-- glossary-ignore: invoice number -->
4. Tap **Rechnung erstellen** (create invoice).

<!-- glossary-ignore: invoice number -->
<img src="../images/fee.png" alt="Part 2 of 2: a fee of 200 euros, the item line, the invoice date and the invoice number 2026-001" width="240">

## Step 5: Check and save the invoice

You now see the finished invoice.
Nothing is saved yet.

<img src="../images/invoice.png" alt="The finished invoice 2026-001 over 200 euros, from DJ Example to Example Events GmbH" width="480">

1. Read it once from top to bottom. If something is wrong, tap the arrow at the top left and change it.
2. Tap **Speichern** (save).
3. Android asks where to put the PDF. Choose a folder you will find again, such as one for this year's invoices. The ☰ menu at the top left lists other places, such as Google Drive.
4. Tap **Speichern** once more.

## Step 6: Send it

abendkasse asks how you want to send the invoice.
Version 0.1.0 does not ask yet: it opens the email at once.

<img src="../images/send.png" alt="The invoice 2026-001 is saved. Three choices: send by email, share with another app, send later" width="240">

- **Per E-Mail senden** (send by email) opens a new email with the invoice attached. The subject and the text are filled in.
- **Mit anderer App teilen** (share with another app) hands the PDF to WhatsApp or any other app. [Send an invoice by WhatsApp](../how-to/send-by-whatsapp.md) shows how.
- **Später senden** (send later) sends nothing. The invoice waits on the start screen: tap it, then **Senden** (send).

To send it by email:

1. Tap **Per E-Mail senden**. If you have several email apps, Android asks which one to use.
2. Check the address in the **To** field, or type it in.
3. Add your name below *Mit freundlichen Grüßen*. abendkasse does not do that yet.
4. Send the email.

Go back to abendkasse.
After your first invoice, it reminds you to keep your invoices for eight years.
The PDFs you save are your archive, not the app.
Tap **Verstanden** (understood).

## What you have now

Your invoice is written and, unless you chose to send it later, sent.
The PDF is in the folder you chose, and the start screen lists the invoice.

<img src="../images/start.png" alt="The start screen lists Bar Example, invoice 2026-001 of 17 August 2026, 200 euros" width="240">

Your next invoice is shorter: tap **Neue Rechnung**, pick the place and enter the date, the times and the fee.

Were you only practising?
Under **Einstellungen** (settings), **Alle Daten löschen** (delete all data) empties the app, your own details included.
Do this only if you have not sent an invoice from it, because the numbering starts again at 001.
