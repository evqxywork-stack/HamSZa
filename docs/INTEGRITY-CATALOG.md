# Offline integrity catalog

The scanner checks the SHA-256 of the entire selected archive against 27 specific publisher-uploaded Modrinth release files. This is a deliberately bounded set of releases; it does not represent every available Minecraft mod or release. The app does not fetch files, query a service, execute mods, or include their JAR files. Each reference was independently checked on 2026-12-31 using the official Modrinth API's `/v2/version_file/{sha512}?algorithm=sha512` endpoint and the size and SHA-512 of the local test artifact; SHA-256 was then computed locally. Declared identity is taken from the actual outermost JAR's root `fabric.mod.json`; catalogue loader refers to that metadata format (some artifact listings additionally support Quilt).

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

## Expanded publisher controls

22 additional Fabric artifacts supporting Minecraft 1.21.11 were selected from official Modrinth version listings. For each artifact, downloaded bytes matched the publisher's file size and SHA-512; the SHA-512 API reverse lookup confirmed the same release/project, SHA-256 was computed locally, and the declared ID and exact version were read from root Fabric metadata. Only these digests and public provenance are bundled; none of the JARs are distributed. These are provenance controls, not security certifications.

### appleskin 3.0.8+mc1.21.11

- Artifact: `appleskin-fabric-mc1.21.11-3.0.8.jar` (180,107 bytes)
- Publisher listing loaders: fabric; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/EsAfCjCV/version/59ti1rvg) · [API release metadata](https://api.modrinth.com/v2/version/59ti1rvg) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/d32206cb8d6fac7f0b579f7269203135777283e1639ccb68f8605e9f5469b5b54305fd36ba82c64b48b89ae4f1a38501bfb5827284520c3ec622d95edcfa34de?algorithm=sha512)
- SHA-256: `04fe837be8f10bb5e6b999238594466c59bdb641a54512f19f1e67241d882ae3`
- SHA-512: `d32206cb8d6fac7f0b579f7269203135777283e1639ccb68f8605e9f5469b5b54305fd36ba82c64b48b89ae4f1a38501bfb5827284520c3ec622d95edcfa34de`

### bobby 5.2.11.1+mc1.21.11

- Artifact: `bobby-5.2.11.1+mc1.21.11.jar` (872,033 bytes)
- Publisher listing loaders: fabric; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/M08ruV16/version/ZwOXWoVI) · [API release metadata](https://api.modrinth.com/v2/version/ZwOXWoVI) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/4a691e6601936baf0e1e6fdc7b041caba315e66c75b08424c500a1903cb225d822a633ac565337f2f14bccfee851eb0c5ad672a2277c205ea00ca187ae762835?algorithm=sha512)
- SHA-256: `50603db67f7626f7ccdeafe8f6de294c3de88cb90981e5f88946b3ca4a055515`
- SHA-512: `4a691e6601936baf0e1e6fdc7b041caba315e66c75b08424c500a1903cb225d822a633ac565337f2f14bccfee851eb0c5ad672a2277c205ea00ca187ae762835`

### c2me 0.3.6.0.0+1.21.11

- Artifact: `c2me-fabric-mc1.21.11-0.3.6.0.0.jar` (4,687,147 bytes)
- Publisher listing loaders: fabric; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/VSNURh3q/version/olrVZpJd) · [API release metadata](https://api.modrinth.com/v2/version/olrVZpJd) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/c9b11100572fb71c3080ff11b011467624e8013b9942aade09a5c77eb62b3289667bad70501ddea8f35deb0a5d26884b79f76d4ed112d32342471ca7384b788a?algorithm=sha512)
- SHA-256: `0f058d35605fcccdf197e5a90774034ae6ecdf273f34c315ddcd48f50631ddff`
- SHA-512: `c9b11100572fb71c3080ff11b011467624e8013b9942aade09a5c77eb62b3289667bad70501ddea8f35deb0a5d26884b79f76d4ed112d32342471ca7384b788a`

### chunky 1.4.55

- Artifact: `Chunky-Fabric-1.4.55.jar` (355,288 bytes)
- Publisher listing loaders: fabric; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/fALzjamp/version/1CpEkmcD) · [API release metadata](https://api.modrinth.com/v2/version/1CpEkmcD) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/3be0e049e3dea6256b395ccb1f7dccc9c6b23cb7b1f6a717a7cd1ca55f9dbda489679df32868c72664ebb28ca05f2c366590d1e1a11f0dc5f69f947903bad833?algorithm=sha512)
- SHA-256: `33cbd9bce0e3366851c4b59861043334eb7c1892248f1ef11403bbedb476bd15`
- SHA-512: `3be0e049e3dea6256b395ccb1f7dccc9c6b23cb7b1f6a717a7cd1ca55f9dbda489679df32868c72664ebb28ca05f2c366590d1e1a11f0dc5f69f947903bad833`

### cloth-config 21.11.153

- Artifact: `cloth-config-21.11.153-fabric.jar` (1,148,427 bytes)
- Publisher listing loaders: fabric; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/9s6osm5g/version/xuX40TN5) · [API release metadata](https://api.modrinth.com/v2/version/xuX40TN5) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/8f455489d4b71069e998568cf4e1450116f4360a4eb481cd89117f629c6883164886cf63ca08ac4fc929dd13d1112152755a6216d4a1498ee6406ef102093e51?algorithm=sha512)
- SHA-256: `8a40c84e5ecde525acfb6c4e13b8002dacfca3ef9534d7faf6e8049656f423c8`
- SHA-512: `8f455489d4b71069e998568cf4e1450116f4360a4eb481cd89117f629c6883164886cf63ca08ac4fc929dd13d1112152755a6216d4a1498ee6406ef102093e51`

### continuity 3.0.1-beta.1+1.21.11

- Artifact: `continuity-3.0.1-beta.1+1.21.11.jar` (997,125 bytes)
- Publisher listing loaders: fabric, quilt; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/1IjD5062/version/mX1iknM1) · [API release metadata](https://api.modrinth.com/v2/version/mX1iknM1) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/b092e95668bf5e32d531842d920e99f865213eaf3e7c26759b51e5a95ef2702c2c0485bba6d8adf4543e8d71680d5a05fad68e94159e8e507033b516b736eb60?algorithm=sha512)
- SHA-256: `1d4d4e86fb20bd0b078fcc518f4641d21985cc8bfaefa6dd49cfa1beff52ac83`
- SHA-512: `b092e95668bf5e32d531842d920e99f865213eaf3e7c26759b51e5a95ef2702c2c0485bba6d8adf4543e8d71680d5a05fad68e94159e8e507033b516b736eb60`

### entityculling 1.10.1

- Artifact: `entityculling-fabric-1.10.1-mc1.21.11.jar` (1,585,638 bytes)
- Publisher listing loaders: fabric; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/NNAgCjsB/version/WORDhU8n) · [API release metadata](https://api.modrinth.com/v2/version/WORDhU8n) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/93fac75432afb97f286827190b3e0363775e013946e22bc62cd86b1d0e0c10c1e7dbd520ca22a9445acb1f50afca38c12d41a4f9a4d3685218287bb7cad237b8?algorithm=sha512)
- SHA-256: `ea8cb1bb11d9c752dfe0d4407f50c1ab64d67a48e67c2c013e08fa3da8a3b3a3`
- SHA-512: `93fac75432afb97f286827190b3e0363775e013946e22bc62cd86b1d0e0c10c1e7dbd520ca22a9445acb1f50afca38c12d41a4f9a4d3685218287bb7cad237b8`

### fabric-language-kotlin 1.14.2+kotlin.2.4.21

- Artifact: `fabric-language-kotlin-1.14.2+kotlin.2.4.21.jar` (8,142,878 bytes)
- Publisher listing loaders: fabric; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/Ha28R6CL/version/SKW1BTL3) · [API release metadata](https://api.modrinth.com/v2/version/SKW1BTL3) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/7fb475c4a7e7bdf8d0aca4b5798a58a354c51443d5b1fbde3e8cf34dfbf7191ef4238b5f07d08ec9490ec180b371624523326c3ad45d4ed2b2be541de9407e5d?algorithm=sha512)
- SHA-256: `fbdbf5286ab9d65fedb49e6e01c15e338ae303eb7b9d8c7423d0a9bcfe526ef9`
- SHA-512: `7fb475c4a7e7bdf8d0aca4b5798a58a354c51443d5b1fbde3e8cf34dfbf7191ef4238b5f07d08ec9490ec180b371624523326c3ad45d4ed2b2be541de9407e5d`

### ferritecore 8.2.0

- Artifact: `ferritecore-8.2.0-fabric.jar` (80,138 bytes)
- Publisher listing loaders: fabric; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/uXXizFIs/version/Ii0gP3D8) · [API release metadata](https://api.modrinth.com/v2/version/Ii0gP3D8) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/3210926a82eb32efd9bcebabe2f6c053daf5c4337eebc6d5bacba96d283510afbde646e7e195751de795ec70a2ea44fef77cb54bf22c8e57bb832d6217418869?algorithm=sha512)
- SHA-256: `f76bd760cbf48280cc7c43180f5089a46235fa24d934a8acf3da04a664c2c715`
- SHA-512: `3210926a82eb32efd9bcebabe2f6c053daf5c4337eebc6d5bacba96d283510afbde646e7e195751de795ec70a2ea44fef77cb54bf22c8e57bb832d6217418869`

### geckolib 5.4.5

- Artifact: `geckolib-fabric-1.21.11-5.4.5.jar` (822,664 bytes)
- Publisher listing loaders: fabric; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/8BmcQJ2H/version/G1BvHQDL) · [API release metadata](https://api.modrinth.com/v2/version/G1BvHQDL) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/e3fec3a07fd2a39af287cfa682f531913a6b82af5c23b60a231e8586ed1c5b1d2857f6714fa069315a1d7366c0d148d167178a9531b59629d488eb1cace6c97e?algorithm=sha512)
- SHA-256: `9ce5452528a4934e561bc847bf655a05a1b2c6ba2f161963ba5cb884fe0a0c1a`
- SHA-512: `e3fec3a07fd2a39af287cfa682f531913a6b82af5c23b60a231e8586ed1c5b1d2857f6714fa069315a1d7366c0d148d167178a9531b59629d488eb1cace6c97e`

### immediatelyfast 1.14.3+1.21.11

- Artifact: `ImmediatelyFast-Fabric-1.14.3+1.21.11.jar` (302,709 bytes)
- Publisher listing loaders: fabric, quilt; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/5ZwdcRci/version/4EwhsTu7) · [API release metadata](https://api.modrinth.com/v2/version/4EwhsTu7) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/2564cb28259352c3aa5759aceca62667de08a7860a40910dad40a043af851a074b2d75cef50b9fa6f1971febb3a5ecebe4067cbd4b60e63ef711b85f4bc21407?algorithm=sha512)
- SHA-256: `c6e939744ed80345a1a70c351c481b8832d33970d6574b8d444dfe750abc2a86`
- SHA-512: `2564cb28259352c3aa5759aceca62667de08a7860a40910dad40a043af851a074b2d75cef50b9fa6f1971febb3a5ecebe4067cbd4b60e63ef711b85f4bc21407`

### iris 1.10.8+mc1.21.11

- Artifact: `iris-fabric-1.10.8+mc1.21.11.jar` (2,807,718 bytes)
- Publisher listing loaders: fabric; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/YL57xq9U/version/ka9PDlsN) · [API release metadata](https://api.modrinth.com/v2/version/ka9PDlsN) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/f0cad4b6af593b6fc25738c4ef5a2b346125f9693d25a0d486858e54798d2ea87b24d1497e1bb4391729d7d9e490f42771f7fb468d4e1420e372d8643f9e2055?algorithm=sha512)
- SHA-256: `5b6b5124c74407ffe4945f8da61491731cbf697f0bba4b14257e0ff977dac087`
- SHA-512: `f0cad4b6af593b6fc25738c4ef5a2b346125f9693d25a0d486858e54798d2ea87b24d1497e1bb4391729d7d9e490f42771f7fb468d4e1420e372d8643f9e2055`

### krypton 0.2.10

- Artifact: `krypton-0.2.10.jar` (270,195 bytes)
- Publisher listing loaders: fabric; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/fQEb0iXm/version/O9LmWYR7) · [API release metadata](https://api.modrinth.com/v2/version/O9LmWYR7) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/4dcd7228d1890ddfc78c99ff284b45f9cf40aae77ef6359308e26d06fa0d938365255696af4cc12d524c46c4886cdcd19268c165a2bf0a2835202fe857da5cab?algorithm=sha512)
- SHA-256: `94291d5690a0ced7fe7da7f380fdbdcbe03cdac8ad4227a037866ba7455eff8b`
- SHA-512: `4dcd7228d1890ddfc78c99ff284b45f9cf40aae77ef6359308e26d06fa0d938365255696af4cc12d524c46c4886cdcd19268c165a2bf0a2835202fe857da5cab`

### midnightlib 1.9.3

- Artifact: `midnightlib-fabric-1.9.3+1.21.11.jar` (59,747 bytes)
- Publisher listing loaders: fabric, quilt; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/codAaoxh/version/jkodor79) · [API release metadata](https://api.modrinth.com/v2/version/jkodor79) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/07155319e25dbcf17cf0253382a7dc8882edea650cab770328fbad91bf55f21ce043fd6e2a6a1680e765b14b89173f960a880511c78942ad3bb2f0200ddd6969?algorithm=sha512)
- SHA-256: `515dcc1602a3e560c2e8c7c5672af661a92bbddb1a6e2acaead3176773cf446f`
- SHA-512: `07155319e25dbcf17cf0253382a7dc8882edea650cab770328fbad91bf55f21ce043fd6e2a6a1680e765b14b89173f960a880511c78942ad3bb2f0200ddd6969`

### moreculling 1.6.2

- Artifact: `moreculling-fabric-1.21.11-1.6.2.jar` (340,975 bytes)
- Publisher listing loaders: fabric, quilt; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/51shyZVL/version/wOzykoLV) · [API release metadata](https://api.modrinth.com/v2/version/wOzykoLV) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/58cec88e84835c543d8604411f89a0984abe51f0332860354355ede290d2442fc33a86ecda1766e0b1a82ba4edfab27f3c9f6855c0af3234e200218b892756f2?algorithm=sha512)
- SHA-256: `45e5e32cd33d38662db9fe45d15dc777c1503ac186522c4397d98c54ed0dda43`
- SHA-512: `58cec88e84835c543d8604411f89a0984abe51f0332860354355ede290d2442fc33a86ecda1766e0b1a82ba4edfab27f3c9f6855c0af3234e200218b892756f2`

### mousetweaks 2.30

- Artifact: `MouseTweaks-fabric-mc1.21.11-2.30.jar` (75,618 bytes)
- Publisher listing loaders: fabric; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/aC3cM3Vq/version/i1duwnJl) · [API release metadata](https://api.modrinth.com/v2/version/i1duwnJl) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/bc2202d067f997a191d6e435d326e12cc5756b72c076e0e342e9f3119dbeb29de7b77fac62d8b48a60e657c79e35bc7e248df969d43f9b5e53492f7890fc2b9c?algorithm=sha512)
- SHA-256: `e6718c6f35f6435294632b68ef8f251fe680bcd5324ffb4943daa41390c1c3c6`
- SHA-512: `bc2202d067f997a191d6e435d326e12cc5756b72c076e0e342e9f3119dbeb29de7b77fac62d8b48a60e657c79e35bc7e248df969d43f9b5e53492f7890fc2b9c`

### particle_core 0.3.2+1.21.11

- Artifact: `particle_core-0.3.2+1.21.11.jar` (141,221 bytes)
- Publisher listing loaders: fabric, quilt; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/RSeLon5O/version/kIlv5noY) · [API release metadata](https://api.modrinth.com/v2/version/kIlv5noY) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/a31cfc8cdf8be7f4a7a6351b3c8e48c6576334436c7bcd07db998fd84ca8aa65c061bd4480884fa866d9c4705890a20d7d007cbdc034361fc8c0fd83a3ff944e?algorithm=sha512)
- SHA-256: `5b8aabe85226601736c65210c50ea1f45ab72b5d50a18133348a1ce1e6ee80ef`
- SHA-512: `a31cfc8cdf8be7f4a7a6351b3c8e48c6576334436c7bcd07db998fd84ca8aa65c061bd4480884fa866d9c4705890a20d7d007cbdc034361fc8c0fd83a3ff944e`

### reeses-sodium-options 2.0.3+mc1.21.11

- Artifact: `reeses-sodium-options-fabric-2.0.3+mc1.21.11.jar` (104,577 bytes)
- Publisher listing loaders: fabric, quilt; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/Bh37bMuy/version/yIgAFMna) · [API release metadata](https://api.modrinth.com/v2/version/yIgAFMna) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/13b54698be3cbecdcf544ff92186423652c6b1e91544864c979f51297a3159137f794db4e3ee21e0bae3abcf651bb4ecc0e2a5b4aa1eab1f1a81d6529fe82e59?algorithm=sha512)
- SHA-256: `ce9e2a07fb3d96dfa342a1f070b47c83d1df8cc437d18124cb1dd57674aba6dc`
- SHA-512: `13b54698be3cbecdcf544ff92186423652c6b1e91544864c979f51297a3159137f794db4e3ee21e0bae3abcf651bb4ecc0e2a5b4aa1eab1f1a81d6529fe82e59`

### sodium 0.8.14+mc1.21.11

- Artifact: `sodium-fabric-0.8.14+mc1.21.11.jar` (1,909,150 bytes)
- Publisher listing loaders: fabric; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/AANobbMI/version/rkdTcxoT) · [API release metadata](https://api.modrinth.com/v2/version/rkdTcxoT) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/04c43f9e8534b87a52c42ffd51b0e344d4ef92dc9cc52da33d13af6a18bf74b05380d2027f1e0db982698d0aff274c42741c1e21b313b0cd75ed3af005fc98d9?algorithm=sha512)
- SHA-256: `fd2619eff5da6b9ba6304b8b72ac3fe132c30e0bd5d675e4581eda417a272f5d`
- SHA-512: `04c43f9e8534b87a52c42ffd51b0e344d4ef92dc9cc52da33d13af6a18bf74b05380d2027f1e0db982698d0aff274c42741c1e21b313b0cd75ed3af005fc98d9`

### sodium-extra 0.8.3+mc1.21.11

- Artifact: `sodium-extra-fabric-0.8.3+mc1.21.11.jar` (394,219 bytes)
- Publisher listing loaders: fabric, quilt; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/PtjYWJkn/version/yqY1efrC) · [API release metadata](https://api.modrinth.com/v2/version/yqY1efrC) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/b268a22ec7d27a45142f839ecf9a902c4ead4a5ef01e480f9e042f700a75a12a0db6346914f5445be68136b849a068de88d54823444c5d13268cfc0661854465?algorithm=sha512)
- SHA-256: `bd634e73fec7c84b47bf3d5701495c6b7d5d4104b81a75cb453346e9c2c92009`
- SHA-512: `b268a22ec7d27a45142f839ecf9a902c4ead4a5ef01e480f9e042f700a75a12a0db6346914f5445be68136b849a068de88d54823444c5d13268cfc0661854465`

### ukulib 1.10.2+1.21.11

- Artifact: `ukulib-1.10.2+1.21.11.jar` (464,276 bytes)
- Publisher listing loaders: fabric, quilt; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/Y8uFrUil/version/t9ZJ7RPT) · [API release metadata](https://api.modrinth.com/v2/version/t9ZJ7RPT) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/b910faa547c636a73d800d1b9afb66fe92fdfd33caf81a535057db04b814370898b36dce784b2fed8237965cea8c1e2f75871b91bf3c205bfd3382b64878c5a3?algorithm=sha512)
- SHA-256: `3af87dbb2b84f0cb5bc21da5fa3818d22780e30c8b6c02cce7afa37847b89aaf`
- SHA-512: `b910faa547c636a73d800d1b9afb66fe92fdfd33caf81a535057db04b814370898b36dce784b2fed8237965cea8c1e2f75871b91bf3c205bfd3382b64878c5a3`

### zoomify 2.15.2+1.21.11

- Artifact: `zoomify-2.15.2+1.21.11.jar` (873,443 bytes)
- Publisher listing loaders: fabric; root declared loader: Fabric.
- [Official project release](https://modrinth.com/project/w7ThoJFB/version/gI5KZI8V) · [API release metadata](https://api.modrinth.com/v2/version/gI5KZI8V) · [API SHA-512 lookup](https://api.modrinth.com/v2/version_file/de9d6097445175f6ef3e93475136fd67d29fc14fd26a6f19e63714efa6cf0961af5d270a95b65c4099a38517c3f91815fe4a1aa21b0acd84230398be2a6e3e24?algorithm=sha512)
- SHA-256: `642b498a6802ad3ed7f37e25556139f5f3cb6ee634927695cec70c7c3fa20312`
- SHA-512: `de9d6097445175f6ef3e93475136fd67d29fc14fd26a6f19e63714efa6cf0961af5d270a95b65c4099a38517c3f91815fe4a1aa21b0acd84230398be2a6e3e24`
