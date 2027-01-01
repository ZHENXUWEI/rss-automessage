package cn.islys.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

/** Run with Gradle txtLibraryTest or Java 21; no game instance or test framework is required. */
public final class TextFileLibraryTest {
    private static int passed;

    public static void main(String[] args) throws Exception {
        Path gameDir = Files.createTempDirectory("automessage-library-test-");
        try {
            TextFileLibrary library = new TextFileLibrary(gameDir);
            library.ensureDirectory();
            check(library.directory().equals(gameDir.resolve("rss-automessage")), "game-root directory");
            check(library.listFiles().isEmpty(), "initial directory is empty");
            library.ensureDirectory();
            check(library.listFiles().isEmpty(), "initialization is idempotent");

            Path directory = library.directory();
            Files.writeString(directory.resolve("b.TXT"), "second");
            Files.writeString(directory.resolve("A.txt"), "first");
            Files.writeString(directory.resolve("ignored.json"), "ignored");
            Files.createDirectory(directory.resolve("folder.txt"));
            Files.writeString(directory.resolve("folder.txt/nested.txt"), "nested");
            check(library.listFiles().equals(List.of("A.txt", "b.TXT")), "direct regular TXT files, sorted without case");

            Files.writeString(directory.resolve("中文.txt"), "\uFEFF# 注释\n// comment\n\n  欢迎！  \n /warp spawn \n/\n", StandardCharsets.UTF_8);
            TextFileLibrary.Content content = library.read("中文.txt");
            check(content.messages().equals(List.of("欢迎！|msg", "warp spawn|cmd")), "UTF-8 BOM, comments, commands and whitespace");
            check(content.commandCount() == 1 && content.commentCount() == 2, "message statistics");
            Files.writeString(directory.resolve("A.txt"), "changed");
            check(library.read("A.txt").messages().equals(List.of("changed|msg")), "reload reads latest content");

            Files.writeString(directory.resolve("empty.txt"), "# comment only\n\n// ignored\n");
            expectFailure(() -> library.read("empty.txt"), "empty messages rejected");
            expectFailure(() -> library.read("missing.txt"), "deleted/missing file rejected");
            Files.write(directory.resolve("bad.txt"), new byte[]{(byte) 0xC3, (byte) 0x28});
            expectFailure(() -> library.read("bad.txt"), "invalid UTF-8 rejected");
            expectFailure(() -> library.read("../outside.txt"), "parent traversal rejected");
            expectFailure(() -> library.read(gameDir.resolve("outside.txt").toString()), "absolute path rejected");
            expectFailure(() -> library.read("ignored.json"), "non-TXT rejected");
            expectFailure(() -> library.read("folder.txt"), "directory rejected");
            check(content.messages().equals(List.of("欢迎！|msg", "warp spawn|cmd")), "failed reads preserve previous snapshot");
            try {
                content.messages().add("mutation");
                throw new AssertionError("snapshot must be immutable");
            } catch (UnsupportedOperationException expected) {
                passed++;
            }
            checkFormat(library);
            checkLinks(gameDir, library);
            checkInputLimits(library);
            System.out.println("PASS: " + passed + " TXT library checks");
        } finally {
            try (var files = Files.walk(gameDir)) {
                for (Path path : files.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    private static void checkLinks(Path gameDir, TextFileLibrary library) throws IOException {
        Path real = Files.createDirectory(gameDir.resolve("real"));
        Path file = Files.writeString(real.resolve("entry.txt"), "text");
        Path linkedDirectory = Files.createDirectory(gameDir.resolve("profile")).resolve("rss-automessage");
        Path linkedFile = library.directory().resolve("linked.txt");
        try {
            Files.createSymbolicLink(linkedDirectory, real);
            Files.createSymbolicLink(linkedFile, file);
        } catch (IOException | UnsupportedOperationException unavailable) {
            System.out.println("SKIP: symlink creation unavailable: " + unavailable.getMessage());
            return;
        }

        TextFileLibrary linkedLibrary = new TextFileLibrary(linkedDirectory.getParent());
        expectFailure(linkedLibrary::ensureDirectory, "linked TXT directory cannot be opened");
        expectFailure(linkedLibrary::listFiles, "linked TXT directory cannot be listed");
        expectFailure(() -> linkedLibrary.read("entry.txt"), "linked TXT directory cannot be read");
        expectFailure(() -> TextFileLibrary.readFile(linkedDirectory.resolve("entry.txt")), "legacy parent link rejected");
        check(!library.listFiles().contains("linked.txt"), "linked TXT not listed");
        expectFailure(() -> library.read("linked.txt"), "linked TXT not selected");
        expectFailure(() -> TextFileLibrary.readFile(linkedFile), "legacy file link rejected");
    }

    private static void checkFormat(TextFileLibrary library) throws IOException {
        check(MessageFormat.decode("/msg Alex a|b|CMD").equals(new MessageFormat("msg Alex a|b", true)),
                "command arguments retain internal pipes");
        check(MessageFormat.decode("text|cmd|msg").equals(new MessageFormat("text|cmd", false)),
                "only the last suffix determines the type");
        check(MessageFormat.decode("a|b").equals(new MessageFormat("a|b", false)), "untagged text stays intact");
        check(MessageFormat.decode("/example|msg").equals(new MessageFormat("/example", false)),
                "chat cannot become a command");
        check(!MessageFormat.valid(MessageFormat.decode(null).content()), "null entry cannot be sent");
        check(MessageFormat.valid("😀".repeat(128)), "paired surrogates accepted");
        check(!MessageFormat.valid("\uD800") && !MessageFormat.valid("\uDC00"), "isolated surrogates rejected");
        check(!MessageFormat.valid(null) && !MessageFormat.valid("") && !MessageFormat.valid("   "), "empty text rejected");

        List<String> messages = List.of("hi|there|msg", "msg Alex a|b|cmd", "literal|cmd|msg", "好😀|msg");
        Path file = library.directory().resolve("roundtrip.txt");
        Files.write(file, MessageFormat.exportLines(messages), StandardCharsets.UTF_8);
        check(library.read("roundtrip.txt").messages().equals(messages), "export adds no live samples or type changes");
        Files.write(file, MessageFormat.exportLines(List.of("/warp spawn|CMD", "plain")), StandardCharsets.UTF_8);
        check(library.read("roundtrip.txt").messages().equals(List.of("warp spawn|cmd", "plain|msg")),
                "export normalizes legacy commands and untagged messages");
        for (String unsafe : List.of("#hidden|msg", "//hidden|msg", "/example|msg", "//example|cmd",
                "leading |msg", "  spaces|msg", "a\n/other|msg", "a\r/other|msg", "x".repeat(257), "|cmd")) {
            expectFailure(() -> MessageFormat.exportLines(List.of("ok|msg", unsafe)), "unsafe export rejected");
        }
        expectFailure(() -> MessageFormat.exportLines(List.of()), "empty export rejected");
        expectFailure(() -> MessageFormat.exportLines(java.util.Collections.nCopies(10_001, "a|msg")),
                "export cannot exceed the import limit");
    }

    private static void checkInputLimits(TextFileLibrary library) throws IOException {
        Path file = library.directory().resolve("limits.txt");
        Files.writeString(file, "好".repeat(256) + "\n/" + "😀".repeat(128));
        check(library.read("limits.txt").messages().size() == 2, "length excludes the command slash and counts UTF-16 units");
        for (String invalid : List.of("a".repeat(257), "/" + "😀".repeat(128) + "a", "a\tb", "a\u007F", "§a", "a\0")) {
            Files.writeString(file, "before\n" + invalid + "\nafter");
            expectFailure(() -> library.read("limits.txt"), "invalid line rejects the entire file");
        }

        Files.writeString(file, "# ignored\n" + "ok\n".repeat(10_000));
        check(library.read("limits.txt").messages().size() == 10_000, "message limit excludes comments");
        Files.writeString(file, "ok\n".repeat(10_001));
        expectFailure(() -> TextFileLibrary.readFile(file), "legacy import enforces the message limit");

        int limit = 8 * 1024 * 1024;
        Files.writeString(file, "ok\n#" + "x".repeat(limit - 4));
        check(library.read("limits.txt").messages().equals(List.of("ok|msg")), "file exactly at byte limit accepted");
        Files.writeString(file, "x", java.nio.file.StandardOpenOption.APPEND);
        expectFailure(() -> TextFileLibrary.readFile(file), "oversized file rejected even for a comment");
    }

    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
        passed++;
    }

    private static void expectFailure(IoAction action, String name) {
        try {
            action.run();
            throw new AssertionError(name);
        } catch (IOException expected) {
            passed++;
        }
    }

    private interface IoAction {
        void run() throws IOException;
    }
}
