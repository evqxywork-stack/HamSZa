# Release checklist

## Publication approval
- [x] Owner approves public repository and MIT license; LICENSE added.
- [x] Owner approves derived reference labels and digest/fingerprint data, including the two supplied references; no original private samples or game binaries are published.
- [ ] Review source, metadata references and provenance; include any required third-party notices. Do not imply Mojang or another project endorses HamSZa.
- [ ] Check tracked source using python3 tools/check_public_tree.py and independently inspect archive members. Never package samples, build output, signing keys, password files, tokens, private notes/logs or reports.
- [ ] Enable private vulnerability reporting if available; configure repository protections and pin CI actions to reviewed immutable SHAs when practical.

## Verification
- [ ] Run bash tests/run.sh (no private inputs). Record optional local corpus results separately and label what fixtures were used without redistributing them.
- [ ] Build twice unsigned with documented SDK/JDK; compare payload, verify alignment and compiled manifest permission list.
- [ ] Verify actual selected folder/file access, denial, interruption, cancellation, no background scanning, case/snapshot deletion and exported evidence on physical Android, particularly Android 11+ OEM document providers. Record device and remaining gaps. Never claim these tests occurred if they did not.
- [ ] Test false-positive controls, incomplete coverage and report privacy; no automatic sanctions. An absence of findings is not a clean certificate.
- [ ] GitHub CI only counts as verified when the workflow really passes; its generated artifact is unsigned and for review only.

## Release artifact
- [ ] Sign locally only with the authorized project's existing PKCS12 identity. Do not generate a replacement or expose keys/passwords if the original signing identity is unavailable. Never run release signing in pull-request CI.
- [ ] Verify certificate identity, SHA-256, alignment and payload equivalence against an independent unsigned build; publish digest/checks and known limitations with the signed APK and matching reviewed source tag.
- [ ] If the prior signing key is lost, stop the signed-release process; explain signature compatibility and obtain owner approval before any migration to a new identity.
- [ ] If a third-party scan is requested, get separate approval for uploading the distributable APK only. Do not upload private samples or user submissions.
