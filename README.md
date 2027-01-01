
# **中文版**

# RS's AutoMessage
## 26.4 与 26.4.1 使用提醒

两个版本使用同一个 AutoMessage 客户端 JAR。升级游戏时请替换旧的模组文件，避免重复加载。

首次使用时，消息列表为空，定时发送与自动回复默认关闭。已有的有效配置沿用原设置。请先检查 TXT，只有在确认每一行都可以发送后再开启定时发送。以 `/` 开头的 TXT 内容会作为游戏指令执行。

- 使用 UTF-8 编码，每个文件最多 8 MiB、10,000 条有效消息。每条正文最多 256 个 UTF-16 单元。读取失败会保留原列表。
- 手动填写时使用 `内容|msg` 或 `指令|cmd`，正文中的 `|` 会保留。未标注的斜杠指令不会作为普通聊天发出。
- 自动回复按玩家消息正文匹配。没有玩家身份的聊天不能触发回复指令。切服、关闭自动回复或修改回复设置会取消待发回复。
- 导出时，如果原内容无法按 TXT 格式无损回读，模组会保留上次导出的文件。

## ✨ 功能特性

- 🕐 **定时批量发送** - 按设定间隔一次性发送消息列表中的所有内容
- 💬 **智能自动回复** - 检测关键词自动回复，支持多关键词匹配
- 🎮 **指令支持** - 支持发送 Minecraft 指令（自动识别 `/` 前缀）
- ⏱️ **倒计时显示** - 屏幕左下角实时显示下次发送剩余时间
- ⚙️ **可视化配置** - 内置 Mod Menu + YACL 配置界面，无需编辑配置文件
- 🌍 **多语言支持** - 支持简体中文与英文


---

## 📋 前置需求

| 依赖项 | 版本要求 | 下载链接 |
|--------|---------|---------|
| **Fabric Loader** | ≥0.20.1 | [Download](https://fabricmc.net/use/installer/) |
| **Fabric API** | 两个版本均实测 0.170.1+26.4.1 | [Download](https://modrinth.com/mod/fabric-api/version/PBs6hru1) |
| **Mod Menu**| ≥22.0.0 | [Download](https://curseforge.com/minecraft/mc-mods/modmenu) |
| **YACL** | ≥3.9.12 | [Download](https://curseforge.com/minecraft/mc-mods/yacl) |

---

## 📥 安装说明

1. 确保已安装 [Fabric Loader](https://fabricmc.net/use/installer/) 0.20.1 或更高版本（Minecraft 26.4 或 26.4.1，Java 25）
2. 下载本模组和上表中适用于当前游戏版本的 Fabric API、Mod Menu、YACL
3. 将这四个 JAR 放入 `.minecraft/mods/` 文件夹
4. 启动游戏，在 **Mods** 菜单中确认加载成功

---

## 🚀 使用指南

### TXT 文本选择（Minecraft 26.4 和 26.4.1）

首次启动会在**当前游戏实例根目录**创建空文件夹 `rss-automessage/`（与 `mods/`、`config/` 同级；启用版本隔离时位于该版本的游戏目录）。

1. 将任意名称的 UTF-8 `.txt` 文件放入该文件夹，无需重命名为 `messages.txt`。
2. 打开模组配置 → **定时发送** → **选择 TXT 文本**，进入 YACL 选择页。
3. 在“可用文本”中点击 **使用 →**，文件会成为“当前使用”。支持打开目录、刷新列表及重新读取当前文件。

TXT 每行一条消息；`/` 开头表示指令，`#` 或 `//` 开头表示注释，空行忽略。例如：

```text
# 欢迎消息
欢迎来到服务器！
/warp spawn
```

切换成功会替换消息列表、停止旧发送队列并重置倒计时。空文件或读取失败不会覆盖已有消息。选择和已读取内容会保存；修改源文件后请点击“重新读取”，重启不会自动重新导入。返回时会重新构建配置界面，保存设置不会覆盖刚切换的消息。选择页读取期间返回会取消本次切换。

原有 `config/rss-automessage/messages.txt` 快速导入和命令仍可使用。

### 基础配置

安装并进入游戏后，按 `Esc` → **Mods** → 找到 **RS's AutoMessage** → **配置** 即可打开设置界面。

![配置界面主菜单](./docs/images/config_main.png)

### 1. 定时发送设置

#### 启用功能
- **启用定时发送** - 开启自动发送功能
- **进入服务器时发送** - 加入服务器立即执行一次发送
- **发送间隔** - 设置循环间隔（毫秒，1000ms = 1秒）

![定时发送设置](./docs/images/scheduled_settings.png)

#### 编辑消息列表
在 **定时发送列表** 中添加消息，支持两种格式：

| 格式 | 示例 | 说明 |
|------|------|------|
| `内容\|msg` | `大家好！\|msg` | 发送普通聊天消息 |
| `内容\|cmd` | `warp spawn\|cmd` | 执行指令（自动添加 `/`） |

**发送逻辑**：当间隔到达时，模组会**一次性顺序发送**列表中的所有内容，每条间隔 150ms 避免卡顿。

![消息列表示例](./docs/images/message_list.png)

### 2. 自动回复设置

#### 配置触发器
- **启用自动回复** - 开启自动回复功能
- **触发关键词列表** - 添加多个触发关键词（如：`你好`、`hello`、`在吗`）
- **回复消息内容** - 设置回复内容（支持指令，以 `/` 开头）
- **回复冷却** - 防止刷屏的最小间隔（毫秒）

![自动回复设置](./docs/images/autoreply_settings.png)

**工作原理**：当收到聊天消息包含**任一**关键词时（不区分大小写），自动发送回复消息。

### 3. 倒计时显示

启用 **显示倒计时** 后，屏幕左下角会显示下次发送的剩余时间：


&gt; **提示**：修改显示设置后需要重启游戏生效。

---

## 📝 配置格式详解

### 消息列表格式

**欢迎语|msg**

**warp lobby|cmd**

**gamemode creative|cmd**

**祝游戏愉快|msg**

**实际执行**：
1. 发送聊天："欢迎语"
2. 执行指令：`/warp lobby`
3. 执行指令：`/gamemode creative`
4. 发送聊天："祝游戏愉快"

### 自动回复示例
**触发关键词**：`["在吗", "有人吗", "help"]`  
**回复内容**：`"我在挂机，有事请留言~"`  

当收到 "在吗？"、"有人在吗？" 或 "help me" 时，都会触发回复。

---

## 🔧 常见问题

**Q: 发送消息时会卡顿？**  
A: 模组已优化为分帧发送，每 3 tick（150ms）发送一条消息，避免一次性发送造成的卡顿。

**Q: 指令执行失败？**  
A: 确保指令格式正确（不需要添加 `/` 前缀，模组会自动处理）。部分服务器可能需要特定权限。

**Q: 倒计时显示异常？**  
A: 请确保：
1. 已启用 "显示倒计时" 和 "启用定时发送"
2. 消息列表不为空
3. 已开启 "循环发送"（或等待首次触发）

**Q: 如何临时暂停发送？**  
A: 在配置界面关闭 "启用定时发送" 即可，不需要重启游戏。

---
<p align="center">
  Made with ❤️ by <b>Real_SShwer</b><br>
  <a href="https://github.com/ZHENXUWEI/rss-automessage">GitHub</a> •
  <a href="https://github.com/ZHENXUWEI/rss-automessage/issues">问题反馈</a> •
  <a href="https://github.com/ZHENXUWEI/rss-automessage/releases">下载 Releases</a>
</p>


---
<br>
# English

# RS's AutoMessage
## Using 26.4 and 26.4.1

Use the same client JAR for both versions. Replace the previous mod file when upgrading.

New profiles start with an empty list and both sending features disabled. Existing valid settings remain in effect. Review files before enabling scheduled delivery. TXT lines beginning with `/` run as game commands.

- UTF-8 TXT files can contain up to 10,000 messages and 8 MiB of data. Each message or command body is limited to 256 UTF-16 units. Failed imports preserve the active list.
- Use `text|msg` or `command|cmd` for manual entries. Internal pipes are preserved. Untagged slash commands are skipped.
- Replies match player message bodies. Unidentified chat cannot trigger reply commands. Changing servers or disabling replies cancels pending replies.
- An export that would change the messages on re-import leaves the previous file intact.

## ✨ Features

- 🕐 **Scheduled Batch Sending** - Send all messages in the list at once at set intervals
- 💬 **Smart Auto Reply** - Automatically reply when keywords are detected, supports multiple keyword matching
- 🎮 **Command Support** - Supports sending Minecraft commands (auto-detects `/` prefix)
- ⏱️ **Countdown Display** - Real-time countdown timer displayed in the bottom-left corner
- ⚙️ **Visual Configuration** - Built-in Mod Menu + YACL configuration interface, no need to edit config files
- 🌍 **Multi-language Support** - Supports Simplified Chinese and English

---

## 📋 Requirements

| Dependency | Version | Download |
|------------|---------|----------|
| **Fabric Loader** | ≥0.20.1 | [Download](https://fabricmc.net/use/installer/) |
| **Fabric API** | 0.170.1+26.4.1 tested on both versions | [Download](https://modrinth.com/mod/fabric-api/version/PBs6hru1) |
| **Mod Menu**| ≥22.0.0 | [Download](https://curseforge.com/minecraft/mc-mods/modmenu) |
| **YACL** | ≥3.9.12 | [Download](https://curseforge.com/minecraft/mc-mods/yacl) |

---

## 📥 Installation

1. Ensure [Fabric Loader](https://fabricmc.net/use/installer/) 0.20.1 or higher is installed (Minecraft 26.4 or 26.4.1 with Java 25)
2. Download the mod plus the matching builds of Fabric API, Mod Menu and YACL
3. Place all four JARs into your `.minecraft/mods/` folder
4. Launch the game and verify the mod is loaded in the **Mods** menu

---

## 🚀 Usage Guide

### TXT Text Selection (Minecraft 26.4 and 26.4.1)

On first launch the mod creates an **empty** `rss-automessage/` folder beside `mods/` and `config/` in the current game instance. For isolated launcher profiles, use that profile's game directory.

Place UTF-8 `.txt` files there, then open **Configure → Scheduled Messages → Choose TXT text**. In the YACL selector, click **Use →** beside an available file to make it active. Use **Open TXT directory**, **Refresh**, and **Reload** to manage the list. TXT filenames can be anything; each line is a message, `/` starts a command, and `#` or `//` starts a comment.

A successful switch replaces the message list, stops the old queue and resets the countdown. Empty or unreadable files leave the previous messages unchanged. The selected filename and imported messages persist across restarts; reload explicitly after editing a source file. Leaving the selector during a read cancels that switch. The legacy `config/rss-automessage/messages.txt` import remains available.

### Opening Settings

After installation, press `Esc` → **Mods** → find **RS's AutoMessage** → **Configure** to open the settings interface.

![Main Config Screen](./docs/images/config_main.png)

### 1. Scheduled Messages Settings

#### Enable Features
- **Enable Scheduled Messages** - Turns on automatic message sending
- **Send on Join** - Execute a send immediately upon joining a server
- **Send Interval** - Set the loop interval (milliseconds, 1000ms = 1 second)

![Scheduled Settings](./docs/images/scheduled_settings.png)

#### Edit Message List
Add messages in the **Scheduled Message List**. Two formats are supported:

| Format | Example | Description |
|--------|---------|-------------|
| `content\|msg` | `Hello everyone!\|msg` | Send a normal chat message |
| `content\|cmd` | `warp spawn\|cmd` | Execute a command (automatically adds `/`) |

**Sending Logic**: When the interval is reached, the mod will send **all items in the list sequentially**, with a 150ms delay between each to prevent lag.

![Message List Example](./docs/images/message_list.png)

### 2. Auto Reply Settings

#### Configure Triggers
- **Enable Auto Reply** - Turns on automatic reply functionality
- **Trigger Keywords List** - Add multiple trigger keywords (e.g., `hello`, `hi`, `help`)
- **Reply Message** - Set the reply content (supports commands starting with `/`)
- **Reply Cooldown** - Minimum interval between replies to prevent spam (milliseconds)

![Auto Reply Settings](./docs/images/autoreply_settings.png)

**How it Works**: When a chat message containing **any** of the keywords is received (case-insensitive), the reply message is automatically sent.

### 3. Countdown Display

Enable **Show Countdown** to display the remaining time until the next send in the bottom-left corner of the screen:

> **Note**: Display settings require a game restart to take effect.

---

## 📝 Configuration Format Details

### Message List Format

**Welcome!\|msg**

**warp lobby\|cmd**

**gamemode creative\|cmd**

**Have fun!\|msg**

**Actual Execution**:
1. Sends chat: "Welcome!"
2. Executes command: `/warp lobby`
3. Executes command: `/gamemode creative`
4. Sends chat: "Have fun!"

### Auto Reply Example
**Trigger Keywords**: `["hello", "hi", "help"]`  
**Reply Content**: `"I'm AFK, leave a message~"`  

When messages like "hello there", "hi!", or "help me" are received, the reply will be triggered.

---

## 🔧 FAQ

**Q: Does sending messages cause lag?**  
A: The mod has been optimized for frame-spaced sending, with a 3 tick (150ms) delay between each message to avoid lag spikes.

**Q: Commands are not executing?**  
A: Ensure the command format is correct (do not add the `/` prefix, the mod handles this automatically). Some servers may require specific permissions.

**Q: Countdown display is not working?**  
A: Please ensure:
1. "Show Countdown" and "Enable Scheduled Messages" are both enabled
2. The message list is not empty
3. "Enable Loop" is turned on (or wait for the first trigger)

**Q: How do I temporarily pause sending?**  
A: Turn off "Enable Scheduled Messages" in the configuration interface. No game restart is required.

---

<p align="center">
  Made with ❤️ by <b>Real_SShwer</b><br>
  <a href="https://github.com/ZHENXUWEI/rss-automessage">GitHub</a> •
  <a href="https://github.com/ZHENXUWEI/rss-automessage/issues">Issues</a> •
  <a href="https://github.com/ZHENXUWEI/rss-automessage/releases">Releases</a>
</p>

