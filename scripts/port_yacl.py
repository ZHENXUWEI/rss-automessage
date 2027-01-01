"""Rebuildable Minecraft 26.4 and 26.4.1 port of the verified 26.3 YACL Reforged source."""
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED


NOTICE = """

## 2027-01-01 — RS's AutoMessage

This local 3.9.7+26.4-automessage.2 build adapts SvyatON's F-3.9.7+26.3
snapshot 58029c60749548115e8a1006b4f30eba195989a6 for Forge 67.0.8.
This port updates the build profile, resource metadata, GUI rendering,
tab groups, codec type bounds and narration callbacks for Minecraft 26.4 and 26.4.1.
The following files were changed under LGPL-3.0-or-later.

"""


def port_26_4(archive, output):
    """Apply only the listed changes. Include the complete build project in the ZIP."""
    with ZipFile(archive) as source:
        files = {info.filename.split("/", 1)[1]: source.read(info)
                 for info in source.infolist() if not info.is_dir()}
    changed = []

    def edit(name, *changes):
        text = files[name].decode("utf-8").replace("\r\n", "\n")
        for before, after in changes:
            if before not in text:
                raise ValueError(f"Expected {before!r} in {name}")
            text = text.replace(before, after)
        files[name] = text.encode("utf-8")
        if name not in changed:
            changed.append(name)

    files["versions/26.4-forge/gradle.properties"] = files.pop("versions/26.3-forge/gradle.properties")
    edit("versions/26.4-forge/gradle.properties", ("26.3", "26.4"), ("66.0.4", "67.0.8"),
         ("meta.mcDep=[26.4]", "meta.mcDep=[26.4],[26.4.1]"),
         ("[66,)", "[67,)"), ("artifact.minecraft=26.4", "artifact.minecraft=26.4-automessage.2"))
    edit("versions/current", ("26.3-forge", "26.4-forge"))
    edit("src/main/resources/pack.mcmeta", ('"pack_format": 14', '"min_format": 104, "max_format": 104'))
    edit("gradle.properties", ("modName=YACL Reforged", "modName=YACL Reforged (AutoMessage port)"))
    edit("src/main/templates/META-INF/mods.toml",
         ("https://github.com/SvyatON/YACL-Reforged/issues", "https://github.com/ZHENXUWEI/rss-automessage/issues"),
         ('sourcesURL = "https://github.com/SvyatON/YACL-Reforged"',
          'sourcesURL = "https://github.com/ZHENXUWEI/rss-automessage/tree/forge-26.4"'))
    edit("README.md", ("# YACL Reforged", """# YACL Reforged (AutoMessage port)

This modified project builds 3.9.7+26.4-automessage.2 for Minecraft 26.4 and 26.4.1.
Use Java 25 and run the following command at the root of the extracted project.

    java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :26.4-forge:buildAndCollect --configure-on-demand

See src/legal/MODIFICATIONS.md for the changes. The original documentation
below describes SvyatON's 26.3 release.

## YACL Reforged"""))

    edit("src/main/java/dev/isxander/yacl3/config/v3/KotlinExts.kt",
         ("fun <T> EntryAddable.register(", "fun <T : Any> EntryAddable.register("))

    # Rendering now receives mouse coordinates and partial ticks via the extractor.
    # Bridge the old controller API once at the common YACL widget base class.
    gui = "src/main/java/dev/isxander/yacl3/gui/"
    edit(gui + "AbstractWidget.java", ("    public boolean canReset()", """    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        extractRenderState(graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
    }

    public abstract void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a);

    public boolean canReset()"""))
    for name in files:
        if not name.startswith(gui) or not name.endswith(".java"):
            continue
        if b"Mth.clamp(" in files[name]:
            edit(name, ("Mth.clamp(", "Math.clamp("))
        if b"RenderPipelines.GUI_TEXTURED" in files[name]:
            edit(name, ("net.minecraft.client.renderer.RenderPipelines", "net.minecraft.client.gui.GuiPipeline"),
                 ("RenderPipelines.GUI_TEXTURED", "GuiPipeline.TEXTURED"))
        if b"NarrationPriority narrationPriority()" in files[name]:
            edit(name, ("NarrationPriority narrationPriority()",
                        "NarrationPriority narrationPriority(net.minecraft.client.gui.narration.NarrationTrigger trigger)"))
    edit(gui + "AbstractWidget.java", ("forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F)", "forUI(SoundEvents.UI_BUTTON_CLICK)"))
    for name in ["render/BaseRenderState", "render/YACLGuiElementRenderState"]:
        edit(gui + name + ".java", ("com.mojang.renderpearl.api.pipeline.RenderPipeline",
                                   "net.minecraft.client.gui.GuiPipeline"),
             ("RenderPipeline pipeline", "GuiPipeline pipeline"))
    edit(gui + "render/BaseRenderState.java", ("RenderPipelines.GUI", "GuiPipeline.DEFAULT"),
         ("import net.minecraft.client.gui.GuiPipeline;\nimport net.minecraft.client.renderer.texture.AbstractTexture;",
          "import net.minecraft.client.renderer.texture.TextureHandle;"),
         ("AbstractTexture texture", "TextureHandle texture"),
         ("texture.getTextureView(), texture.getSampler()", "texture.textureView(), texture.sampler()"))
    # ExternalTextureProvider delegates texture lifetime to its caller.
    edit(gui + "image/impl/DynamicTextureImage.java",
         ("import net.minecraft.client.renderer.texture.DynamicTexture;",
          "import net.minecraft.client.renderer.texture.TextureResources;\nimport net.minecraft.client.renderer.texture.ExternalTextureProvider;"),
         ("protected DynamicTexture texture;", "protected TextureResources texture;"),
         ("new DynamicTexture(location::toString, image)", "TextureResources.from2dImage(location::toString, image)"),
         ("textureManager.register(this.uniqueLocation, this.texture);",
          "textureManager.registerProvider(this.uniqueLocation, new ExternalTextureProvider(this.texture));"),
         ("        image.close();", "        if (image == null) return;\n        image.close();"),
         ("        texture = null;\n        textureManager.release(uniqueLocation);",
          "        textureManager.release(uniqueLocation);\n        texture.close();\n        texture = null;"))

    old_args = "GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)"
    for widget in ("LowProfileButtonWidget", "SearchFieldWidget", "YACLSelectionList", "tab/ScrollableNavigationBar"):
        path = gui + widget + ".java"
        edit(path, (old_args, "GuiGraphicsExtractor graphics)"))
        if widget == "LowProfileButtonWidget":
            edit(path, ("isHoveredOrFocused()", "isHighlighted()"))
        else:
            edit(path, ("super.extractWidgetRenderState(graphics, mouseX, mouseY, a)",
                        "super.extractWidgetRenderState(graphics)"))
    edit(gui + "OptionDescriptionWidget.java", ("isHoveredOrFocused()", "isHighlighted()"),
         (old_args + " {", """GuiGraphicsExtractor graphics) {
        float a = graphics.partialTicks();"""))
    edit(gui + "OptionListWidget.java",
         ("GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float a)",
          "GuiGraphicsExtractor graphics, boolean hovered)"),
         ("isMouseOver(mouseX, mouseY)", "isMouseOver(graphics.mouseX(), graphics.mouseY())"),
         ("super.extractContent(graphics, mouseX, mouseY, hovered, a)", "super.extractContent(graphics, hovered)"),
         (".extractRenderState(graphics, mouseX, mouseY, a)", ".extractRenderState(graphics)"))
    edit(gui + "controllers/ListEntryWidget.java",
         (".extractRenderState(graphics, mouseX, mouseY, a)", ".extractRenderState(graphics)"))
    edit(gui + "YACLScreen.java",
         ("extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick)",
          "extractBackground(GuiGraphicsExtractor guiGraphics)"),
         ("super.extractBackground(guiGraphics, mouseX, mouseY, partialTick)", "super.extractBackground(guiGraphics)"))
    edit(gui + "controllers/PopupControllerScreen.java",
         (old_args, "GuiGraphicsExtractor graphics)"),
         ("controllerPopup.extractBackground(graphics, mouseX, mouseY, a)",
          "controllerPopup.extractBackground(graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks())"),
         ("this.backgroundYaclScreen.extractRenderState(graphics, -1, -1, a); // mouseX/Y set to -1 to prevent hovering outlines",
          "graphics.extractWithoutMouse(() -> this.backgroundYaclScreen.extractRenderState(graphics));"),
         ("super.extractRenderState(graphics, mouseX, mouseY, a)", "super.extractRenderState(graphics)"),
         ("""extractBackground(
            GuiGraphicsExtractor guiGraphics,
            int mouseX,
            int mouseY,
            float partialTick
    )""", "extractBackground(GuiGraphicsExtractor guiGraphics)"),
         ("this.backgroundYaclScreen.extractBackground(guiGraphics, mouseX, mouseY, partialTick)",
          "this.backgroundYaclScreen.extractBackground(guiGraphics)"))

    # 26.4 moves titles from Tab to the button and groups buttons by alignment.
    edit("src/main/resources/META-INF/accesstransformer.cfg",
         ("public net.minecraft.client.gui.components.tabs.TabNavigationBar <init>(ILnet/minecraft/client/gui/components/tabs/TabManager;Ljava/lang/Iterable;)V",
          "public net.minecraft.client.gui.components.tabs.TabNavigationBar$TabGroup <init>()V"),
         ("public net.minecraft.client.gui.components.Tooltip <init>(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/Component;)V\n", ""))
    edit(gui + "tab/TabExt.java", ("public interface TabExt extends Tab {",
                                  "public interface TabExt extends Tab {\n    Component getTabTitle();\n"))
    edit(gui + "tab/ScrollableNavigationBar.java",
         ("""var tabsList = ImmutableList.<Tab>copyOf(tabs);
        var tabButtonsList = ImmutableList.copyOf(tabsList.stream()
                .<TabButton>map(tab -> new MenuTabButton(tabManager, tab, 0, 24))
                .toList());
        super(0, 0, width, 24, tabManager, tabButtonsList, tabsList);""",
          """var group = new TabGroup();
        for (Tab tab : tabs) {
            var label = tab instanceof TabExt ext ? ext.getTabTitle() : tab.getTabExtraNarration();
            group.add(new MenuTabButton(tabManager, tab, 0, 24, label), tab);
        }
        super(0, 0, width, 24, tabManager, java.util.Map.of(Align.LEFT_OR_TOP, group),
                net.minecraft.network.chat.Component.empty());"""),
         ("tabButton.setMessage(tabButton.tab().getTabTitle());",
          "if (tabButton.tab() instanceof TabExt tab) tabButton.setMessage(tab.getTabTitle());"))

    notice = "src/legal/MODIFICATIONS.md"
    files[notice] += (NOTICE + "".join(f"- `{name}`\n" for name in changed + [notice])).encode("utf-8")
    with ZipFile(output, "w") as target:
        for name, data in sorted(files.items()):
            info = ZipInfo("yacl-reforged-26.4/" + name)
            info.create_system = 3
            info.external_attr = (0o100755 if name == "gradlew" else 0o100644) << 16
            target.writestr(info, data, compress_type=ZIP_DEFLATED)
