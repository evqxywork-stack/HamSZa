# Security policy

HamSZa is an offline, consent-based review tool, not an antivirus or an anti-cheat verdict. Only the current beta is intended for active review; no long-term support guarantee is made.

## Report a security or privacy concern

If private vulnerability reporting is enabled in the repository's Security tab, use that channel. Otherwise contact the maintainer through an explicitly approved private channel before sharing sensitive material. Please do not post exploit files, account data, original launcher logs, private cheat samples, signing keys, or credentials in public issues. Include the affected version, Android version, a minimal synthetic reproducer, expected and actual behavior, and relevant sanitized evidence. No bounty or guaranteed response time is offered.

## Verify a release

Review the Android manifest and scanner source; run the public tests and build unsigned locally. Compare non-signature APK entries with verify_payload.py, then independently verify a signed release's certificate, SHA-256, alignment and manifest permission list. The unsigned CI artifact is for reproducibility review, not a signed release. See [engineering security notes](docs/SECURITY.md).

No outside security certification has been obtained. A passing build or malware scan cannot prove device safety or establish cheating. Never use HamSZa findings alone to punish a player. Do not upload another person's files without explicit consent.
