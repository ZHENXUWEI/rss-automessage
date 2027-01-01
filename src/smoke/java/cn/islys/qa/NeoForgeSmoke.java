package cn.islys.qa;

import cn.islys.RSsAutoMessageClient;
import cn.islys.config.AutoMessengerConfig;
import cn.islys.util.MessageImporter;
import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.gui.YACLScreen;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.TimeUnit;

/** Disposable, run-only integration mod. Never included in the shipped mod JAR. */
@Mod(value = "rss_automessage_qa", dist = Dist.CLIENT)
public final class NeoForgeSmoke {
    private int phase;
    private int ticks;
    private int checks;
    private int closedTick;
    private long deadline = System.currentTimeMillis() + 180000;
    private Screen busyScreen;
    private boolean readPoolDrained;
    private boolean countdownRegistered;

    public NeoForgeSmoke(IEventBus modBus) {
        // This probe loads after the mod. An unknown HUD layer makes wrapLayer fail.
        modBus.addListener(RegisterHudLayersEvent.class, event ->
                event.wrapLayer(Identifier.fromNamespaceAndPath("rss-automessage", "countdown"), layer -> {
                    countdownRegistered = true;
                    return layer;
                }));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, this::tick);
    }

    private void tick(ClientTickEvent.Post event) {
        try {
            ticks++;
            if (System.currentTimeMillis() > deadline) throw new AssertionError("Smoke timeout in phase " + phase);
            if (phase == 0) {
                if (ticks < 20 || screen() == null || overlay() != null) return;
                String gameVersion = SharedConstants.getCurrentVersion().id();
                String neoVersion = ModList.get().getModContainerById("neoforge").orElseThrow()
                        .getModInfo().getVersion().toString();
                check(gameVersion.equals(System.getProperty("automessage.smoke.minecraft")), "Minecraft " + gameVersion);
                check(neoVersion.equals(System.getProperty("automessage.smoke.neo")), "NeoForge " + neoVersion);
                Path jar = ModList.get().getModFileById("rss_automessage").getFile().getFilePath();
                Path installed = FMLPaths.MODSDIR.get().resolve("automessage-under-test.jar");
                check(Files.isRegularFile(jar) && Files.isSameFile(jar, installed), "packaged mod loaded from " + jar);
                check(RSsAutoMessageClient.getInstance() != null, "client-only entry point initialized");
                check(countdownRegistered, "countdown registered with the NeoForge HUD");
                Path directory = MessageImporter.getTextLibrary().directory();
                check(Files.isDirectory(directory), "TXT directory created");
                check(MessageImporter.getTextLibrary().listFiles().isEmpty(), "TXT directory initially empty");
                AutoMessengerConfig config = AutoMessengerConfig.getInstance();
                check(!config.enableScheduledMessages && !config.sendOnJoin && !config.enableAutoReply,
                        "isolated QA profile has sending disabled");
                Files.writeString(directory.resolve("alpha.txt"), "# alpha fixture\nalpha message\n/warp alpha\n");
                Files.writeString(directory.resolve("beta.txt"), "beta message\n");
                Files.writeString(directory.resolve("empty.txt"), "# only comments\n");
                var container = ModList.get().getModContainerById("rss_automessage").orElseThrow();
                var factory = container.getCustomExtension(IConfigScreenFactory.class).orElseThrow();
                Screen settings = factory.createScreen(container, screen());
                check(settings instanceof YACLScreen, "native Mods config factory creates YACL screen");
                open(settings);
                pressByKey("config.auto-messenger.txt.choose");
                check(screen() instanceof YACLScreen && screen() != settings, "TXT chooser opens through settings button");
                press("alpha.txt");
                step(1);
            } else if (phase == 1) {
                if (!AutoMessengerConfig.getInstance().selectedTextFile.equals("alpha.txt")) return;
                check(AutoMessengerConfig.getInstance().scheduledMessageList.equals(List.of("alpha message|msg", "warp alpha|cmd")),
                        "TXT message and command imported");
                check(RSsAutoMessageClient.getInstance().getRemainingMs() == AutoMessengerConfig.getInstance().sendIntervalMs,
                        "successful selection resets countdown");
                press("beta.txt");
                step(2);
            } else if (phase == 2) {
                if (!AutoMessengerConfig.getInstance().selectedTextFile.equals("beta.txt")) return;
                check(AutoMessengerConfig.getInstance().scheduledMessageList.equals(List.of("beta message|msg")),
                        "second text replaces previous messages");
                Files.writeString(MessageImporter.getTextLibrary().directory().resolve("beta.txt"), "reloaded beta\n");
                press("beta.txt");
                step(3);
            } else if (phase == 3) {
                if (!AutoMessengerConfig.getInstance().scheduledMessageList.equals(List.of("reloaded beta|msg"))) return;
                check(true, "active file reloads changed content");
                press("empty.txt");
                busyScreen = screen();
                step(4);
            } else if (phase == 4) {
                if (screen() == busyScreen || !button("empty.txt").available()) return;
                check(AutoMessengerConfig.getInstance().selectedTextFile.equals("beta.txt"), "empty text keeps previous selection");
                check(AutoMessengerConfig.getInstance().scheduledMessageList.equals(List.of("reloaded beta|msg")),
                        "empty text keeps previous messages");
                press("alpha.txt");
                screen().onClose();
                closedTick = ticks;
                step(5);
            } else if (phase == 5) {
                if (!readPoolDrained) {
                    check(ForkJoinPool.commonPool().awaitQuiescence(5, TimeUnit.SECONDS),
                            "async read pool drained after closing selector");
                    readPoolDrained = true;
                    closedTick = ticks;
                    return;
                }
                if (ticks - closedTick < 10) return;
                check(AutoMessengerConfig.getInstance().selectedTextFile.equals("beta.txt"), "leaving during read cancels selection");
                check(AutoMessengerConfig.getInstance().scheduledMessageList.equals(List.of("reloaded beta|msg")),
                        "cancelled read does not change messages");
                check(screen() instanceof YACLScreen, "closing TXT chooser returns to YACL settings");
                YACLScreen settings = (YACLScreen) screen();
                @SuppressWarnings("unchecked")
                Option<Boolean> display = (Option<Boolean>) options(settings).stream()
                        .filter(option -> key(option).equals("config.auto-messenger.show_countdown")).findFirst().orElseThrow();
                display.requestSet(!display.pendingValue());
                settings.finishOrSave();
                check(AutoMessengerConfig.getInstance().scheduledMessageList.equals(List.of("reloaded beta|msg")),
                        "saving rebuilt settings preserves imported messages");
                AutoMessengerConfig.load();
                check(AutoMessengerConfig.getInstance().selectedTextFile.equals("beta.txt"), "selected filename persists on config reload");
                check(AutoMessengerConfig.getInstance().scheduledMessageList.equals(List.of("reloaded beta|msg")),
                        "message snapshot persists on config reload");
                String json = Files.readString(FMLPaths.CONFIGDIR.get().resolve("rss-automessage.json"));
                check(json.contains("beta.txt") && json.contains("reloaded beta|msg"), "selected text saved to expected config path");
                var config = AutoMessengerConfig.getInstance();
                check(!new AutoMessengerConfig().enableScheduledMessages
                        && new AutoMessengerConfig().scheduledMessageList.isEmpty(), "new profiles have no live sample commands");
                config.replaceMessages(List.of("msg Alex a|b|cmd", "literal|cmd|msg"), "");
                check(MessageImporter.exportToDefault(), "export to isolated legacy directory");
                Path legacy = MessageImporter.getConfigDir().resolve("messages.txt");
                check(cn.islys.util.TextFileLibrary.readFile(legacy).messages().equals(config.scheduledMessageList),
                        "export re-import preserves private command and literal pipe");
                config.replaceMessages(List.of("#comment|msg"), "");
                check(!MessageImporter.exportToDefault() && Files.readString(legacy).contains("/msg Alex a|b"),
                        "unsafe export keeps previous TXT");
                config.sendIntervalMs = -1;
                config.autoReplyCooldownMs = 0;
                config.scheduledMessageList.add(null);
                AutoMessengerConfig.save();
                AutoMessengerConfig.load();
                var loaded = AutoMessengerConfig.getInstance();
                check(loaded.sendIntervalMs == 1000 && loaded.autoReplyCooldownMs == 500
                        && loaded.scheduledMessageList.equals(List.of("#comment|msg")), "sanitize malformed settings");
                open(cn.islys.config.ModConfigScreen.create(screen()));
                pressByKey("config.auto-messenger.quick_import");
                pressByKey("config.auto-messenger.clear_list");
                busyScreen = screen();
                closedTick = ticks;
                step(6);
            } else if (phase == 6) {
                if (ticks - closedTick < 10 || !ForkJoinPool.commonPool().isQuiescent()) return;
                var config = AutoMessengerConfig.getInstance();
                check(screen() == busyScreen && config.scheduledMessageList.isEmpty() && config.selectedTextFile.isEmpty(),
                        "quick import cannot overwrite clear or reopen its old settings");
                pressByKey("config.auto-messenger.quick_import");
                step(7);
            } else if (phase == 7) {
                if (screen() == busyScreen) return;
                check(AutoMessengerConfig.getInstance().scheduledMessageList.equals(
                        List.of("msg Alex a|b|cmd", "literal|cmd|msg")), "quick import applies the current request");
                // Only send QA commands in a new, unpublished local world in this disposable profile.
                Minecraft game = Minecraft.getInstance();
                check(game.level == null && game.getConnection() == null, "no remote connection before world test");
                step(8);
                deadline = System.currentTimeMillis() + 180000;
                game.createWorldOpenFlows().createFreshLevel("AutoMessageQA",
                        new LevelSettings("AutoMessageQA", GameType.CREATIVE,
                                LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT),
                        new WorldOptions(264L, false, false), WorldPresets::createTestWorldDimensions, screen());
            } else if (phase == 8) {
                Minecraft game = Minecraft.getInstance();
                if (game.player == null || game.level == null || screen() != null || overlay() != null) return;
                var server = game.getSingleplayerServer();
                check(server != null && !server.isPublished() && game.getConnection().getConnection().isMemoryConnection(),
                        "disposable singleplayer world active");
                check(game.player.gameMode() == GameType.CREATIVE, "initial creative mode");
                var config = AutoMessengerConfig.getInstance();
                config.enableScheduledMessages = true;
                config.enableLoop = true;
                config.sendIntervalMs = 1000;
                config.replaceMessages(List.of("gamemode spectator|cmd"), "");
                step(9);
            } else if (phase == 9) {
                Minecraft game = Minecraft.getInstance();
                if (game.player == null || game.player.gameMode() != GameType.SPECTATOR) return;
                check(true, "scheduled command reached integrated server");
                var config = AutoMessengerConfig.getInstance();
                config.replaceMessages(List.of("gamemode creative|cmd", "gamemode survival|cmd"), "");
                step(10);
            } else if (phase == 10) {
                Minecraft game = Minecraft.getInstance();
                if (game.player == null || game.player.gameMode() != GameType.CREATIVE) return;
                check(true, "replacement batch sent its first command");
                AutoMessengerConfig.getInstance().replaceMessages(List.of(), "");
                closedTick = ticks;
                step(11);
            } else if (phase == 11) {
                if (ticks - closedTick < 20) return;
                Minecraft game = Minecraft.getInstance();
                check(game.player != null && game.player.gameMode() == GameType.CREATIVE,
                        "clear stopped the queued survival command");
                AutoMessengerConfig.getInstance().enableScheduledMessages = false;
                AutoMessengerConfig.save();
                Files.writeString(FMLPaths.GAMEDIR.get().resolve("neo-smoke-result.json"),
                        "{\"passed\":true,\"checks\":" + checks + "}");
                System.out.println("NEOFORGE_SMOKE_PASS checks=" + checks);
                phase = 12;
                Minecraft.getInstance().stop();
            }
        } catch (Throwable failure) {
            System.err.println("NEOFORGE_SMOKE_FAIL phase=" + phase + " " + failure);
            failure.printStackTrace();
            throw new RuntimeException("NeoForge smoke test failed", failure);
        }
    }

    private void step(int next) { phase = next; deadline = System.currentTimeMillis() + 15000; }
    private void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
        System.out.println("NEOFORGE_SMOKE_CHECK " + message);
    }
    private List<Option<?>> options(YACLScreen screen) {
        return screen.config.categories().stream().flatMap(category -> category.groups().stream())
                .flatMap(group -> group.options().stream()).<Option<?>>map(option -> option).toList();
    }
    private String key(Option<?> option) {
        return option.name().getContents() instanceof TranslatableContents text ? text.getKey() : "";
    }
    private ButtonOption button(String name) {
        return options((YACLScreen) screen()).stream().filter(option -> option instanceof ButtonOption)
                .map(option -> (ButtonOption) option).filter(option -> option.name().getString().equals(name))
                .findFirst().orElseThrow(() -> new AssertionError("No button: " + name));
    }
    private void press(String name) { YACLScreen current = (YACLScreen) screen(); ButtonOption button = button(name); button.action().accept(current, button); }
    private void pressByKey(String key) {
        YACLScreen current = (YACLScreen) screen();
        ButtonOption button = options(current).stream().filter(option -> option instanceof ButtonOption && key(option).equals(key))
                .map(option -> (ButtonOption) option).findFirst().orElseThrow();
        button.action().accept(current, button);
    }
    private Screen screen() {
        return Minecraft.getInstance().gui.screen();
    }
    private Overlay overlay() {
        return Minecraft.getInstance().gui.overlay();
    }
    private void open(Screen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }
}
