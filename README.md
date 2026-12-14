# CookAssistant · PICO 厨房空间助手

> 基于 **PICO OS 6 Spatial SDK 6.3.4** 打造的混合现实（MR）与空间计算厨房烹饪助手（包名：`com.pico.cookassistant`）。

---

## 核心特性

- **Shared Space 原生 3D 毛玻璃主空间**
  - 采用 PICO SpatialUI 原生容器架构（`DefaultWindowContainer`、`TabBar`、右侧 `14°` 倾斜 `Subwindow` 备忘/计时舱、底部 `Toolbar`），支持明/暗双主题自适应对比度及随菜品主色调动态染色的玻璃高光质感。
- **真实 B 站视频菜谱 + AI 副厨引擎**
  - 内置 4 道百万播放量 B 站热门家常视频教程，支持实时搜索与 BV 号/短链导入、真实 MP4 流解析播放（45 分钟缓存 TTL 与失效自动重签）、本步 A-B 片段循环与 `0.75x ~ 1.5x` 变速。
  - 支持接入 **DeepSeek / 通义千问 / 豆包 / OpenAI 兼容接口**，完成营销标题清洗、食材结构化拆解、基于灶具/锅具硬件档案的真实烹饪时长重校准，以及跟做步骤 AI 副厨问答。
- **多菜并行排程与多锅计时**
  - `CookingScheduler` 自动将多道选菜的“主动操作”与“被动等待”穿插排程；`MultiTimerEngine` 支持最多 4 路并行倒计时/超时追踪。
- **Full-Space MR 实景厨房舞台 (`KitchenMRStage`)**
  - `StageStyle.Mixed` 彩色透视 + `UpperLimbRenderMode.Visible` 真实手臂遮挡。
  - 实体优先交互：3D 陶瓷备料碗（`mr_ingredient_bowl.glb`）与 3D 铝制厨房闹钟（`mr_clock_timer.glb`）支持后台无感墙面/台面平面吸附、点击按需展开卡片、PICO 原生角落捏合缩放与 `SpatialAudioMode.OBJECT` 听声辨位响铃。
- **PICO 26 关节裸手防误触手势 & 左手掌心随身表盘**
  - **翻掌表盘**：左手掌心朝向自己保持约 `450ms` 在掌心上方展开随身迷你表盘（上/下步、视频播停、停响/+30s/开计），内置 `380ms` 收起防抖。
  - **隔空切步**：稳态竖大拇指保持 `550ms` 进下一步；抬手五指张开（非捏合、未朝向锅灶）横向挥手切换上/下一步，并附 `1350ms` 防回摆冷却。
  - **拍停/挥停闹钟**：闹钟响铃时靠近 3D 闹钟 `0.17m` 轻拍或隔空挥手即可静音。

---

## 快速开始

### 1. 环境准备
- **JDK**：Java 11+（推荐 JDK 17 / 21）
- **Android SDK**：`compileSdk 35` / `minSdk 35` / `targetSdk 35`（`arm64-v8a`）
- **SDK 路径配置**：在项目根目录 `local.properties`（已被 `.gitignore` 忽略）填写本地 Android SDK 路径：
  ```properties
  sdk.dir=C\:\\Users\\<YourUser>\\AppData\\Local\\Android\\Sdk
  ```
- **API Key 配置**：开源/交接版本已清空默认内置 Key（`DEFAULT_DEEPSEEK_API_KEY = ""`）。应用安装启动后，在底部切换至 **「设置」** 页填写你的 DeepSeek 或其他 OpenAI 兼容接口 Key 即可启用 AI 功能。

### 2. 编译与单元测试
```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

### 3. 安装与启动到 PICO 真机
```powershell
pico-cli device list
pico-cli app install app\build\outputs\apk\debug\app-debug.apk --replace
pico-cli app launch com.pico.cookassistant
```

---

## 工程交接文档

详细的架构说明、模块职责索引、3D 资产清单、权限与避坑记录以及下阶段开发建议，请阅读 [**HANDOVER.md**](./HANDOVER.md)。
