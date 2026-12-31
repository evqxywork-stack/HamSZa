# Log timeline and correlation
The scanner extracts bounded technical observations from user-selected text logs or GZIP logs. It does not read other apps' private directories, launch mods, send files, or establish that a log is genuine.

## How to read results
- **LOADER / MOD LIST**: the log announces a loader or a list of mods. A loader's identity is only reported context, not verified installation.
- **MOD DISCOVERED**: an ID and conventional version token appear in a loader mod list or discovery message. This is not a successful load.
- **MOD LOADED**: the log contains an explicit load or initialization message. This still does not establish that the mod's functionality was used.
- **MOD FAILED**: the log says loading or initialization failed; don't interpret this as a successful load.
- **CLIENT TRACE**, **FEATURE MENTION**, **JAVA AGENT**, **NATIVE AGENT**, **JVM MODIFICATION**, **INTEGRITY ERROR**, **INSTRUMENTATION**, **MIXIN FAILURE**: technical context for manual review. Legitimate tools and normal errors may produce some of these indicators; a reported integrity error isn't independent verification of a mismatch.

Results are in source line order. A full valid date/time is retained when explicitly present. A clock-only value has unknown date; a dated time without an offset has unknown timezone. An untimed continuation line is not assigned the header's time. Events from unrelated logs aren't merged chronologically.

Correlation compares IDs and conventional version tokens from the report against archive declarations from the same selected scan. Matching IDs and versions are corroboration only, not a byte-for-byte match or proof of cheating. Differing versions can be normal updates. Missing identity metadata results in no correlation, not an assurance of safety. File names and raw log lines are not part of this cross-file summary.

Only fixed technical labels, source line numbers, conventional mod IDs/versions and timestamp tokens are retained by the timeline. Common chat and command-message formats are excluded. There are limits of 512 retained events (at most 384 mod identity events), 16 MiB decoded log data, 150,000 lines and 8,192 bytes per line; omissions are reported. This intentionally cannot recognize all log formats, renamed clients, missing logs, fabricated timestamps or arbitrary private content.

## Verification
Tests use synthetic logs through the scanner input entry point: clock-only and dated timestamps, Fabric-style nested mod lists, explicit success/failure/discovery, JVM agents, integrity errors, chat, GZIP, secret redaction, same/different/unknown declared versions, caps and list boundaries. Real launcher formats and device-specific access may require further testing. Do not ban a player based solely on a scanner result.

0.8.1 groups exact declared ID/version occurrences across distinct log files
for archives that already have independent review indicators. Arbitrary
renamed mod IDs are not treated as cheat signatures. Matching metadata does
not authenticate a binary, prove that a mod loaded, or establish use.

0.9 groups repeated finding labels across inspected ordinary and compressed
log file results. Each group reports recorded occurrence counts, number of
log results carrying the finding and coverage context. Repetition never
raises the evidence tier, and grouping does not imply a number of cheats,
players, sessions, or executions. Individual file findings remain available.
