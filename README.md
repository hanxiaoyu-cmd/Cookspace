<div align="center">

<img src="./design/assets/app-icon/icon_preview.png" alt="Cookspace App Icon" width="116" />

# Cookspace · PICO MR 空间烹饪助手 (`v1.0.0`)

**专为 PICO OS 6 打造的混合现实（MR）与纯裸手交互厨房烹饪助手**

<p>
  <img src="https://img.shields.io/badge/Version-v1.0.0-111827?style=flat-square" alt="Release v1.0.0" />
  <img src="https://img.shields.io/badge/PICO_Spatial_SDK-6.3.4-0078D4?style=flat-square&logo=android&logoColor=white" alt="PICO Spatial SDK 6.3.4" />
  <img src="https://img.shields.io/badge/Kotlin-2.1.20-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.1.20" />
  <img src="https://img.shields.io/badge/Android_API-35_(arm64--v8a)-3DDC84?style=flat-square" alt="Android API 35" />
  <img src="https://img.shields.io/badge/Hand_Tracking-26_Joint_Robust-FF7A18?style=flat-square" alt="26-Joint Hand Tracking" />
  <img src="https://img.shields.io/badge/Unit_Tests-30_Passed-2EA043?style=flat-square" alt="30 Unit Tests Passed" />
</p>

<p>
  <a href="https://hanxiaoyu-cmd.github.io/Cookspace/"><strong>🌐 在线交互预览</strong></a> •
  <a href="#-实机画面与空间交互展示">实机与空间交互</a> •
  <a href="#-核心能力矩阵">核心亮点</a> •
  <a href="#-实战使用示例">实战示例</a> •
  <a href="#-mr-裸手防误触手势速查">手势交互</a> •
  <a href="#-系统架构与-mr-空间布局">系统架构</a> •
  <a href="#-快速开始">快速开始</a> •
  <a href="./HANDOVER.md">工程交接文档</a>
</p>

</div>

---

## 📖 项目简介

**Cookspace**（Android 包名 `com.pico.cookassistant`，发布版本 `v1.0.0`）围绕真实下厨时的**单菜全流程专注跟做**体验构建，将 B 站真实美食视频教程、大模型（DeepSeek / 通义千问 / 豆包 / OpenAI 兼容接口）厨房火候与硬件校准拆解，以及 PICO OS 6 的 **VST 彩色透视 MR 实景 + 26 关节纯裸手追踪**（零语音权限依赖）融为一体：

- **选菜与备料时**：在 Shared Space `1120x680` 原生 3D 毛玻璃主空间搜菜、导入网页/B 站教程或 AI 定制单道菜谱（支持随时取消生成与后台异步补齐封面）；顶部外挂 3 栏 `TabBar`（`菜谱 · 跟做 · 设置`），左右对称搭配 `14°` Y 轴倾斜 `Subwindow`（左翼 **备料舱** 与当前菜品联动勾选，右翼 **计时器舱** 提供预设工序快捷定时）；点击菜谱卡片可展开 **菜谱详情抽屉** 核对全部食材并一键跳转任意步骤。
- **下厨跟做时**：步骤卡通过 `StepIngredientMatcher` 自动识别并内联**本步所需食材克数胶囊**与防溅油/防烫安全提示；一键进入 Full-Space MR 厨房舞台后，主面板内置 `当前步骤 | 食材` 原地切换，搭配精致 Canvas **可展开 2D 空间闹钟图标**（平时 `96.dp` 走针闹钟不挡视线，点击即展开 `292.dp` 调时面板，最多 4 路独立空间音频闹钟）与底部 Dock 栏 **`挂墙` 独立开关**（开启自动吸附前方墙面，关闭恢复自由移动悬停）；双手沾油沾水时，只需**抬手看手腕**即可在腕上直接查看并调节计时器（滑块、`±30s`/`±1分`、暂停/重置/新建/停响），**竖起左手大拇指**回到上一步，**竖起右手大拇指**进入下一步（闹钟响铃时任意一只手原地竖大拇指即静音）；支持 `暂离` 全局暂停与 `完成出锅` 口味打卡。

---

## 📸 实机画面与空间交互展示

### 1. PICO OS 6 真机空间实拍（Shared Space 3D 毛玻璃大厅）

> 真机空间界面：主面板采用 PICO OS 6 原生透光毛玻璃材质（`materialbackground=1`），上方外挂悬浮 3 栏 `TabBar`（`菜谱 / 跟做 / 设置`，`跟做` 标签实时展示运行中计时器徽标），左右对称外挂 `14°` 倾斜 `Subwindow`（左翼备料清单舱 + 右翼多路计时舱）；内置真实 B 站高播放量家常菜教程。

<div align="center">
  <img src="./docs/images/pico_spatial_home.png" alt="PICO OS 6 Shared Space 3D Frosted Glass Home" width="88%" />
</div>

<br />

### 2. Full-Space MR 空间交互架构（可展开 2D 空间闹钟 × 挂墙开关 × 步内食材内联）

> 进入 `KitchenMRStage` 后，围绕真实灶台操作区优化视觉遮挡与单手可达性，彻底取消杂乱常驻大窗口，并将操作收束为清晰的高对比空间玻璃组件：

<table>
  <tr>
    <td width="50%" valign="top">
      <h4>⏰ 可展开 2D 空间闹钟图标 (<code>MrClockDialCard</code>)</h4>
      <p align="left">
        • <b>平时极简图标态</b>：Canvas 绘制 `96.dp` 高透毛玻璃双耳 2D 闹钟图标，实时展示 12 刻度表盘、动态倒计时进度环、走动指针与底部 <code>MM:SS</code> 胶囊，不遮挡锅具操作视野<br />
        • <b>点击即展开调时</b>：轻点图标原地展开 <code>292.dp</code> 完整控制面板（支持 <code>+1分</code> / <code>暂停·继续</code> / <code>重置</code> / <code>收起</code> / <code>删除</code>）<br />
        • <b>4 路固定槽位 + 空间方位音</b>：支持 1~4 路独立闹钟，底部配备动态水晶拖拽条（仅拖拽或靠近时显示），响铃伴随 <code>SpatialAudioMode.OBJECT</code> 空间音频与边框脉冲提醒
      </p>
    </td>
    <td width="50%" valign="top">
      <h4>📌 <code>挂墙</code> 独立开关 & 步内融合面板 (<code>KitchenMRStage</code>)</h4>
      <p align="left">
        • <b>挂墙开关控制吸附</b>：Dock 栏提供清晰的状态开关——<b>开启时</b>自动检测并贴合前方真实墙面（<code>&lt;= 4.20m</code>）；<b>关闭时</b>解除墙面吸附，恢复任意拖动摆放的自由悬停模式<br />
        • <b>步内食材 + 原地双视图</b>：主面板内支持 <code>当前步骤 | 食材</code> 一键切换，步骤卡内直接内联本步食材用量胶囊与防溅提示，无需多窗口频繁转头<br />
        • <b>动态碰撞与防遮挡缩放</b>：面板四角配备 <code>42.dp</code> 居中缩放手势区、动态水晶拖拽条及 <code>重置视野</code> 一键召回
      </p>
    </td>
  </tr>
</table>

### 3. 菜品自适应 3D 玻璃色板（封面抽色 × 离线兜底图库）

> 选中不同菜品时，`DishThemeExtractor` 会实时提取封面主色调（或在无图时按语义映射），动态驱动空间玻璃边框、进度条与按钮高光；`app/src/main/assets/recipe_covers/` 同时内置 8 张高清菜品封面用于离线/AI 定制兜底：

<table>
  <tr>
    <td align="center" width="25%">
      <img src="./app/src/main/assets/recipe_covers/tomato_egg.jpg" alt="番茄炒蛋" width="100%" /><br />
      <sub><b>番茄炒蛋</b> · 珊瑚暖红玻璃韵律</sub>
    </td>
    <td align="center" width="25%">
      <img src="./app/src/main/assets/recipe_covers/yuxiang_pork.jpg" alt="鱼香肉丝" width="100%" /><br />
      <sub><b>鱼香肉丝</b> · 琥珀红油玻璃韵律</sub>
    </td>
    <td align="center" width="25%">
      <img src="./app/src/main/assets/recipe_covers/braised_beef.jpg" alt="番茄土豆炖牛腩" width="100%" /><br />
      <sub><b>炖牛腩</b> · 焦糖琥珀玻璃韵律</sub>
    </td>
    <td align="center" width="25%">
      <img src="./app/src/main/assets/recipe_covers/kung_pao_chicken.jpg" alt="宫保鸡丁" width="100%" /><br />
      <sub><b>宫保鸡丁</b> · 糊辣金红玻璃韵律</sub>
    </td>
  </tr>
</table>

---

## ✨ 核心能力矩阵

| 模块 | 核心特性 | 实现位置 |
| --- | --- | --- |
| **空间双容器与对称双翼** | Shared Space `1120x680`（`920x560` ~ `1360x840`）毛玻璃主空间 + 左翼备料 / 右翼计时 `14°` `Subwindow` + Full-Space VST 彩色透视 MR 舞台（`UpperLimbRenderMode.Visible`） | `Main.kt` · `HomePage.kt` · `KitchenMRStage.kt` |
| **单菜全流程专注闭环** | 首次启动全应用引导 `AppOnboardingSheet`（支持随时跳过、设置页随时重看）、详情抽屉 `RecipeDetailSheet`、步内食材克数匹配、`暂离` 冻结、`完成出锅` 与 `5s` 撤销 | `CookingSession.kt` · `StepIngredientMatcher.kt` · `AppOnboardingSheet.kt` |
| **B 站真流教程播放器** | 实时搜索 & BV/短链解析、MP4 直链播放、`45` 分钟流缓存 TTL 过期自动 1 次重签、A-B 本步循环、`0.75x ~ 1.5x` 变速、主/MR 双窗口音轨互斥 | `BilibiliGuideClient.kt` · `MediaWidgets.kt` · `CookingSession.kt` |
| **AI 厨房副厨引擎** | 支持 DeepSeek / 通义千问 / 豆包 / OpenAI 兼容接口；自动清洗标题、补充精确克数、支持可取消生成与异步封面回填、按灶具/锅具硬件重校准时长 | `LlmRecipeClient.kt` · `RecipeModels.kt` |
| **2D 空间闹钟 & 4 路计时** | Canvas 可展开 2D 双铃空间闹钟（`96.dp` 图标态 ↔ `292.dp` 调时态）、`OBJECT` 空间音频、最多 4 路并行倒计时与响铃置顶胶囊 | `MultiTimerEngine.kt` · `TimerSidebarPanel.kt` · `KitchenMRStage.kt` |
| **26 关节纯裸手防误触** | `40Hz` 后台流直驱 ECS 零重组渲染：**抬手看手腕**显示可调节腕上计时器界面、**竖起左手大拇指**上一步、**竖起右手大拇指**下一步 / 停响闹钟 | `KitchenHandGestureEngine.kt` · `KitchenMRStage.kt` |
| **双主题自适应光学玻璃** | 基于 `isSystemInDarkTheme()` 自动切换深墨/高亮文本色板，兼顾真实厨房强光/暗光背景下 PICO OS 6 毛玻璃可读性 | `KitchenTheme.kt` · `KitchenWindowBarActions.kt` |

---

## 🎯 实战使用示例

### 示例 1：一分钟开灶全流程（搜菜/AI 定制 → 详情核对 → 平面/MR 跟做）

1. **搜菜 / 导菜 / AI 定制**：在「菜谱」页输入关键词（如 `宫保鸡丁`）、粘贴 B 站链接（如 `https://www.bilibili.com/video/BV1MfpwzcEKA` 或 `b23.tv` 短链），或直接点 AI 定制一道新菜（生成过程支持随时取消，文字拆解完成即可开始，AI 封面在后台异步补齐）。
2. **核对详情与左翼备料**：点击菜谱卡片打开 `RecipeDetailSheet` 预览全部食材用量与步骤节拍，或在左侧 `14°` 备料 `Subwindow` 中一键勾选备好的主料、配料和调料。
3. **平面跟做或一键入 MR**：在「跟做」页内可直接查看当前步所需食材克数与 `safetyTip` 防烫/防溅提示；点击底部 **`MR 实景`**（若未选菜将通过 `ensureActiveRecipeForMr()` 自动载入默认教程），立即进入 VST 混合现实厨房舞台。

---

### 示例 2：MR 空间挂墙切换、2D 闹钟定时与「暂离 / 出锅」闭环

- **自由悬停 ↔ 自动挂墙**：刚进入 MR 默认采用自由悬停模式，主面板与 2D 闹钟可任意拖拽摆放；当你需要让面板紧贴厨房瓷砖墙面不占操作台空间时，点击 Dock 栏 **`挂墙`** 开关变为开启状态，系统即刻识别前方墙面（`forwardDot >= -0.15f`，`<= 4.20m`）完成自动吸附；再次关闭即脱墙恢复自由悬停。
- **单菜多路 2D 闹钟**：在炖煮/腌制步骤点击开启计时后，空间中出现紧凑的 `96.dp` 2D 走针闹钟图标；需要加时或暂停时点开图标即可原地调时（最多支持 4 路并行槽位）。
- **暂离冻结与出锅打卡**：临时离开灶台时点击 **`暂离`**，视频播放与当前计时器状态统一冻结并弹出恢复遮罩；烧完点击 **`完成出锅`** 可记录今日口味笔记并归档烹饪历史，关键步骤误触也支持 5 秒内一键 **`撤销`**。

---

### 示例 3：MR 裸手防误触手势速查

> 面向真实炒菜场景的**纯手势防误触稳健模式（Robust Mode）**：无需语音或麦克风授权，所有动作均内置手速门限、掌心/指节姿态约束与冷却时间，颠勺、切菜、抓取面板都不会误触发。

| 你想做的操作 | 推荐动作与防误触条件 | 反馈效果 |
| --- | --- | --- |
| **抬手看手腕显示腕上计时器** | 像看手表一样抬起手腕横收于胸前注视（手腕高于腹/腰部且前臂横向收起，停稳保持 **`0.30s`**；放腿或握锅把不触发） | 腕部上方朝向眼睛弹出**腕上计时器界面**，可直接滑动调时、点按 `-1分/-30s/+30s/+1分`、暂停/重置/新建/删减多路计时器，点击交互期间自动防遮挡保活，垂臂或摆出大拇指后收起 |
| **进入下一步** | 举起 **右手** 摆出稳态 **竖大拇指**（其余三指以上收拢，手速 `< 0.50 m/s`）保持 **`0.40s`** | 视线下方胶囊展示实时进度条，走满后触发下一步切换与 `SpatialSoundEffect.StateSuccess` 音效，进入 `1.30s` 冷却 |
| **回到上一步** | 举起 **左手** 摆出稳态 **竖大拇指**（其余三指以上收拢，手速 `< 0.50 m/s`）保持 **`0.40s`** | 视线下方胶囊展示进度条，走满后切回上一步并同步回跳视频章节进度，进入 `1.30s` 冷却 |
| **闹钟响铃静音** | 无需走近或拍打远处闹钟，任意一只手在前方视野内**原地稳态竖起大拇指**保持 **`0.42s`**；或直接点击腕上计时器 / 眼前响铃胶囊 / 闹钟面板 **`停响`** | 立即静音确认响铃闹钟（`闹钟已停`），进入 `1.20s` 冷却 |

---

### 示例 4：大模型配置、硬件校准与手势引擎调用

在 App **「设置」** 页可随时切换大模型预设（支持剪贴板一键粘贴 Key、密文隐藏/明文核对开关，并在切离页面时自动保存），还可标注真实厨具（**燃气明火 / 电磁炉·电陶炉 / 小功率电锅·卡式炉** × **熟铁炒锅 / 不粘平底锅 / 砂锅·铸铁锅 / 蒸锅·多功能锅**），AI 会结合硬件导热特性重新校准每一步秒数。

此外，核心手势判定逻辑解耦在零 Android/SDK 依赖的纯 JVM 类 `KitchenHandGestureEngine` 中，可在单元测试或 PC 端直接实例化回放调试：

```kotlin
val engine = KitchenHandGestureEngine()
val frame = engine.update(
    timestampMs = elapsedMs,
    head = HeadPoseSnapshot(position, forward, up, right),
    leftHand = leftSkeletonSnapshot,
    rightHand = rightSkeletonSnapshot,
    ringingClocks = activeRingingClockTargets,
)
// 1. 直接同步腕上计时器 HUD 的可见性与 6DoF 世界朝向（不触发 Compose 重组）
sceneOwner.updatePalmHudTransform(frame.palmHud)
// 2. 分发离散交互事件（NextStep / PrevStep / SilenceAlarm）
when (val action = frame.action) {
    is HandGestureAction.NextStep -> state.moveGuideStep(+1)
    is HandGestureAction.PrevStep -> state.moveGuideStep(-1)
    is HandGestureAction.SilenceAlarm -> state.silenceAnyRingingAlarm(action.timerId)
    null -> Unit
}
```

---

## 🏗 系统架构与 MR 空间布局

```mermaid
flowchart TB
    subgraph Shared["Shared Space 主空间 (DefaultWindowContainer 1120x680)"]
        Home["HomePage 壳层 · 3 栏 TabBar (菜谱/跟做/设置) · 顶栏操作"]
        Screens["菜谱大厅 (详情抽屉) · 单菜分步跟做 (步内食材) · 设置"]
        LeftWing["左翼 14° Subwindow (备料清单舱)"]
        RightWing["右翼 14° Subwindow (多路计时舱)"]
    end

    Session["CookingStateHolder (单菜状态中心 + 45m 流缓存 + 暂离/撤销 + 持久化)"]

    subgraph Data["远端解析与领域引擎"]
        Bili["BilibiliGuideClient (搜菜 / 章节 / MP4 真流)"]
        LLM["LlmRecipeClient (DeepSeek / Qwen / 豆包 / OpenAI)"]
        MatchTimer["StepIngredientMatcher & MultiTimerEngine"]
    end

    subgraph MR["Full-Space MR 厨房舞台 (KitchenMRStage)"]
        Stage["StageStyle.Mixed + UpperLimbRenderMode.Visible"]
        WallOrHover["挂墙独立开关 (开启自动贴墙 / 关闭自由悬停) + 主面板 (步骤/食材切换)"]
        Clocks["可展开 2D 空间闹钟图标 (96.dp <-> 292.dp, 1~4 路) + OBJECT 音效"]
        Gestures["HandTrackingProvider + HMDTrackingProvider -> 40Hz KitchenHandGestureEngine -> 腕上计时 HUD / 左右手大拇指"]
    end

    Home --> Screens
    Home --> LeftWing
    Home --> RightWing
    Screens <--> Session
    LeftWing <--> Session
    RightWing <--> Session
    Session <--> Bili
    Session <--> LLM
    Session <--> MatchTimer
    Session <--> MR
    Stage --> WallOrHover
    Stage --> Clocks
    Stage --> Gestures
```

<details>
<summary><b>展开查看完整仓库目录结构与核心模块说明</b></summary>

```text
Cookspace/
├── README.md                                # 项目总览与快速开始
├── HANDOVER.md                              # 工程交接手册
├── CLAUDE.md                                # AI 协作架构约束速览
├── design/assets/app-icon/                  # 启动图标原图与预览图
├── docs/images/                             # README 实机截图与素材
└── app/src/
    ├── main/
    │   ├── AndroidManifest.xml              # Spatial 容器参数与 HAND_TRACKING / SPATIAL_DATA 权限（无麦克风权限）
    │   ├── assets/
    │   │   └── recipe_covers/*.jpg          # 8 张离线备用高清菜品封面
    │   └── java/com/pico/cookassistant/
    │       ├── Main.kt                      # Shared Space 容器与 Full-Space MR Stage 入口
    │       ├── content/HomePage.kt          # 主空间壳层（3 栏 TabBar + 左右 14° Subwindow + 撤销条）
    │       ├── audio/AlertSoundPlayer.kt    # 44.1kHz PCM 音频合成 + SpatialAudioMode.OBJECT
    │       ├── data/local/                  # LocalRecipeStore & SampleRecipes
    │       ├── data/remote/                 # BilibiliGuideClient / LlmRecipeClient / WebRecipeParser
    │       ├── domain/                      # 模型、StepIngredientMatcher、CookingScheduler、MultiTimerEngine
    │       ├── mr/                          # KitchenHandGestureEngine & PlaneSnapEngine
    │       ├── ui/CookingSession.kt         # 单菜状态中心 CookingStateHolder（含暂离、出锅、撤销）
    │       ├── ui/theme/KitchenTheme.kt     # 明/暗双主题色板、动态染色玻璃与矢量图标
    │       ├── ui/components/               # AppOnboardingSheet、MediaWidgets、TimerSidebarPanel、CookingStateOverlays、KitchenWindowBarActions
    │       ├── ui/mr/KitchenMRStage.kt      # Full-Space MR 舞台（2D 空间闹钟、挂墙开关、腕上计时 HUD）
    │       └── ui/screens/                  # 3 个主 Tab 页：RecipeHub / CookingGuide / Settings + 独立左翼 KitchenPrepWingCabin
    └── test/java/com/pico/cookassistant/    # 8 个测试集共 30 条纯 JVM 单元测试
        ├── domain/StepIngredientMatcherTest.kt
        ├── domain/timer/MultiTimerEngineTest.kt
        ├── mr/KitchenHandGestureEngineTest.kt
        ├── mr/VoiceAndPlaneSnapTest.kt
        ├── ui/AppOnboardingTest.kt
        └── ...
```

</details>

---

## 🚀 快速开始与版本发布

### 1. 直接下载 Release 安装包（推荐终端用户）
前往本仓库 **Releases (`v1.0.0`)** 下载已签名的发布版安装包 `Cookspace-v1.0.0-release.apk`，连接 PICO 头显或通过头显文件管理器直接安装：
```powershell
pico-cli device list
pico-cli app install Cookspace-v1.0.0-release.apk --device <DEVICE_ID> -r -g
pico-cli app launch com.pico.cookassistant --activity .platform.LaunchActivity --device <DEVICE_ID>
```
*(若使用标准 Android ADB，可执行 `adb install -r -g Cookspace-v1.0.0-release.apk`。)*

### 2. 从源码构建（开发者）
- **JDK**：Java 11+（推荐 JDK 17 / 21）
- **Android SDK**：API `35`（`minSdk = 35`，`compileSdk = 35`，`arm64-v8a`）
- **Maven 源**：`settings.gradle.kts` 已内置 Google、MavenCentral 与火山引擎 Maven 仓库（用于拉取 `com.pico.spatial:bom:6.3.4`）。
- 在项目根目录新建 `local.properties`（已被 `.gitignore` 忽略）配置本机 Android SDK 路径：
  ```properties
  sdk.dir=C\:\\Users\\<YourUser>\\AppData\\Local\\Android\\Sdk
  ```
- 运行全部单元测试并打包 Release / Debug APK：
```powershell
.\gradlew.bat testDebugUnitTest assembleRelease assembleDebug
```
> - 内置 **8 个测试集共 30 条纯 JVM 单元测试**（涵盖全应用首次引导、坐姿/防误触手势状态机、左手大拇指上一步/右手大拇指下一步/抬腕看表计时、B 站章节与 JSON 清洗、步内食材提取、平面吸附、多路计时器等），无需连接头显即可秒级回归。
> - 若根目录提供 `keystore.properties`（已被 `.gitignore` 忽略），`assembleRelease` 将自动启用正式 V1+V2+V3 证书签名；未提供时自动回退至本地调试签名，确保开源克隆后即可零配置编译。

### 3. 配置大模型 API Key（重要）
> 为保证仓库安全，代码库已将 `DEFAULT_DEEPSEEK_API_KEY` 置空为 `""`，仓库内**零硬编码密钥**，也未提交任何签名 `.jks` 或 `keystore.properties`。

安装启动后切至底部 **「设置」** 页，选择服务商预设并粘贴你的 API Key（支持一键从剪贴板读取，配置仅保存在头显本地 `SharedPreferences`）即可开启 AI 菜谱拆解、硬件时长重校准与步骤副厨问答。

---

## 📚 交接与开发文档

- [**HANDOVER.md**](./HANDOVER.md)：工程交接手册，包含架构细节、模块职责索引、真机调试命令及 PICO Spatial SDK 避坑记录。
- [**CLAUDE.md**](./CLAUDE.md)：面向 AI 编程助手的快速架构与约束参考。
