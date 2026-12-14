# 畫面守門員 ScreenGate

**繁體中文** | [English](README.en.md) | [日本語](README.ja.md)

一個 Android App，會定時在畫面上蓋一層圖片，可以遮住全螢幕或其中一塊區域，提醒自己休息、別再滑手機。靈感來自 Cat Gatekeeper，但不限定貓：小動物、小物件、自己用 ComfyUI 畫的圖、GIF 動圖、逐格動畫都可以。

![內建範例圖](docs/samples.png)

## 功能

**什麼時候遮**
- **間隔模式**：累計螢幕亮著 25 分鐘就遮 5 分鐘。閒置 10 分鐘以上（可在主畫面修改）會歸零。可以限定生效時段（09:00–23:00，也可以跨午夜）。
- **每日模式**：一天可以設好幾個時間點，再勾選星期幾。
- 開機、更新 App、修改時間或時區之後，會自動重新排程。

**遮哪裡**
- 全螢幕、上半部、下半部、左半部、右半部、中間橫條、右下角，或用滑桿自訂位置和大小。

**顯示什麼**
- **單張圖片**：支援 PNG、JPG、WebP、HEIC。GIF 和動態 WebP 會自動播放。
- **多張輪播**：圖片之間淡入淡出切換，可以設定每張停留幾秒。
- **逐格動畫**：一組圖依檔名順序播放，fps 可調。
- **動態效果**（可以疊加在上面任何一種）：呼吸縮放、上下漂浮、左右搖擺、彈跳、旋轉、緩慢推近（Ken Burns）。
- 背景色、背景與圖片的不透明度、完整顯示或填滿裁切、提示文字、倒數計時。

**怎麼關掉**
- 長按數秒（有進度條）、點兩下、點一下，或「不能提前關閉」的硬派模式。
- **觸控穿透**：只遮視線，不擋操作。Android 12 以上規定，可穿透的視窗不透明度最高只能 80%。
- 通知列上有「提前結束」按鈕。

**圖片庫**
- 內建 26 張可愛的向量風插圖：12 種動物（貓、狗、兔、熊、貓熊、狐狸、企鵝、貓頭鷹、青蛙、倉鼠、小雞、鯨魚）、10 種小物件（書、鬧鐘、水壺、耳機、檯燈、太陽、星星、愛心、蘑菇、飯糰）、4 張月亮／茶／雲／盆栽，另外還有一組 40 格的呼吸引導動畫，以及 3 張 9:16 全螢幕海報（見下方）。
- 可以一次從相簿加入多張。加入時會依挑選順序命名，直接拿來做逐格動畫也不會亂序。
- 每條規則可以指定要用哪些圖，不指定就用整個圖片庫。
- 刪掉的範例圖不會自己跑回來。要找回來的話，按圖片庫的「還原範例圖」。

## 建置

需要 Android Studio，或是 JDK 17 加上 Android SDK（compileSdk 35）。

```bash
# Windows
.\gradlew.bat assembleDebug
# macOS / Linux
./gradlew assembleDebug
```

APK 會產生在 `app/build/outputs/apk/debug/app-debug.apk`。手機接上電腦、開啟 USB 偵錯後，也可以執行 `gradlew installDebug` 直接安裝。

如果出現 `SDK location not found`，請在專案根目錄建立 `local.properties`：

```properties
sdk.dir=C\:\\Users\\<你>\\AppData\\Local\\Android\\Sdk
```

- minSdk 28（Android 9）、targetSdk 35
- 純 Kotlin 加原生 View，只依賴 `androidx.core` 和 `androidx.appcompat`
- release 版也用 debug 簽章，方便自己側載；要上架的話請換成自己的簽章

## 第一次使用

主畫面最上方會列出需要的權限，出現 ⚠️ 的就點「去設定」。

| 權限 | 用途 |
|---|---|
| 顯示在其他應用程式上層 | **必要**，遮擋畫面靠這個權限 |
| 通知 | 顯示「提前結束」按鈕 |
| 不受電池最佳化限制 | 避免背景排程被系統停掉 |

小米、OPPO、vivo、三星等手機，還要到系統設定開啟「自動啟動」，或把電池使用設成「不限制」。

預設的兩條規則一開始是關閉的。可以先按「預覽 10 秒」看效果，再打開開關。

## 用 ComfyUI 自製素材

- **單張**：任何尺寸都可以，App 會依遮擋區域大小自動降採樣。輸出成**透明背景的 PNG**，背景色就會透出來。
- **逐格動畫**：把影片工作流輸出成 PNG 序列（例如 `SaveImage` 的 `xxx_00001_.png …`），一次全部加入圖片庫，規則裡選「逐格動畫」。建議每組 240 格以內，邊長 600–800 px 左右就夠了。
- **動圖**：存成 GIF 或動態 WebP，選「單張圖片」就會播放。

## 內建插圖

插圖用 Python + cairo 以向量方式繪製，SVG 原始檔放在 `art/svg/`，可以直接用 Inkscape 或 Illustrator 修改。要重新產生 PNG，執行：

```bash
pip install cairocffi
python art/draw_samples.py app/src/main/assets/samples art/svg
```

## 全螢幕海報與 Prompt 產生器

![海報範例](docs/posters.png)

內建 3 張用 AI 產生的 9:16 海報（`poster_*.webp`）。建議搭配這些設定：範圍選「全螢幕」、縮放選「填滿（裁切）」、文字留空、背景不透明度調低。

想自己大量生圖的話，可以用 `art/gatekeeper_prompts.py`。它會從角色、動作、畫風、場景、標語五組素材隨機組合出 prompt，每行一條，可以直接丟進 ComfyUI（MOSS-Image 等）或 Gemini 的批次生圖。

```bash
python art/gatekeeper_prompts.py -n 20 --no-text          # 無字版（推薦）
python art/gatekeeper_prompts.py -n 20 -l zh              # 圖上帶繁中標語（zh / en / ja / mix）
python art/gatekeeper_prompts.py -n 20 --seed 42 -o my.txt
```

推薦用無字版。App 會自己疊上文字和倒數計時，而且圖上的字不會跟著語系切換。prompt 裡已經加了 no logos、no brand names，避免模型畫出別人的商標或產品名。

## 程式結構

```
app/src/main/java/com/screengate/
├─ Rule.kt              規則資料、Store（SharedPreferences、圖片庫檔案）
├─ Scheduler.kt         AlarmManager 排程、AlarmReceiver、BootReceiver
├─ OverlayService.kt    前景服務、通知「提前結束」
├─ OverlayController.kt 懸浮視窗本體：範圍、圖片、輪播／逐格、動態效果、倒數、關閉手勢
├─ ImageLoader.kt       ImageDecoder 降採樣讀圖（含動圖）
├─ MainActivity.kt      權限、總開關、規則列表
├─ RuleEditActivity.kt  規則編輯表單
├─ GalleryActivity.kt   圖片庫、挑圖
└─ Ui.kt                純程式碼組版面的小工具
```

## 已知限制

- 懸浮窗的層級在狀態列之下，所以通知列永遠可以下拉。這是 Android 的限制，也剛好可以當作安全出口。
- 「不能提前關閉」模式萬一出問題，可以到 設定 → 應用程式 → 畫面守門員 → 強制停止。
- 間隔模式計的是螢幕亮著的時間，所以會有一個常駐的計時通知。
