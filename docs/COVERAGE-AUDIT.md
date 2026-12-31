# Coverage audit (0.5)

A coverage audit records what the scan actually attempted, independently of any
cheat-detection finding. It never gives a device-wide verdict. It does not read
additional files or request additional Android permissions.

## Counts

- Selected files/folders: user-provided sources, not every file on the device.
- Visited entries: folder enumeration entries examined by the traversal.
- Unique supported candidates: direct file selections plus new accepted tree
  files, deduplicated by the caller. A skipped duplicate is not an extra
  candidate.
- Inspected: completed plus partially inspected scanner results.
- Attempted: inspected plus failed/invalid results.
- Accepted but not scanned: known candidates with no terminal result, e.g.
  because a scan was interrupted before reaching them.
- Reason counts: occurrences of exclusions, limits, and errors. A skipped
  directory counts as one event; the number of hidden descendants is unknown.
  These numbers must not be added to the candidate total as distinct files.

Input selection, directory traversal, candidate count and each individual
scanner have separate limits. Inaccessible directories, exceeded limits,
failed/partial files and cancelled scans are explicitly incomplete, even when
other files produced strong findings. Privacy and unsupported-type exclusions
are deliberate scope boundaries; duplicate paths are not additional scans.
"No recorded coverage gaps" only applies inside the supported, selected scope.
"No supported candidates discovered" is not a clean verdict.

## Privacy and bounds

The audit API never retains file names, raw paths, document IDs, URIs,
exceptions, account data or content. Audit notes are limited to generated
categories (mods/logs/config/selected location; JAR/ZIP/log/config/text/item).
There are at most 48 important notes (errors, partial results and limits) and
24 ordinary notes (completed results or policy exclusions); omitted notes are
counted, aggregate reasons remain complete. These guarantees concern the audit
section; review the other evidence report sections before sharing them.

## Developer integration

Create new CoverageAudit(uniqueDirectSelectionCount, selectedFolderCount).
For every examined directory entry call visited(), and for each newly accepted
unique tree file call candidate(). Direct selections are already counted.
Use skip(Reason, logicalPath) for an exclusion or traversal error; only use
fixed enum reasons, never exception-message text. For an accepted file with a
returned scanner result call
fileFinished(result.invalid, result.incomplete, logicalPath) exactly once.
On a read failure, the caller may also record FILE_UNAVAILABLE to clarify the
cause; it is a reason occurrence rather than another terminal result. On
cancellation, unfinished candidates stay unscanned. Finally call
finish(wasCancelled). Subsequent writes are ignored.

The audit is exported as a plain-text section and a bounded structured JSON
object. Neither is proof of cheat use, absence of cheats, nor grounds for an
automatic ban.

## 0.8 candidate planning
All discovered supported candidates are counted before applying a 500-file
inspection limit (12,000 visited entries; depth 12). Direct selections are
preferred; folder files are ordered by type, newest first within a type:
JAR, ZIP, current/plain logs, configs, compressed history. The traversal
gives selected roots and relevant subdirectories priority. Every discovered
candidate omitted by the inspection budget remains unscanned in Coverage.
The report summarizes the whole scan and displays higher-evidence files first.
Limits do not guarantee access or complete inspection of individual files.
