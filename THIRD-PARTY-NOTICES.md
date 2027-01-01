# Bundled YACL Reforged

RS's AutoMessage's own code is MIT licensed. Its Forge distribution embeds the
YACL Reforged mod using Forge Jar-in-Jar. Players install only the
AutoMessage release JAR. The nested library remains a separate Forge mod with
its original package names, metadata, notices and licenses.

YACL Reforged is SvyatON's unofficial Forge port of isXander's Yet Another Config
Lib, licensed LGPL-3.0-or-later. Original source:
https://github.com/SvyatON/YACL-Reforged

This Minecraft 26.4 and 26.4.1 distribution includes a modified YACL Reforged build,
3.9.7+26.4-automessage.2, based on SvyatON's F-3.9.7+26.3 source commit
58029c60749548115e8a1006b4f30eba195989a6. RS's AutoMessage adapted the
Minecraft profile, GUI and resource metadata on 2027-01-01. These changes
remain under LGPL-3.0-or-later. See META-INF/MODIFICATIONS.md in the nested JAR
for the changed files. The full corresponding source is in ported-sources.zip
alongside the original upstream.zip, sources JAR and provenance.json.
The build scripts and instructions are available at
https://github.com/ZHENXUWEI/rss-automessage/tree/forge-26.4

The nested YACL JAR contains its original META-INF/LICENSE, NOTICE,
MODIFICATIONS.md, THIRD-PARTY-LICENSES.md and individual third-party licenses,
including the notices for its nine nested libraries. Those files retain their
original terms and authorship.

To inspect or replace this library, open the outer mod JAR as a ZIP archive and
locate the YACL JAR using META-INF/jarjar/metadata.json. The embedded file can be
replaced with a compatible modified build retaining the expected mod ID and
version. The supplied source project includes the build scripts and Gradle wrapper.
