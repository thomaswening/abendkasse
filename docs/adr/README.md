# Architecture decision records

Each file records one significant decision: its context, the decision, the alternatives considered and the consequences.
Records are numbered and never rewritten.
If a decision changes, a new record supersedes the old one.
The old one's status is updated to point to it.

Status values: **Proposed** (direction chosen, not yet validated), **Accepted**, **Rejected** (proposed, then dropped before it was accepted), **Superseded by ADR-NNNN**.
Each record is proposed in its own pull request and accepted by merging it.
A proposal dropped in its pull request is closed unmerged and never reaches `main`.
A record already on `main` that is dropped before it was accepted is marked Rejected, with the reason, so that its question is not asked again from scratch.
[ADR-0001](0001-share-on-phones-gmail-compose-on-computers.md) is the one such case: it was merged as Proposed before this rule.

A record that settles an open decision of [requirements.md](../requirements.md) names it in its title and links it.
The decision's entry in the requirements points back here.
Evidence that was measured rather than argued lives in [spikes](../spikes/) and is linked from the record.

New records copy [template.md](template.md).

| Record | Title | Status |
|---|---|---|
| [ADR-0001](0001-share-on-phones-gmail-compose-on-computers.md) | Phones share the PDF; computers save it, download it and open a pre-filled email (resolves OPEN-B) | Rejected |
| [ADR-0002](0002-native-android-app-structure-and-build.md) | How abendkasse is built: Kotlin and Compose, [Room](../glossary.md#room), Android's PDF drawing, a Word template (resolves OPEN-G) | Accepted |
| [ADR-0003](0003-signed-releases-from-a-tag.md) | A version tag starts the release, and a job that only signs holds the key | Accepted |
