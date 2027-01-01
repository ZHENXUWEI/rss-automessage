package cn.islys.config;

import cn.islys.RSsAutoMessageClient;
import cn.islys.util.MessageFormat;
import cn.islys.util.MessageImporter;
import dev.isxander.yacl3.config.v2.api.ConfigClassHandler;
import dev.isxander.yacl3.config.v2.api.SerialEntry;
import dev.isxander.yacl3.config.v2.api.serializer.GsonConfigSerializerBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class AutoMessengerConfig {
    public static final ConfigClassHandler<AutoMessengerConfig> HANDLER =
            ConfigClassHandler.createBuilder(AutoMessengerConfig.class)
                    .id(Identifier.fromNamespaceAndPath("rss-automessage", "config"))
                    .serializer(config -> GsonConfigSerializerBuilder.create(config)
                            .setPath(FabricLoader.getInstance().getConfigDir().resolve("rss-automessage.json"))
                            .build())
                    .build();

    @SerialEntry
    public boolean enableScheduledMessages = false;

    @SerialEntry
    public boolean sendOnJoin = true;

    @SerialEntry
    public List<String> scheduledMessageList = new ArrayList<>();

    @SerialEntry
    public int currentMessageIndex = 0;

    @SerialEntry
    public boolean enableLoop = true;

    @SerialEntry
    public int sendIntervalMs = 300000; // 默认5分钟 = 300000ms

    @SerialEntry
    public boolean enableAutoReply = false;

    @SerialEntry
    public List<String> autoReplyTriggers = new ArrayList<>(Arrays.asList(
            "你好",
            "hello",
            "在吗",
            "有人吗"
    ));

    @SerialEntry
    public String autoReplyMessage = "我在挂机，稍后回复~";

    @SerialEntry
    public int autoReplyCooldownMs = 3000;

    @SerialEntry
    public boolean showCountdown = true;

    // ===== 新增字段 =====
    @SerialEntry
    public boolean showAllMessages = false;  // 是否显示全部消息（警告：大量数据可能卡顿）

    @SerialEntry
    public boolean randomSend = false;  // 随机发送顺序

    @SerialEntry
    public String selectedTextFile = "";

    public static AutoMessengerConfig getInstance() {
        return HANDLER.instance();
    }

    public static void load() {
        boolean loaded = HANDLER.load();
        AutoMessengerConfig config = getInstance();
        if (!loaded) {
            config.enableScheduledMessages = false;
            config.enableAutoReply = false;
        }
        if (config.scheduledMessageList == null) config.scheduledMessageList = new ArrayList<>();
        if (config.autoReplyTriggers == null) config.autoReplyTriggers = new ArrayList<>();
        config.scheduledMessageList.removeIf(java.util.Objects::isNull);
        config.autoReplyTriggers.removeIf(java.util.Objects::isNull);
        if (config.selectedTextFile == null) config.selectedTextFile = "";
        if (config.autoReplyMessage == null) config.autoReplyMessage = "";
        config.showAllMessages = false;
        config.sendIntervalMs = Math.clamp(config.sendIntervalMs, 1000, 3600000);
        config.autoReplyCooldownMs = Math.clamp(config.autoReplyCooldownMs, 500, 60000);
        if (config.scheduledMessageList.size() > MessageFormat.MAX_MESSAGES) {
            config.enableScheduledMessages = false;
        }
    }

    public void replaceMessages(List<String> messages, String filename) {
        MessageImporter.cancelImport();
        scheduledMessageList = new ArrayList<>(messages);
        selectedTextFile = filename;
        currentMessageIndex = 0;
        RSsAutoMessageClient client = RSsAutoMessageClient.getInstance();
        if (client != null) client.onMessageListChanged();
    }

    public static void save() {
        HANDLER.save();
    }
}
