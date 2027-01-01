package cn.islys;

import cn.islys.command.AutoMessageCommand;
import cn.islys.config.AutoMessengerConfig;
import cn.islys.util.MessageFormat;
import cn.islys.hud.CountdownHud;
import cn.islys.util.MessageImporter;
import cn.islys.config.ModConfigScreen;
import net.minecraftforge.eventbus.api.listener.Priority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory;
import net.minecraft.client.Minecraft;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Mod(RSsAutoMessage.MOD_ID)
public class RSsAutoMessageClient {

    private static RSsAutoMessageClient instance;
    private final MessageScheduler scheduler = new MessageScheduler();
    private final AutoReplyHandler autoReply = new AutoReplyHandler();
    private final CountdownHud countdownHud = new CountdownHud();

    private long lastSendTime = 0;
    private int remainingMs = 0;

    public RSsAutoMessageClient(FMLJavaModLoadingContext context) {
        instance = this;
        AutoMessengerConfig.load();

        context.registerExtensionPoint(ConfigScreenFactory.class,
                () -> new ConfigScreenFactory(ModConfigScreen::create));
        ClientPlayerNetworkEvent.LoggingIn.BUS.addListener(event -> onServerJoined());
        ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(event -> onServerLeft());
        ClientChatReceivedEvent.BUS.addListener(Priority.LOWEST, this::onChatReceived);
        ClientTickEvent.Post.BUS.addListener(event -> onClientTick(Minecraft.getInstance()));
        RegisterClientCommandsEvent.BUS.addListener(event -> AutoMessageCommand.register(event.getDispatcher()));
        AddGuiOverlayLayersEvent.BUS.addListener(countdownHud::register);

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
        } else {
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
