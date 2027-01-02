# CoreProtect Neo

English documentation: [README-en.md](README-en.md)

> [!IMPORTANT]
> **AI制作声明：本mod使用AI参与代码编写、文档编写。** AI 生成或修改的内容由项目维护者测试、审阅并承担最终维护责任。

## !!!WARN:该 mod 由 AI 制作!!!

> CoreProtect 24.1 的 NeoForge 1.21.1 移植版：方块保护、操作记录、查询与回滚。
>
> 配置项、语言文件（14 种语言，含简繁中文）、数据库表结构、指令与提示文本均与原版插件对齐。

---

## 一、这是什么

原版 CoreProtect 是 Paper/Spigot 插件，本项目把它移植到 NeoForge 平台：

- 保留原版内核：数据库层、写入队列、语言短语、配置键名、SQL 语句与列顺序均沿用原版
- 替换平台层：Bukkit 事件改为 NeoForge 事件，Bukkit 的世界/物品/方块 API 改为 Minecraft/NeoForge API
- 提示与原版一致：所有指令反馈都取自原版的 Phrase 词条与 lang 语言文件

modid：`coreprotect`　版本：`24.1-neoforge`　包名：`net.coreprotect`

---

## 二、环境要求

| 项目 | 要求 |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.228 及以上 |
| Java | 21 |
| 服务端 | 必需（所有记录与指令都在服务端执行） |
| 客户端 | 可选（无客户端专属功能） |
| 数据库 | 内置 SQLite（默认），可选 MySQL |

---

## 三、安装与数据目录

1. 把 `coreprotect-24.1-neoforge.jar` 放进服务端 mods 目录；
2. 启动一次服务器，会自动创建数据目录 `coreprotect/`，位置在服务器根目录下，内容如下：

| 文件 / 目录 | 说明 |
|---|---|
| `config.yml` | 配置（键名与原版一致） |
| `database.db` | SQLite 数据库（使用 MySQL 时不生成） |
| `blacklist.txt` | 可选：忽略名单 |
| `lang/` | 可选：自定义词条与翻译 |

3. 修改 `config.yml` 后执行 `/co reload` 或重启即可生效。

---

## 四、记录范围

| 类型 | 状态 |
|---|---|
| 方块放置与破坏 | 已实现 |
| 容器事务（逐物品增删，支持箱子、木桶、潜影盒、熔炉、漏斗等） | 已实现 |
| 物品掉落与拾取 | 已实现 |
| 实体击杀（玩家击杀、生物击杀、自然死亡归因） | 已实现 |
| 玩家登录与退出会话 | 已实现 |
| 聊天消息 | 已实现 |
| 自然变化（树叶腐烂、作物生长、火焰、活塞、流体） | 部分移植：爆炸、耕地踩踏已实现，其余待移植 |
| 爆炸（TNT、苦力怕、水晶、床……） | 已实现（用户标记 `#tnt` / `#creeper` / `#explosion` 等，走 `explosions` 开关） |
| 耕地踩踏（含上方作物） | 已实现 |
| 头颅（玩家头颅的 owner） | 已实现：放置/破坏时写 `skull` 表，并把行 id 记进 `block.data` |
| 告示牌文本 | 待移植：`SignStatement` 已移植，但 NeoForge 没有 SignChangeEvent，还需要 mixin 或轮询监听 |
| 漏斗与发射器自动传输 | 待移植 |
| 玩家指令记录 | 已实现（NeoForge `CommandEvent`，不需要 mixin） |

所有记录都受 `config.yml` 中的开关控制（`block-place`、`block-break`、`item-transactions`、`entity-kills`、`player-sessions`、`player-messages` 等），与原版同名同义。

---

## 五、与原版的差异

以下功能暂未移植，但不影响核心的记录、查询与回滚：

- WorldEdit 与 FAWE 的改动记录（NeoForge 端无对应插件体系）
- bStats 遥测（移植版不发送任何遥测数据）
- AdvancedChests 兼容
- API 包：`LookupFilter`、`LookupOptions`、`UsernameAPI`，需要把 Bukkit 的 Material 与 World 换成注册名与维度 ID
- 告示牌文本记录（NeoForge 没有 SignChangeEvent）；头颅的 owner 记录已实现，但回滚/还原时恢复头颅 owner 与告示牌文本尚未接入
- 旧版本数据库升级脚本 2.11 至 2.20，迁移极老数据库时需要重写，相关文件当前保留在 `src/pending-java`
- 检查器目前是右键单点查看历史，原版是可点击分页列表并区分交互与容器页签

---

## 六、移植进度

| 阶段 | 内容 | 状态 |
|---|---|---|
| 1 | 工程骨架、语言文件、无平台依赖代码 | 已完成 |
| 2 | 配置系统与数据库层（建表、连接池、语句） | 已完成 |
| 3 | 队列与消费者引擎，方块、会话、聊天记录 | 已完成 |
| 4 | 容器事务、物品、实体击杀记录 | 已完成 |
| 5 | 查询引擎、回滚与还原、`/co` 指令集 | 已完成 |
| 6 | 检查器 `/co i`、清理 `/co purge` | 已完成 |
| 7 | 查询分页、`/co tp`、物品拾取 | 已完成 |
| 8 | 自然变化、漏斗与发射器、指令记录、API 层、告示牌与头颅 | **进行中**：指令记录、爆炸、耕地踩踏、头颅记录已完成；树叶腐烂/火焰/活塞/流体、漏斗、API 层、告示牌文本待做 |

//TODO:支持1.20.1Forge、1.21.1Fabric、26.1NeoForge/Fabric+的版本
