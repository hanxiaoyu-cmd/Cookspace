## Cookspace Spatial Project Architecture & Onboarding Notes

### What This Project Does
**Cookspace (`com.pico.cookassistant`, `v1.0.0`)** is a PICO OS 6 Spatial & Mixed Reality kitchen cooking assistant built on **PICO Spatial SDK `6.3.4`**, **Kotlin `2.1.20`**, and **Android `minSdk 35` / `compileSdk 35`** (`arm64-v8a`) with zero heavy third-party runtime dependencies.

See [README.md](./README.md) for quick start and [HANDOVER.md](./HANDOVER.md) for full technical handover notes.

### Spatial Containers & UI Rules
- **SpatialUI-Only Hard Constraint**: All UI is built strictly with `com.pico.spatial.ui.*` wrapped in `PicoTheme`. `androidx.compose.material` / `material3` / `MaterialTheme` are forbidden.
- **Shared Space (`DefaultWindowContainer`)**: Frosted-glass planar main window (`1120x680 dp`, `materialbackground=1`, `WorldScale.Dynamic`) with 3-tab external floating `TabBar` (`菜谱` / `跟做` / `设置` with `NumberBadge`), bilateral `14°` Y-axis tilted `Subwindow`s (`KitchenPrepWingCabin` left wing + `KitchenSideWingCabin` right wing), and skippable 4-step `AppOnboardingSheet`.
- **Full-Space MR (`Stage` — `KitchenMRStage`)**: Opened with `StageStyle.Mixed` (VST color passthrough) and `UpperLimbRenderMode.Visible` (real hand & forearm occlusion), featuring an explicit `挂墙` toggle (wall-snap vs free hover via `PlaneTrackingManager`), expandable 2D Canvas spatial timer clocks (`96.dp` dial <-> `292.dp` controls, up to 4 slots with `SpatialAudioMode.OBJECT` positional chimes), resizable floating video panel (`45` min stream TTL + auto-refresh), and PICO 26-joint hand-tracking (`KitchenHandGestureEngine`: Left Thumbs-Up = Prev Step, Right Thumbs-Up = Next Step / Silence Alarm, Raised Wrist Glance = Adjustable Wrist Timer HUD).

### Key Files
- `app/src/main/java/com/pico/cookassistant/Main.kt`: Declares `DefaultWindowContainer` and `KitchenMRStage`.
- `app/src/main/java/com/pico/cookassistant/ui/CookingSession.kt`: Shared reactive state holder across Shared Space and Full-Space MR.
- `app/src/main/java/com/pico/cookassistant/data/remote/`: `BilibiliGuideClient.kt`, `WebRecipeParser.kt`, `LlmRecipeClient.kt`, `HttpJsonHelper.kt`.
- `app/src/main/java/com/pico/cookassistant/domain/`: `CookingScheduler.kt` (zero-active-overlap parallel scheduler) and `MultiTimerEngine.kt` (monotonic multi-pot countdown/overtime engine).
- `app/src/main/java/com/pico/cookassistant/audio/AlertSoundPlayer.kt`: 44.1kHz PCM chord synthesizer + `SpatialAudioTrackExtension` (`AMBIENT` & 3D `OBJECT`).
- `app/src/main/java/com/pico/cookassistant/mr/KitchenHandGestureEngine.kt` & `PlaneSnapEngine.kt`: Pure-JVM 26-joint anti-false-trigger gesture/palm-HUD state machine and plane snapping geometry.
- `app/src/main/java/com/pico/cookassistant/ui/mr/KitchenMRStage.kt`: Full-Space MR kitchen workbench, 3D rigs, and 40Hz ECS hand-tracking bridge.

### Build, Test, and Run
```powershell
.\gradlew.bat testDebugUnitTest assembleRelease assembleDebug
pico-cli app install app\build\outputs\apk\release\app-release.apk --replace
pico-cli app launch com.pico.cookassistant
```
