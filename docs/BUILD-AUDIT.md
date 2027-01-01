# Minecraft 26.4 and 26.4.1 · Forge

Both versions use a single artifact compiled against Minecraft 26.4 and Forge 67.0.8 with Java 25, ForgeGradle 7.0.29, Gradle 9.7.1 and JarJar 0.2.3. Install the AutoMessage JAR on the client. It includes YACL Reforged 3.9.7+26.4-automessage.2, a local port of the upstream 26.3 sources, plus the nine upstream nested dependencies. The dependency stays separate inside the archive. Forge supplies MixinExtras. Both resource packs declare format 104.

The packaged client probe verified both code origins and all three YACL tabs. The release contains no test entry point or promotional image. See [Forge build instructions](FORGE-BUILD.md) for the modified sources, notices and reproduction steps.

## Verification on both versions

| Minecraft | Forge | Isolated client checks |
| --- | --- | --- |
| 26.4 | 67.0.8 | 39 passed |
| 26.4.1 | 68.0.4 | 39 passed |

Both runs loaded the same unmodified release JAR. The QA mod compares the running Minecraft and Forge versions to the requested profile. The release and nested YACL use the exact Maven version union `[26.4],[26.4.1]`. The archive verifier checks both declarations and the embedded library hash.

The local Windows build passed 82 standalone checks (49 file and format, 11 editor, 22 delivery). Windows did not allow creation of symbolic links for seven additional conditional checks. The TXT reader also rejects Windows directory junctions. The probe checks switching and cancelling TXT imports, invalid configuration values, command round trips, quick import followed by clear, and file persistence. Only after verifying an unpublished integrated server with an in-memory connection does it enable the scheduler. It checks creative → spectator → creative and clears the queue before the survival command. The client then exits. Public multiplayer, live replies from a second account and visual HUD positioning were not assessed.

## Defensive review

- Delayed replies run on the client tick, with one pending reply per session. Identity, enablement and the configured reply are checked before delivery. The scheduler respects the client's chat and command permissions.
- Queue snapshots are invalidated on replacement, clearing, logout or a connection change. Only a final type suffix has special meaning. Untagged slash entries are skipped to avoid public disclosure.
- The selector and quick import reject invalid UTF-8, invalid message bodies, links and oversized inputs. A closed screen or superseded import cannot overwrite a newer selection. Exports are validated before atomic replacement.
- The 2027-01-01 [OSV](https://osv.dev/) Maven version check included the Mojang manifest, loader and selected mod dependencies. The game lists `log4j-api:2.26.0`, affected by [CVE-2026-49844](https://logging.apache.org/security.html#CVE-2026-49844) when non-finite numbers are serialized by `MapMessage.asJson()`. AutoMessage does not use that API or ship a Log4j replacement. An advisory match on a game library does not establish an exploitable mod path. Public databases may omit mod artifacts, locally ported code or unreported issues.
