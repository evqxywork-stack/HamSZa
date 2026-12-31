# HamSZa

![HamSZa icon](docs/hamsza-icon.svg)

[![Build and verify](https://github.com/evqxywork-stack/HamSZa/actions/workflows/ci.yml/badge.svg)](https://github.com/evqxywork-stack/HamSZa/actions/workflows/ci.yml)

An independent Android tool for offline, consent-based review of Minecraft Java mods, client archives, launcher logs and configuration files. HamSZa helps collect evidence for manual review. It is not an anti-cheat verdict, an antivirus, or proof that a player cheated.

**Download:** [HamSZa 0.9 Beta](https://github.com/evqxywork-stack/HamSZa/releases/tag/v0.9-beta) (signed APK, pre-release).

Android 8.0+ (API 26). Android 11+ storage restrictions remain in effect. The app-owned interface and reports are in English. No affiliation with Mojang or the referenced clients is implied.

## Features
- Static JAR/ZIP analysis, exact reference hashes and structural fingerprints; bounded JVM invoke and direct call-chain analysis.
- Cross-source evidence overview that separates known artifacts, related archive indicators, technical log traces and declared identities. Explicit config flags and generic capability overlap do not establish which mod used them.
- Structured game and launcher log timelines, mod identity correlation and local SHA-256 baselines.
- Offline game/loader/library comparison: 810 published metadata references across 17 selected Java releases and selected Fabric, Quilt and NeoForge artifacts; unlisted versions are not verified.
- Bounded config parsing (JSON, conservative TOML/INI/YAML/properties/CFG subsets).
- User-selected files and recursive folder scans; read-only saved folder grants, optional scan-on-open, coverage audit, local folder snapshots and moderator cases.
- Evidence-ranked TXT/JSON export, signed offline rule packs, no network permission or input execution.

## Usage

Choose **Scan > Select files** or **Select folders**. Android may block Android/data; use the launcher's export or an authorized file manager to copy relevant game folders into Documents/HamSZa-Review. Preserve the originals and avoid accounts, session files or unrelated personal data.

Use **Results** for the evidence overview, individual file findings, coverage, full report and export. Use **Tools** for saved folder history, local moderator cases and detection rules. Report and UI labels are evidence categories, not probabilities. A log trace or matching file does not establish actual use. Incomplete scans are not clean results.

Read the [English guide](docs/USER-GUIDE-EN.txt) or [Russian guide](docs/USER-GUIDE-RU.txt).

## Build from source

Linux/Bash, JDK 17, Android SDK Platform 34, Build Tools 34.0.0, Python 3 and zip. No Gradle, native dependencies, third-party SDKs or network-dependent application libraries.

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_JAR="$ANDROID_HOME/platforms/android-34/android.jar"
export BUILD_TOOLS="$ANDROID_HOME/build-tools/34.0.0"
bash tests/run.sh
UNSIGNED=1 bash build.sh
"$BUILD_TOOLS/aapt2" dump permissions build/aligned.apk
"$BUILD_TOOLS/zipalign" -c -p 4 build/aligned.apk
```

The public tests require no private files. Optional reference-corpus tests require authorized local JAR inputs; they do not execute them or distribute them. An unsigned APK is for independent review, not installation. If an official signed release is available, compare its payload and verify identity independently:

```bash
python3 verify_payload.py build/aligned.apk /path/to/official-release.apk
"$BUILD_TOOLS/apksigner" verify --verbose --print-certs /path/to/official-release.apk
```

For authorized release builds, the existing private PKCS12 signing key and password file must be supplied using HAMSZA_KEYSTORE and HAMSZA_KEY_PASSWORD_FILE (legacy environment names are also accepted) (alias modguard). Never commit or replace a signing identity merely to build a release. The GitHub CI workflow builds unsigned twice, checks payloads, permissions and alignment. The [verified CI run](https://github.com/evqxywork-stack/HamSZa/actions/runs/52984643936) passed; its downloadable unsigned artifact matched all seven non-signature entries of the signed 0.7 APK. This demonstrates payload reproducibility, not independent safety certification.

## Documentation

- [Cross-source evidence](docs/CROSS-SOURCE-EVIDENCE.md) · [Bytecode review](docs/BYTECODE-ANALYSIS.md) · [Parser hardening](docs/PARSER-HARDENING.md) · [Coverage](docs/COVERAGE-AUDIT.md)
- [Game integrity](docs/GAME-INTEGRITY-CATALOG.md) · [Mod integrity](docs/INTEGRITY-CATALOG.md) · [Config scan](docs/CONFIG-SCAN.md) · [Log timeline](docs/LOG-TIMELINE.md)
- [Folder snapshots](docs/FOLDER-SNAPSHOTS.md) · [Moderator cases](docs/MODERATOR-CASES.md) · [Detection packs](docs/DETECTION-PACKS.md)
- [Test results](docs/TEST-RESULTS.txt) · [Engineering security notes](docs/SECURITY.md) · [Security reporting](SECURITY.md) · [Contributing](CONTRIBUTING.md) · [Release checklist](docs/RELEASE-CHECKLIST.md)

The 0.7 beta introduced the renamed HamSZa project (formerly ModGuard). It retains the Android package dev.modguard, signing identity from 0.6, local settings, cases, saved folder identifiers and existing signed rule-pack compatibility. 0.6 installations can update in place. Older 0.5 installations with the former signer still require a one-time reinstall after exporting needed reports. A broad independent false-positive/recall benchmark and physical Android testing on this revision are still outstanding. No third-party safety certification has been obtained.

## License

[MIT](LICENSE). Reference client hashes and structural fingerprints are review data; no original client binaries are distributed. Third-party projects and Minecraft retain their own rights.

### 0.8.1 beta
- Discover supported candidates before prioritizing up to 500 inspections,
  with explicit coverage counts for omitted files.
- Prioritize review evidence in the UI and export; summarize the entire scan.
- Compare additional verified publisher metadata, group exact reported
  ID/version observations for review archives, and support a bounded JSON5 syntax subset.
- No detection rule relies on a renamed test mod ID alone.
- No new Android permissions or network access. No automatic sanctions;
  user-provided test files are not included.

### 0.9 beta
- More concrete static method/call-site evidence and independent review signals.
- Expanded offline publisher reference catalogue.
- Grouped log findings and evidence tiers independent of content-analysis coverage.
- Previous fully hashed folder inventory comparison alongside explicitly pinned
  baselines, with locally visible changes and aggregate-only exported summaries.
- No new Android permissions, no execution of inputs, no numerical cheating probabilities.
