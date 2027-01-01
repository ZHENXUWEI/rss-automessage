package cn.islys;

import java.util.List;
import java.util.UUID;

public final class SendingTest {
    private static int checks;
    private static final UUID SELF = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();
    private static final Object A = new Object(), B = new Object();

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        checks++;
    }

    private static void trigger(AutoReplyHandler replies, long now, UUID sender) {
        replies.receive(A, SELF, sender, "HELLO", List.of("", "hello"), "/msg Alex hi", 500, now, 1000);
    }

    public static void main(String[] args) {
        AutoReplyHandler replies = new AutoReplyHandler();
        trigger(replies, 0, null);
        check(replies.poll(A, "/msg Alex hi", 2000) == null, "anonymous chat cannot trigger commands");
        trigger(replies, 0, new UUID(0, 0));
        check(replies.poll(A, "/msg Alex hi", 2000) == null, "system sender cannot trigger commands");
        replies.receive(A, SELF, OTHER, "hello", List.of("hello"), " /msg Alex hi", 500, 0, 500);
        check(replies.poll(A, " /msg Alex hi", 2000) == null, "never leak ambiguous reply as chat");
        trigger(replies, 0, SELF);
        check(replies.poll(A, "/msg Alex hi", 2000) == null, "ignore own messages");
        trigger(replies, 2000, OTHER);
        check(replies.poll(B, "/msg Alex hi", 3000) == null, "no cross-server reply");
        check(replies.poll(A, "/msg Alex hi", 4000) == null, "old reply cancelled");
        trigger(replies, 4000, OTHER);
        check(replies.poll(A, null, 4300) == null, "disable before deadline");
        check(replies.poll(A, "/msg Alex hi", 5000) == null, "re-enable cannot restore cancelled reply");
        trigger(replies, 5000, OTHER);
        check(replies.poll(A, "/other", 6000) == null, "editing cannot send another command");
        trigger(replies, 6000, OTHER);
        trigger(replies, 6600, OTHER);
        check(replies.poll(A, "/msg Alex hi", 6999) == null, "no early send");
        var reply = replies.poll(A, "/msg Alex hi", 7000);
        check(reply != null && reply.isCommand() && reply.content().equals("msg Alex hi"), "one delayed command");
        trigger(replies, 7499, OTHER);
        check(replies.poll(A, "/msg Alex hi", 9000) == null, "cooldown starts when sent");
        trigger(replies, 9000, OTHER);
        replies.reset();
        check(replies.poll(A, "/msg Alex hi", 11000) == null, "logout cancels pending reply");
        replies.receive(A, SELF, OTHER, "hello", List.of("hello"), "a".repeat(257), 500, 11000, 500);
        check(replies.poll(A, "a".repeat(257), 12000) == null, "invalid reply skipped");

        MessageScheduler queue = new MessageScheduler();
        List<String> batch = List.of("hello|msg", "msg Alex a|b|cmd");
        queue.start(A, batch, false);
        check(queue.tick(A) == null && queue.tick(A) == null, "three ticks between sends");
        check(queue.tick(A).content().equals("hello"), "first message");
        queue.reset();
        check(queue.tick(A) == null && queue.tick(A) == null && queue.tick(A) == null, "clear cancels old commands");
        queue.start(A, batch, false);
        queue.tick(A);
        queue.tick(A);
        check(queue.tick(B) == null && !queue.active(), "connection change drops batch");
        queue.start(A, List.of("msg Alex a|b|cmd"), false);
        queue.tick(A);
        queue.tick(A);
        var command = queue.tick(A);
        check(command.isCommand() && command.content().equals("msg Alex a|b") && !queue.active(), "command stays private");
        queue.start(A, List.of("a".repeat(257) + "|msg", "hello\n/warp|msg"), false);
        check(!queue.active(), "unsafe entries never queued");
        queue.start(A, java.util.Collections.nCopies(10_001, "hi|msg"), false);
        check(!queue.active(), "oversized config cannot enqueue a batch");
        queue.start(A, List.of("/msg Alex secret", " /msg Alex secret", "msg Alex secret|cmd "), false);
        check(!queue.active(), "ambiguous manual commands are never broadcast");
        System.out.println("SendingTest passed " + checks + " checks");
    }
}
