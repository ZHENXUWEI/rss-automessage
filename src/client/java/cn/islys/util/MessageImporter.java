package cn.islys.util;

import cn.islys.config.AutoMessengerConfig;
import dev.isxander.yacl3.gui.YACLScreen;
import net.minecraft.client.gui.screens.Screen;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class MessageImporter {

    private static final Path CONFIG_DIR = FabricLoader.getInstance().getConfigDir()
            .resolve("rss-automessage");
    private static final Path DEFAULT_FILE = CONFIG_DIR.resolve("messages.txt");
    private static final TextFileLibrary TEXT_LIBRARY = new TextFileLibrary(FabricLoader.getInstance().getGameDir());

    public static TextFileLibrary getTextLibrary() {
        return TEXT_LIBRARY;
    }

    /** Apply a fully read snapshot on the Minecraft client thread. */
    public static void applyTextFile(String filename, TextFileLibrary.Content content) {
        AutoMessengerConfig.getInstance().replaceMessages(content.messages(), filename);
        AutoMessengerConfig.save();
    }

    // Only the client thread owns this request and the configuration. Workers only read bytes.
    private static long generation;

    public static void cancelImport() {
        generation++;
    }

    public static void importDefaultAsync(Screen owner, Consumer<ImportResult> callback) {
        Minecraft client = Minecraft.getInstance();
        var connection = client.getConnection();
        long request = ++generation;
        CompletableFuture.runAsync(() -> {
            try {
                var content = TextFileLibrary.readFile(DEFAULT_FILE);
                client.execute(() -> {
                    if (!current(request, owner, client, connection)) return;
                    applyTextFile("", content);
                    int count = content.messages().size();
                    callback.accept(new ImportResult(true, "导入 " + count + " 条，其中指令 "
                            + content.commandCount() + " 条，跳过 " + content.commentCount() + " 行注释"));
                });
            } catch (IOException | RuntimeException error) {
                client.execute(() -> {
                    if (current(request, owner, client, connection)) {
                        callback.accept(new ImportResult(false, "读取失败 " + error.getMessage()));
                    }
                });
            }
        });
    }

    private static boolean current(long request, Screen owner, Minecraft client, Object connection) {
        return request == generation && connection == client.getConnection()
                && (owner == null || client.gui.screen() == owner)
                && (!(owner instanceof YACLScreen settings) || !settings.pendingChanges());
    }

    public record ImportResult(boolean success, String message) {}

    public static void ensureConfigDirectory() throws IOException {
        Files.createDirectories(CONFIG_DIR);
        TextFileLibrary.requireDirectory(CONFIG_DIR);
    }

    private static boolean writeLines(Path file, List<String> lines) throws IOException {
        ensureConfigDirectory();
        Path temp = Files.createTempFile(CONFIG_DIR, "messages-", ".tmp");
        try {
            Files.write(temp, lines, StandardCharsets.UTF_8);
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public static boolean exportToDefault() {
        try {
            return writeLines(DEFAULT_FILE, MessageFormat.exportLines(AutoMessengerConfig.getInstance().scheduledMessageList));
        } catch (IOException | SecurityException error) {
            return false;
        }
    }

    public static boolean createExampleFile() {
        try {
            Path file = CONFIG_DIR.resolve("messages-example.txt");
            List<String> example = new ArrayList<>();
            example.add("# ========== RS's AutoMessage 示例文件 ==========");
            example.add("# 每行一条消息，支持以下格式：");
            example.add("#");
            example.add("# 1. 注释行（以 # 或 // 开头）");
            example.add("// 这也是注释");
            example.add("#");
            example.add("# 2. 指令行（以 / 开头，自动识别为指令）");
            example.add("/warp spawn");
            example.add("/gamemode survival");
            example.add("/sethome home");
            example.add("#");
            example.add("# 3. 普通消息（无特殊前缀）");
            example.add("欢迎来到服务器！");
            example.add("请遵守游戏规则，文明游戏");
            example.add("有问题请联系管理员");
            example.add("");
            example.add("# 实际导入时会自动转换格式：");
            example.add("# /warp spawn     →  warp spawn|cmd");
            example.add("# 欢迎！          →  欢迎！|msg");

            return writeLines(file, example);
        } catch (IOException | SecurityException error) {
            return false;
        }
    }

    public static Path getConfigDir() {
        return CONFIG_DIR;
    }
}
