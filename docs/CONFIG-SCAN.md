# Structured config scan

HamSZa performs read-only, bounded static analysis of selected game configuration files. It does not evaluate expressions, expand variables, resolve references, follow linked file paths, access the network, or load any client classes. It reviews explicit boolean `true` for a small list of named cheat-related settings, including a named module object with an enabled boolean and a module key whose child object has an enabled boolean. The aliases `enabled`, `active`, and `toggled` are recognized; conflicting flags do not imply an enabled module. Values such as a quoted string "true", numeric 1, comments, and disabled flags are not treated as enabled.

- JSON: strict recursive parsing, nested objects and arrays, standard escaped strings, and duplicate-field rejection. JSON5 files are accepted only if they also conform to strict JSON; other JSON5 syntax is marked incomplete.
- TOML/INI: conservative scalar assignments, sections and flat/dotted keys.
- YAML: conservative indentation-based mappings and mapping-form sequences; anchors, aliases, multiline scalars, tags and flow collections are unsupported.
- Properties/CFG/CONF and Minecraft options: conservative one-line key-value subset, without continuation or expression evaluation.

Unsupported/malformed structures and complexity limits mark the scan incomplete rather than inferring setting evidence from unparsed text. Limits: 256 KiB UTF-8 input, 24,000 lines/nodes, nesting depth of 40. Only the canonical recognized setting name and line number are recorded, not raw strings, arbitrary configuration names or values. Private account/credential files remain excluded by the existing folder/file selection policy.

A finding describes an explicit possible cheat-related setting, and stays a **weak indicator**. It does not establish that the module belongs to a cheat client, was enabled at the time of a match, or was ever executed. Legitimate mods can have similar feature names. Review context and corroborate with other evidence.

Run from repository root after compiling the normal JVM test classes:
```sh
java -cp build/core dev.modguard.ConfigScannerTest
```

0.8: bounded JSON5 subset supports comments, identifier keys, single-quoted
strings and trailing commas. Unsupported syntax or duplicate keys remains
incomplete; no evaluation or scripting. Specific combat-related filenames
may be marked for manual review separately from explicit enabled settings.
