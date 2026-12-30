# ByConity辅助

面向 Windows 的 **ByConity SQL 离线速查与学习工具**。把 ByConity 官方文档中的 SQL 语句、数据类型与函数整理成可检索的速查卡片，配合语法高亮示例、收藏与已掌握标记、随机自测和可选的悬浮智能体问答，帮助你快速查阅与练习。

- **离线可用**：全部 97 条内容内置在应用内，查资料不联网、无需注册登录、不收集隐私。
- **轻量原生**：使用 JDK 26 + JavaFX 26 开发，打包为 Windows `.exe`，自带精简运行时，双击即用。
- **可选的 AI 助手**：主窗口内悬浮一个可拖动的圆形机器人，点击即可围绕 ByConity 提问；仅在主动提问时才访问你在设置中配置的智能体接口。

---

## 目录

- [功能特性](#功能特性)
- [如何使用](#如何使用)
- [智能体配置](#智能体配置)
- [从源码构建](#从源码构建)
- [项目结构](#项目结构)
- [内容数据维护](#内容数据维护)
- [隐私说明](#隐私说明)
- [已知限制](#已知限制)
- [版本修订记录](#版本修订记录)

---

## 功能特性

### 内容速查

- **六大内容模块**：DDL、DML、DQL、DCL 四类 SQL 语句，加上数据类型（TYPE）与函数（FUNC），共 97 条：
  - DDL 24 条、DML 6 条、DQL 22 条、DCL 7 条；
  - 数据类型 16 条：整数、浮点、Decimal、String、FixedString、Date、DateTime、Array、Map、Tuple、Enum、Nested、Nullable、UUID、IPv4/IPv6、Boolean；
  - 函数 22 类：聚合、字符串、数学、日期时间、条件、数组、Map/Tuple、窗口、类型转换、Nullable、逻辑、比较、哈希、编码、UUID、IP、JSON、位与位图、随机、加密、地理、其他。
- **结构化详情**：每条包含语法、参数说明、示例 SQL、注意事项、常见错误、版本与文档出处；官方文档未收录或存在版本差异的条目会明确标注「待核对/版本差异」，不编造语法。
- **双色 SQL 示例**：固定关键字与标点为一种颜色，库/表/列名与字面量为另一种颜色，注释弱化显示。
- **一键复制**：复制可执行 SQL 时自动剔除注释，直接粘贴即可运行。
- **依据官方文档**：内容对照 ByConity 官方仓库的 `sql-statements.mdx`、`data-types.mdx` 与 `functions/*.mdx` 整理，每条附文档依据与核对状态。

### 学习与效率

- **实时搜索**：在关键词、标题、摘要、语法、参数、示例、注意事项中全文过滤，支持函数名（如 `arrayMap`）。
- **模块与收藏筛选**：左侧按模块切换，顶部可只看「★ 收藏」。
- **收藏 / 最近学习 / 已掌握**：三者均持久化保存；最近学习保留最近 20 条，已掌握支持再次点击取消；状态栏实时显示学习计数。
- **随机自测**：从「官方文档已核对」的条目中随机抽 5 题，含进度条、选项卡片与对错反馈。

### 界面与桌面体验

- **无边框透明窗口**：半透明圆角面板 + 阴影，支持浅色 / 深色主题、背景透明度（0.72–1.00）与字号缩放（11–20 px）。
- **顺手好操作**：标题栏可拖动，窗口八条边与四个角均可缩放；右上角仅保留关闭按钮，布局简洁。
- **窗口记忆**：始终自动记住窗口大小与位置，最小尺寸限制，多显示器环境下自动校正越界位置。
- **关闭到托盘**：点击关闭会保存窗口状态并隐藏到托盘；双击托盘图标恢复主窗口。托盘右键菜单自绘（与主窗口同主题、无中文乱码），提供「始终置顶」与「退出」。
- **单实例运行**：重复启动只会唤醒已打开的主窗口；通过本机回环端口互斥，不联网。
- **专属图标**：窗口、任务栏、托盘、exe、安装器与快捷方式均使用专属图标。

### 悬浮智能体

- 主窗口内悬浮一个可鼠标拖动的圆形机器人，位置会自动记忆，且始终限制在软件可见范围内。
- 点击机器人弹出对话浮层：优先在机器人左上 / 左下 / 右上 / 右下展开，其次选择左、右、上、下；四周空间都不足时，按可用空间最大的方向贴边展示，并自动挪动机器人，保证对话框与机器人完整可见、互不遮挡。
- 支持流式回复、中途停止、代码块等宽渲染；未配置 Token、Token 失效或网络异常均有明确提示。

---

## 如何使用

### 获取与启动

1. 从 GitHub Releases 下载发布包（或按[从源码构建](#从源码构建)自行打包）。
2. **免安装版（推荐）**：解压后保持目录完整，直接双击 `ByConity辅助.exe` 即可启动，无需安装、无黑框。
3. **安装器（可选）**：运行 `ByConity辅助-安装器.exe`，按向导安装并创建开始菜单 / 桌面快捷方式。

> `ByConity辅助-安装器.exe` 是安装向导，不是应用本体；想立即打开应用请双击免安装版的 `ByConity辅助.exe`。

启动后：

- **查资料**：左侧选择模块（全部 / DDL / DML / DQL / DCL / 数据类型 / 函数），在中间列表或顶部搜索框找到关键词，点击即可在右侧查看详情。
- **复制示例**：在详情区点击「复制示例」，示例 SQL 去掉注释后写入剪贴板。
- **管理学习状态**：点击「☆ 收藏」收藏关键词；点击「标记已掌握 / ✓ 已掌握」切换掌握状态；「最近学习」自动记录浏览过的条目。
- **随机自测**：点击标题栏「自测」，从已核对条目中随机抽取 5 题作答。
- **调整外观**：点击「设置」，在「外观」中切换浅色 / 深色主题、调整背景透明度与字体大小，修改即时生效。
- **置顶 / 退出**：关闭窗口会最小化到托盘；在托盘图标上右键可切换「始终置顶」或「退出」，双击托盘图标可恢复主窗口。
- **问智能体**：点击悬浮机器人打开对话浮层，输入问题回车发送（首次使用需先在「设置 → 智能体」填写 Access Token）。

---

## 智能体配置

智能体通过 Coze 的 `/stream_run` 接口以 SSE 流式返回，调用方式与官方 Python 示例一致：

| 配置项 | 默认值 | 说明 |
|---|---|---|
| 服务地址 | `https://nfnd642zny.coze.site/stream_run` | 可替换为自建或代理地址 |
| Project ID | `7722377604149411840` | 智能体所在项目 |
| Session ID | `DioGk5i7ZB6x-qZQD31B1` | 会话标识，可自行修改 |
| Access Token | 空 | 需在软件内填写你的 Bearer Token |

在软件中点击「设置 → 智能体」，把 Token 粘贴到输入框即可（输入后防抖自动保存到本机）。Token 留空或仍是占位符 `<YOUR_TOKEN>` 时不会发起请求，对话区会提示去填写；Token 无效 / 过期时提示「Access Token 无效或已过期（HTTP 401）」。

请求细节：`POST {服务地址}`，请求头 `Authorization: Bearer <token>`、`Accept: text/event-stream`、`Content-Type: application/json`；请求体包含 `content.query.prompt[].content.text`、`type: "query"`、`session_id` 与 `project_id`；解析 SSE 事件并按 `sequence_id` 顺序拼接 `answer` 文本。

> 仅当你在对话框主动提问时才会访问该接口，请求只携带提问文本与 Token，不发送本地内容数据。Token 明文保存在本机 `Preferences` 中，请勿在共享电脑上保留。

---

## 从源码构建

### 环境要求

- Windows 10/11 x64；
- **JDK**：将 `JAVA_HOME` 指向本机 JDK 安装目录即可，脚本不限制版本（不会自动下载或切换 JDK）。**建议使用 JDK 26**，使用其他 JDK 不保证能否正常构建与使用；
- **OpenJFX 26 Windows x64 SDK**，解压到 `.tools/javafx-sdk/`（脚本会在该目录下自动查找含 `lib/javafx.controls.jar` 的子目录）；
- **WiX Toolset 3.11**（仅打安装器 `--type exe` 时需要），解压到 `.tools/wix/`；
- Git Bash（用于运行 `.sh` 脚本）或直接使用 `.cmd` 脚本；
- Python 3（可选，仅重新生成图标时需要，只用标准库）。

上述 `.tools/` 目录已在 `.gitignore` 中忽略，不会进入仓库。

### 构建命令

全部命令在项目根目录执行：

```bash
# 0. 环境检测（可选）
scripts/check_env.cmd

# 1. 重新生成专属图标（可选，仅用 Python 标准库）
python scripts/generate_icons.py

# 2. 编译并生成 build/ByConityAssistant.jar
bash scripts/build.sh          # 或 scripts/build.cmd

# 3. 打包（默认 all：免安装版 + 安装器）
bash scripts/package.sh all    # 或 scripts/package.cmd all

# 也可单独打包：
bash scripts/package.sh app-image   # 仅免安装版（无需 WiX）
bash scripts/package.sh exe         # 仅单文件安装器（需 WiX）
```

打包产物位于 `release/`（已在 `.gitignore` 中忽略）：

```text
release/
├── ByConity辅助.exe                  ← 免安装主程序：双击直接启动（推荐）
├── app/                              ← 应用 jar 与资源
├── runtime/                          ← 精简 JDK 26 + JavaFX 26 运行时
└── installer/
    └── ByConity辅助-安装器.exe        ← 可选安装器
```

### 开发期直接运行

必须通过 `--module-path` 把项目内 JavaFX SDK 加入模块路径，否则 JDK 26 会报「缺少 JavaFX 运行时组件」或 `NoClassDefFoundError: javafx/application/Application`。推荐直接使用脚本（会校验 `JAVA_HOME` 指向的 JDK 与 JavaFX SDK，未编译时先自动编译）：

```bash
bash scripts/run.sh     # 或 scripts/run.cmd
```

脚本等价于：

```bash
"$JAVA_HOME/bin/java.exe" \
  --module-path ".tools/javafx-sdk/javafx-sdk-26/lib" \
  --add-modules javafx.controls \
  -cp "build/classes;build/resource" com.byconity.assistant.Main
```

> 注意：不要双击 `build/ByConityAssistant.jar`、也不要直接执行 `java -jar`（JavaFX 不在 jar 内），也不要在 IDE 里直接运行 `App.main()`——请运行 `Main.main()`，并为运行配置加上上面的 VM 选项 `--module-path ... --add-modules javafx.controls`。日常使用请直接启动打包好的 `release/ByConity辅助.exe`，它自带含 JavaFX 的精简运行时，无需任何额外配置。

### 打包说明

- `jpackage` 不传 `--win-console`，exe 为 GUI 子系统，启动无命令行黑框；`--icon` 使用 `src/main/resources/icons/byconity.ico`。
- OpenJFX Windows SDK 不附带 `jmods`，打包脚本会用本机 JDK 26 的 `jmod` 从 SDK 的模块化 jar 与 JavaFX 专属 DLL 现场生成 `javafx.base/graphics/controls.jmod`，再交给 `jlink` 生成仅含必要模块的精简运行时；全程离线。

---

## 项目结构

```text
ByConityStudy/
├── src/main/java/com/byconity/assistant/
│   ├── Main.java                    # 无控制台启动入口
│   ├── App.java                     # JavaFX Application / 单实例 / 托盘
│   ├── data/ContentRepository.java  # JSON 内容加载与查询
│   ├── model/
│   │   ├── AppSettings.java         # 应用设置模型与默认值
│   │   └── SqlEntry.java            # 关键词详情模型
│   ├── util/
│   │   ├── Json.java                # 零依赖 JSON 解析器/序列化器
│   │   ├── SettingsStore.java       # Preferences 持久化
│   │   ├── SingleInstance.java      # 单实例运行
│   │   ├── WindowGeometry.java      # 窗口尺寸 / 多显示器越界校正
│   │   ├── IconFactory.java         # 专属图标加载
│   │   ├── SqlHighlighter.java      # 固定 / 可替换 / 注释三色渲染
│   │   ├── AgentClient.java         # 智能体流式调用（SSE，按 sequence_id 拼接）
│   │   └── TrayManager.java         # 系统托盘与自绘菜单
│   └── ui/
│       ├── MainController.java      # 主界面与交互
│       ├── DialogSupport.java       # 子面板公共层：层级同步、可拖动标题栏、统一风格
│       ├── SettingsDialog.java      # 设置面板（外观 / 智能体 / 关于）
│       ├── QuizDialog.java          # 随机自测
│       ├── AgentOverlay.java        # 悬浮机器人 + 智能体对话浮层与自适应定位
│       └── Toast.java               # 轻量提示
├── src/main/resources/
│   ├── css/app.css                  # CSS 变量 + 浅色 / 深色主题
│   ├── data/byconity-sql.json       # 内容数据（97 条：SQL 语句 / 数据类型 / 函数）
│   ├── icons/                       # SVG 源文件、16–256 PNG、byconity.ico
│   └── version.properties           # 应用与内容版本号
├── scripts/
│   ├── generate_icons.py            # 纯标准库图标生成脚本
│   ├── check_env.cmd                # 环境检测
│   ├── build.sh / build.cmd         # 离线编译
│   ├── run.sh / run.cmd             # 开发期带 JavaFX 模块路径运行
│   └── package.sh / package.cmd     # jlink + jpackage 打包
├── docs/
│   ├── FEATURES.md                  # 功能清单与实现位置
│   └── ACCEPTANCE.md                # 验收清单与自测记录
├── .gitignore
└── README.md
```

技术要点：零第三方依赖（自研 `Json.java`，设置用 `java.util.prefs.Preferences`，HTTP 用 JDK 自带 `java.net.http.HttpClient`）；界面用 JavaFX 26 与 `StageStyle.TRANSPARENT` 自绘；打包用 JDK 26 自带 `javac` / `jar` / `jmod` / `jlink` / `jpackage`。

---

## 内容数据维护

数据与代码分离，位于 `src/main/resources/data/byconity-sql.json`。

- 顶层字段：`contentVersion`、`modules`、`entries`。
- 每条记录包含：`id`、`module`、`keyword`、`title`、`summary`、`syntax`、`version`、`status`（`verified` / `pending`）、`docRef`、`params`、`examples`、`notes`、`errors`。
- `examples[].segments` 每段为 `{"t": "fixed|var|comment", "s": "..."}`：
  - `fixed`：固定 SQL 关键字、必需子句、固定标点 → 主色；
  - `var`：库名、表名、列名、表达式、参数、字符串 → 强调色；
  - `comment`：注释 → 弱化色，复制时自动剔除。
- 不确定或官方文档未收录的语法：`status` 设为 `pending`，`version` 写明「待核对 / 版本差异」，详情区显示醒目提示。
- 修改 JSON 后重新执行 `build.sh` 与 `package.sh` 即可生效。

---

## 隐私说明

- 无注册登录、无遥测、无广告，不收集任何个人信息。
- 内容速查完全离线，不发起任何网络请求。
- 仅当你主动向悬浮机器人提问时，才会向「设置 → 智能体」中配置的接口发送提问文本与 Token；接口地址、项目 ID、会话 ID、Token 与机器人位置均只保存在本机。
- 不写日志文件；单实例互斥仅绑定 `127.0.0.1` 回环端口；关闭窗口、隐藏到托盘、修改设置时自动保存窗口几何与偏好设置。

---

## 已知限制

1. ByConity 官方 `sql-statements.mdx`、`data-types.mdx` 与 `functions/*.mdx` 未标注具体版本号，部分函数文档注明示例改编自 ClickHouse 文档；`GRANT` / `REVOKE` / `CREATE USER`、`UPDATE` / `DELETE`、`CREATE WAREHOUSE` 等未收录于开源官方语句文档，均标记「待核对 / 版本差异」，不同 ByConity 版本或托管服务语法可能存在差异，请以目标集群为准。
2. `WITH` CTE 官方文档一处声明「禁止子查询」又给出 `WITH (SELECT 1) AS number` 示例，条目内已标注该差异。
3. 智能体提问需要可用的 Access Token 与网络连接；Token 明文保存在本机 `Preferences`，共享电脑上请用完后清空。
4. 透明度与阴影依赖 JavaFX 硬件加速，极旧显卡驱动下会自动回退到软件渲染，性能可能略降。
5. 系统托盘在部分精简版 Windows 或无托盘环境下会自动降级，关闭行为转为直接退出。
6. 本项目仅面向 Windows x64；仅提供离线速查，不包含连接数据库执行 SQL 的功能。

---

## 版本修订记录

| 版本 | 日期 | 变更说明 |
|---|---|---|
| v1.0.0 | 2026-12-23 | **首个公开版本**。新增 DDL / DML / DQL / DCL 语句速查、数据类型与函数模块（共 97 条，含语法、参数、双色示例、注意事项、常见错误与文档依据）；自定义无边框透明窗口、浅色 / 深色主题、透明度与字号调节、窗口大小位置记忆、关闭到托盘与自绘托盘菜单、始终置顶、单实例运行、专属图标；关键词搜索、收藏、最近学习、已掌握标记、一键复制可执行 SQL、随机自测；悬浮机器人智能体问答（Coze `/stream_run` SSE 流式回复、自适应定位与拖动、Token 设置）；修复窗口缩放时沿拖动方向持续偏移、托盘菜单中文乱码等问题。 |

### 内容数据修订

| 数据版本 | 变更说明 |
|---|---|
| `2026-12-23-r3` | 新增数据类型（16 条）与函数（22 类）模块，总数 59 → 97 条（已核对 91 / 待核对 6）。 |
| `2026-12-23-r2` | 补齐 `SET`、`PRIMARY KEY`、`SAMPLE BY`、`TTL`、引擎 `SETTINGS` 子句，总数 54 → 59 条。 |
| `2026-12-23` | 初版内容：DDL / DML / DQL / DCL 语句速查。 |
