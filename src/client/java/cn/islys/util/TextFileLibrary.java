package cn.islys.util;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** A single, game-local folder of message files. Reading never changes live configuration. */
public final class TextFileLibrary {
    // Includes comments and separators. Enough for 10,000 maximum-length UTF-8 entries.
    private static final int MAX_BYTES = 8 * 1024 * 1024;
    private final Path directory;

    public TextFileLibrary(Path gameDirectory) {
        directory = gameDirectory.resolve("rss-automessage").toAbsolutePath().normalize();
    }

    public Path directory() {
        return directory;
    }

    public void ensureDirectory() throws IOException {
        Files.createDirectories(directory);
        requireDirectory(directory);
    }

    static void requireDirectory(Path path) throws IOException {
        if (path == null) throw new IOException("Missing TXT directory");
        BasicFileAttributes attributes = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        // On Windows a junction reports both isDirectory() and isOther().
        if (!attributes.isDirectory() || attributes.isOther()) {
            throw new IOException("Expected a directory without links: " + path);
        }
    }

    public List<String> listFiles() throws IOException {
        ensureDirectory();
        try (var paths = Files.list(directory)) {
            return paths.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                    .map(path -> path.getFileName().toString())
                    .filter(TextFileLibrary::isTxt)
                    .sorted(String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder()))
                    .toList();
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
    }

    public Content read(String filename) throws IOException {
        if (filename == null) throw new IOException("Missing TXT filename");
        try {
            Path path = directory.resolve(filename).normalize();
            if (filename.isBlank() || !isTxt(filename) || Path.of(filename).isAbsolute()
                    || !directory.equals(path.getParent()) || !path.getFileName().toString().equals(filename)) {
                throw new IOException("Not an available TXT file: " + filename);
            }
            return readFile(path);
        } catch (InvalidPathException e) {
            throw new IOException("Invalid TXT filename", e);
        }
    }

    /** Also used by the legacy explicit-path importer. */
    public static Content readFile(Path file) throws IOException {
        requireDirectory(file.toAbsolutePath().getParent());
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Expected a regular TXT file without links: " + file.getFileName());
        }
        byte[] data;
        // Bound the actual read, including files which grow after opening.
        try (InputStream input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            data = input.readNBytes(MAX_BYTES + 1);
        }
        if (data.length > MAX_BYTES) throw new IOException("TXT file exceeds 8 MiB");

        List<String> messages = new ArrayList<>();
        int commands = 0;
        int comments = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new ByteArrayInputStream(data), StandardCharsets.UTF_8.newDecoder()))) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (lineNumber == 1 && line.startsWith("\uFEFF")) line = line.substring(1);
                String trimmed = trimSpaces(line);
                if (trimmed.startsWith("#") || trimmed.startsWith("//")) {
                    comments++;
                    continue;
                }
                String parsed = parseLine(trimmed);
                if (parsed == null) continue;
                if (messages.size() >= MessageFormat.MAX_MESSAGES) {
                    throw new IOException("TXT file exceeds " + MessageFormat.MAX_MESSAGES + " messages");
                }
                MessageFormat entry = MessageFormat.decode(parsed);
                if (parsed.startsWith("/") || !MessageFormat.valid(entry.content())) {
                    throw new IOException("Invalid or oversized message at line " + lineNumber);
                }
                messages.add(parsed);
                if (entry.isCommand()) commands++;
            }
        }
        if (messages.isEmpty()) throw new IOException("No valid messages in " + file.getFileName());
        return new Content(messages, commands, comments);
    }

    public static String parseLine(String line) {
        String trimmed = trimSpaces(line);
        if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) return null;
        if (trimmed.startsWith("/")) {
            String command = trimSpaces(trimmed.substring(1));
            return command.isEmpty() ? null : command + "|cmd";
        }
        return trimmed + "|msg";
    }

    // String.trim() would silently discard illegal control characters before validation.
    private static String trimSpaces(String line) {
        int start = 0, end = line.length();
        while (start < end && (line.charAt(start) == ' ' || line.charAt(start) == '\t')) start++;
        while (start < end && (line.charAt(end - 1) == ' ' || line.charAt(end - 1) == '\t')) end--;
        return line.substring(start, end);
    }

    private static boolean isTxt(String filename) {
        return filename.toLowerCase(Locale.ROOT).endsWith(".txt");
    }

    public record Content(List<String> messages, int commandCount, int commentCount) {
        public Content {
            messages = List.copyOf(messages);
        }
    }
}
