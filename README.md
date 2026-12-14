<div align="center">

<img src="./design/assets/app-icon/icon_preview.png" alt="CookAssistant App Icon" width="116" />

# CookAssistant · PICO 厨房空间助手

**专为 PICO OS 6 打造的混合现实（MR）与裸手交互厨房烹饪助手**

<p>
  <img src="https://img.shields.io/badge/PICO_Spatial_SDK-6.3.4-0078D4?style=flat-square&logo=android&logoColor=white" alt="PICO Spatial SDK 6.3.4" />
  <img src="https://img.shields.io/badge/Kotlin-2.1.20-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.1.20" />
  <img src="https://img.shields.io/badge/Android_API-35_(arm64--v8a)-3DDC84?style=flat-square" alt="Android API 35" />
  <img src="https://img.shields.io/badge/Hand_Tracking-26_Joint_Robust-FF7A18?style=flat-square" alt="26-Joint Hand Tracking" />
  <img src="https://img.shields.io/badge/Unit_Tests-19_Passed-2EA043?style=flat-square" alt="19 Unit Tests Passed" />
</p>

<p>
  <a href="#-实机画面与-3d-器具展示">实机展示</a> •
  <a href="#-核心能力矩阵">核心亮点</a> •
  <a href="#-实战使用示例">实战示例</a> •
  <a href="#-裸手防误触手势速查">手势交互</a> •
  <a href="#-系统架构与-mr-空间布局">系统架构</a> •
  <a href="#-快速开始">快速开始</a> •
  <a href="./HANDOVER.md">工程交接文档</a>
</p>

</div>

---

## 📖 项目简介

**CookAssistant**（`com.pico.cookassistant`）把 B 站真实美食视频教程、大模型（DeepSeek / 通义千问 / 豆包 / OpenAI 兼容接口）厨房火候拆解、多菜并行排程，以及 PICO OS 6 的 **VST 彩色透视 MR 实景 + 26 关节裸手追踪** 融为一体：

- **备菜时**：在 Shared Space 原生 3D 毛玻璃主空间搜菜、生成多菜零冲突备料清单，按菜品主色自动切换界面光影质感。
- **下厨时**：一键切入 Full-Space MR 厨房舞台，视频浮窗 + 3D 陶瓷备料碗 + 3D 铝制厨房闹钟吸附于真实墙面与灶台；双手沾油沾水时，只需**左手翻掌**唤出掌心迷你表盘，或用**竖大拇指 / 隔空挥手 / 轻拍闹钟**完成全部控制。

---

## 📸 实机画面与 3D 器具展示

### 1. PICO OS 6 真机空间实拍（Shared Space 3D 毛玻璃大厅）

> 真实真机截屏展示：主面板采用 PICO OS 6 原生透光毛玻璃材质（`materialbackground=1`），上方外挂悬浮 `TabBar`，右侧搭配 `14°` Y 轴倾斜 `Subwindow` 今日菜单/计时舱；默认内置真实 B 站百万播放家常教程。

<div align="center">
  <img src="./docs/images/pico_spatial_home.png" alt="PICO OS 6 Shared Space 3D Frosted Glass Home" width="88%" />
</div>

<br />

### 2. MR 实景台面 3D 实体道具（实体优先 · 按需展开）

> 进入 `KitchenMRStage` 后，文字清单默认收敛隐藏，仅在灶台/备菜台呈现高精度 3D PBR 道具；**点击或近距互动**才按需展开详情，闹钟响铃伴随 `SpatialAudioMode.OBJECT` 空间定位声效。

<table>
  <tr>
    <td width="50%" align="center">
      <img src="./docs/images/mr_prop_bowl.jpg" alt="3D Ceramic Ingredient Bowl" width="82%" />
      <br />
      <h4>🥣 3D 日式陶瓷备料碗 (<code>mr_ingredient_bowl.glb</code>)</h4>
      <p align="left">
        • <b>台面吸附</b>：解锁摆位后自动吸附左前方备菜区水平面<br />
        • <b>点击展开</b>：轻点碗身按需弹出可勾选的食材胶囊浮卡<br />
        • <b>防呆同步</b>：与「备料」页勾选状态实时持久化互通
      </p>
    </td>
    <td width="50%" align="center">
      <img src="./docs/images/mr_prop_clock.jpg" alt="3D Aluminum Kitchen Timer Clock" width="82%" />
      <br />
      <h4>⏰ 3D 铝制厨房闹钟 (<code>mr_clock_timer.glb</code>)</h4>
      <p align="left">
        • <b>极简胶囊</b>：平时仅在钟顶显示紧凑 <code>MM:SS</code> 胶囊不遮挡视线<br />
        • <b>响铃联动</b>：到时自动展开调时面板 + 钟体震动 + 空间方位鸣响<br />
        • <b>隔空停闹</b>：手掌靠近钟体 <code>0.17m</code> 轻拍或凌空挥手即停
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
| **空间双容器架构** | Shared Space `1040x700` 毛玻璃主空间 + Full-Space VST 彩色透视 MR 舞台（含真实手部遮挡 `UpperLimbRenderMode.Visible`） | `Main.kt` · `HomePage.kt` · `KitchenMRStage.kt` |
| **B 站真流教程播放器** | 实时搜索 & BV/短链解析、MP4 直链播放、`45` 分钟流缓存 TTL 过期自动 1 次重签、A-B 本步循环、`0.75x ~ 1.5x` 变速、主/MR 双窗口音轨互斥 | `BilibiliGuideClient.kt` · `MediaWidgets.kt` · `CookingSession.kt` |
| **AI 厨房副厨引擎** | 支持 DeepSeek / 通义千问 / 豆包 / OpenAI 兼容接口；自动清洗“保姆级”营销标题、补充精确克数、区分视频剪辑与真实烹调时长、按灶具/锅具硬件重校准 | `LlmRecipeClient.kt` · `RecipeModels.kt` |
| **多菜并行排程 & 计时** | `ACTIVE`（占双手）零重叠与 `PASSIVE`（焖煮/腌制）穿插排程；最多 4 路并行倒计时与超时累计提示 | `CookingScheduler.kt` · `MultiTimerEngine.kt` |
| **26 关节裸手 & 掌心表盘** | 后台 `DataListener` + `40Hz` 直接驱动 ECS 零重组渲染；翻掌展开随身迷你表盘、竖大拇指进下一步、抬手横挥切步、靠近闹钟拍停 | `KitchenHandGestureEngine.kt` · `KitchenMRStage.kt` |
| **双主题自适应光学玻璃** | 基于 `isSystemInDarkTheme()` 自动切换深墨/高亮文本色板，兼顾 PICO OS 6 浅色毛玻璃与深色环境下可读性 | `KitchenTheme.kt` |

---

## 🎯 实战使用示例

### 示例 1：一分钟开灶全流程（搜 B 站 → 智能备料 → 进入 MR）

1. **搜菜 / 导菜**：在「菜谱」页输入关键词（如 `宫保鸡丁`）或直接粘贴 B 站链接（如 `https://www.bilibili.com/video/BV1MfpwzcEKA` 或 `b23.tv` 短链）。
   - 系统自动通过 `BilibiliGuideClient` 拉取简介时间戳与采样字幕；若在「设置」中配置了大模型 Key，则由 `LlmRecipeClient` 清洗标题并拆解为 5~8 个结构化步骤。
2. **加入今日菜单 & 核对备料**：点击右上角圆形勾选把菜品加入右侧 `14°` 侧翼清单，切到「备料」页勾选已准备好的主料、配料和调料。
3. **点击底部「MR 实景」**：即使忘了提前选菜，系统也会通过 `ensureActiveRecipeForMr()` 自动为你载入首道热门教程，并将步骤浮窗、B 站同步视频、3D 备料碗与 3D 闹钟投影到你的厨房实景空间中。

---

### 示例 2：多菜并行排程（`红烧肉 + 番茄炒蛋`）

当你在今日清单中同时勾选了耗时长的炖菜（含 `PASSIVE` 被动焖煮）和快手小炒时，`CookingScheduler` 会自动交错生成**零双手冲突**的时间线（在「排程」页可一键跳转到每一步对应的时间点与视频章节）：

| 建议时段 | 所属菜品 | 步骤类型 | 厨房并发状态 |
| --- | --- | --- | --- |
| `00:00 ~ 03:00` | 红烧肉 · 焯水炒糖色 | `ACTIVE` 占双手 | 单线专心炒糖色 |
| `03:00 ~ 33:00` | 红烧肉 · 加开水盖盖小火焖炖 | `PASSIVE` 可并行 | **开 30 分钟 3D 闹钟** ⏰ 释放双手 |
| `03:30 ~ 09:30` | 番茄炒蛋 · 切块打蛋 + 热油合炒 | `ACTIVE` 占双手 | 趁红烧肉焖煮空档炒完装盘 ✅ |
| `33:00 ~ 36:00` | 红烧肉 · 大火收汁出锅 | `ACTIVE` 占双手 | 闹钟空间方位响铃提示收汁 ✅ |

---

### 示例 3：MR 裸手防误触手势速查

> 面向真实炒菜场景的**防误触稳健模式（Robust Mode）**：所有手势内置速度门限、掌心朝向约束与冷却时间，日常颠勺、切菜、抓取面板都不会误触发。

| 你想做的操作 | 推荐动作与防误触条件 | 反馈效果 |
| --- | --- | --- |
| **唤出左手随身表盘** | 左手五指自然张开、**掌心朝向自己**并保持约 **`0.45s`** | 掌心上方平滑弹出随身迷你表盘（含 `上步` / `下步` / `视频播停` / `停响·+30s·开计`），转开手腕延迟 `0.38s` 后自动收起 |
| **进入下一步** | 举手比稳态 **竖大拇指**（手速 `< 0.35 m/s`）保持 **`0.55s`**；或抬手五指张开（非捏合、掌心不朝下）**向左明显挥手 `>= 0.22m`** | 视线下方胶囊展示实时进度条，完成后触发步骤切换与 `SpatialSoundEffect.StateSuccess` 音效，进入 `1.35s` 防回摆冷却 |
| **回到上一步** | 抬手五指张开（非捏合、掌心不朝下）**向右明显挥手 `>= 0.22m`** | 切回上一步并同步回跳视频章节进度，进入 `1.35s` 冷却 |
| **闹钟响铃静音** | **方式 A**：手掌伸近响铃的 3D 闹钟 **`0.17m`** 内直接“轻拍”<br />**方式 B**：在前方视野内对准空气快速横挥或向下轻拍（`>= 0.17m`） | 立即静音确认该闹钟（`闹钟已停`），若掌心表盘开着也可直接点「停响」 |

---

### 示例 4：大模型配置、硬件校准与手势引擎调用

在 App「设置」页可随时切换模型或标注当前真实厨具（**燃气明火 / 2100W 电磁炉 / 小功率卡式炉** × **熟铁炒锅 / 不粘锅 / 砂锅铸铁锅 / 蒸锅**），AI 会保留菜品本身所需火候，仅针对你的硬件导热效率重新估算每一步真实秒数。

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
// 1. 直接同步左手掌心随身表盘的可见性与 6DoF 世界朝向（不触发 Compose 重组）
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
    subgraph Shared["Shared Space 主空间 (DefaultWindowContainer)"]
        Home["HomePage 壳层 · TabBar · 底部 Toolbar"]
        Screens["菜谱库 · 备料清单 · 分步跟做 · 并行排程 · 设置"]
        Wing["右侧 14° 倾斜 Subwindow (今日菜单 / 多锅计时舱)"]
    end

    Session["CookingStateHolder (全局响应式状态 + 45m 流缓存 + 持久化)"]

    subgraph Data["远端解析与领域引擎"]
        Bili["BilibiliGuideClient (搜菜 / 章节 / MP4 真流)"]
        LLM["LlmRecipeClient (DeepSeek / Qwen / 豆包 / OpenAI)"]
        Sched["CookingScheduler & MultiTimerEngine"]
    end

    subgraph MR["Full-Space MR 厨房舞台 (KitchenMRStage)"]
        Stage["StageStyle.Mixed + UpperLimbRenderMode.Visible"]
        Props["3D 陶瓷备料碗 (.glb) & 1~4 路 3D 闹钟 (.glb) + OBJECT 音效"]
        Gestures["HandTrackingProvider + HMDTrackingProvider -> 40Hz KitchenHandGestureEngine -> 左手掌心 HUD"]
    end

    Home --> Screens
    Home --> Wing
    Screens <--> Session
    Wing <--> Session
    Session <--> Bili
    Session <--> LLM
    Session <--> Sched
    Session <--> MR
    Stage --> Props
    Stage --> Gestures
```

<details>
<summary><b>展开查看完整仓库目录结构与核心模块说明</b></summary>

```text
pico-kitchen/
├── README.md                                # 项目总览与快速开始
├── HANDOVER.md                              # 完整工程交接文档（强烈建议接手必读）
├── CLAUDE.md                                # AI 协作架构约束速览
├── design/assets/app-icon/                  # 启动图标原图与预览图
├── docs/images/                             # README 实机截图与 3D 渲染素材
└── app/src/
    ├── main/
    │   ├── AndroidManifest.xml              # Spatial 容器参数与 HAND_TRACKING / SPATIAL_DATA 权限
    │   ├── assets/
    │   │   ├── mr_clock_timer.glb           # 3D 铝制厨房定时器模型
    │   │   ├── mr_ingredient_bowl.glb       # 3D 日式陶瓷备料碗模型
    │   │   └── recipe_covers/*.jpg          # 8 张离线备用高清菜品封面
    │   └── java/com/pico/cookassistant/
    │       ├── Main.kt                      # Shared Space 容器与 Full-Space MR Stage 入口
    │       ├── content/HomePage.kt          # 主空间外挂导航壳层
    │       ├── audio/AlertSoundPlayer.kt    # 44.1kHz PCM 音频合成 + SpatialAudioMode.OBJECT
    │       ├── data/local/                  # LocalRecipeStore & SampleRecipes
    │       ├── data/remote/                 # BilibiliGuideClient / LlmRecipeClient / WebRecipeParser
    │       ├── domain/                      # 模型、CookingScheduler、MultiTimerEngine
    │       ├── mr/                          # KitchenHandGestureEngine & PlaneSnapEngine
    │       ├── ui/CookingSession.kt         # 状态中心 CookingStateHolder
    │       ├── ui/theme/KitchenTheme.kt     # 明/暗双主题色板、动态染色玻璃与矢量图标
    │       ├── ui/components/               # MediaWidgets (视频播放) & TimerSidebarPanel
    │       ├── ui/mr/KitchenMRStage.kt      # Full-Space MR 舞台实现
    │       └── ui/screens/                  # RecipeHub / PrepChecklist / CookingGuide / Timers / Settings
    └── test/java/com/pico/cookassistant/    # 6 个测试集共 19 条纯 JVM 单元测试
```

</details>

---

## 🚀 快速开始

### 1. 环境准备
- **JDK**：Java 11+（推荐 JDK 17 / 21）
- **Android SDK**：API `35`（`minSdk = 35`，`compileSdk = 35`，`arm64-v8a`）
- **Maven 源**：`settings.gradle.kts` 已内置 Google、MavenCentral 与火山引擎 Maven 仓库（用于拉取 `com.pico.spatial:bom:6.3.4`）。
- 在项目根目录新建 `local.properties`（已被 `.gitignore` 忽略）配置本机 Android SDK 路径：
  ```properties
  sdk.dir=C\:\\Users\\<YourUser>\\AppData\\Local\\Android\\Sdk
  ```

### 2. 运行单元测试与打包 APK
```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```
> 内置 6 个测试集共 **19 条纯 JVM 单元测试**（涵盖手势防误触状态机、B 站章节/JSON 清洗、多菜并行排程、平面吸附、多锅计时器等），无需连接头显即可秒级回归。

### 3. 安装与启动到 PICO 头显
```powershell
pico-cli device list
pico-cli app install app\build\outputs\apk\debug\app-debug.apk --replace
pico-cli app launch com.pico.cookassistant
```

### 4. 配置大模型 API Key（重要）
> 为保证仓库安全，开源/交接分支已将 `DEFAULT_DEEPSEEK_API_KEY` 置空，代码库内**零硬编码密钥**。

安装启动后切至底部 **「设置」** 页，选择服务商预设并填入你的 API Key（配置仅保存在头显本地 `SharedPreferences`）即可开启 AI 菜谱拆解、硬件时长重校准与步骤副厨问答。

---

## 📚 交接与开发文档

- [**HANDOVER.md**](./HANDOVER.md)：完整工程交接手册，包含架构细节、全部类职责索引、3D 资产打包规则、真机调试命令（`pico-cli` 查崩溃/空间抓图）、PICO Spatial SDK 关键避坑记录（如严禁对高频手部流 `collectAsState`、禁止引入 Material 组件等）以及下阶段演进建议。
- [**CLAUDE.md**](./CLAUDE.md)：面向 AI 编程助手的快速架构与约束参考。
