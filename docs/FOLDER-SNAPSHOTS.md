# Local folder snapshots
Snapshots help compare selected supported game files over time. They are local inventories, not a proof of file safety, a device-wide scan, or a mechanism to detect deleted files that were never observed.

A snapshot covers the exact set of user-authorized folder roots. Selecting the same roots in another order does not change the scope. Using a different folder, provider, or copy/export location may create a different scope. Access remains subject to Android's storage restrictions and the selected-file policy. Nothing is sent to a server.

## What comparison means

- **Added:** a supported path is present now but wasn't present in a completely enumerated previous scope.
- **Removed from selection:** a supported path was present in the previous inventory but is absent from the completely enumerated current scope. This does not establish that the file was deleted from the phone.
- **Changed:** both scans obtained complete-file SHA-256 digests for the same path and they differ.
- **Unchanged:** both complete-file digests are equal.
- **Unknown:** a matching path's contents could not be fully hashed, conflicting observations occurred, or a path was not observed on an incomplete side of the comparison.

Path presence and a successful content scan are distinct. A hash can be obtained even when the file's contents cannot be analyzed. Missing or unreadable files are never silently treated as clean. Incomplete enumeration prevents additions/removals from being inferred on the relevant incomplete side. A canceled or limited scan should not replace a complete saved baseline.

Renaming and moving files may look like removal/addition; valid updates, log rotation, or configuration editing may change digests. A file can be replaced before or after a scan, and the absence of a difference does not establish what was actually used in-game. Never ban someone solely on these counts.

## Privacy and persistence

A randomly generated, installation-local 32-byte secret keys HMAC-SHA256 identifiers for folder/file paths. Exact folder identifiers are combined into a canonical scope key. The serialized snapshot stores only opaque scope/path keys, full-file hashes (or an unknown marker) and completeness flag. The Android UI additionally saves display names and capture time locally after explicit save to show which selected items changed. Raw paths, URI parameters, account tokens, file contents and logs are not stored in snapshot records. Exported comparison reports contain aggregate counts only. Up to eight folder scopes may be saved; Clear saved removes all saved snapshots and companion labels/timestamps. Keep the local secret and snapshot storage private; the snapshot file itself is not a report to share.

The versioned snapshot format accepts at most 1,024 entries and 140,000 characters, validates identifier/hash syntax and canonical ordering, and includes a checksum to detect accidental corruption. Invalid or incompatible records are rejected. The checksum is not a security certification or proof that a maliciously altered history is authentic. Reinstalling the app, resetting local storage, or changing the secret can invalidate otherwise matching scopes.

## Verification

Synthetic pure-JVM tests cover exact scope matching, local opaque identifiers, duplicate display names, all five outcomes, unknown file digests, incomplete scans, changing folder selection, discovery-to-hash updates, conflicting observations, empty inventories, caps, corruption and privacy. Twenty synthetic checks passed, including local change-item classification. Physical Android storage-provider behavior and granted-folder access need device testing.

## 0.9 comparison references

Folder-only scans automatically retain the previous fully hashed inventory.
This is separate from the manually pinned baseline (legacy baseline format
remains compatible). Both comparisons use exact authorized folder scope.
The UI shows grouped local display names for added, changed, removed from
selection and unknown files; text/JSON exports retain aggregate comparison
counts only. A complete inventory requires all discovered supported files
to have full-file hashes and complete enumeration, including no budget skips
or cancellation. Individual content-analysis limits do not invalidate a
complete byte hash; this distinction is shown and never certifies safety.
Eight scopes per reference type are retained; Clear history removes both
types of references without modifying game files.
