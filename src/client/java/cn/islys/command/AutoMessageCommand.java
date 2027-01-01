package cn.islys.command;

import cn.islys.config.AutoMessengerConfig;
import cn.islys.util.MessageImporter;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public class AutoMessageCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("automessage") // 2. 使用 Commands.literal
                .then(Commands.literal("import")
                        .executes(context -> {
                            CommandSourceStack source = context.getSource();
                            sendFeedback(source,
                                    Component.literal("正在导入消息列表...").withStyle(ChatFormatting.YELLOW)
                            );

                            MessageImporter.importDefaultAsync(null, result ->
                                    sendFeedback(source, Component.literal(result.message())
                                            .withStyle(result.success() ? ChatFormatting.GREEN : ChatFormatting.RED)));

                            return 1;
                        })
                )
                .then(Commands.literal("export")
                        .executes(context -> {
                            CommandSourceStack source = context.getSource();
                            boolean success = MessageImporter.exportToDefault();
                            if (success) {
                                sendFeedback(source,
                                        Component.literal("✓ 已导出到 config/rss-automessage/messages.txt")
                                                .withStyle(ChatFormatting.GREEN)
                                );
                            } else {
                                sendFeedback(source,
                                        Component.literal("✗ 导出失败")
                                                .withStyle(ChatFormatting.RED)
                                );
                            }
                            return 1;
                        })
                )
                .then(Commands.literal("example")
                        .executes(context -> {
                            CommandSourceStack source = context.getSource();
                            boolean success = MessageImporter.createExampleFile();
                            sendFeedback(source, Component.literal(success
                                    ? "✓ 已创建示例文件 config/rss-automessage/messages-example.txt"
                                    : "✗ 无法创建示例文件").withStyle(success ? ChatFormatting.GREEN : ChatFormatting.RED));
                            return 1;
                        })
                )
                .then(Commands.literal("clear")
                        .executes(context -> {
                            CommandSourceStack source = context.getSource();
                            AutoMessengerConfig config = AutoMessengerConfig.getInstance();
                            int count = config.scheduledMessageList.size();
                            config.replaceMessages(java.util.List.of(), "");
                            AutoMessengerConfig.save();
                            sendFeedback(source,
                                    Component.literal("✓ 已清空 " + count + " 条消息")
                                            .withStyle(ChatFormatting.GREEN)
                            );
                            return 1;
                        })
                )
        );
    }
    private static void sendFeedback(CommandSourceStack source, Component message) {
        source.sendSuccess(() -> message, false);
    }

}
