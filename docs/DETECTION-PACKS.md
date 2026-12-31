# Signed offline detection packs (format 1)

A pack is a declarative, offline catalog of exact SHA-256 reference hashes. It is not a plugin or executable: it contains no scripts, regular expressions, commands, bytecode, paths to read, or downloaded resources. The app verifies the full signed payload using its embedded public key before accepting a pack. No network connection is involved.

Revision 1 is embedded and contains seven reviewed client references. The signed `packs/hamsza-2.mgpack` contains those seven and four exact clean reference/control hashes (Fabric API, Sodium, Lithium and Mod Menu). The references and original public provenance are documented in PUBLIC-SAMPLES.md, ADDITIONAL-SAMPLES.md and INTEGRITY-CATALOG.md. The two owner-provided reference identifiers were hashed locally. No client binaries or signing secrets are part of either pack.

## Canonical format

- US-ASCII bytes, LF line endings, and a final LF. No BOM, carriage returns, or other control characters, except LF and permitted entry-field TAB delimiters.
- Header exactly `MODGUARD-DETECTION-PACK 1`.
- One `revision=N` line with canonical positive decimal integer (1 to 999999999), no leading zero.
- One `source=TEXT` line, 1–160 printable ASCII characters without leading or trailing spaces.
- 1–1024 entry lines: `entry=KIND<TAB>SHA256<TAB>FAMILY<TAB>NAME<TAB>PROVENANCE`.
  - KIND is `CLIENT` (known client artifact) or `CLEAN` (reference/control artifact).
  - SHA256 is exactly 64 lowercase hexadecimal characters; entries must be strictly sorted by this field, with no duplicates.
  - FAMILY, NAME and PROVENANCE are 1–64, 1–128 and 1–192 printable ASCII characters respectively, without leading/trailing whitespace.
  - A clean reference match is informational evidence about those exact bytes only. It must not suppress other evidence or imply the device/player is clean.
- Last line: `signature=BASE64` followed by LF. BASE64 uses the canonical standard padded alphabet.
- The signature is RSA PKCS#1 v1.5 with SHA-256 over all original bytes preceding the signature line, including the LF after the final entry. The app pins a dedicated RSA-3072 public key (not the APK signing key).
- Total file size cannot exceed 262144 bytes. Unknown formats, malformed records, invalid signatures, and duplicate/out-of-order entries are rejected. The loader accepts an inclusive caller-specified revision floor; a replacement must have a strictly greater revision than the current active pack.

## Verification and issuing

From the repository root, an independent JVM verification needs Java 8+:
```sh
mkdir -p build/pack-cli
javac -d build/pack-cli src/main/java/dev/modguard/{DetectionPack,PackTrust}.java tools/PackSigning.java
java -cp build/pack-cli PackSigning verify packs/hamsza-2.mgpack
```

A maintainer can issue a higher revision by creating canonical unsigned data (without the signature line, but including the final LF), reviewing the reference hashes and provenance, and using the developer-only signing utility with the existing dedicated password-protected PKCS12 keystore (alias detectionpack). Keep the keystore and its password file private, never upload them to GitHub or bundle them with source. The tool creates a new signed output path rather than overwriting an existing pack; it verifies grammar and signature before writing.

```sh
java -cp build/pack-cli PackSigning sign PRIVATE_KEYSTORE PRIVATE_PASSWORD_FILE unsigned.txt new.mgpack
java -cp build/pack-cli PackSigning verify new.mgpack
```

The pinned public key is part of PackTrust.java; do not generate a replacement key for routine updates. Losing the existing private key prevents issuing updates trusted by currently installed app versions. A new trust key would require an app upgrade.

## Limits

Hashes authenticate reference bytes, not a person's behavior. Changes to a single byte alter the hash. Static/heuristic evidence remains necessary for modified, renamed or obfuscated clients. The pack signature proves authenticity of the catalog, not correctness of every label, absence of false positives, or safety of the referenced artifact.

Brand migration: HamSZa keeps the original signed pack header, embedded public key and signed source label (“ModGuard reviewed reference catalog”) intentionally. Pack filenames may be renamed without altering the authenticated bytes; previously imported packs remain compatible. APK signing is separate. The old pack-signing private key is unavailable, so no new signed pack is claimed.
