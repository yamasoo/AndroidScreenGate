# ScreenGate

[繁體中文](README.md) | **English** | [日本語](README.ja.md)

ScreenGate is an Android app that covers your screen, or just part of it, with images on a schedule. Use it as a nudge to take a break or to stop doom-scrolling. It was inspired by Cat Gatekeeper, but you're not limited to cats: animals, everyday objects, your own ComfyUI art, GIFs and frame-by-frame animations all work.

> The app's UI is currently in Traditional Chinese (畫面守門員). Button names in this README are translated.

![Built-in samples](docs/samples.png)

## Features

**When**
- **Interval mode**: after 25 minutes of screen-on time, cover the screen for 5 minutes. Idle for 10 minutes or more (adjustable on the main screen) resets the count. You can limit it to an active window (09:00–23:00, including windows that cross midnight).
- **Daily mode**: set several times per day and pick the weekdays.
- Schedules are restored automatically after a reboot, an app update, or a time or time-zone change.

**Where**
- Full screen, top half, bottom half, left half, right half, center band, bottom-right corner, or a custom rectangle set with sliders.

**What**
- **Single image**: PNG, JPG, WebP and HEIC. GIF and animated WebP files play automatically.
- **Slideshow**: images cross-fade, with an adjustable number of seconds per image.
- **Frame animation**: a set of images plays in file-name order at an adjustable fps.
- **Motion effects**, which can be layered on top of any of the above: breathe, float, sway, bounce, spin, and Ken Burns zoom.
- Background color, background and image opacity, fit or fill, a caption, and a countdown timer.

**How to dismiss**
- Long-press for N seconds (with a progress bar), double-tap, single-tap, or a strict mode that can't be dismissed early.
- **Touch pass-through**: hides the content but still lets you operate the phone underneath. On Android 12 and later, the system caps a pass-through window at 80% opacity.
- A "Stop now" action in the notification.

**Image library**
- 26 cute vector-style illustrations are built in: 12 animals (cat, dog, rabbit, bear, panda, fox, penguin, owl, frog, hamster, chick, whale), 10 objects (book, alarm clock, water bottle, headphones, desk lamp, sun, star, heart, mushroom, rice ball), and 4 scenes (moon, tea, cloud, plant). There is also a 40-frame breathing-guide animation and three 9:16 full-screen posters (see below).
- You can add many photos at once. Imported files are named in the order you picked them, so frame sequences stay in order.
- Each rule can use selected images or the whole library.
- Deleted samples stay deleted. Tap "Restore samples" in the library to bring them back.

## Build

You need Android Studio, or JDK 17 plus the Android SDK (compileSdk 35).

```bash
# Windows
.\gradlew.bat assembleDebug
# macOS / Linux
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. With a phone connected and USB debugging enabled, `gradlew installDebug` installs it directly.

If you get `SDK location not found`, create a `local.properties` file in the project root:

```properties
sdk.dir=/path/to/Android/Sdk
```

- minSdk 28 (Android 9), targetSdk 35
- Plain Kotlin and Android Views; the only dependencies are `androidx.core` and `androidx.appcompat`
- The release build is signed with the debug key so you can sideload it easily. Use your own key if you publish the app.

## First run

The permissions the app needs are listed at the top of the main screen. Tap **Go to settings** next to any item marked ⚠️.

| Permission | Why |
|---|---|
| Display over other apps | **Required**: this is what draws the overlay |
| Notifications | Shows the "Stop now" button |
| Ignore battery optimizations | Keeps background schedules from being killed |

On Xiaomi, OPPO, vivo, Samsung and similar phones, you may also need to enable **Auto-start** or set battery usage to **Unrestricted**.

The two default rules start disabled. Tap **Preview 10 s** to see what they look like, then switch them on.

## Making your own images with ComfyUI

- **Single images**: any size works, because the app downsamples to fit the overlay area. Export **transparent PNGs** if you want the background color to show through.
- **Frame animation**: save a video workflow's output as a PNG sequence (for example, `SaveImage`'s `xxx_00001_.png …`), import all the frames at once, and choose **Frame animation** in the rule. Keep each set under 240 frames; about 600–800 px per side is enough.
- **Animated files**: save as GIF or animated WebP and choose **Single image**; the file will play on its own.

## Built-in artwork

The illustrations are drawn as vectors with Python and cairo. The SVG sources are in `art/svg/` and can be edited in Inkscape or Illustrator. To regenerate the PNGs, run:

```bash
pip install cairocffi
python art/draw_samples.py app/src/main/assets/samples art/svg
```

## Full-screen posters and the prompt generator

![Poster samples](docs/posters.png)

Three AI-generated 9:16 posters (`poster_*.webp`) are built in. These settings work well with them: area **Full screen**, scaling **Fill (crop)**, an empty caption, and low background opacity.

To generate your own in bulk, use `art/gatekeeper_prompts.py`. It builds random prompts from five pools (character, action, art style, setting and slogan) and writes one prompt per line, ready for batch generation in ComfyUI (MOSS-Image, etc.) or Gemini.

```bash
python art/gatekeeper_prompts.py -n 20 --no-text          # text-free (recommended)
python art/gatekeeper_prompts.py -n 20 -l en              # slogan on the image (zh / en / ja / mix)
python art/gatekeeper_prompts.py -n 20 --seed 42 -o my.txt
```

Text-free images are recommended, because the app draws its own caption and countdown and text baked into an image can't follow the UI language. Every prompt includes "no logos, no brand names" so the model doesn't paint other products' names or trademarks.

## Code layout

```
app/src/main/java/com/screengate/
├─ Rule.kt              rule model and Store (SharedPreferences, image library files)
├─ Scheduler.kt         AlarmManager scheduling, AlarmReceiver, BootReceiver
├─ OverlayService.kt    foreground service and the "Stop now" notification
├─ OverlayController.kt the overlay window: area, images, slideshow/frames, motion, countdown, gestures
├─ ImageLoader.kt       downsampled decoding with ImageDecoder (animated images included)
├─ MainActivity.kt      permissions, master switch, rule list
├─ RuleEditActivity.kt  rule editor
├─ GalleryActivity.kt   image library and picker
└─ Ui.kt                small helpers for building layouts in code
```

## Known limitations

- Overlay windows sit below the status bar, so the notification shade can always be pulled down. This is an Android restriction, and it also works as a safety exit.
- If strict mode ever gets stuck, go to Settings → Apps → ScreenGate → Force stop.
- Interval mode counts screen-on time, so a persistent timer notification is shown.
