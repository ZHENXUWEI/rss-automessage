# Minecraft 26.4 · Fabric

This branch targets Minecraft 26.4 with Java 25. Use Fabric Loader 0.20.1, Fabric API 0.169.4+26.4, Mod Menu 22.0.0 and YACL 3.9.12+26.4-fabric. Install the three dependency mods separately. The published archive is client-only.

Gradle 9.9.4 and Loom 1.20.2 handle Mojang's 26.4 library version strings. The HUD uses the single-argument render-state callback. The client probe opens the mod's registered Mod Menu factory and exercises real YACL screens.

```sh
./gradlew clean build
./gradlew --init-script scripts/fabric-smoke.init.gradle runClient
```

The second command requires a graphical desktop. It creates a separate game directory under `run/` and writes `fabric-smoke-result.json` there on success. Test code is excluded from both published JARs.

## Final 26.4 verification

The local Windows build passed 82 standalone checks (49 file and format, 11 editor, 22 delivery). Windows did not allow creation of symbolic links for seven additional conditional checks. The TXT reader also rejects Windows directory junctions. The isolated game client passed 33 checks. The probe checks switching and cancelling TXT imports, invalid configuration values, command round trips, quick import followed by clear, and file persistence. Only after verifying an unpublished integrated server with an in-memory connection does it enable the scheduler. It checks creative → spectator → creative and clears the queue before the survival command. The client then exits. Public multiplayer, live replies from a second account and visual HUD positioning were not assessed.

## Defensive review

- Delayed replies run on the client tick, with one pending reply per session. Identity, enablement and the configured reply are checked before delivery. The scheduler respects the client's chat and command permissions.
- Queue snapshots are invalidated on replacement, clearing, logout or a connection change. Only a final type suffix has special meaning. Untagged slash entries are skipped to avoid public disclosure.
- The selector and quick import reject invalid UTF-8, invalid message bodies, links and oversized inputs. A closed screen or superseded import cannot overwrite a newer selection. Exports are validated before atomic replacement.
- The 2027-01-01 [OSV](https://osv.dev/) Maven version check included the Mojang manifest, loader and selected mod dependencies. The game lists `log4j-api:2.26.0`, affected by [CVE-2026-49844](https://logging.apache.org/security.html#CVE-2026-49844) when non-finite numbers are serialized by `MapMessage.asJson()`. AutoMessage does not use that API or ship a Log4j replacement. An advisory match on a game library does not establish an exploitable mod path. Public databases may omit mod artifacts, locally ported code or unreported issues.
