# JVM callsite review (0.5)
HamSZa reads JVM Code attributes statically, decodes instruction lengths including
switch/wide, and records actual invoke instructions rather than only unused
constant-pool references. It inventories game attack, rotation, movement and
packet API callsites and other security-relevant API categories. Same-method
co-occurrence and up to two exact direct intra-archive invocation edges can
support a review indicator. It does not interpret player intent, prove execution,
resolve arbitrary indirect/virtual dynamic dispatch, track data flow, or defeat
arbitrary obfuscation. It never loads or runs scanned bytecode. Generic game
and library code can legitimately call these APIs. Findings are advisory.
Bounded graph, class/method/instruction limits and malformed inputs are
reported as incomplete. Tests cover harmless code, unused symbolic references,
unconnected methods, direct chains and unsupported dispatch.
