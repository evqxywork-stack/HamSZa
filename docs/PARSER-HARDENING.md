# Pre-publication parser hardening

0.6 adds checks of actual ZIP central-directory header count and record bounds
before Java ZipFile allocates its index. Nonstandard/oversized directories are
rejected rather than interpreted unsafely. Decoded bytes from rejected entries
are charged to the global budget. Unusual path segments are marked incomplete;
archives are never extracted to caller-controlled paths.

Class parsing bounds individual symbolic strings and aggregate expanded member
references. Repeated string constants are deduplicated. Duplicate Code
attributes and incompatible invocation operand tags are rejected; class and
callsite parsing are still bounded static analysis, not a full JVM verifier.
Typed metadata parsing replaces free-form name scraping for declared mod IDs.
Logs handle LF, CR and CRLF, reject malformed UTF-8 lines and mark a truncated
line or byte limit as incomplete instead of inspecting partial text.

Batch evidence text/JSON now cap detail output; omitted details are explicitly
reported, and previews are separately bounded. Local per-file baseline storage
is limited. Existing folder, archive, config, log, case, and snapshot limits
remain. The public regression suite includes inert synthetic malformed ZIP and
class fixtures, boundary/UTF-8 log tests, metadata impersonation and report-size
tests. No input is loaded or executed. This is engineering hardening, not proof
that all possible malformed inputs are handled or an independent security audit.
