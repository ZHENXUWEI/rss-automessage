package cn.islys;

import cn.islys.util.MessageFormat;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Accessed only by client events. A delayed reply belongs to the original connection and text. */
public final class AutoReplyHandler {
    private record Pending(Object connection, String text, long due, MessageFormat message) {}
    private Pending pending;
    private long lastSent;
    private boolean sent;

    void receive(Object connection, UUID self, UUID sender, String text, List<String> triggers,
                 String reply, int cooldown, long now, int delay) {
        if (connection == null || self.equals(sender) || pending != null || text == null || text.isBlank()
                || reply == null || (sent && now - lastSent < cooldown)) return;
        boolean command = reply.startsWith("/");
        if (command && (sender == null || sender.equals(new UUID(0, 0)))) return;
        if (!command && reply.stripLeading().startsWith("/")) return;
        String content = command ? reply.substring(1) : reply;
        if (!MessageFormat.valid(content)) return;
        String lower = text.toLowerCase(Locale.ROOT);
        for (String trigger : triggers) {
            if (trigger != null && !trigger.isBlank() && lower.contains(trigger.toLowerCase(Locale.ROOT))) {
                pending = new Pending(connection, reply, now + delay, new MessageFormat(content, command));
                return;
            }
        }
    }

    MessageFormat poll(Object connection, String enabledReply, long now) {
        if (pending == null) return null;
        if (pending.connection() != connection || !pending.text().equals(enabledReply)) {
            pending = null;
            return null;
        }
        if (now < pending.due()) return null;
        MessageFormat result = pending.message();
        pending = null;
        lastSent = now;
        sent = true;
        return result;
    }

    public void cancelPending() {
        pending = null;
    }

    void reset() {
        pending = null;
        sent = false;
    }
}
