# Check: the invoice requirements against the current law texts

Date: 17 December 2026 | For: [OPEN-F](../requirements.md#open-f), [REQ-004](../requirements.md#req-004), [REQ-005](../requirements.md#req-005), [REQ-008](../requirements.md#req-008), [REQ-012](../requirements.md#req-012), [REQ-021](../requirements.md#req-021), [REQ-030](../requirements.md#req-030)

This check compares what the requirements assume about German invoice law with the law texts as published on 17 December 2026.
Claude read the texts and wrote this table; Thomas checks the table and decides ([OPEN-F](../requirements.md#open-f)).
It is not tax advice ([REQ-032](../requirements.md#req-032)).

## Question

Do the cited texts, as in force now, say what the requirements assume about an invoice of a business under the [small-business rule](../glossary.md#small-business-rule)?

## Method

The texts were read on [gesetze-im-internet.de](https://www.gesetze-im-internet.de/), the federal government's publication of the law in force, on 17 December 2026.
The administrative guideline UStAE was read on a secondary site that reproduces the official 2024 edition; only its publication in the *Bundessteuerblatt* is binding.
Quotes are short excerpts; the linked pages hold the full wording.

| Source | Link |
|---|---|
| §14 [UStG](../glossary.md#ustg) (invoices) | [§14](https://www.gesetze-im-internet.de/ustg_1980/__14.html) |
| §14b UStG (retention) | [§14b](https://www.gesetze-im-internet.de/ustg_1980/__14b.html) |
| §14c UStG (VAT shown without entitlement) | [§14c](https://www.gesetze-im-internet.de/ustg_1980/__14c.html) |
| §19 UStG (small businesses) | [§19](https://www.gesetze-im-internet.de/ustg_1980/__19.html) |
| §33 UStDV (invoices up to 250 euros) | [§33](https://www.gesetze-im-internet.de/ustdv_1980/__33.html) |
| §34a UStDV (invoices of small businesses) | [§34a](https://www.gesetze-im-internet.de/ustdv_1980/__34a.html) |
| UStAE 14.5 ([invoice numbers](../glossary.md#invoice-number)) | [UStAE 14.5](https://www.steuerschroeder.de/steuergesetze/ustae/14.5) |

## Result

Each row compares a requirement as it stood in version 0.11 with the law.
**Holds** means an invoice built to it meets the law.
**Fell short** means it may not; the row says what version 0.12 changes.

| Requirement assumes | The law says | Verdict |
|---|---|---|
| [REQ-005](../requirements.md#req-005): a small business's invoice needs name and address of both sides, date, service, fee and the small-business note; the tax number only "when present". | §34a UStDV lists six details. Its no. 2 is "die … Steuernummer oder die … Umsatzsteuer-Identifikationsnummer oder Kleinunternehmer-Identifikationsnummer". | **Fell short; fixed in 0.12.** An invoice without one of the three numbers does not meet §34a. Version 0.12 makes one mandatory and adds the Kleinunternehmer ID. |
| [REQ-005](../requirements.md#req-005) (d), (f): the invoice number and the service date are shown although §34a does not ask for them. | §34a has neither. §14 (4) no. 4 and 6 have both, for every other business. | **Holds.** Showing more than the minimum is allowed. |
| [REQ-008](../requirements.md#req-008): the note "Gemäß § 19 UStG wird keine Umsatzsteuer ausgewiesen." | §34a no. 5: the fee "in einer Summe mit einem Hinweis darauf", that "die Steuerbefreiung für Kleinunternehmer gilt (§ 19 des Gesetzes)". §19 (1) calls the turnover "steuerfrei". | **Fell short in wording; fixed in 0.12.** The law asks for a note that the exemption applies; the old note only said that no VAT is shown. Version 0.12's note names the exemption in the law's words. |
| [REQ-008](../requirements.md#req-008): showing VAT would make the [performer](../glossary.md#performer) owe it. | §14c (2): whoever shows tax without being entitled "schuldet den ausgewiesenen Betrag". | **Holds.** |
| [REQ-012](../requirements.md#req-012), [REQ-038](../requirements.md#req-038): a unique number; gaps from cancelled or corrected invoices are acceptable. | UStAE 14.5 (10): the number makes the invoice "einmalig"; "Eine lückenlose Abfolge … ist nicht zwingend." UStAE 14.5 (11): any number of ranges, each "eindeutig" assignable. | **Holds.** |
| [REQ-021](../requirements.md#req-021): keep invoices for eight years. | §14b (1): "acht Jahre"; the period starts at the end of the calendar year in which the invoice was issued. | **Holds.** The start of the period is worth saying in the notice. |
| [REQ-030](../requirements.md#req-030): the limits are 25,000 euros in the previous year and 100,000 euros in the current one. | §19 (1): 25 000 Euro in the previous calendar year, 100 000 Euro in the current one. | **Holds.** |
| [REQ-004](../requirements.md#req-004): e-invoices (XRechnung, ZUGFeRD) are out of scope; the invoice is a PDF. | §14 (2) no. 1 requires an e-invoice for services to other businesses. §34a sentence 3 allows a small business's invoice to be sent as a "sonstige Rechnung", which includes a PDF. | **Holds,** while the performer is a small business. Leaving the rule would bring the e-invoice duty ([REQ-034](../requirements.md#req-034)). |
| — (not assumed anywhere) | §33 UStDV: an invoice of at most 250 euros needs fewer details; §34a leaves §33 untouched. | **No change.** abendkasse always gives the full details, which also satisfies §33. |

## Not checked

- The transition rules in §27 UStG, which set when the e-invoice duty of §14 (2) applies to which business.
  They do not matter while §34a sentence 3 exempts small businesses.
- §31 UStDV (details given by reference to other documents); abendkasse does not use it.
- Whether a tax adviser would phrase the small-business note differently.

## Conclusion

The requirements hold except for two points, both in the [profile](../glossary.md#profile) and on the invoice:

1. **A tax number is mandatory.** [REQ-005](../requirements.md#req-005) should require one of: tax number (*Steuernummer*), VAT ID (*USt-IdNr.*) or the small-business ID (*Kleinunternehmer-Identifikationsnummer*), and refuse to generate without one ([REQ-016](../requirements.md#req-016)).
2. **The note should say that the exemption applies.** [REQ-008](../requirements.md#req-008)'s note should name the small-business exemption, not only the missing VAT.

## Decisions

Thomas, 17 December 2026:

1. A number of the three kinds is mandatory, and the profile offers all three ([REQ-005](../requirements.md#req-005)).
2. The note becomes "Gemäß § 19 UStG wird keine Umsatzsteuer berechnet (Steuerbefreiung für Kleinunternehmer)." It keeps the familiar sentence and names the exemption ([REQ-008](../requirements.md#req-008)).
