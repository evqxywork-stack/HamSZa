# Public reference samples — 0.4 Beta

All examples were treated as untrusted bytes and **never executed**. No binaries from these clients are bundled or distributed with the app.

| Client / artifact | Source (original publisher) | SHA-256 | Observed |
|---|---|---|---|
| Meteor Client 1.21.11 build 86 | https://github.com/MeteorDevelopment/meteor-client (official Maven snapshot; checksum verified against publisher) | `93390cfdb1030e47f116357ba421c90a9b1ca4832b6551c2dec1ade5eeb42e71` | 2593 classes, 16 archives; recognized by namespace/main class and generic feature evidence |
| Wurst Client 7.58 MC 1.21.11 | https://github.com/Wurst-Imperium/Wurst7 (publisher's Wurst-MCX2 release) | `7ffb501c4cf1b16619e11a1f8582c77f4195397d6cc785c7d442cde044716e7f` | 829 classes; recognized by namespace/main class and generic feature evidence |
| ThunderHack Recode 1.7 | https://github.com/Pan4ur/ThunderHack-Recode/releases (archived original release, older 1.21 line) | `027e6416484838a69da359714ba6e99ade5c06153cc4e5b55901ce7fa20c6e11` | 1009 classes, 3 unsupported native components; now named family plus generic evidence |

The initial beta was tested against the owner's Doomsday and Orchard JARs. NovaClient and Donut Client were added in 0.4 (see ADDITIONAL-SAMPLES.md). There are seven actual positive sample files, not a population-wide accuracy measurement. LiquidBounce's package indicators are present but its binary was not obtained or tested. Four public normal version-matched controls passed without cheat-alert classifications (Fabric API, Sodium, Lithium, Mod Menu); ordinary reflection/dynamic-loading observations may still appear as informational. 
