# Security and privacy review — HamSZa 0.7 Beta

**Engineering evidence package, not independent safety certification.**

The compiled manifest declares no permissions, including INTERNET, broad
storage, accessibility, installation, or overlay permissions. All file input
comes from user-selected documents or authorized read-only folder grants (up to
eight). No background service, root, Shizuku, telemetry, account access or
automatic upload. A chosen cloud-backed document provider may use its own
network connection. Android's folder denials are not bypassed.

Archive entries are read as bounded data, never extracted to caller-controlled
paths or loaded as executable code. See [parser hardening](PARSER-HARDENING.md)
for 0.6 changes. Temporary input and nested archive files remain in private
cache, with cleanup on completion/startup. Bounded static analysis of JVM
instructions, references, configs and logs is not a complete verifier.
Unsupported data and limits are flagged incomplete. No raw log lines or
config values are exported. Selected display names and validated metadata can
appear in reports; review them before sharing. Folder snapshots and moderator
cases are local and explicitly saved, not an authenticated forensic record.

Cross-source observations distinguish exact reference bytes, structural leads,
reported log events, and generic config overlap. They do not prove execution,
actual use or player misconduct. See [cross-source evidence](CROSS-SOURCE-EVIDENCE.md).
No automatic sanction. Absence of indicators is not a safety certificate.
No private sample bytes, signing secrets, or game binaries are distributed.

Local verification on the 0.7 source: public synthetic regression
suite (no private reference corpora) and catalog assertions, signed APK,
compiled permission check, alignment and independent unsigned payload
comparison. See TEST-RESULTS.txt and PAYLOAD-COMPARISON.txt. Previous 0.5
reference corpus tests are historical, not a claim of 0.7 population-wide
accuracy. The owner plans a broad blind benchmark separately. No outside audit or VirusTotal upload. The GitHub CI run [52984643936](https://github.com/evqxywork-stack/HamSZa/actions/runs/52984643936) passed: its independently downloaded unsigned APK matched all seven non-signature entries of the signed 0.7 release. Physical Android testing of 0.7, real
OEM document providers and end-to-end UI/report flows is still pending.

HamSZa 0.7 reuses the owner-approved 0.6 RSA-3072 signer (SHA-256 d487c7afae73e9539c9f8ed48ee65b102d56f47d31762b3749cf2bc2fa11b0f1) and the existing Android package dev.modguard. An in-place update from 0.6 preserves Android private data. The older 0.5 signer is incompatible. The name, icon and neutral palette change only; there are no new requested permissions. Signed detection pack bytes and pinned verification key are unchanged. Signing material is excluded from public source. See SHA256SUMS.txt for current APK hash.

The 0.7 rebrand is independently checked with public regressions, Android SDK compilation, manifest and APK signature verification. Existing signed packs and local identity namespaces are retained.
