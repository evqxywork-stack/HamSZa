# Contributing

Use JDK 17 and the Android SDK 34 toolchain described in the README. Run bash tests/run.sh without private samples and UNSIGNED=1 bash build.sh before submitting a change. Prefer minimal synthetic fixtures. Do not execute or redistribute cheat binaries to create tests; optional local reference tests must use authorized files and stay offline.

Keep evidence categories distinct: exact reference matches, structural or behavioral leads, informational artifacts and incomplete coverage. Explain false-positive risk for every detection change and test ordinary benign cases. No automatic sanctions, arbitrary code execution, broad storage permission, hidden scanning, telemetry, credential collection, or Android access bypasses. Respect user-selected scope, bounded resources, and readable English report labels.

Do not commit keys, passwords, APKs, reference archives, raw logs, or user reports. The publication allowlist is tools/check_public_tree.py; update it only for reviewed source paths. Public issues must use synthetic/sanitized reproduction material. Security/privacy issues belong in the channel described in SECURITY.md.

By contributing, you agree that code you have the right to submit is licensed under the project’s MIT license. Retain applicable third-party notices.
