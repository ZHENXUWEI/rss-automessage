# Minecraft 26.4 and 26.4.1 build and client checks

| Component | Version |
|---|---|
| Git branch | `neofor-26.4` |
| Minecraft | 26.4 and 26.4.1 |
| Java | 25 |
| NeoForge on 26.4 | [26.4.0.34-beta](https://maven.neoforged.net/releases/net/neoforged/neoforge/26.4.0.34-beta/) |
| NeoForge on 26.4.1 | [26.4.1.10-beta](https://maven.neoforged.net/releases/net/neoforged/neoforge/26.4.1.10-beta/) |
| YACL | [3.9.12+26.4-neoforge](https://modrinth.com/mod/yacl/version/RtfTksv4) |
| ModDevGradle / Gradle | 2.0.148 / 9.2.1 |
| Mod version / registration ID | 1.1.5 / `rss_automessage` |

The single release is built against Minecraft 26.4. Its required Minecraft dependency is the union of two exact Maven versions, `[26.4],[26.4.1]`. The external YACL NeoForge JAR is the same for both versions. The resource namespace, TXT directory and configuration filename continue to use `rss-automessage`.

## Changes for 26.4

The countdown now registers below chat using [RegisterHudLayersEvent](https://github.com/neoforged/NeoForge/blob/26.4.x/src/client/java/net/neoforged/neoforge/client/event/RegisterHudLayersEvent.java) and `VanillaHudLayers.CHAT`. Its [HudLayer renderer](https://github.com/neoforged/NeoForge/blob/26.4.x/src/client/java/net/neoforged/neoforge/client/gui/HudLayer.java) takes a single `GuiGraphicsExtractor`. The test client uses the 26.4 `Minecraft.gui` screen and overlay methods directly.

## Reproducing the checks

Run these commands with JDK 25 at the project root. On Windows, use `gradlew.bat` in place of `./gradlew`.

```sh
./gradlew --init-script scripts/neoforge-smoke.init.gradle clean build neoSmokeClasses
./gradlew --init-script scripts/neoforge-smoke.init.gradle runClient
./gradlew --init-script scripts/neoforge-smoke.init.gradle "-Pneo_version=26.4.1.10-beta" "-PsmokeJar=build/libs/rss-automessage-neoforge-1.1.5.jar" runClient
```

The first command builds the release and compiles the integration probe. Gradle `check` runs the TXT library, message editor and delivery tests. It also parses the finished JAR's TOML using NeoForge's libraries and checks the Minecraft range against both releases, 26.3, 26.4.1-pre-1, 26.4.2 and 26.5.

The next two commands require a graphical session. They copy the 26.4 JAR into a separate `run/qa-neofor-<version>-*/mods/` directory for each Minecraft version. The 26.4.1 command uses the existing release and compiles only the test mod against the newer loader. Both test profiles start with scheduling, replies and sending on join disabled.

The probe checks HUD registration, the native Mods configuration factory, YACL settings, TXT selection and reload, empty-file protection, cancellation, countdown reset and persistence. On success it writes `neo-smoke-result.json`, prints `NEOFORGE_SMOKE_PASS` and closes the client. See the final singleplayer verification below for scheduler coverage.

## Port verification

The 26.4 and 26.4.1 test profiles loaded byte-identical copies of the release JAR. The probe verifies the Minecraft and NeoForge versions and the loaded mod path before exercising the client. The binary and source JARs exclude the test mod.

The Mods screen reads the mod's square icon from `iconFile`. NeoForge still reports a deprecated `logoFile` field in the external YACL release. That warning did not interfere with startup or the configuration screens. The unmodified YACL JAR's SHA-512 matched the Modrinth release.

## Singleplayer verification

The local Windows build passed 82 standalone checks (49 file and format, 11 editor, 22 delivery) plus packaged metadata verification. Windows did not allow creation of symbolic links for seven additional conditional checks. The TXT reader also rejects Windows directory junctions. Each game version passed 37 checks. The probe checks switching and cancelling TXT imports, invalid configuration values, command round trips, quick import followed by clear, and file persistence. Only after verifying an unpublished integrated server with an in-memory connection does it enable the scheduler. It checks creative → spectator → creative and clears the queue before the survival command. The client then exits. Public multiplayer, live replies from a second account and visual HUD positioning were not assessed.

## Defensive review

- Delayed replies run on the client tick, with one pending reply per session. Identity, enablement and the configured reply are checked before delivery. The scheduler respects the client's chat and command permissions.
- Queue snapshots are invalidated on replacement, clearing, logout or a connection change. Only a final type suffix has special meaning. Untagged slash entries are skipped to avoid public disclosure.
- The selector and quick import reject invalid UTF-8, invalid message bodies, links and oversized inputs. A closed screen or superseded import cannot overwrite a newer selection. Exports are validated before atomic replacement.
- The 2027-01-01 [OSV](https://osv.dev/) Maven version check included the Mojang manifest, loader and selected mod dependencies. The game lists `log4j-api:2.26.0`, affected by [CVE-2026-49844](https://logging.apache.org/security.html#CVE-2026-49844) when non-finite numbers are serialized by `MapMessage.asJson()`. AutoMessage does not use that API or ship a Log4j replacement. An advisory match on a game library does not establish an exploitable mod path. Public databases may omit mod artifacts, locally ported code or unreported issues.
