# ADR-0003: A version tag starts the release, and a job that only signs holds the key

- **Status:** Accepted
- **Date:** 2026-12-30

## Context

[REQ-028](../requirements.md#req-028) asks for a signed [APK](../glossary.md#apk) on the GitHub releases page, built and signed in CI, with Thomas's approval for each release.
[ADR-0002](0002-native-android-app-structure-and-build.md) point 11 says "as in Skip the Fluff".

Skip the Fluff, Thomas's other Android app, decided how its [signing key](../glossary.md#signing-key) is kept ([its record on the signing key](https://github.com/thomaswening/skip-the-fluff/blob/main/docs/adr/0005-signing-key.md)).
Its release job was never built, as of 30 December 2026.
So abendkasse takes over the decisions about the key and builds the job first.

Android installs an update only if it is signed with the same key as the installed app.
In .NET terms, the key is like the `.pfx` file of a code-signing certificate, except that Android ties every later update to it.
Two things can go wrong:

- **The key is lost.** The installed app can never be updated again.
  Thomas would have to export his data, uninstall, install a release with a new key and import.
- **The key is stolen.** Whoever has it can make an APK that Android accepts as an update of abendkasse, which holds invoices and bank details.

## Decision

**Pushing a tag such as `v0.1.0` starts the release. One job builds the APK without the key. A second job, which waits for Thomas's approval, signs and publishes it.**

```mermaid
flowchart TD
  tag["Tag v0.1.0 on a commit of main"] --> build["Job build:<br/>APK without a signature"]
  build --> same{"On main, and tag =<br/>version in the APK?"}
  same -- "no" --> stop["Stops. Nothing is published"]
  same -- "yes" --> wait{"Thomas approves<br/>in the environment release?"}
  wait -- "no" --> stop
  wait -- "yes" --> sign["Job publish: signs the APK"]
  sign --> print{"Fingerprint is<br/>abendkasse's own?"}
  print -- "no" --> stop
  print -- "yes" --> release["Release 0.1.0 with<br/>abendkasse-0.1.0.apk"]
```

1. **A tag starts it.** The tag is `v` and the version in `app/build.gradle.kts`.
   It must sit on a commit of `main`, so only merged changes are released.
2. **Two jobs.** The first runs Gradle and its plugins and has no access to the key.
   The second runs only Android's own signing tool and publishes.
   A manipulated library in the build therefore cannot read the key.
3. **The environment `release`.** The keystore, its password and the key's name are secrets of this GitHub environment.
   It needs Thomas's approval for every run and accepts only tags `v*`.
   No other job can read them.
4. **The key, as in Skip the Fluff.** One RSA key of 4096 bits in a password-protected keystore file (`.p12`), valid for 30 years, used for abendkasse only.
   Thomas generates it, chooses the password, makes the backups and enters the secrets himself.
   Claude gives the commands and never sees the password.
5. **Two backups, both off GitHub.** One is in Thomas's password manager or on an encrypted USB stick.
   The other is on an encrypted USB stick kept away from his computer.
   GitHub never shows a secret again, so its copy is not a backup.
6. **A published fingerprint.** The README and every release state the SHA-256 fingerprint of the signing certificate.
   The second job publishes nothing that has another one.
7. **The version number rises by itself.** Android compares the `versionCode`, a whole number.
   It is calculated from the version: `0.1.0` gives 1,000, `0.2.1` gives 2,001 and `1.0.0` gives 1,000,000.

## Alternatives considered

- **release-please, as Skip the Fluff uses it:** a bot keeps a pull request open with the next version and the changelog.
  It is made for frequent releases.
  abendkasse has one user, and a release here is a deliberate step.
  It can be added later without changing the signing.
- **Create the release on GitHub's website first and let CI add the APK:** for some minutes the release would have no APK, or for good if the build fails.
- **Let Gradle sign:** the usual way, with one job less.
  Every Gradle plugin would then run next to the key.
- **Sign on Thomas's computer:** nothing secret on GitHub, but every release would be manual work on one machine and not built from the reviewed source in a clean place.
- **A repository secret instead of an environment secret:** every workflow on every branch could read it, without approval.

## Consequences

- Easier: a release takes one tag and one approval.
- Easier: a release that fails publishes nothing, so it can be repeated.
- Harder: the backups must stay findable for years.
- Harder: the signing job can be tried in full only with the real key.
  Its script is tested with a throwaway key ([release workflow](../development.md#release-workflow)).
- IF the key is stolen, THEN the next release moves to a new key, signed by the old one (key rotation in Android's signature scheme v3).
- IF the key is lost, THEN the way out is export, uninstall, install, import ([REQ-025](../requirements.md#req-025), [REQ-041](../requirements.md#req-041)).
