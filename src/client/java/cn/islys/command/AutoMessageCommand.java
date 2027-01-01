package cn.islys.command;

import cn.islys.config.AutoMessengerConfig;
import cn.islys.util.MessageImporter;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands; // 1. 导入新的类
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public class AutoMessageCommand {

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            registerCommands(dispatcher);
        });
    }

    private static void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(ClientCommands.literal("automessage") // 2. 使用 ClientCommands.literal
                .then(ClientCommands.literal("import")
                        .executes(context -> {
                            FabricClientCommandSource source = context.getSource();
                            source.sendFeedback(
                                    Component.literal("正在导入消息列表...").withStyle(ChatFormatting.YELLOW)
                            );

                            MessageImporter.importDefaultAsync(null, result ->
                                    source.sendFeedback(Component.literal(result.message())
                                            .withStyle(result.success() ? ChatFormatting.GREEN : ChatFormatting.RED)));

                            return 1;
                        })
                )
                .then(ClientCommands.literal("export")
                        .executes(context -> {
                            FabricClientCommandSource source = context.getSource();
                            boolean success = MessageImporter.exportToDefault();
                            if (success) {
                                source.sendFeedback(
                                        Component.literal("✓ 已导出到 config/rss-automessage/messages.txt")
                                                .withStyle(ChatFormatting.GREEN)
                                );
                            } else {
                                source.sendFeedback(
                                        Component.literal("✗ 导出失败")
                                                .withStyle(ChatFormatting.RED)
                                );
                            }
                            return 1;
                        })
                )
                .then(ClientCommands.literal("example")
                        .executes(context -> {
                            FabricClientCommandSource source = context.getSource();
                            boolean success = MessageImporter.createExampleFile();
                            source.sendFeedback(Component.literal(success
                                    ? "✓ 已创建示例文件 config/rss-automessage/messages-example.txt"
                                    : "✗ 无法创建示例文件").withStyle(success ? ChatFormatting.GREEN : ChatFormatting.RED));
                            return 1;
                        })
                )
                .then(ClientCommands.literal("clear")
                        .executes(context -> {
                            FabricClientCommandSource source = context.getSource();
                            AutoMessengerConfig config = AutoMessengerConfig.getInstance();
                            int count = config.scheduledMessageList.size();
                            config.replaceMessages(java.util.List.of(), "");
                            AutoMessengerConfig.save();
                            source.sendFeedback(
                                    Component.literal("✓ 已清空 " + count + " 条消息")
                                            .withStyle(ChatFormatting.GREEN)
                            );
                            return 1;
                        })
                )
        );
    }
}