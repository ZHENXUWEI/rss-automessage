package cn.islys;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.apache.maven.artifact.versioning.VersionRange;

import java.util.List;
import java.util.jar.JarFile;

/** Parse the actual release metadata with the same libraries used by NeoForge. */
public final class MinecraftVersionsTest {
    public static void main(String[] args) throws Exception {
        try (var mod = new JarFile(args[0])) {
            var entry = mod.getJarEntry("META-INF/neoforge.mods.toml");
            var config = new TomlParser().parse(mod.getInputStream(entry));
            List<Config> dependencies = config.get("dependencies.rss_automessage");
            var minecraft = dependencies.stream().filter(d -> "minecraft".equals(d.get("modId"))).toList();
            if (minecraft.size() != 1 || !"required".equals(minecraft.getFirst().get("type"))) {
                throw new AssertionError("Expected one required Minecraft dependency");
            }
            String spec = minecraft.getFirst().get("versionRange");
            if (!"[26.4],[26.4.1]".equals(spec)) throw new AssertionError("Unexpected Minecraft range " + spec);
            var range = VersionRange.createFromVersionSpec(spec);
            var supported = List.of("26.4", "26.4.1");
            for (String version : List.of("26.3", "26.4", "26.4.1-pre-1", "26.4.1", "26.4.2", "26.5")) {
                if (range.containsVersion(new DefaultArtifactVersion(version)) != supported.contains(version)) {
                    throw new AssertionError("Incorrect compatibility for " + version);
                }
            }
            System.out.println("PASS: packaged NeoForge Minecraft version range " + spec);
        }
    }
}
