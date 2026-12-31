# Game / loader / library integrity catalog

HamSZa 0.5 uses a bounded **offline** snapshot of publisher metadata. It does not retrieve game binaries or game assets, send hashes anywhere, execute JARs, or treat a reference match as a declaration of safety.

## Interpretation

- **Publisher metadata match**: complete input length and the publisher-listed SHA-1 match a catalogued artifact; SHA-256 is additionally compared where a trusted SHA-256 reference is available. The metadata hash is a legacy integrity identifier, not a cryptographic proof of origin, and SHA-1 is no longer collision-resistant.
- **Digest or length differs**: the file's literal basename matches one or more specifically catalogued artifacts, but its complete digest/length do not match those references. This is a review indicator, not proof of modification, cheating, or malicious content. Legitimate forks, launcher-specific repacking/remapping, additional publisher builds, arbitrary renaming and custom installers may produce different results.
- **Filename differs**: bytes match a different catalogued artifact than the name suggests. This may be a legitimate rename.
- **Unknown artifact**: the catalog is finite; unrecognized names/digests are not classified or treated as verified safe. In particular, an unknown loader version is not a detection.
- The integrity result does not suppress scanner findings about unrelated malicious code. Vanilla Minecraft has obfuscated classes; short names alone are not proof of cheating.

## Mojang metadata

Source: [Mojang version manifest v2](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json). Each selected version JSON was fetched over HTTPS and its SHA-1 recomputed and compared with the official manifest's SHA-1. From each authenticated-by-transport/hash metadata document, only the published client-JAR and declared JAR library download records (including native-classifier JARs when listed) were retained. No game client JAR or game asset was downloaded by this process. SHA-1 and declared file length are publisher metadata, not our independent calculation of the game binary's digest. Artifact basenames are taken from the official paths, except the client JAR which is catalogued under the standard `<version>.jar` basename.

| Java version | Version metadata SHA-1 | Library records |
|---|---|---:|
| [1.8.9](https://piston-meta.mojang.com/v1/packages/d546f1707a3f2b7d034eece5ea2e311eda875787/1.8.9.json) | `d546f1707a3f2b7d034eece5ea2e311eda875787` | 47 |
| [1.12.2](https://piston-meta.mojang.com/v1/packages/832d95b9f40699d4961394dcf6cf549e65f15dc5/1.12.2.json) | `832d95b9f40699d4961394dcf6cf549e65f15dc5` | 49 |
| [1.16.5](https://piston-meta.mojang.com/v1/packages/fba9f7833e858a1257d810d21a3a9e3c967f9077/1.16.5.json) | `fba9f7833e858a1257d810d21a3a9e3c967f9077` | 81 |
| [1.18.2](https://piston-meta.mojang.com/v1/packages/1a561f13f2d007d968f01636e726bbb5aabbf01f/1.18.2.json) | `1a561f13f2d007d968f01636e726bbb5aabbf01f` | 84 |
| [1.19.4](https://piston-meta.mojang.com/v1/packages/0b276990dc2fe4c1af284f05ad14aa6edb6272a1/1.19.4.json) | `0b276990dc2fe4c1af284f05ad14aa6edb6272a1` | 88 |
| [1.20.1](https://piston-meta.mojang.com/v1/packages/1b7bc59c96a8f0461b9adc15cbe7d3985b2d6004/1.20.1.json) | `1b7bc59c96a8f0461b9adc15cbe7d3985b2d6004` | 88 |
| [1.20.4](https://piston-meta.mojang.com/v1/packages/34e9df1462c692b9261a767af5d58e76b732808a/1.20.4.json) | `34e9df1462c692b9261a767af5d58e76b732808a` | 88 |
| [1.20.6](https://piston-meta.mojang.com/v1/packages/42074ad1561db6a5da38356e63deef862ce055b5/1.20.6.json) | `42074ad1561db6a5da38356e63deef862ce055b5` | 97 |
| [1.21.1](https://piston-meta.mojang.com/v1/packages/46a0d7e24a0c94496e0390bbe6e6c416d1ee16be/1.21.1.json) | `46a0d7e24a0c94496e0390bbe6e6c416d1ee16be` | 97 |
| [1.21.4](https://piston-meta.mojang.com/v1/packages/6b88792cda317a9938d4ada0245ed9f114b795e0/1.21.4.json) | `6b88792cda317a9938d4ada0245ed9f114b795e0` | 113 |
| [1.21.8](https://piston-meta.mojang.com/v1/packages/f66bfcd08d0935fa057515172329eea519146b3b/1.21.8.json) | `f66bfcd08d0935fa057515172329eea519146b3b` | 113 |
| [1.21.11](https://piston-meta.mojang.com/v1/packages/bda29aadf2d68522df61f4d69bd74fe17c32b354/1.21.11.json) | `bda29aadf2d68522df61f4d69bd74fe17c32b354` | 107 |
| [26.1](https://piston-meta.mojang.com/v1/packages/3dd6e2a5e2bda4005153690ae8007ba65ea59f5e/26.1.json) | `3dd6e2a5e2bda4005153690ae8007ba65ea59f5e` | 107 |
| [26.1.2](https://piston-meta.mojang.com/v1/packages/895e3cb889ec35a202e0ff6aa20e909154895a35/26.1.2.json) | `895e3cb889ec35a202e0ff6aa20e909154895a35` | 107 |
| [26.2](https://piston-meta.mojang.com/v1/packages/0bbb47da5ac1ca531f54c4c0152f80571068fab2/26.2.json) | `0bbb47da5ac1ca531f54c4c0152f80571068fab2` | 131 |
| [26.3](https://piston-meta.mojang.com/v1/packages/bf32ea63c2916b974ab4eaa7af9b7b5a333b6448/26.3.json) | `bf32ea63c2916b974ab4eaa7af9b7b5a333b6448` | 114 |
| [26.4.1](https://piston-meta.mojang.com/v1/packages/9e644161ef390571bf01f72f722d6a428aedbbfd/26.4.1.json) | `9e644161ef390571bf01f72f722d6a428aedbbfd` | 115 |

## Independently checked loader artifacts

The following downloadable software-only loader JARs were read as bytes without being executed. Their SHA-1 was recomputed and compared with publisher metadata or the official Maven checksum sidecar, and SHA-256 and length computed locally. Some launcher metadata additionally supplies SHA-256 for Fabric dependencies.

- **[fabric-loader-0.20.1.jar](https://maven.fabricmc.net/net/fabricmc/fabric-loader/0.20.1/fabric-loader-0.20.1.jar)**, 1988880 bytes. [Source metadata](https://meta.fabricmc.net/v2/versions/loader/1.21.11); SHA-1 `7c7f9831e9f27b303d5d08decb5f4258a9f03296`; SHA-256 `d0c5a082e07410aaff9de7ab196aa6b4236002870f9ba3ad5c1260fcce5110ad`.
- **[fabric-loader-0.19.3.jar](https://maven.fabricmc.net/net/fabricmc/fabric-loader/0.19.3/fabric-loader-0.19.3.jar)**, 1976502 bytes. [Source metadata](https://meta.fabricmc.net/v2/versions/loader/1.21.11); SHA-1 `354dfaa02d0552e11867f85dff7cdbfaf813ba3e`; SHA-256 `73eed8c34bbad0320a2a3cba5346351e822f74f82b3f3c060574068474132958`.
- **[fabric-loader-0.18.6.jar](https://maven.fabricmc.net/net/fabricmc/fabric-loader/0.18.6/fabric-loader-0.18.6.jar)**, 1959227 bytes. [Source metadata](https://meta.fabricmc.net/v2/versions/loader/1.21.11); SHA-1 `b823a25197a42c7f32bb904f187cd05730e8873c`; SHA-256 `2bc15285dde1d5b9ea3c8444d7063c60184c7e21883785e180f7a26e93772e41`.
- **[fabric-loader-0.16.14.jar](https://maven.fabricmc.net/net/fabricmc/fabric-loader/0.16.14/fabric-loader-0.16.14.jar)**, 1416842 bytes. [Source metadata](https://meta.fabricmc.net/v2/versions/loader/1.21.11); SHA-1 `05778d47f536bf2c63ed2abc1a56f5a1c129e34a`; SHA-256 `9ed7b7f4197153ad97d71b4b9cd9148989e8f0c600934b035ce45f3ef003efc0`.
- **[fabric-loader-0.16.10.jar](https://maven.fabricmc.net/net/fabricmc/fabric-loader/0.16.10/fabric-loader-0.16.10.jar)**, 1387408 bytes. [Source metadata](https://meta.fabricmc.net/v2/versions/loader/1.21.11); SHA-1 `dbd932c2a3641d2c41cf9abfe47e140a5753fa86`; SHA-256 `23557a7d6da3db971a6f9620cb62e7b6e6d1509f5138ebb87529877d2400e568`.
- **[quilt-loader-0.24.0.jar](https://maven.quiltmc.org/repository/release/org/quiltmc/quilt-loader/0.24.0/quilt-loader-0.24.0.jar)**, 1835091 bytes. [Source metadata](https://meta.quiltmc.org/v3/versions/loader/1.21.1); SHA-1 `4871568efbf6714774904c97b438d2b2bb7f4eba`; SHA-256 `c5ae7358819fe4dde4e2836cddfe57e76ed84ab7851a54edd56f7831b2af73fc`.
- **[quilt-loader-0.23.0.jar](https://maven.quiltmc.org/repository/release/org/quiltmc/quilt-loader/0.23.0/quilt-loader-0.23.0.jar)**, 1784362 bytes. [Source metadata](https://meta.quiltmc.org/v3/versions/loader/1.21.1); SHA-1 `87c072efe4c4d4ffdd38085c12fa21d7f469b20d`; SHA-256 `59aa83d760460516e226e3012bd80d197ffb7f1b83bb1bab3f42dd09f4eea3c9`.
- **[neoforge-21.1.269-universal.jar](https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.269/neoforge-21.1.269-universal.jar)**, 3565564 bytes. [Source metadata](https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml); SHA-1 `4c6195cf351e088afd671efad455590d568b726f`; SHA-256 `a7414b8a50c3c6890a21794010a2154af15d6f89eab292a79f2966ce8c418c75`.
- **[neoforge-21.11.48-universal.jar](https://maven.neoforged.net/releases/net/neoforged/neoforge/21.11.48/neoforge-21.11.48-universal.jar)**, 3833335 bytes. [Source metadata](https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml); SHA-1 `8097c6382d38648441484f58e1e95f9ac838ac18`; SHA-256 `95882e7dda195b8cdf8c7fcddd69c32b9163ca1c84cd33ea47a1afc9e51960a6`.

Total distinct (basename, SHA-1, length) references: **810**; SHA-256 additionally available for **38**.

Unlisted Minecraft/loader versions, installer-generated or remapped artifacts, and custom distributions remain unsupported by this snapshot; an unknown outcome is not a clean verdict. The generated Java table may be audited directly.
