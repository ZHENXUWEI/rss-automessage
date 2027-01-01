package cn.islys;

import cn.islys.command.AutoMessageCommand;
import cn.islys.config.AutoMessengerConfig;
import cn.islys.util.MessageFormat;
import cn.islys.hud.CountdownHud;
import cn.islys.util.MessageImporter;
import cn.islys.config.ModConfigScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.minecraft.client.Minecraft;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Mod(value = RSsAutoMessage.MOD_ID, dist = Dist.CLIENT)
public class RSsAutoMessageClient {

    private static RSsAutoMessageClient instance;
    private final MessageScheduler scheduler = new MessageScheduler();
    private final AutoReplyHandler autoReply = new AutoReplyHandler();
    private final CountdownHud countdownHud = new CountdownHud();

    private long lastSendTime = 0;
    private int remainingMs = 0;

    public RSsAutoMessageClient(IEventBus modBus, ModContainer container) {
        instance = this;
        AutoMessengerConfig.load();

        container.registerExtensionPoint(IConfigScreenFactory.class,
                (IConfigScreenFactory) (modContainer, parent) -> ModConfigScreen.create(parent));
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingIn.class, event -> onServerJoined());
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event -> onServerLeft());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onChatReceived);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class,
                event -> onClientTick(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class,
                event -> AutoMessageCommand.register(event.getDispatcher()));
        modBus.addListener(countdownHud::register);

        try {
            MessageImporter.getTextLibrary().ensureDirectory();
        } catch (java.io.IOException e) {
            RSsAutoMessage.LOGGER.error("Could not create TXT directory", e);
        }
    }

    private void onChatReceived(ClientChatReceivedEvent event) {
        if (event instanceof ClientChatReceivedEvent.Player player) {
            var chat = player.getPlayerChatMessage();
            receiveChat(chat.filterMask().apply(chat.signedContent()), chat.sender());
        } else if (!(event instanceof ClientChatReceivedEvent.System)) {
            receiveChat(event.getMessage().getString(), null);
        }
    }

    private void receiveChat(String message, UUID sender) {
        Minecraft client = Minecraft.getInstance();
        AutoMessengerConfig config = AutoMessengerConfig.getInstance();
        if (!config.enableAutoReply || client.player == null) return;
        autoReply.receive(client.getConnection(), client.player.getUUID(), sender, message,
                config.autoReplyTriggers, config.autoReplyMessage, config.autoReplyCooldownMs,
                nowMs(), ThreadLocalRandom.current().nextInt(500, 1500));
    }

    private static long nowMs() {
        return System.nanoTime() / 1_000_000L;
    }

    private void onServerJoined() {
        autoReply.reset();
        scheduler.reset();
        resetCountdown();
        AutoMessengerConfig config = AutoMessengerConfig.getInstance();
        if (config.sendOnJoin && config.enableScheduledMessages) {
            scheduler.start(Minecraft.getInstance().getConnection(), config.scheduledMessageList, config.randomSend);
        }
    }

    private void onServerLeft() {
        MessageImporter.cancelImport();
        autoReply.reset();
        stopAllSending();
    }

    private void onClientTick(Minecraft client) {
        var connection = client.getConnection();
        if (client.player == null || connection == null || !connection.isAcceptingMessages()) {
            autoReply.reset();
            scheduler.reset();
            return;
        }
        AutoMessengerConfig config = AutoMessengerConfig.getInstance();
        long now = nowMs();
        send(client, autoReply.poll(connection, config.enableAutoReply ? config.autoReplyMessage : null, now));

        if (!config.enableScheduledMessages) {
            if (scheduler.active()) stopAllSending();
            return;
        }
        if (scheduler.active()) {
            send(client, scheduler.tick(connection));
            return;
        }
        if (!config.enableLoop) return;
        remainingMs = (int) Math.max(0L, config.sendIntervalMs - (now - lastSendTime));
        countdownHud.updateCountdown(remainingMs);
        if (remainingMs == 0) {
            scheduler.start(connection, config.scheduledMessageList, config.randomSend);
            resetCountdown();
        }
    }

    private static void send(Minecraft client, MessageFormat message) {
        if (message == null) return;
        var connection = client.getConnection();
        if (connection == null || client.player == null || connection != client.player.connection
                || !connection.isAcceptingMessages()) return;
        var abilities = client.computeChatAbilities();
        if (message.isCommand()) {
            if (abilities.canSendCommands()) connection.sendCommand(message.content());
        } else if (abilities.canSendMessages()) {
            connection.sendChat(message.content());
        }
    }

    public void cancelPendingReply() {
        autoReply.cancelPending();
    }

    public void stopAllSending() {
        scheduler.reset();
        remainingMs = 0;
        countdownHud.updateCountdown(0);
    }

    public void onMessageListChanged() {
        scheduler.reset();
        resetCountdown();
    }

    public void resetCountdown() {
        lastSendTime = nowMs();
        remainingMs = AutoMessengerConfig.getInstance().sendIntervalMs;
        countdownHud.updateCountdown(remainingMs);
    }

    public int getRemainingMs() { return remainingMs; }
    public static RSsAutoMessageClient getInstance() { return instance; }
}
