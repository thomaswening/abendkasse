# Check: the rules for correcting an invoice

Date: 25 December 2026 | For: [REQ-039](../requirements.md#req-039), [REQ-005](../requirements.md#req-005), [REQ-012](../requirements.md#req-012)

This check asks what German invoice law requires of a corrected invoice, before slice 4.3 is built.
Claude read the texts and wrote this record; Thomas decides.
It is not tax advice ([REQ-032](../requirements.md#req-032)).

## Question

What must a corrected invoice of a business under the [small-business rule](../glossary.md#small-business-rule) say about the invoice it replaces, which number does it have, and which date?

## Method

The law texts were read on [gesetze-im-internet.de](https://www.gesetze-im-internet.de/) on 25 December 2026.
The administrative guideline UStAE was read on a secondary site, because the pages of the Federal Ministry of Finance did not answer that day.
Quotes are short excerpts; the linked pages hold the full wording.

| Source | Link |
|---|---|
| §14 [UStG](../glossary.md#ustg) (invoices) | [§14](https://www.gesetze-im-internet.de/ustg_1980/__14.html) |
| §14c UStG (VAT shown without entitlement) | [§14c](https://www.gesetze-im-internet.de/ustg_1980/__14c.html) |
| §31 UStDV (details in an invoice) | [§31](https://www.gesetze-im-internet.de/ustdv_1980/__31.html) |
| §34a UStDV (invoices of small businesses) | [§34a](https://www.gesetze-im-internet.de/ustdv_1980/__34a.html) |
| UStAE 14.11 (correcting invoices) | [UStAE 14.11](https://www.steuerschroeder.de/steuergesetze/ustae/14.11) |

## Result

| Question | What the texts say | What abendkasse does |
|---|---|---|
| Do the rules apply to a small business? | §34a UStDV: "§ 31 gilt entsprechend" | follows §31 (5) UStDV |
| Must the correction name the first invoice? | §31 (5) UStDV: by a document "spezifisch und eindeutig auf die Rechnung bezogen" | names its number and its date |
| Is a wording prescribed? | no | "Berichtigte Rechnung", "Ersetzt die Rechnung … vom …." |
| Does it need a new number? | UStAE 14.11 (1): not required; the number of the first invoice is normally enough as the reference | keeps the number by default, offers the next one |
| Which date does it have? | an invoice needs an issue date (§14 (4) no. 3 UStG, §34a UStDV); none is prescribed for a correction | the day of the correction, which the [performer](../glossary.md#performer) can change |
| Must the first invoice be returned or cancelled? | UStAE 14.11 (1): returning it is not required | asks for neither |
| Is a wrong VAT amount a case? | §14c UStG concerns VAT shown separately, which this invoice never does | nothing |

## Not checked

- The official pages of the UStAE.
  Only the publication in the *Bundessteuerblatt* is binding.
- Whether a number may be kept in a new year.
  No text says anything about it for a correction.
  §14 (4) no. 4 UStG asks for a number issued once, and the corrected invoice is the same invoice.
- Whether the first version must be kept next to the corrected one.
  [§14b UStG](https://www.gesetze-im-internet.de/ustg_1980/__14b.html) asks for a copy of every invoice issued, for eight years ([REQ-021](../requirements.md#req-021)).
  It names no exception for an invoice corrected later, and no text read here speaks of that case.

## Conclusion

A corrected invoice that names the number and the date of the first one meets the rule on the reference.
It may keep its number.

## Decisions

Decided by Thomas, 26 December 2026:

- The title is "Berichtigte Rechnung", with the line "Ersetzt die Rechnung 2026-014 vom 21.12.2026." below it.
- An invoice that was never sent can do without both.
- The date is the day of the correction, and the performer can change it.
- The number can be kept in a new year.

Decided by Thomas, 30 December 2026: abendkasse follows the text of §14b UStG and asks the performer to keep a version already sent for eight years.
