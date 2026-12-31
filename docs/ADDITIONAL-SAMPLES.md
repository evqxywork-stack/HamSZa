# Additional public reference samples – Minecraft Java 1.21.11

Checked 2026-12-31. These files were fetched from the original projects' public GitHub release pages, inspected only as archives and parsed with HamSZa's static CLI. No sample was executed or installed; no sample payload is included with HamSZa. These projects have publicly documented PvP assistance/automation capabilities; the observed indicators establish a need for review, not proof of use during gameplay.

| Project / publisher | Source and release | Released binary / metadata | SHA-256 |
|---|---|---|---|
| NovaClient / MoleClient | [Source](https://github.com/MoleClient/novaclient) · [v06.1](https://github.com/MoleClient/novaclient/releases/tag/v06.1) | `NovaClient-06.1.jar`; `profps`, 0.6.1, Minecraft `~1.21.11`, Java 21+, CC0-1.0; 267 classes | `dc18be43681601d6f72c6c0809a65e2bf7b4289a1adc2fc2b05d126f673775a2` |
| Donut Client / Raindots | [Source](https://github.com/Raindots/donut-client) · [v4.0](https://github.com/Raindots/donut-client/releases/tag/v4.0) | `donut-client-4.0.jar`; `donut`, 4.0, Minecraft `1.21.11`, Java 21+; MIT root LICENSE, multiple licenses declared in Fabric metadata (GPL-3.0-only, MIT, OFL-1.1, CC0-1.0); 300 classes | `e17b4611fdb4f067b60ea4bd7344aff8dae34c57cabdfecc9f64c984a4418bfa` |

## Static evidence and CLI results

- **NovaClient:** Fabric entry point `com.profps.client.ProFPSClient` and matching `com/profps/client/` class namespace. The CLI returned `REVIEW REQUIRED`, identifying combined aim assistance and attack automation indicators. Representative class entries: `com/profps/client/aim/SilentAimController.class`, `com/profps/client/instants/AutoClickerController.class`, `com/profps/client/mixin/TriggerbotPreMovementMixin.class`. No archive entries skipped.
- **Donut Client:** Fabric entry point `dev.donut.client.DonutClient` and matching `dev/donut/client/` namespace. The CLI returned `REVIEW REQUIRED`, with weak aim assistance and combined automatic attack indicators. Representative entries: `dev/donut/client/combat/AimAssistController.class`, `dev/donut/client/combat/TriggerbotController.class`, `dev/donut/client/combat/AutoTotemController.class`. No archive entries skipped. Strings inside UI art/catalogue classes also triggered weak indicators; this illustrates the need to distinguish genuine behavior evidence from unrelated strings.

The preceding verdicts were produced using the existing compiled static CLI; later rule-pack changes should be verified separately. Hashes identify only these exact bytes, not modified/repacked binaries. Neither the published source nor static scanner output establishes that the release was built reproducibly from source, that the file is safe, or that a user cheated.

Other candidates investigated: [GeoWare](https://github.com/gkursi/geoware/) explicitly targets Fabric 1.21.11 and sword PvP, but its official release page had no published artifact; [CoralMod](https://github.com/jirmjahu/coralmod) advertises latest-version Fabric PvP and Actions builds, but no tagged release was available. These are not verified binary reference samples. No private, closed-source, cracked or unofficial binaries were obtained. No runtime or on-device verification was performed.
