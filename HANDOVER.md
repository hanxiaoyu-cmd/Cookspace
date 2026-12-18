# Cookspace · PICO 空间烹饪助手 工程交接文档

> **应用名称**：`Cookspace` (`v1.0.0`)  
> **仓库定位**：PICO OS 6 空间计算 & MR 实景厨房烹饪助手  
> **Android 包名**：`com.pico.cookassistant`  
> **更新日期**：2026-12-19

---

## 一、项目概览与技术栈

| 维度 | 配置 / 选型 | 说明 |
| --- | --- | --- |
| 应用名 / 包名 | `Cookspace` (`v1.0.0`) / `com.pico.cookassistant` | 入口 Activity：`com.pico.cookassistant.platform.LaunchActivity` |
| PICO Spatial SDK | `com.pico.spatial:bom:6.3.4` | 包含 `core`、`ui.platform`、`ui.foundation`、`ui.design`、`sense`、`tracking` |
| 构建工具 | AGP `8.13.2` · Kotlin `2.1.20` · Java `11` | `gradle/libs.versions.toml` 统一管理依赖 |
| Android API | `minSdk 35` · `compileSdk 35` · `targetSdk 35` | 仅打包 `arm64-v8a` |
| Maven 仓库 | Google / MavenCentral / Volcengine | Volcengine：`https://artifact.bytedance.com/repository/Volcengine` |
| 第三方运行库 | 零重型第三方网络/图片/视频库 | 网络使用 `HttpURLConnection`、JSON 使用原生 `org.json`、视频使用系统 `MediaPlayer` |

### 声明权限 ([AndroidManifest.xml](./app/src/main/AndroidManifest.xml))
- `android.permission.INTERNET`：B 站搜索/视频流解析与大模型 HTTP 请求
- `com.picovr.permission.SPATIAL_DATA`：MR 平面检测（`PlaneTrackingManager`）
- `com.picovr.permission.HAND_TRACKING`：MR 裸手 26 关节骨骼与捏合追踪（运行时动态申请）

---

## 二、产品架构与核心功能现状

应用在 [Main.kt](./app/src/main/java/com/pico/cookassistant/Main.kt) 中定义了两级空间容器：

### 1. Shared Space 主空间 (`DefaultWindowContainer`)
- 窗口默认尺寸 `1120x680 dp`（`920x560` ~ `1360x840`），开启 `materialbackground = 1` 与 `WorldScale.Dynamic`；首次启动展示可随时跳过的 4 步全应用引导 `AppOnboardingSheet`。
- 外挂组件由 [HomePage.kt](./app/src/main/java/com/pico/cookassistant/content/HomePage.kt) 统一调度：
  - 顶部悬浮 3 栏 `TabBar`：`菜谱` / `跟做` / `设置`（`跟做` 附带 `NumberBadge` 运行中计时角标）。
  - 左右对称 `14°` Y 轴倾斜外挂 `Subwindow`：左翼备料舱（`KitchenPrepWingCabin`）与右翼多路计时舱（`KitchenSideWingCabin`）。

### 2. 三大主功能页 + 单菜专注闭环 (`ui/screens/`)
1. **菜谱库 (`RecipeHubScreen.kt`)**：
   - 默认内置 B 站真实家常教程（番茄炒蛋、鱼香肉丝等，带真实 BVID/CID 与高清封面）。
   - 支持 B 站实时关键词搜索 / BV 号或 `b23.tv` 短链解析导入 / 网页食谱 JSON-LD 解析 / AI 定制单道菜谱（支持随时取消生成与后台异步补齐封面）。
   - 点击菜谱卡片可展开详情抽屉（`RecipeDetailSheet`）预览全部食材与步骤并跳转任意步。
2. **单菜分步跟做 (`CookingGuideScreen.kt` + `MediaWidgets.kt`)**：
   - 步骤内通过 `StepIngredientMatcher` 自动匹配并内联当前步骤食材用量胶囊与防溅/防糊安全提示。
   - 播放器支持 B 站 MP4 真流加载、`45` 分钟流缓存 TTL（`STREAM_CACHE_TTL_MS`）及播放异常自动 1 次强制重签；支持 A-B 循环、`0.75x ~ 1.5x` 倍速及与 MR 舞台音频互斥。
   - 支持「暂离」一键冻结视频与计时器、「完成出锅」口味记录，以及 5 秒关键操作撤销。
3. **偏好设置 (`SettingsScreen.kt`)**：
   - 厨房硬件档案配置（燃气明火 / 电磁炉 / 小功率电锅 × 熟铁炒锅 / 不粘锅 / 砂锅铸铁锅 / 蒸锅）。
   - 大模型预设与参数配置（DeepSeek / 通义千问 / 火山方舟豆包 / OpenAI / 自定义兼容接口）与「应用新手引导」重看入口。

### 3. Full-Space MR 实景厨房舞台 (`KitchenMRStage.kt`)
- 通过 `Stage(id = KITCHEN_MR_STAGE_ID, upperLimbRenderMode = UpperLimbRenderMode.Visible)` 启动，进入后轮询最小化主窗口，退出时恢复主窗口并保存 MR 摆位快照（`mrSavedPoses`）。
- **轻量简洁 UI**：主面板内置 `当前步骤 | 食材` 原地切换；底部 Dock 栏提供独立 `挂墙` 开关（开启自动贴合前方墙面，关闭恢复自由悬停摆位）、`指引` 开关、手势/视频开关与退出。
- **可展开 2D 空间闹钟图标 (`MrClockDialCard`)**：最多 4 路固定槽位，平时为 `96.dp` Canvas 2D 双耳走针闹钟图标，点击即展开 `292.dp` 完整调时面板（`+1分` / `暂停·继续` / `重置` / `收起` / `删除`），响铃伴随 `SpatialAudioMode.OBJECT` 空间定位音效。

### 4. PICO 26 关节裸手手势 & 腕上计时器 (`KitchenHandGestureEngine.kt`)
采用**防误触稳健模式** + `40Hz` 直接驱动 ECS `TransformComponent`（与 `workspaceAnchorRoot` 同坐标系朝向用户）：
- **抬手看手腕展开腕上计时器 (`MrWristTimerHudContent`)**：前臂横向收起抬至看表区保持 `300ms`，腕上方即展开可调节计时面板（滑块、`±1分`/`±30s`、暂停/重置/停响/新建/删减），点击操作期间防遮挡保活，垂臂或摆出大拇指后收起（放腿或握锅把不误触）。
- **左手大拇指上一步 · 右手大拇指下一步 · 原地竖大拇指静音闹钟**：稳态保持 `400ms` 触发步进（`420ms` 静音响铃闹钟），进入 `1300ms` 冷却防连触；竖大拇指优先级高于腕上计时，不会被同侧腕表状态拦截。

---

## 三、代码结构与核心文件索引

```text
app/src/
├── main/
│   ├── AndroidManifest.xml                  # 应用权限与 Spatial 窗口容器 Meta-data 配置
│   ├── assets/
│   │   ├── mr_clock_timer.glb               # 3D 铝制厨房闹钟模型
│   │   ├── mr_ingredient_bowl.glb           # 3D 日式陶瓷备料碗模型
│   │   └── recipe_covers/*.jpg              # 8 张离线备用菜品封面图
│   ├── res/                                 # 3D/SDF 启动图标与主题资源
│   └── java/com/pico/cookassistant/
│       ├── Main.kt                          # SpatialAppScope：Shared Space 容器与 MR Stage 声明
│       ├── platform/
│       │   ├── LaunchActivity.kt            # SpatialLaunchActivity 入口
│       │   └── SpatialApplication.kt        # Application 入口
│       ├── content/
│       │   └── HomePage.kt                  # 主空间壳层（TabBar / 页面路由 / 右侧翼 / Toolbar）
│       ├── audio/
│       │   └── AlertSoundPlayer.kt          # 44.1kHz PCM 合成 + SpatialAudioTrackExtension (OBJECT/AMBIENT)
│       ├── data/
│       │   ├── local/
│       │   │   ├── RecipeStorage.kt         # 本地菜谱/菜单/备料/配置 SharedPreferences + JSON 持久化
│       │   │   └── SampleRecipes.kt         # 默认 B 站热门教程库与快捷提问词
│       │   └── remote/
│       │       ├── BilibiliGuideClient.kt   # B 站搜教程/简介章节/字幕/MP4 流解析
│       │       ├── HttpJsonHelper.kt        # HttpURLConnection 封装
│       │       ├── LlmRecipeClient.kt       # 大模型关键词提炼/选片/菜谱结构化/时长重校准/问答
│       │       └── WebRecipeParser.kt       # 网页食谱 HTML / JSON-LD 提取
│       ├── domain/
│       │   ├── TimeFormat.kt                # 时长格式化工具
│       │   ├── model/RecipeModels.kt        # 核心领域数据模型（Recipe / CookingStep / AiSettingsConfig 等）
│       │   ├── scheduler/CookingScheduler.kt# 零主动冲突多菜并行排程算法
│       │   └── timer/MultiTimerEngine.kt    # 单调时钟驱动的多锅计时器引擎
│       ├── mr/
│       │   ├── KitchenHandGestureEngine.kt  # 纯 JVM 可测 26 关节裸手手势与掌心 HUD 状态机
│       │   └── PlaneSnapEngine.kt           # 墙面/台面平面吸附几何计算
│       ├── ui/
│       │   ├── CookingSession.kt            # 全局状态中心 CookingStateHolder（含 45 分钟流缓存 TTL）
│       │   ├── theme/KitchenTheme.kt        # 明/暗自适应配色、菜品动态色板、毛玻璃高光与矢量图标
│       │   ├── components/
│       │   │   ├── MediaWidgets.kt          # B站播放器（自动重签/A-B循环/变速）与步骤配图组件
│       │   │   └── TimerSidebarPanel.kt     # 右侧 14° 倾斜 Subwindow（今日菜单 + 计时舱）
│       │   ├── mr/KitchenMRStage.kt         # Full-Space MR 主舞台、3D 道具加载与手势追踪桥接
│       │   └── screens/                     # 5 个主界面：RecipeHub / PrepChecklist / CookingGuide / Timers / Settings
│       └── voice/
│           └── VoiceCommandController.kt    # 语音指令解析预留模块（当前 UI 默认关闭语音入口）
└── test/java/com/pico/cookassistant/        # 6 个纯 JVM 单元测试集（共 19 条用例）
```

---

## 四、美术、3D 资产与图标清单

- **3D 模型 (`app/src/main/assets/`)**：
  - `mr_clock_timer.glb`：MR 台面厨房定时器模型
  - `mr_ingredient_bowl.glb`：MR 台面陶瓷备料碗模型
  - （早期原型残留的 `timer_hourglass.*` 与 `timer_pot_*.*` 已在交接整理阶段清理移除）
- **菜品封面 (`app/src/main/assets/recipe_covers/`)**：共 8 张本地兜底高清大图（红烧牛腩、可乐鸡翅、蒜蓉西兰花、宫保鸡丁、麻婆豆腐、清蒸鲈鱼、番茄炒蛋、鱼香肉丝）。
- **分层 3D 启动图标**：原图保存在 `design/assets/app-icon/`，已集成至 `app/src/main/res/drawable/icon_3d_layer_*` 与 `icon_3d_sdf_*`，并在 [AndroidManifest.xml](./app/src/main/AndroidManifest.xml) 通过 `icon.3d.list` / `icon.sdf.list` 声明。
- **`build.gradle.kts` 打包规则**：已设置 `.bundle`、`.glb`、`.ktx`、`.usdz` `noCompress`，新增 3D 资产时无需额外调整压缩白名单。

---

## 五、环境搭建、构建与真机调试命令

### 1. 本地配置文件
在仓库根目录创建 `local.properties`（不提交 Git）：
```properties
sdk.dir=C\:\\Users\\<用户名>\\AppData\\Local\\Android\\Sdk
```
如终端未配置全局 `JAVA_HOME`，在 PowerShell 构建前临时指定 JDK 17/21（例如 IDE 自带 JBR）：
```powershell
$env:JAVA_HOME = 'C:\Program Files\JetBrains\PyCharm 2025.1.2\jbr'
```

### 2. 编译、单元测试与 Release 签名打包
```powershell
.\gradlew.bat testDebugUnitTest assembleRelease assembleDebug
```
当前包含 **8 个测试集共 30 条纯 JVM 单元测试**：
- `KitchenHandGestureEngineTest`（9 条）：抬腕看表与点击防遮挡保活、端锅/戳面板防误触、右手大拇指下一步与抖动滤波、左手大拇指上一步与双手互锁抵消、横向挥手屏蔽、大拇指原地静音闹钟、坐姿放腿防误触、左手带偏斜角度与光学 pinch 下切换及左右腕/掌心最小眼距校验
- `VoiceAndPlaneSnapTest`（7 条）：墙面/台面吸附与语音指令文本解析
- `GuideAndLlmTest`（4 条）：B 站简介时间戳拆解、兜底分步、Markdown JSON 清洗、网页食谱提取
- `MultiTimerEngineTest`（4 条）：多路计时、加减调时、重置与超时响铃状态转换
- `CookingSchedulerTest`（3 条）：排程冲突校验
- `StepIngredientMatcherTest`（1 条）：步内食材克数匹配
- `AppOnboardingTest`（1 条）：4 步全应用新手导览分页与边界限制
- `ExampleUnitTest`（1 条）

> **关于 Release 签名**：[app/build.gradle.kts](./app/build.gradle.kts) 会自动读取根目录未纳入 Git 的 `keystore.properties` 进行 V1+V2+V3 正式签名；若无该文件则自动回退到调试签名。

### 3. PICO 真机部署与排查（`pico-cli`）
```powershell
# 查看已连接头显
pico-cli device list

# 安装（替换覆盖）并启动应用
pico-cli app install app\build\outputs\apk\debug\app-debug.apk --replace
pico-cli app launch com.pico.cookassistant

# 查看崩溃日志 / 停止应用
pico-cli log -b crash -n 30
pico-cli app stop com.pico.cookassistant

# 戴机亮屏后抓取空间画面截图
pico-cli capture screenshot --spatial --size 1920x1080 --out .\capture_mr.png --replace
```

---

## 六、密钥安全与外部接口说明

1. **大模型 API Key（已脱敏）**：
   - [RecipeModels.kt](./app/src/main/java/com/pico/cookassistant/domain/model/RecipeModels.kt) 中 `DEFAULT_DEEPSEEK_API_KEY` 已置空为 `""`，仓库内**零硬编码密钥**。
   - 接手开发/测试时，在 App 内 **「设置」页** 填入自己的 API Key 即可；支持 DeepSeek（默认预设）、通义千问、火山方舟/豆包、OpenAI 及自定义 OpenAI 兼容端点，配置通过 `SharedPreferences` 保存在头显本地。
2. **B 站视频流机制**：
   - [BilibiliGuideClient.kt](./app/src/main/java/com/pico/cookassistant/data/remote/BilibiliGuideClient.kt) 在请求 `api.bilibili.com` 与流媒体播放时会自动注入 `Referer`、`Origin`、`User-Agent` 及 `/x/frontend/finger/spi` 获取的 `buvid3` Cookie。
   - `CookingStateHolder.streamCache` 设了 `45` 分钟 TTL 并在 `MediaPlayer` 报错时自动重签 1 次，以应对 B 站 CDN 签名链接过期。

---

## 七、PICO Spatial SDK 开发规范与避坑记录

1. **严禁混用 Material 组件**：全项目只能使用 `com.pico.spatial.ui.*` 并包裹在 `PicoTheme` 内；[app/build.gradle.kts](./app/build.gradle.kts) 已显式 `exclude` `androidx.compose.ui` 与 `foundation` 冲突依赖，切勿引入 `material` / `material3`。
2. **禁止高频状态驱动 Compose 重组**：`HandTrackingProvider` 与 `HMDTrackingProvider` 均为高频热流，禁止直接在 `KitchenMRStage` 中调用 `.dataFlow.collectAsState()`。务必保持当前架构：`DataProvider.DataListener` 写入 `AtomicReference`，再由 `40Hz` `LaunchedEffect` 直接更新 ECS `TransformComponent` 与节流后的离散状态。
3. **成对管理 `DataProvider` 生命周期**：`start()` 与 `stop()` 必须在 `DisposableEffect` 中成对释放，即便 `start()` 返回 `PENDING` 也必须调用 `stop()`。
4. **双播放器音轨互斥**：`CookingGuideScreen` 与 `KitchenMRStage` 都会挂载 `BilibiliVideoPlayer`，通过 `isPlaybackActive` 配合 `state.isInMrStage` 保证同一时刻仅一个窗口发声并同步进度。
5. **明/暗双主题可读性**：PICO 系统默认浅色毛玻璃与深色模式下文字对比度差异很大，新增 UI 高亮文本或图标请统一调用 `DishGlassPalette.adaptiveTextColor()` 及 `KitchenColors.adaptive*()`。
6. **关于 `VoiceCommandController.kt`**：产品早期版本包含语音指令入口，后续按手势优先交互路线从 UI 隐藏并关闭开关，该类因 `VoiceAndPlaneSnapTest` 仍校验其文本解析逻辑而保留，暂不向用户界面暴露。

---

## 八、当前状态、已知限制与下阶段建议

### 当前交付状态
- 最近一次全量编译与单元测验证（含脱敏与无用资产清理后）将在当前提交节点保持 19/19 测试全绿与 APK 正常生成。
- **待戴机真机实测项**：前两轮“全局对比度与实体交互优化”及“26 关节裸手手势与左手掌心随身表盘”完成编码并安装至 PICO 真机运行无崩溃，但当时头显处于熄屏休眠状态未能抓取空间实景画面。接手后请第一时间佩戴头显进入「MR 实景」重点验收：
  1. 左手翻掌随身表盘的触发舒适度、悬停位置与右键点击防抖；
  2. 竖大拇指与隔空挥手在真实厨房光照/灶台动作下的误触率；
  3. 明/暗主题下卡片图文分离排布与 3D 闹钟胶囊观感。

### 下阶段建议功能方向
1. **3D 实体器具进阶互动**：支持捏住 3D 闹钟旋转调节时长（配 `SpatialSoundEffect` 机械刻度声）、3D 备料碗只高亮当前步骤需投料的食材、在灶台旁增加随步骤火候变化的 3D 动态火焰指示环。
2. **AI 副厨实战闭环**：每步增加熟度关键自检点、常用翻车一键救急按钮（偏咸/粘锅/缺料平替）、以及出锅后记录个人口味备注并于下次做同菜品时高亮提示。
3. **多菜空档接力卡片**：当某道菜进入 `PASSIVE`（焖炖/蒸制）长计时时，在 MR 界面主动弹出“切至下一道菜并保留当前闹钟”的一键接力卡片。
4. **应用分发**：如需提交 PICO VibeLab，可使用工作区集成的 PICO 发布工具完成 `vibelab.yaml` 初始化与构建校验。
