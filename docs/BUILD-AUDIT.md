# Minecraft 26.4 build and client checks

| Component | Version |
|---|---|
| Git branch | `neofor-26.4` |
| Minecraft | 26.4 exactly |
| Java | 25 |
| NeoForge | [26.4.0.34-beta](https://github.com/NeoForgeMDKs/MDK-26.4-ModDevGradle/blob/main/gradle.properties) |
| YACL | [3.9.12+26.4-neoforge](https://modrinth.com/mod/yacl/version/RtfTksv4) |
| ModDevGradle / Gradle | 2.0.148 / 9.2.1 |
| Mod version / registration ID | 1.1.5 / `rss_automessage` |

The NeoForge version follows the official MDK for the original Minecraft 26.4 release. This branch requires the matching external YACL NeoForge JAR. The resource namespace, TXT directory and configuration filename continue to use `rss-automessage`.

## Changes for 26.4

The countdown now registers below chat using [RegisterHudLayersEvent](https://github.com/neoforged/NeoForge/blob/26.4.x/src/client/java/net/neoforged/neoforge/client/event/RegisterHudLayersEvent.java) and `VanillaHudLayers.CHAT`. Its [HudLayer renderer](https://github.com/neoforged/NeoForge/blob/26.4.x/src/client/java/net/neoforged/neoforge/client/gui/HudLayer.java) takes a single `GuiGraphicsExtractor`. The test client uses the 26.4 `Minecraft.gui` screen and overlay methods directly.

## Reproducing the checks

Run these commands with JDK 25 at the project root. On Windows, use `gradlew.bat` in place of `./gradlew`.

```sh
./gradlew clean build
./gradlew --init-script scripts/neoforge-smoke.init.gradle build neoSmokeClasses
./gradlew --init-script scripts/neoforge-smoke.init.gradle runClient
```

The first command builds the mod and runs the TXT library, message editor and sending checks. The second command is the CI build, which also compiles the integration probe. The third starts a Minecraft client in a new `run/qa-neofor-26.4-*` directory. It requires a graphical session. The profile disables scheduled messages, automatic replies and sending on join.

The probe checks HUD registration, the native Mods configuration factory, YACL settings, TXT selection and reload, empty-file protection, cancellation, countdown reset and persistence. On success it writes `neo-smoke-result.json`, prints `NEOFORGE_SMOKE_PASS` and closes the client. See the final singleplayer verification below for scheduler coverage.

## Port verification

The initial 26.4 port passed a clean Java 25 build, the TXT and editor tests, and 21 checks in a separate Minecraft client. The binary and source JARs exclude the test mod. The binary contains Java 25 bytecode and declares the exact Minecraft and YACL versions shown above.

The Mods screen reads the mod's square icon from `iconFile`. NeoForge still reports a deprecated `logoFile` field in the external YACL release. That warning did not interfere with startup or the configuration screens. The unmodified YACL JAR's SHA-512 matched the Modrinth release.

## Final 26.4 verification

The local Windows build passed 82 standalone checks (49 file and format, 11 editor, 22 delivery). Windows did not allow creation of symbolic links for seven additional conditional checks. The TXT reader also rejects Windows directory junctions. The isolated game client passed 34 checks. The probe checks switching and cancelling TXT imports, invalid configuration values, command round trips, quick import followed by clear, and file persistence. Only after verifying an unpublished integrated server with an in-memory connection does it enable the scheduler. It checks creative → spectator → creative and clears the queue before the survival command. The client then exits. Public multiplayer, live replies from a second account and visual HUD positioning were not assessed.

## Defensive review

- Delayed replies run on the client tick, with one pending reply per session. Identity, enablement and the configured reply are checked before delivery. The scheduler respects the client's chat and command permissions.
- Queue snapshots are invalidated on replacement, clearing, logout or a connection change. Only a final type suffix has special meaning. Untagged slash entries are skipped to avoid public disclosure.
- The selector and quick import reject invalid UTF-8, invalid message bodies, links and oversized inputs. A closed screen or superseded import cannot overwrite a newer selection. Exports are validated before atomic replacement.
- The 2027-01-01 [OSV](https://osv.dev/) Maven version check included the Mojang manifest, loader and selected mod dependencies. The game lists `log4j-api:2.26.0`, affected by [CVE-2026-49844](https://logging.apache.org/security.html#CVE-2026-49844) when non-finite numbers are serialized by `MapMessage.asJson()`. AutoMessage does not use that API or ship a Log4j replacement. An advisory match on a game library does not establish an exploitable mod path. Public databases may omit mod artifacts, locally ported code or unreported issues.
