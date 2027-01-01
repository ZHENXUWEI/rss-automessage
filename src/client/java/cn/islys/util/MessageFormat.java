package cn.islys.util;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** A scheduled entry after removing its optional type suffix and command slash. */
public record MessageFormat(String content, boolean isCommand) {
    public static final int MAX_MESSAGES = 10_000;
    private static final int MAX_LENGTH = 256;

    public static MessageFormat decode(String raw) {
        if (raw == null) return new MessageFormat("", false);
        int suffix = raw.length() - 4;
        boolean command = raw.regionMatches(true, suffix, "|cmd", 0, 4);
        boolean chat = raw.regionMatches(true, suffix, "|msg", 0, 4);
        // An untagged slash or a mistyped command suffix must never fall back to public chat.
        if (!command && !chat && (raw.stripLeading().startsWith("/")
                || raw.stripTrailing().toLowerCase(java.util.Locale.ROOT).endsWith("|cmd"))) {
            return new MessageFormat("", false);
        }
        String text = command || chat
                ? raw.substring(0, suffix) : raw;
        if (command && text.startsWith("/")) text = text.substring(1);
        return new MessageFormat(text, command);
    }

    /** Validate the actual packet text. Supplementary characters occupy two UTF-16 units. */
    public static boolean valid(String sendText) {
        if (sendText == null || sendText.length() > MAX_LENGTH || sendText.isBlank()) return false;
        return sendText.codePoints().noneMatch(c -> c < 32 || c == 127 || c == '§'
                || (c >= Character.MIN_SURROGATE && c <= Character.MAX_SURROGATE));
    }

    /** Prepare the entire export before the caller opens or replaces the destination. */
    public static List<String> exportLines(List<String> rawMessages) throws IOException {
        if (rawMessages == null || rawMessages.isEmpty() || rawMessages.size() > MAX_MESSAGES) {
            throw new IOException("Expected 1 to " + MAX_MESSAGES + " messages");
        }
        List<String> lines = new ArrayList<>(rawMessages.size() + 2);
        lines.add("# RS's AutoMessage");
        lines.add("# / = command, # or // = comment, all other lines = chat");
        int index = 0;
        for (String raw : rawMessages) {
            index++;
            MessageFormat message = decode(raw);
            String text = message.content();
            // TXT trims whitespace, treats // as a comment and / as a command.
            if (!valid(text) || !text.equals(text.trim()) || text.startsWith("/")
                    || (!message.isCommand() && text.startsWith("#"))) {
                throw new IOException("Message " + index + " cannot be exported to TXT without changes");
            }
            lines.add(message.isCommand() ? "/" + text : text);
        }
        return lines;
    }
}
