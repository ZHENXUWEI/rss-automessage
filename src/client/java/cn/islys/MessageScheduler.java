package cn.islys;

import cn.islys.util.MessageFormat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One client-thread batch. Tick advances the cursor before handing a message to networking. */
public final class MessageScheduler {
    private final List<MessageFormat> pending = new ArrayList<>();
    private Object connection;
    private int index;
    private int ticks;

    void start(Object connection, List<String> messages, boolean random) {
        reset();
        if (connection == null || messages.size() > MessageFormat.MAX_MESSAGES) return;
        for (String raw : messages) {
            MessageFormat entry = MessageFormat.decode(raw);
            if (MessageFormat.valid(entry.content())) pending.add(entry);
        }
        if (random) Collections.shuffle(pending);
        if (active()) this.connection = connection;
    }

    boolean active() {
        return !pending.isEmpty();
    }

    MessageFormat tick(Object currentConnection) {
        if (currentConnection != connection) reset();
        if (!active() || ++ticks < 3) return null;
        ticks = 0;
        MessageFormat message = pending.get(index++);
        if (index == pending.size()) reset();
        return message;
    }

    public void reset() {
        pending.clear();
        connection = null;
        index = ticks = 0;
    }
}
