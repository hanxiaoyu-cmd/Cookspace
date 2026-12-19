(() => {
  const RECIPES = [
    {
      id: "tomato_egg",
      title: { zh: "番茄炒蛋", en: "Tomato & Egg Stir-Fry" },
      summary: { zh: "B站 237万播 · Fish吃了没", en: "Bilibili 2.37M views · Fish" },
      servings: 2,
      totalSeconds: 360,
      accent: "#e86a33",
      cover: "./assets/previews/dish_tomato.jpg",
      ingredients: [
        { name: "熟透番茄", en: "Ripe Tomatoes", amount: "2个 (320g)" },
        { name: "鸡蛋", en: "Eggs", amount: "3枚" },
        { name: "小葱", en: "Scallion", amount: "15g" },
        { name: "食盐", en: "Salt", amount: "3g" },
        { name: "白糖", en: "Sugar", amount: "4g" },
        { name: "食用油", en: "Cooking Oil", amount: "25ml" },
      ],
      steps: [
        {
          title: { zh: "番茄切块与打蛋", en: "Dice Tomatoes & Whisk Eggs" },
          desc: { zh: "番茄去蒂切滚刀块（留少许碎丁更易出沙）；鸡蛋加 1g 盐与少许清水搅打起泡。", en: "Cut tomatoes into wedges with a few small pieces for rich sauce; whisk eggs with 1g salt and splash of water." },
          tip: { zh: "切番茄时手指内扣护指，避免汁水打滑。", en: "Curl fingertips inward when slicing juicy tomatoes." },
          heat: { zh: "无火备菜", en: "Prep" },
          range: "00:00 – 01:25",
          seconds: 120,
        },
        {
          title: { zh: "热油滑炒嫩蛋", en: "Quick-Scramble Eggs" },
          desc: { zh: "热锅宽油大火倒入蛋液，凝固后大块推散至八成熟立即盛出。", en: "Pour whisked eggs into hot oil over high heat, push into fluffy curds until 80% set, then remove." },
          tip: { zh: "蛋液下锅前确保锅底无明水，避免热油飞溅。", en: "Dry the pan completely before heating oil to prevent splatter." },
          heat: { zh: "大火", en: "High Heat" },
          range: "01:25 – 02:45",
          seconds: 60,
        },
        {
          title: { zh: "煸炒番茄出红沙", en: "Simmer Tomato Sauce" },
          desc: { zh: "底油爆香葱白下番茄块，加 2g 盐中火轻压炒出浓稠红油沙汁。", en: "Stir-fry scallions and tomatoes with 2g salt on medium heat, gently pressing until glossy and pulpy." },
          tip: { zh: "加盐翻炒出沙时留意锅边温度，避免干烧焦糊。", en: "Keep an eye on pan edges so the reduction does not scorch." },
          heat: { zh: "中火", en: "Medium" },
          range: "02:45 – 04:10",
          seconds: 120,
        },
        {
          title: { zh: "合炒裹汁出锅", en: "Fold & Plate" },
          desc: { zh: "倒回滑蛋加白糖提鲜，大火翻炒 25 秒裹满茄汁，撒葱花装盘。", en: "Return eggs with sugar, toss on high heat for 25s to coat evenly, finish with scallions." },
          tip: { zh: "合炒时间控制在 25 秒内，关火再盛盘防烫。", en: "Keep the final toss under 25 seconds and turn off heat before plating." },
          heat: { zh: "大火", en: "High Heat" },
          range: "04:10 – 05:06",
          seconds: 60,
        },
      ],
    },
    {
      id: "braised_pork",
      title: { zh: "红烧肉", en: "Braised Pork Belly" },
      summary: { zh: "B站 231万播 · 村驴", en: "Bilibili 2.31M views · Cunlv" },
      servings: 3,
      totalSeconds: 2760,
      accent: "#d94f3d",
      cover: "./assets/previews/dish_pork.jpg",
      ingredients: [
        { name: "精品五花肉", en: "Pork Belly", amount: "500g" },
        { name: "生姜", en: "Ginger", amount: "20g" },
        { name: "大葱", en: "Scallion", amount: "30g" },
        { name: "八角桂皮香叶", en: "Star Anise & Spices", amount: "各1份" },
        { name: "老冰糖", en: "Rock Sugar", amount: "25g" },
        { name: "生抽 / 老抽", en: "Soy Sauces", amount: "30ml / 10ml" },
        { name: "花雕料酒", en: "Cooking Wine", amount: "30ml" },
      ],
      steps: [
        {
          title: { zh: "五花肉切块干煸出油", en: "Render Pork Belly" },
          desc: { zh: "五花肉切 3cm 见方大块，冷锅不放油中小火煸炒至表面微焦、逼出多余油脂后盛出。", en: "Cube pork into 3cm pieces and render slowly in a dry pan until lightly browned." },
          tip: { zh: "冷锅煸肉出油时用长柄锅铲，防止油脂迸溅。", en: "Use a long spatula while rendering to avoid popping oil." },
          heat: { zh: "中小火", en: "Med-Low" },
          range: "00:00 – 00:42",
          seconds: 300,
        },
        {
          title: { zh: "炒琥珀糖色上色", en: "Caramelize Rock Sugar" },
          desc: { zh: "留少许底油小火炒化冰糖至枣红冒细密小泡，倒入五花肉翻匀裹上红亮糖色。", en: "Melt rock sugar on low heat until amber foam forms, then toss pork to glaze evenly." },
          tip: { zh: "炒糖色全程保持最小火，冒大泡变苦前迅速下肉。", en: "Stay on lowest heat; add pork before bubbles turn dark and bitter." },
          heat: { zh: "小火", en: "Low Heat" },
          range: "00:42 – 01:18",
          seconds: 180,
        },
        {
          title: { zh: "加开水小火慢焖入味", en: "Slow Braise" },
          desc: { zh: "加葱姜香料、生抽老抽与料酒翻香，冲入没过肉块的开水，盖盖转小火慢炖 35 分钟。", en: "Add aromatics and soy sauces, submerge in boiling water, cover and braise gently for 35 min." },
          tip: { zh: "务必冲入开水防肉质回缩，中途留意勿烧干糊底。", en: "Always add boiling water so pork stays tender." },
          heat: { zh: "小火", en: "Simmer" },
          range: "01:18 – 01:55",
          seconds: 2100,
        },
        {
          title: { zh: "大火收浓红亮酱汁", en: "Reduce Glaze" },
          desc: { zh: "挑出香料，转大火不停翻拌收至酱汁浓稠挂肉，亮油出锅。", en: "Remove spices and reduce over high heat until glossy glaze coats each cube." },
          tip: { zh: "收汁糖分高易粘锅，需连续轻推锅底并避开热蒸汽。", en: "Stir constantly during high-sugar reduction to prevent sticking." },
          heat: { zh: "大火", en: "High Heat" },
          range: "01:55 – 02:20",
          seconds: 180,
        },
      ],
    },
    {
      id: "cola_wings",
      title: { zh: "可乐鸡翅", en: "Cola Chicken Wings" },
      summary: { zh: "B站 208万播 · 阿白厨房", en: "Bilibili 2.08M views · Abai" },
      servings: 2,
      totalSeconds: 1080,
      accent: "#d97706",
      cover: "./assets/previews/dish_wings.jpg",
      ingredients: [
        { name: "鸡中翅", en: "Chicken Wings", amount: "10只 (450g)" },
        { name: "可口可乐", en: "Cola", amount: "330ml" },
        { name: "姜片葱段", en: "Ginger & Scallion", amount: "25g" },
        { name: "生抽", en: "Light Soy Sauce", amount: "25ml" },
        { name: "老抽", en: "Dark Soy Sauce", amount: "5ml" },
        { name: "料酒", en: "Cooking Wine", amount: "15ml" },
      ],
      steps: [
        {
          title: { zh: "改刀冷水焯水去腥", en: "Score & Blanch Wings" },
          desc: { zh: "鸡翅背面划两刀，冷水下锅加葱姜料酒煮沸撇沫，捞出温水洗净控干。", en: "Score wings, blanch from cold water with ginger/wine, rinse warm and pat dry." },
          tip: { zh: "焯水后用温水洗净并彻底控干，避免下锅煎时炸油。", en: "Dry wings well before pan-frying to avoid oil splash." },
          heat: { zh: "大火", en: "High Heat" },
          range: "00:00 – 00:48",
          seconds: 240,
        },
        {
          title: { zh: "两面煎至金黄焦香", en: "Pan-Sear Golden" },
          desc: { zh: "少许底油下鸡翅中小火慢煎，将两面鸡皮煎至微焦金黄。", en: "Sear both sides over medium-low heat until crisp and golden." },
          tip: { zh: "鸡翅下锅后先静置定型再翻面，避免粘锅破皮。", en: "Let skin set before flipping so it releases cleanly." },
          heat: { zh: "中小火", en: "Med-Low" },
          range: "00:48 – 01:36",
          seconds: 180,
        },
        {
          title: { zh: "倒可乐盖盖焖煮", en: "Braise in Cola" },
          desc: { zh: "加生抽、老抽翻匀，倒入整听可乐没过鸡翅，中火盖盖焖煮 8 分钟。", en: "Season with soy sauces, pour in cola, cover and simmer for 8 minutes." },
          tip: { zh: "盖盖焖煮时留意锅盖边溢沫，防止汤汁扑锅。", en: "Watch lid edges for bubbling foam during simmering." },
          heat: { zh: "中火", en: "Medium" },
          range: "01:36 – 02:18",
          seconds: 480,
        },
        {
          title: { zh: "大火收汁挂亮釉", en: "Glaze & Serve" },
          desc: { zh: "揭盖转大火翻拌收汁至浓稠冒泡、鸡翅红亮裹釉后装盘。", en: "Uncover and reduce until syrupy cola glaze shines over every wing." },
          tip: { zh: "可乐含糖收汁极快，气泡密集即刻不停翻拌防糊。", en: "Cola caramelizes quickly — stir nonstop once bubbles thicken." },
          heat: { zh: "大火", en: "High Heat" },
          range: "02:18 – 02:51",
          seconds: 180,
        },
      ],
    },
    {
      id: "yuxiang_pork",
      title: { zh: "鱼香肉丝", en: "Yu-Xiang Shredded Pork" },
      summary: { zh: "B站 111万播 · 村驴", en: "Bilibili 1.11M views · Cunlv" },
      servings: 2,
      totalSeconds: 540,
      accent: "#c25e32",
      cover: "./assets/previews/dish_yuxiang.jpg",
      ingredients: [
        { name: "猪里脊肉", en: "Pork Tenderloin", amount: "250g" },
        { name: "青椒胡萝卜", en: "Pepper & Carrot", amount: "各半个" },
        { name: "水发木耳", en: "Wood Ear Mushroom", amount: "50g" },
        { name: "葱姜蒜末", en: "Aromatics", amount: "25g" },
        { name: "郫县豆瓣酱", en: "Pixian Doubanjiang", amount: "1大勺" },
        { name: "陈醋白糖生抽", en: "Sauce Base", amount: "2勺/2勺/1.5勺" },
      ],
      steps: [
        {
          title: { zh: "肉丝上浆与调鱼香汁", en: "Velvet Pork & Mix Sauce" },
          desc: { zh: "里脊切丝加少许盐、生抽、水淀粉抓匀封油；另取碗调匀生抽、陈醋、白糖与淀粉。", en: "Velvet shredded pork with soy/starch; mix vinegar, sugar, soy sauce, and starch in a bowl." },
          tip: { zh: "切胡萝卜与木耳丝时保持砧板干燥防滑，手指内扣。", en: "Keep cutting board dry when julienning firm vegetables." },
          heat: { zh: "无火备菜", en: "Prep" },
          range: "00:00 – 00:42",
          seconds: 210,
        },
        {
          title: { zh: "滑散肉丝变色盛出", en: "Velvet-Fry Pork" },
          desc: { zh: "热锅凉油中火下肉丝迅速滑散，变白断生后立即盛出保持嫩滑。", en: "Quickly loosen pork in cool oil over medium heat until pale, then transfer out." },
          tip: { zh: "凉油滑肉不易粘锅，下锅后迅速滑散防结团。", en: "Cool oil prevents sticking and keeps meat silky." },
          heat: { zh: "中火", en: "Medium" },
          range: "00:42 – 01:16",
          seconds: 90,
        },
        {
          title: { zh: "炒香豆瓣与配菜丝", en: "Fry Chili Paste & Veggies" },
          desc: { zh: "底油小火炒出豆瓣酱红油，下葱姜蒜末爆香，倒入配菜丝大火翻炒断生。", en: "Bloom chili bean paste gently, add aromatics, then stir-fry shredded veggies on high heat." },
          tip: { zh: "豆瓣酱需小火炒出红油防焦苦，配菜丝下锅后再转大火。", en: "Keep heat low for doubanjiang so it releases red oil cleanly." },
          heat: { zh: "大火", en: "High Heat" },
          range: "01:16 – 01:52",
          seconds: 150,
        },
        {
          title: { zh: "合炒烹入鱼香碗汁", en: "Toss with Yu-Xiang Sauce" },
          desc: { zh: "倒回肉丝，搅匀碗汁沿锅边淋入，大火快速翻炒均匀挂芡出锅。", en: "Return pork, swirl in stirred sauce around pan rim, toss rapidly until glossy." },
          tip: { zh: "下锅前先搅匀碗底沉淀淀粉，沿锅边烹入防热气扑面。", en: "Re-stir settled starch before pouring along the wok edge." },
          heat: { zh: "大火", en: "High Heat" },
          range: "01:52 – 02:17",
          seconds: 90,
        },
      ],
    },
  ];

  const I18N = {
    zh: {
      navSim: "空间模拟器",
      navGallery: "实机画廊",
      navGestures: "裸手交互",
      navAudio: "声效与火候",
      navTech: "技术架构",
      audioOff: "厨房音效 · 静音",
      audioOn: "厨房音效 · 开启",
      heroBadge: "PICO SPACE PROGRAM · ANDROID SPATIAL SDK 6.3.4 · v1.0",
      heroSubtitle: "MR 实景厨房空间烹饪助手",
      heroDesc: "专为 PICO OS 6 打造的混合现实与纯裸手交互厨房助手。解决下厨双手沾水沾油、频繁低头看手机与多步骤计时易忘的痛点：14° 双侧备料计时翼、全空间 VST 灶台悬窗、左右拇指切步与抬腕看表计时。",
      heroCtaSim: "体验空间模拟器",
      heroCtaMr: "切换 MR 实景舞台",
      heroHint: "移动光标可扰动温暖灶台光晕与水雾粒子 · 点击右侧海报可全屏预览",
      zoomHint: "点击放大海报",
      simKicker: "INTERACTIVE SPATIAL SIMULATOR",
      simTitle: "交互式 MR 厨房空间模拟器",
      simLead: "选择任意家常菜切换空间主色调，在线体验 14° 双侧翼、备料勾选、实时倒计时、抬腕 HUD 与全空间 VST MR 实景舞台。",
      modeShared: "Shared Space · 双侧翼",
      modeMr: "Full-Space · MR 实景",
      wingPrepTitle: "备料清单",
      wingTimerTitle: "空间计时器",
      enterMrBtn: "进入 MR 实景",
      exitMrBtn: "返回主大厅",
      btnPrev: "← 上一步",
      btnNext: "下一步 →",
      btnLoadTimer: "载入本步定时",
      timerStart: "开始计时",
      timerPause: "暂停计时",
      timerReset: "重置",
      mrVideoTitle: "实操画面 · 挂墙锚定",
      mrWallPinned: "📌 墙面已吸附",
      wristTitle: "⌚ 腕表计时 HUD",
      gestLeft: "左手大拇指 · 上一步",
      gestRight: "右手大拇指 · 下一步",
      gestWrist: "抬腕看表 · 计时 HUD",
      gestMr: "一键切换 MR 实景",
      galleryKicker: "HEADSET CAPTURE GALLERY",
      galleryTitle: "实机掠影 · 真机画面画廊",
      galleryLead: "以下画面均采集自 PICO 头显真机运行态（2560×1440 原始素材），点击任意画幅进入沉浸灯箱预览。",
      gal1Title: "14° 双侧展开翼 · 备料与计时舱",
      gal1Desc: "Shared Space 左右对称 Subwindow，视线轻扫即可掌握全部备菜进度与倒计时",
      gal2Title: "MR 实景厨房舞台 · Full-Space VST",
      gal2Desc: "一键隐藏主窗口，保留不遮挡灶台视线的步骤卡与挂墙视频窗",
      gal3Title: "菜谱详情与食材勾选抽屉",
      gal3Desc: "按主料、配料、调料清晰分层，直接勾选备齐进度",
      gal4Title: "单菜分步视频跟做",
      gal4Desc: "内联视频分段播放、防溅油安全提示与快捷自由定时",
      gal5Title: "灶具档案与 AI 模型设置",
      gal5Desc: "支持燃气/电磁炉校准、多大模型兼容接口与随时重看新手引导",
      gestKicker: "TOUCH-FREE HAND INTERACTION",
      gestTitle: "湿手油手 · 零语音纯裸手交互",
      gestLead: "针对真实厨房油烟嘈杂与双手不便触碰屏幕的环境，摒弃脆弱语音唤醒，用最可靠的裸手姿态完成全部高频操作。",
      audioKicker: "SPATIAL AUDIO & HEAT CALIBRATION",
      audioTitle: "空间提示音 × 灶具火候校准",
      audioLead: "试听由浏览器 Web Audio API 实时合成的厨房空间提醒音景，并在线调整灶具与锅具档案重新测算烹饪耗时。",
      audioCardTitle: "AlertSoundPlayer · 空间方位提醒音",
      activeSoundLabel: "当前试听：",
      snd1Title: "定时到点陶瓷铃",
      snd1Desc: "柔和三音泛音 · 穿透油烟机底噪",
      snd2Title: "超时提醒脉冲音",
      snd2Desc: "双拍节奏警示 · 避免糊锅干烧",
      snd3Title: "裸手拇指切步反馈",
      snd3Desc: "轻巧空间木鱼声 · 盲操作即时确认",
      stoveCardTitle: "灶具 × 锅具档案动态测算",
      stoveCardDesc: "依据热功率与导热效率自动修正当前菜谱与模拟器内各步骤参考时长：",
      stoveTypeLabel: "灶具类型",
      cookwareLabel: "常用锅具",
      calcDishLabel: "当前菜谱预估总时长",
      techKicker: "ENGINEERING ARCHITECTURE",
      techTitle: "PICO Spatial 原生工程架构",
      techLead: "纯 Kotlin + Jetpack Compose 空间声明式架构，已通过 PICO Vibe Lab 云端打包校验并进入审核流程。",
      pipeTitle: "Cookspace v1.0 开源与发布通道",
      pipeDesc: "遵循 Gradle 8.13 + AGP 8.13.2 + JDK 17 规范，零私库、无硬编码密钥，支持一键洁净云端构建。",
      btnRelease: "下载 Release v1.0.0",
      btnBranch: "查看 Vibe Lab 源码分支",
    },
    en: {
      navSim: "Simulator",
      navGallery: "Gallery",
      navGestures: "Gestures",
      navAudio: "Audio & Heat",
      navTech: "Architecture",
      audioOff: "Kitchen Audio · Off",
      audioOn: "Kitchen Audio · On",
      heroBadge: "PICO SPACE PROGRAM · ANDROID SPATIAL SDK 6.3.4 · v1.0",
      heroSubtitle: "Mixed Reality Hands-Free Cooking Assistant",
      heroDesc: "Built for PICO OS 6 with VST passthrough and 26-joint hand tracking: 14° bilateral prep & timer wings, anchored MR kitchen panels, left/right thumbs-up step navigation, and a wrist-glance timer HUD.",
      heroCtaSim: "Launch Spatial Simulator",
      heroCtaMr: "Toggle MR Kitchen Stage",
      heroHint: "Move your cursor to stir warm kitchen bokeh & steam · Click poster to zoom",
      zoomHint: "Zoom Poster",
      simKicker: "INTERACTIVE SPATIAL SIMULATOR",
      simTitle: "Interactive MR Kitchen Simulator",
      simLead: "Switch dishes to adapt glass accent colors, check off prep ingredients, run live timers, open the wrist-glance HUD, and enter Full-Space VST MR mode.",
      modeShared: "Shared Space · Wings",
      modeMr: "Full-Space · MR Stage",
      wingPrepTitle: "Prep Checklist",
      wingTimerTitle: "Spatial Timer",
      enterMrBtn: "Enter MR Stage",
      exitMrBtn: "Exit to Hub",
      btnPrev: "← Prev",
      btnNext: "Next →",
      btnLoadTimer: "Load Step Timer",
      timerStart: "Start",
      timerPause: "Pause",
      timerReset: "Reset",
      mrVideoTitle: "Reference Video · Wall-Anchored",
      mrWallPinned: "📌 Snapped to Wall",
      wristTitle: "⌚ Wrist Timer HUD",
      gestLeft: "Left Thumb-Up · Prev Step",
      gestRight: "Right Thumb-Up · Next Step",
      gestWrist: "Wrist Glance · Timer HUD",
      gestMr: "Toggle MR Stage",
      galleryKicker: "HEADSET CAPTURE GALLERY",
      galleryTitle: "Live PICO Headset Gallery",
      galleryLead: "Captured directly from PICO hardware at 2560×1440. Click any card to inspect in fullscreen lightbox.",
      gal1Title: "14° Bilateral Wings · Prep & Timer",
      gal1Desc: "Symmetric Shared Space subwindows keep ingredients and timers in effortless view",
      gal2Title: "MR Kitchen Stage · Full-Space VST",
      gal2Desc: "Hides the main window and floats high-contrast step & video cards beside the stove",
      gal3Title: "Recipe Detail & Prep Drawer",
      gal3Desc: "Grouped by main ingredients, aromatics, and seasonings with live progress",
      gal4Title: "Single-Dish Step Guide",
      gal4Desc: "Segmented tutorial playback, splash safety tips, and quick countdown controls",
      gal5Title: "Stove Profile & AI Settings",
      gal5Desc: "Configure stove/cookware heat calibration, compatible LLM APIs, and onboarding",
      gestKicker: "TOUCH-FREE HAND INTERACTION",
      gestTitle: "Zero-Voice Pure Hand Tracking",
      gestLead: "Designed for noisy, wet, oily kitchens — replace fragile wake-words with reliable 26-joint hand gestures.",
      audioKicker: "SPATIAL AUDIO & HEAT CALIBRATION",
      audioTitle: "Spatial Alerts × Heat Calibration",
      audioLead: "Audition real-time Web Audio API kitchen chimes and recalculate dish duration for your stove and cookware.",
      audioCardTitle: "AlertSoundPlayer · Spatial Chimes",
      activeSoundLabel: "Now playing: ",
      snd1Title: "Timer Ceramic Bell",
      snd1Desc: "Warm triad chime tuned to cut through range-hood noise",
      snd2Title: "Overtime Alert Pulse",
      snd2Desc: "Crisp double pulse to prevent scorching",
      snd3Title: "Thumb-Up Step Tick",
      snd3Desc: "Subtle spatial tap confirming eyes-free navigation",
      stoveCardTitle: "Stove × Cookware Calibration",
      stoveCardDesc: "Dynamically scales recipe and step durations using thermal output multipliers:",
      stoveTypeLabel: "Stove Type",
      cookwareLabel: "Cookware",
      calcDishLabel: "Adjusted Total Duration",
      techKicker: "ENGINEERING ARCHITECTURE",
      techTitle: "PICO Spatial Native Architecture",
      techLead: "Pure Kotlin + Compose spatial architecture, cloud-built and verified on PICO Vibe Lab.",
      pipeTitle: "Cookspace v1.0 Open Source & Release",
      pipeDesc: "Gradle 8.13 + AGP 8.13.2 + JDK 17 compliant, zero private repos, zero hardcoded keys.",
      btnRelease: "Download Release v1.0.0",
      btnBranch: "View Vibe Lab Branch",
    },
  };

  // App State
  let lang = "zh";
  let dishIdx = 0;
  let stepIdx = 0;
  let isMrMode = false;
  let wristOpen = false;
  let checkedPrep = new Set();
  let stoveFactor = 1.0;
  let potFactor = 1.0;
  let stoveName = "燃气明火";
  let potName = "熟铁炒锅";
  let timerSeconds = 120;
  let timerRunning = false;
  let timerRinging = false;
  let timerInterval = null;
  let audioEnabled = false;
  let audioCtx = null;
  let eqBoost = 0;
  let toastTimer = null;

  const $ = (id) => document.getElementById(id);

  function fmt(sec) {
    const s = Math.max(0, Math.round(sec));
    const m = Math.floor(s / 60);
    const r = s % 60;
    return `${String(m).padStart(2, "0")}:${String(r).padStart(2, "0")}`;
  }

  function mult() {
    return stoveFactor * potFactor;
  }

  function ensureAudio() {
    if (!audioCtx) {
      const AC = window.AudioContext || window.webkitAudioContext;
      if (AC) audioCtx = new AC();
    }
    if (audioCtx && audioCtx.state === "suspended") audioCtx.resume();
    return audioCtx;
  }

  function playSynth(type, force = false) {
    if (!force && !audioEnabled) return;
    const ctx = ensureAudio();
    if (!ctx) return;
    eqBoost = 1.0;
    const now = ctx.currentTime;
    const labelMap = {
      chime: lang === "zh" ? "定时到点陶瓷铃" : "Timer Ceramic Bell",
      overtime: lang === "zh" ? "超时提醒脉冲音" : "Overtime Alert Pulse",
      gesture: lang === "zh" ? "裸手拇指切步反馈" : "Thumb-Up Step Tick",
    };
    const labelEl = $("active-sound-label");
    if (labelEl) labelEl.textContent = labelMap[type] || "";

    const tone = (freq, start, dur, gainVal, wave = "sine") => {
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = wave;
      osc.frequency.setValueAtTime(freq, now + start);
      gain.gain.setValueAtTime(0.0001, now + start);
      gain.gain.exponentialRampToValueAtTime(gainVal, now + start + 0.02);
      gain.gain.exponentialRampToValueAtTime(0.0001, now + start + dur);
      osc.connect(gain);
      gain.connect(ctx.destination);
      osc.start(now + start);
      osc.stop(now + start + dur + 0.05);
    };

    if (type === "chime") {
      tone(587.33, 0, 0.75, 0.16);
      tone(880.0, 0.16, 0.85, 0.12);
      tone(1174.66, 0.34, 1.0, 0.1);
    } else if (type === "overtime") {
      tone(660, 0, 0.18, 0.14, "triangle");
      tone(660, 0.24, 0.18, 0.14, "triangle");
      tone(880, 0.52, 0.32, 0.16, "triangle");
    } else {
      tone(460, 0, 0.09, 0.1, "sine");
      tone(720, 0.04, 0.08, 0.07, "sine");
    }
  }

  function showToast(msg) {
    const el = $("gesture-toast");
    el.textContent = msg;
    el.classList.add("show");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.remove("show"), 1800);
  }

  function applyTheme() {
    const dish = RECIPES[dishIdx];
    document.documentElement.style.setProperty("--dish-accent", dish.accent);
  }

  function renderDishCards() {
    const grid = $("dish-grid");
    grid.innerHTML = "";
    RECIPES.forEach((d, idx) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "dish-card" + (idx === dishIdx ? " active" : "");
      btn.style.setProperty("--card-accent", d.accent);
      const mins = Math.round((d.totalSeconds * mult()) / 60);
      btn.innerHTML = `
        <img src="${d.cover}" alt="${d.title[lang]}" class="dish-card-thumb" />
        <div class="dish-card-top">
          <strong>${d.title[lang]}</strong>
          <span class="dish-card-time">${mins} ${lang === "zh" ? "分钟" : "min"}</span>
        </div>
        <div class="dish-card-sub">${d.summary[lang]}</div>
      `;
      btn.addEventListener("click", () => {
        dishIdx = idx;
        stepIdx = 0;
        checkedPrep.clear();
        stopTimer();
        timerRinging = false;
        timerSeconds = Math.round(RECIPES[dishIdx].steps[0].seconds * mult());
        applyTheme();
        renderAll();
        playSynth("gesture");
        showToast(`${lang === "zh" ? "已切换菜谱" : "Loaded"}: ${RECIPES[dishIdx].title[lang]}`);
      });
      grid.appendChild(btn);
    });
  }

  function renderPrepList() {
    const dish = RECIPES[dishIdx];
    const ul = $("prep-list");
    ul.innerHTML = "";
    dish.ingredients.forEach((ing, i) => {
      const key = `${dish.id}_${i}`;
      const isChecked = checkedPrep.has(key);
      const li = document.createElement("li");
      li.className = "prep-item" + (isChecked ? " checked" : "");
      li.innerHTML = `
        <span class="prep-check">${isChecked ? "✓" : ""}</span>
        <span>${lang === "zh" ? ing.name : ing.en}</span>
        <span class="prep-amt">${ing.amount}</span>
      `;
      li.addEventListener("click", () => {
        if (checkedPrep.has(key)) checkedPrep.delete(key);
        else checkedPrep.add(key);
        renderPrepList();
        playSynth("gesture");
      });
      ul.appendChild(li);
    });
    const done = dish.ingredients.filter((_, i) => checkedPrep.has(`${dish.id}_${i}`)).length;
    $("prep-count").textContent = `${done}/${dish.ingredients.length}`;
    $("prep-progress-bar").style.width = `${(done / dish.ingredients.length) * 100}%`;
  }

  function renderTimerUI() {
    const txt = fmt(timerSeconds);
    const readout = $("timer-readout");
    readout.textContent = txt;
    readout.classList.toggle("ringing", timerRinging);
    $("mr-timer-inline").textContent = txt;
    $("wrist-readout").textContent = txt;
    $("dock-timer").textContent = txt;
    $("dock-pill-text").textContent = `Cookspace · ${txt}`;
    $("timer-start-btn").textContent = timerRunning
      ? I18N[lang].timerPause
      : I18N[lang].timerStart;
    $("wrist-toggle-btn").textContent = timerRunning ? "⏸" : "▶";
    $("timer-state-badge").textContent = timerRinging
      ? (lang === "zh" ? "响铃中" : "Ringing")
      : timerRunning
        ? (lang === "zh" ? "运行中" : "Running")
        : (lang === "zh" ? "待机" : "Idle");
  }

  function stopTimer() {
    timerRunning = false;
    clearInterval(timerInterval);
    timerInterval = null;
  }

  function toggleTimer() {
    if (timerRinging) {
      timerRinging = false;
      renderTimerUI();
      showToast(lang === "zh" ? "已静音闹钟" : "Alarm muted");
      return;
    }
    if (timerRunning) {
      stopTimer();
    } else {
      if (timerSeconds <= 0) timerSeconds = 60;
      timerRunning = true;
      timerInterval = setInterval(() => {
        timerSeconds -= 1;
        if (timerSeconds <= 0) {
          timerSeconds = 0;
          stopTimer();
          timerRinging = true;
          playSynth("chime", true);
          showToast(lang === "zh" ? "⏰ 计时到点！任意手竖大拇指静音" : "⏰ Time up! Thumbs-up to mute");
        }
        renderTimerUI();
      }, 1000);
    }
    renderTimerUI();
  }

  function stepNav(delta) {
    if (timerRinging) {
      timerRinging = false;
      renderTimerUI();
      playSynth("gesture");
      showToast(lang === "zh" ? "👍 响铃已静音" : "👍 Alarm muted");
      return;
    }
    const dish = RECIPES[dishIdx];
    const next = Math.max(0, Math.min(dish.steps.length - 1, stepIdx + delta));
    if (next !== stepIdx) {
      stepIdx = next;
      stopTimer();
      timerSeconds = Math.round(dish.steps[stepIdx].seconds * mult());
      renderAll();
      playSynth("gesture");
      showToast(
        delta > 0
          ? (lang === "zh" ? `👍 右手大拇指 · 进入第 ${stepIdx + 1} 步` : `👍 Right Thumb · Step ${stepIdx + 1}`)
          : (lang === "zh" ? `👍 左手大拇指 · 返回第 ${stepIdx + 1} 步` : `👍 Left Thumb · Step ${stepIdx + 1}`)
      );
    } else {
      showToast(delta > 0 ? (lang === "zh" ? "已是最后一步" : "Last step") : (lang === "zh" ? "已是第一步" : "First step"));
    }
  }

  function setMrMode(on) {
    isMrMode = on;
    $("shared-wings-view").classList.toggle("hidden", isMrMode);
    $("mr-fullspace-view").classList.toggle("hidden", !isMrMode);
    $("mode-shared-btn").classList.toggle("active", !isMrMode);
    $("mode-mr-btn").classList.toggle("active", isMrMode);
    playSynth("gesture");
  }

  function toggleWrist() {
    if (!isMrMode) setMrMode(true);
    wristOpen = !wristOpen;
    $("wrist-hud").classList.toggle("hidden", !wristOpen);
    showToast(
      wristOpen
        ? (lang === "zh" ? "⌚ 已唤出腕表计时 HUD" : "⌚ Wrist timer HUD visible")
        : (lang === "zh" ? "⌚ 已收起腕表 HUD" : "⌚ Wrist HUD hidden")
    );
  }

  function renderAll() {
    const dish = RECIPES[dishIdx];
    const step = dish.steps[stepIdx];
    const stepEst = Math.round(step.seconds * mult());
    const totalEst = Math.round(dish.totalSeconds * mult());

    applyTheme();
    renderDishCards();
    renderPrepList();

    $("sim-dish-title").textContent = dish.title[lang];
    $("sim-dish-meta").textContent = `${Math.round(totalEst / 60)} ${lang === "zh" ? "分钟" : "min"} · ${dish.servings} ${lang === "zh" ? "人份" : "servings"}`;
    $("sim-dish-summary").textContent = dish.summary[lang];
    $("sim-dish-cover").src = dish.cover;
    $("mr-video-thumb").src = dish.cover;
    $("sim-video-timestamp").textContent = `${lang === "zh" ? "视频片段" : "Clip"} ${step.range}`;
    $("mr-video-range").textContent = step.range;
    $("sim-heat-badge").textContent = step.heat[lang];
    $("mr-heat-chip").textContent = step.heat[lang];
    $("sim-step-counter").textContent = lang === "zh" ? `第 ${stepIdx + 1} / ${dish.steps.length} 步` : `Step ${stepIdx + 1} / ${dish.steps.length}`;
    $("mr-step-chip").textContent = `${dish.title[lang]} · ${stepIdx + 1}/${dish.steps.length}`;
    $("sim-step-est").textContent = `${lang === "zh" ? "参考" : "Est."} ${fmt(stepEst)}`;
    $("sim-step-title").textContent = step.title[lang];
    $("mr-step-title").textContent = step.title[lang];
    $("sim-step-desc").textContent = step.desc[lang];
    $("mr-step-desc").textContent = step.desc[lang];
    $("sim-step-tip").textContent = `🛡 ${step.tip[lang]}`;
    $("mr-step-tip").textContent = `🛡 ${step.tip[lang]}`;
    $("timer-label").textContent = step.title[lang];
    $("stage-status-text").textContent = `${dish.title[lang]} · ${stoveName} · ${potName}`;
    $("calc-dish-name").textContent = dish.title[lang];
    $("calc-total-time").textContent = fmt(totalEst);
    $("calc-multiplier").textContent = `${lang === "zh" ? "综合系数" : "Factor"} ${mult().toFixed(2)}×`;
    $("dock-dish").textContent = dish.title[lang];
    $("dock-step").textContent = `${stepIdx + 1}/${dish.steps.length}`;
    renderTimerUI();
  }

  function applyLang() {
    document.documentElement.lang = lang === "zh" ? "zh-CN" : "en";
    document.querySelectorAll("[data-i18n]").forEach((el) => {
      const k = el.getAttribute("data-i18n");
      if (k === "audioOff" || k === "audioOn") {
        el.textContent = audioEnabled ? I18N[lang].audioOn : I18N[lang].audioOff;
      } else if (I18N[lang][k]) {
        el.textContent = I18N[lang][k];
      }
    });
    renderAll();
  }

  // Wire Controls
  $("audio-toggle").addEventListener("click", () => {
    audioEnabled = !audioEnabled;
    $("audio-toggle").classList.toggle("active", audioEnabled);
    $("audio-toggle").textContent = audioEnabled ? I18N[lang].audioOn : I18N[lang].audioOff;
    if (audioEnabled) playSynth("chime", true);
  });

  $("lang-toggle").addEventListener("click", () => {
    lang = lang === "zh" ? "en" : "zh";
    applyLang();
  });

  $("hero-mr-btn").addEventListener("click", () => {
    setMrMode(true);
    $("simulator").scrollIntoView({ behavior: "smooth" });
  });

  $("mode-shared-btn").addEventListener("click", () => setMrMode(false));
  $("mode-mr-btn").addEventListener("click", () => setMrMode(true));
  $("sim-enter-mr-inline").addEventListener("click", () => setMrMode(true));
  $("mr-exit-btn").addEventListener("click", () => setMrMode(false));

  $("sim-prev-btn").addEventListener("click", () => stepNav(-1));
  $("sim-next-btn").addEventListener("click", () => stepNav(1));
  $("mr-prev-btn").addEventListener("click", () => stepNav(-1));
  $("mr-next-btn").addEventListener("click", () => stepNav(1));
  $("gest-left-thumb").addEventListener("click", () => stepNav(-1));
  $("gest-right-thumb").addEventListener("click", () => stepNav(1));
  $("gest-wrist").addEventListener("click", toggleWrist);
  $("wrist-close-btn").addEventListener("click", () => { wristOpen = false; $("wrist-hud").classList.add("hidden"); });
  $("gest-mr").addEventListener("click", () => setMrMode(!isMrMode));

  $("sim-use-timer-btn").addEventListener("click", () => {
    stopTimer();
    timerRinging = false;
    timerSeconds = Math.round(RECIPES[dishIdx].steps[stepIdx].seconds * mult());
    renderTimerUI();
    playSynth("gesture");
    showToast(lang === "zh" ? "已载入当前步骤参考时长" : "Loaded step duration");
  });

  document.querySelectorAll("[data-adjust]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const delta = Number(btn.getAttribute("data-adjust"));
      timerSeconds = Math.max(0, timerSeconds + delta);
      timerRinging = false;
      renderTimerUI();
      playSynth("gesture");
    });
  });

  $("timer-start-btn").addEventListener("click", toggleTimer);
  $("wrist-toggle-btn").addEventListener("click", toggleTimer);
  $("mr-timer-btn").addEventListener("click", toggleTimer);
  $("timer-reset-btn").addEventListener("click", () => {
    stopTimer();
    timerRinging = false;
    timerSeconds = Math.round(RECIPES[dishIdx].steps[stepIdx].seconds * mult());
    renderTimerUI();
    playSynth("gesture");
  });

  // Sound preview pills
  document.querySelectorAll(".sound-pill").forEach((pill) => {
    pill.addEventListener("click", () => {
      playSynth(pill.getAttribute("data-sound"), true);
    });
  });

  // Stove / Cookware calibration chips
  document.querySelectorAll("#stove-options .chip-btn").forEach((btn) => {
    btn.addEventListener("click", () => {
      document.querySelectorAll("#stove-options .chip-btn").forEach((b) => b.classList.remove("active"));
      btn.classList.add("active");
      stoveFactor = Number(btn.getAttribute("data-factor"));
      stoveName = btn.textContent.split(" (")[0];
      renderAll();
      playSynth("gesture");
    });
  });

  document.querySelectorAll("#cookware-options .chip-btn").forEach((btn) => {
    btn.addEventListener("click", () => {
      document.querySelectorAll("#cookware-options .chip-btn").forEach((b) => b.classList.remove("active"));
      btn.classList.add("active");
      potFactor = Number(btn.getAttribute("data-factor"));
      potName = btn.textContent.split(" (")[0];
      renderAll();
      playSynth("gesture");
    });
  });

  // Spatial Dock
  $("dock-prev-btn").addEventListener("click", () => stepNav(-1));
  $("dock-next-btn").addEventListener("click", () => stepNav(1));
  $("dock-wrist-btn").addEventListener("click", () => {
    $("simulator").scrollIntoView({ behavior: "smooth" });
    toggleWrist();
  });
  $("dock-mr-btn").addEventListener("click", () => {
    $("simulator").scrollIntoView({ behavior: "smooth" });
    setMrMode(!isMrMode);
  });
  $("dock-collapse-btn").addEventListener("click", () => {
    $("spatial-dock").classList.add("hidden");
    $("dock-collapsed-pill").classList.remove("hidden");
  });
  $("dock-collapsed-pill").addEventListener("click", () => {
    $("dock-collapsed-pill").classList.add("hidden");
    $("spatial-dock").classList.remove("hidden");
  });

  // Lightbox
  const lightbox = $("lightbox");
  document.querySelectorAll("[data-lightbox-src]").forEach((el) => {
    el.addEventListener("click", () => {
      $("lightbox-img").src = el.getAttribute("data-lightbox-src");
      $("lightbox-caption").textContent = el.getAttribute("data-lightbox-caption") || "";
      lightbox.classList.remove("hidden");
    });
  });
  $("lightbox-close").addEventListener("click", () => lightbox.classList.add("hidden"));
  lightbox.addEventListener("click", (e) => { if (e.target === lightbox) lightbox.classList.add("hidden"); });
  document.addEventListener("keydown", (e) => { if (e.key === "Escape") lightbox.classList.add("hidden"); });

  // Scroll Reveal
  const io = new IntersectionObserver((entries) => {
    entries.forEach((en) => {
      if (en.isIntersecting) en.target.classList.add("visible");
    });
  }, { threshold: 0.1 });
  document.querySelectorAll(".reveal").forEach((el) => io.observe(el));

  // Animated 12-bar EQ
  const eqBars = Array.from(document.querySelectorAll("#eq-bars .eq-bar"));
  setInterval(() => {
    eqBoost = Math.max(0.08, eqBoost * 0.88);
    eqBars.forEach((bar, i) => {
      const wave = 0.5 + 0.5 * Math.sin(Date.now() * 0.006 + i * 0.7);
      const h = Math.round(14 + wave * (18 + eqBoost * 68));
      bar.style.height = `${Math.min(96, h)}%`;
    });
  }, 90);

  // Ambient Culinary Bokeh & Steam Canvas
  const canvas = $("kitchen-canvas");
  const c = canvas.getContext("2d");
  let w = 0, h = 0;
  const pointer = { x: 0.5, y: 0.4 };
  const particles = Array.from({ length: 34 }, (_, i) => ({
    x: Math.random(),
    y: Math.random(),
    r: 18 + (i % 6) * 26,
    vy: 0.00018 + Math.random() * 0.00028,
    vx: (Math.random() - 0.5) * 0.00014,
    alpha: 0.03 + Math.random() * 0.055,
  }));

  function resize() {
    w = canvas.width = window.innerWidth;
    h = canvas.height = window.innerHeight;
  }
  window.addEventListener("resize", resize);
  window.addEventListener("pointermove", (e) => {
    pointer.x = e.clientX / Math.max(1, w);
    pointer.y = e.clientY / Math.max(1, h);
  });
  resize();

  function frame() {
    c.clearRect(0, 0, w, h);
    const accent = RECIPES[dishIdx].accent;
    // Soft moving warm light following pointer
    const gx = pointer.x * w;
    const gy = pointer.y * h;
    const glow = c.createRadialGradient(gx, gy, 10, gx, gy, Math.max(w, h) * 0.34);
    glow.addColorStop(0, `${accent}26`);
    glow.addColorStop(1, "rgba(0,0,0,0)");
    c.fillStyle = glow;
    c.fillRect(0, 0, w, h);

    particles.forEach((p) => {
      p.y -= p.vy;
      p.x += p.vx + (pointer.x - 0.5) * 0.00008;
      if (p.y < -0.15) { p.y = 1.15; p.x = Math.random(); }
      if (p.x < -0.1) p.x = 1.1;
      if (p.x > 1.1) p.x = -0.1;
      const g = c.createRadialGradient(p.x * w, p.y * h, 0, p.x * w, p.y * h, p.r);
      g.addColorStop(0, `rgba(255, 196, 152, ${p.alpha})`);
      g.addColorStop(1, "rgba(255, 196, 152, 0)");
      c.fillStyle = g;
      c.beginPath();
      c.arc(p.x * w, p.y * h, p.r, 0, Math.PI * 2);
      c.fill();
    });
    requestAnimationFrame(frame);
  }
  requestAnimationFrame(frame);

  // Initial render
  renderAll();
})();
