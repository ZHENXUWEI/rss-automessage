# Forge build and dependency preparation

Players install one AutoMessage JAR. Forge Jar-in-Jar loads [SvyatON's YACL Reforged](https://github.com/SvyatON/YACL-Reforged) from that file. The 26.4 branch bundles an AutoMessage port of SvyatON's 26.3 source snapshot. Its local version identifies this build separately from upstream releases.

| Branch | Minecraft | Forge | YACL Reforged | Gradle wrapper |
| --- | --- | --- | --- | --- |
| forge-26.1 | 26.1 | 62.0.9 | 3.9.7+26.1-26.1.2 | 9.7.1 |
| forge-26.2 | 26.2 | 65.1.5 | 3.9.7+26.2 | 9.7.1 |
| forge-26.3 | 26.3 | 66.0.13 | 3.9.7+26.3 | 9.7.1 |
| forge-26.4 | 26.4 / 26.4.1 | [67.0.8](https://files.minecraftforge.net/net/minecraftforge/forge/index_26.4.html) / [68.0.4](https://files.minecraftforge.net/net/minecraftforge/forge/index_26.4.1.html) | 3.9.7+26.4-automessage.2 | 9.7.1 |

All targets use Java 25, ForgeGradle 7.0.29 and JarJar 0.2.3. The dependency's original build also retains Stonecutter 0.9.8 and Kotlin 2.3.0. Java API consumers do not require a separate Kotlin mod. The outer JarJar metadata requests Forge's existing MixinExtras library explicitly because Forge's automatic mixin detection only inspects root mods; no extra MixinExtras file is embedded or required from the player.

## Reproduce a build

Install Python 3.11+ and JDK 25, set `JAVA_HOME`, then run from the repository root:

```powershell
python scripts/prepare-yacl.py
.\gradlew.bat --gradle-user-home .gradle-agent clean build --no-daemon --console=plain
python scripts/verify-bundled-yacl.py
```

On Linux use `python3` and `./gradlew`. The preparation script verifies the upstream archive pinned in [prepare-yacl.py](../scripts/prepare-yacl.py). The 26.4 [port script](../scripts/port_yacl.py) adapts the build profile, resources, rendering, textures, tab groups and narration callbacks, then writes a dated modification notice. The original archive and the complete modified project are saved as `upstream.zip` and `ported-sources.zip` in `.gradle-agent/yacl-source/26.4-automessage.2/`.

The script runs the project's Gradle Wrapper JAR directly to avoid the upstream POSIX launcher's CRLF shebang. It publishes to `.gradle-agent/yacl-repository/dev/svyaton/yacl-reforged/<version>/` and records SHA-256 hashes of both ZIPs, the built dependency and its sources JAR in `provenance.json`. JarJar embeds that exact binary in `build/libs/rss-automessage-forge-1.1.5.jar`. The thin intermediate stays under `build/intermediates/`.

| Minecraft | Author tag | Source commit |
| --- | --- | --- |
| 26.1 | F-3.9.7+26.1-26.1.2 | ab2bc9ba56f31c5e0c4fa4a9a0c578e741268b22 |
| 26.2 | F-3.9.7+26.2 | 0d92aeb8865ca08fa401313bc0a918cdf871f0b2 |
| 26.3 | F-3.9.7+26.3 | a70ec655b25f68b33885889a0fe26bc1dd4fca65 |
| 26.4 / 26.4.1 | F-3.9.7+26.3 (Nov 2 snapshot, locally ported) | [58029c60749548115e8a1006b4f30eba195989a6](https://github.com/SvyatON/YACL-Reforged/commit/58029c60749548115e8a1006b4f30eba195989a6) |

YACL Reforged and the local port are LGPL-3.0-or-later. The nested JAR retains the original licenses, notices and nine bundled libraries. AutoMessage's own code remains MIT licensed. The outer mod includes `META-INF/THIRD-PARTY-NOTICES.md`. To rebuild the library independently, extract `ported-sources.zip` and follow its README. To replace it, use the nested path in `META-INF/jarjar/metadata.json` and retain the expected mod ID and version.

CI checks the dependency hashes, nested contents, licenses, modification notice and Minecraft version metadata. Its artifacts include AutoMessage, both source JARs, the original and ported source projects, and provenance. Only the AutoMessage binary belongs in `mods/`.

## Test one release JAR on both game versions

Build the release once using the commands above. Both the outer mod and its nested YACL declare the exact version union `[26.4],[26.4.1]`. The default build targets Forge 67.0.8. Run the following two probes on a graphical desktop. Each reads the same JAR and checks the Minecraft and Forge versions reported by the running client.

```powershell
$jar = "build/libs/rss-automessage-forge-1.1.5.jar"
$hash = (Get-FileHash $jar).Hash
.\gradlew.bat --gradle-user-home .gradle-agent -I scripts/forge-smoke.init.gradle "-PsmokeJar=$jar" runSmokeClient --no-daemon
if ($LASTEXITCODE -ne 0 -or (Get-FileHash $jar).Hash -ne $hash) { throw "26.4 verification failed" }
.\gradlew.bat --gradle-user-home .gradle-agent -I scripts/forge-smoke.init.gradle "-PsmokeJar=$jar" "-Pminecraft_version=26.4.1" "-Pforge_version=68.0.4" runSmokeClient --no-daemon
if ($LASTEXITCODE -ne 0 -or (Get-FileHash $jar).Hash -ne $hash) { throw "26.4.1 verification failed" }
```

The optional init script creates a separate QA mod and a fresh `run/qa-forge-*` profile, with scheduled messages and replies initially disabled. It loads the actual release JAR while excluding the standalone YACL dependency and main development output. Two origin checks establish that AutoMessage and YACL load from packaged JARs. Two more exercise the 26.4 tab groups and button labels alongside 27 configuration and TXT checks and 6 singleplayer checks. Success prints `FORGE_SMOKE_PASS checks=39` and writes `forge-smoke-result.json` in that profile. It then closes its own client. QA classes and metadata are excluded from release archives.

To reuse an already complete Minecraft asset cache for a local probe, set `AUTOMESSAGE_ASSETS` to its absolute path. Without this optional environment variable, the official launcher handles asset downloads normally.

The probe covers initial empty directory creation, TXT import/switch/reload, empty text preservation, cancellation when leaving the page, countdown reset, saving and persisted filename/message data. Multiplayer delivery and visible HUD behavior inside a world require separate gameplay testing.
