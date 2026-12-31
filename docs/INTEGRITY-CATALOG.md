# Offline integrity catalog

The scanner checks the SHA-256 of the entire selected archive against four specific publisher-uploaded Modrinth release files. The catalog is deliberately small; it does not represent every available Minecraft mod or release. The app does not fetch files, query a service, execute mods, or include their JAR files. Each reference was independently checked on 2026-12-31 using the official Modrinth API's `/v2/version_file/{sha512}?algorithm=sha512` endpoint and the size and SHA-512 of the local test artifact; SHA-256 was then computed locally. Declared identity is taken from the actual outermost JAR's root `fabric.mod.json`; catalogue loader refers to that metadata format (some artifact listings additionally support Quilt).

- **Exact reference**: informational; exact archive SHA-256 matches that catalogued artifact. This does not certify safety or excuse other scanner findings.
- **Digest differs**: review; self-declared mod ID, literal version and loader match a catalogue entry, but the complete SHA-256 differs. A different legitimate build, fork, repack, or modified artifact may produce the same result. This is not proof of tampering.
- **No reference**: informational; no catalogue entry matches the exact digest or self-declared identity. Unknown provenance is not a clean verdict.
- **Unavailable**: informational; complete SHA-256 was not available. No integrity conclusion is possible.

Metadata is self-declared, never an identity credential. Only the exact root metadata paths are accepted. Nested archive identities do not affect the outer archive's integrity status. The parser supports strict Fabric/Quilt JSON and literal Forge/NeoForge mod ID/version declarations; unresolved placeholders and unsupported or malformed declarations do not produce a match. Archive scanning must still proceed for an exact reference; integrity cannot establish whether a player used cheats.

## Verified artifacts

### fabric-api 0.141.7+1.21.11

- Artifact: `fabric-api-0.141.7+1.21.11.jar`
- Root declared loader: Fabric; publisher listing loaders: fabric.
- Size: 2426111 bytes.
- [Official project release](https://modrinth.com/project/P7dR8mSH/version/aBAd8A8F) · [API release metadata](https://api.modrinth.com/v2/version/aBAd8A8F) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/23758d496268e905b228311dd61fe1c5409323f5ae703d618bce47f50553d1bd882aec218a831079ebf98702646a5f1e12a2c50746a6a1e04c0ddccd8f267487?algorithm=sha512)
- SHA-256: `63bcf20cf433fd6eade427be0303827b0b84c2bc48669a40037276c5e339c6be`
- SHA-512: `23758d496268e905b228311dd61fe1c5409323f5ae703d618bce47f50553d1bd882aec218a831079ebf98702646a5f1e12a2c50746a6a1e04c0ddccd8f267487`

### lithium 0.21.4+mc1.21.11

- Artifact: `lithium-fabric-0.21.4+mc1.21.11.jar`
- Root declared loader: Fabric; publisher listing loaders: fabric, quilt.
- Size: 900462 bytes.
- [Official project release](https://modrinth.com/project/gvQqBUqZ/version/Ow7wA0kG) · [API release metadata](https://api.modrinth.com/v2/version/Ow7wA0kG) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/f14a5c3d2fad786347ca25083f902139694f618b7c103947f2fd067a7c5ee88a63e1ef8926f7d693ea79ed7d00f57317bae77ef9c2d630bf5ed01ac97a752b94?algorithm=sha512)
- SHA-256: `5135c41da5b43cbdcb29424bde65195143ac4084e23834c8eac065942201c78b`
- SHA-512: `f14a5c3d2fad786347ca25083f902139694f618b7c103947f2fd067a7c5ee88a63e1ef8926f7d693ea79ed7d00f57317bae77ef9c2d630bf5ed01ac97a752b94`

### modmenu 17.0.1

- Artifact: `modmenu-17.0.1.jar`
- Root declared loader: Fabric; publisher listing loaders: fabric, quilt.
- Size: 960882 bytes.
- [Official project release](https://modrinth.com/project/mOgUt4GM/version/cLkYaVuL) · [API release metadata](https://api.modrinth.com/v2/version/cLkYaVuL) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/cb68cc39c8da66d05a1d2054a0e7b62144881e0cdb5fd681bc4f337b1313fafac394246f4e0aa0c4b6343db9e9750250a00c1bb72689b762da685ce1ccfee51f?algorithm=sha512)
- SHA-256: `2eb2d6db9964fcf2e44e2be1e4d172b8c4e829e385c8f31636de94a1708c2076`
- SHA-512: `cb68cc39c8da66d05a1d2054a0e7b62144881e0cdb5fd681bc4f337b1313fafac394246f4e0aa0c4b6343db9e9750250a00c1bb72689b762da685ce1ccfee51f`

### sodium 0.8.15+mc1.21.11

- Artifact: `sodium-fabric-0.8.15+mc1.21.11.jar`
- Root declared loader: Fabric; publisher listing loaders: fabric.
- Size: 1915377 bytes.
- [Official project release](https://modrinth.com/project/AANobbMI/version/YDluZZCl) · [API release metadata](https://api.modrinth.com/v2/version/YDluZZCl) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/3b1b7f8616e65abeff433f7f104b58aa23ae8dc600452bbf44fc31fa384732a5d006df332dfb9784cf2a2eac220fc48ebc7547c023ad564f404a034b4b20fdb5?algorithm=sha512)
- SHA-256: `ebacdddfc49336bfceea2ce09b8993a4d35708b0d3a1acd409d2fc2d44070026`
- SHA-512: `3b1b7f8616e65abeff433f7f104b58aa23ae8dc600452bbf44fc31fa384732a5d006df332dfb9784cf2a2eac220fc48ebc7547c023ad564f404a034b4b20fdb5`


0.8 adds the official Fabric CreativeCore 2.14.11 release for Minecraft
1.21.11 (Modrinth version jyLHWJlj). The primary JAR (1,392,373 bytes) was
downloaded and its SHA-512 verified against publisher metadata before
computing SHA-256. A lookalike publisher filename with different bytes is
review-only evidence even when metadata declares another ID. No private JAR,
log or user-specific hash is included.
