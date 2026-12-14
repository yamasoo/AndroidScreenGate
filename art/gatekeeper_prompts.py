"""
ScreenGate 遮擋圖 prompt 產生器（ComfyUI / MOSS-Image / Gemini 等自然語言模型通用）

用法：
    python art/gatekeeper_prompts.py -n 20 --no-text      # 無字版（推薦，App 會自己疊文字與倒數）
    python art/gatekeeper_prompts.py -n 20 -l zh          # 圖上帶繁中標語
"""
import argparse
import random
from pathlib import Path

# 1. 守門員角色池 (不再侷限於貓，涵蓋各種有戲的動物/生物)
SUBJECTS = [
    ("a chubby orange tabby cat", "肥橘貓"),
    ("a stern Shiba Inu dog wearing a tiny security cap", "戴警帽的嚴肅柴犬"),
    ("a grumpy Pallas's cat with fluffy fur and narrowed eyes", "一臉不爽的毛絨兔猻"),
    ("a wise barn owl perched with one wing raised in a halt gesture", "舉起翅膀比出停止手勢的倉鴞"),
    ("a round red panda crossing its arms stubbornly", "雙手抱胸固執攔路的紅熊貓"),
    ("a cool capybara wearing dark sunglasses and a reflective vest", "戴墨鏡穿反光背心的淡定水豚"),
    ("a tiny knight hamster holding a miniature wooden shield and spear", "拿著迷你木盾與長矛的倉鼠騎士"),
    ("a tuxedo cat dressed as a strict station master", "穿成嚴格站長模樣的賓士貓"),
    ("a sleepy sloth hanging down from the top edge of the screen", "從螢幕頂端倒掛下來的樹懶"),
    ("a serious black crow wearing round spectacles", "戴著圓框眼鏡的嚴肅黑烏鴉"),
    ("a chunky Samoyed dog blocking the path with a big grin", "笑咪咪擋住去路的薩摩耶犬"),
    ("a fierce miniature dragon guarding a glowing hourglass", "守護發光沙漏的迷你守衛龍"),
]

# 2. 動作與阻擋道具池
ACTIONS_AND_PROPS = [
    "holding up a bright red octagonal STOP sign",
    "standing behind a black-and-yellow striped caution barrier",
    "pressing both front paws firmly against the inner glass of the phone screen",
    "pointing dramatically toward a ticking vintage alarm clock",
    "sitting squarely on top of a locked smartphone with a heavy padlock",
    "holding a wooden signboard with bold lettering",
    "blowing a silver referee whistle while raising a red penalty card",
    "curled up fast asleep directly over the screen with gentle 'zzz' marks floating up",
]

# 3. 藝術風格池 (涵蓋插畫、像素、賽博、水彩、日漫、攝影、奇幻、復古海報、黏土、浮世繪)
STYLES = [
    "cozy warm hand-drawn digital illustration, soft cel-shading, inviting pastel tones",
    "retro 16-bit pixel art style, crisp pixel edges, classic arcade UI aesthetics",
    "cyberpunk sci-fi digital art, dark navy holographic grid, glowing cyan and neon orange rim light",
    "soft traditional watercolor painting on textured cold-press paper, gentle low-glare palette",
    "Japanese manga comic panel layout, dynamic speed lines, crisp ink linework and screentone",
    "cute kawaii flat vector illustration, bold clean outlines, playful doodle stickers",
    "candid realistic smartphone macro photograph, shallow depth of field, natural indoor lighting",
    "medieval fantasy storybook illustration, rich painterly brushwork, warm golden hour lighting",
    "lo-fi synthwave evening room illustration, nostalgic CRT glow, purple and warm amber mood",
    "vintage retro screenprint propaganda poster, halftone dot texture, distressed paper grain",
    "3D claymation stop-motion style, tactile miniature textures, soft studio spotlight",
    "traditional Japanese Ukiyo-e woodblock print style, mineral pigments, wave and cloud motifs",
]

# 4. 場景與環境氛圍池
ENVIRONMENTS = [
    "in a sunlit cozy living room next to potted houseplants",
    "at a futuristic digital firewall checkpoint with glowing circuit lines",
    "on a wooden windowsill overlooking a peaceful rainy garden",
    "in front of an ancient stone castle gatehouse with hanging lanterns",
    "on a messy late-night desk beside a steaming mug of tea",
    "against a clean high-contrast graphic backdrop with floating paw and clock icons",
    "in a quiet Japanese tatami room with shoji screens",
    "at a miniature railway crossing with blinking warning lights",
]

# 5. 多語系畫面文字池 (繁體中文 / 英文 / 日文)
TEXT_SETS = {
    "zh": [
        ('螢幕使用時間到！', '放下手機，讓眼睛休息一下'),
        ('前方禁止通行！', '守門員已接管此畫面'),
        ('暫停滑手機！', '起來喝口水、伸個懶腰吧'),
        ('休息協定啟動中', '距離解鎖還有幾分鐘，先放空吧'),
        ('不准再看螢幕了！', '現在是強制護眼時間'),
        ('噓，正在午睡中…', '別吵醒守門員，你也去休息'),
    ],
    "en": [
        ('SCREEN TIME OVER!', 'REST YOUR EYES, HUMAN!'),
        ('ACCESS DENIED!', 'STEP AWAY FROM THE PHONE'),
        ('TIME TO PAUSE!', 'YOU HAVE BEEN SCROLLING TOO LONG'),
        ('BREAK PROTOCOL: ACTIVE', 'TAKE A 5-MINUTE BREAK'),
        ('THOU SHALT NOT SCROLL!', 'MANDATORY REST IN PROGRESS'),
        ('SHH... NAP TIME', 'PUT THE PHONE DOWN AND BREATHE'),
    ],
    "ja": [
        ('スマホ見すぎ注意！', 'ちょっと目を休めよう'),
        ('ここから先は通行止め！', '休憩タイムに入ります'),
        ('強制ロック発動中', '画面を閉じて深呼吸しよう'),
        ('スマホ禁止令！', '今すぐ手を止めてリラックス'),
        ('只今休憩時間です', 'あと少し、のんびりしよう'),
        ('おやすみモード作動中', '目を閉じてゆっくり休んでね'),
    ],
}

# 6. 構圖與畫質收尾詞
COMPOSITION_BASE = "vertical 9:16 mobile wallpaper composition, centered character framing"
COMPOSITION_TEXT = "clean negative space at top and bottom for crisp readable typography"
COMPOSITION_NO_TEXT = "absolutely no text, no letters, no captions"
# 避免模型自己寫出其他產品名稱或商標
COMPOSITION_TAIL = "no logos, no brand names, no watermark, high detail, masterpiece"


def build_prompt(lang_mode: str, no_text: bool) -> str:
    subject_en, _ = random.choice(SUBJECTS)
    action = random.choice(ACTIONS_AND_PROPS)
    style = random.choice(STYLES)
    env = random.choice(ENVIRONMENTS)

    # 決定該張圖的文字語系
    if lang_mode == "mix":
        chosen_lang = random.choice(["zh", "en", "ja"])
    else:
        chosen_lang = lang_mode

    if no_text:
        text_clause = "clean text-free illustration, open clear space at top and bottom for app UI overlay"
    else:
        top_txt, bottom_txt = random.choice(TEXT_SETS[chosen_lang])
        lang_label = {"zh": "Traditional Chinese", "en": "English", "ja": "Japanese"}[chosen_lang]
        text_clause = (
            f'bold integrated {lang_label} typography at the top reading "{top_txt}" '
            f'and clean {lang_label} caption at the bottom reading "{bottom_txt}"'
        )

    # 組合為單行自然語言描述
    prompt = (
        f"{style}. {subject_en} {action}, {env}. "
        f"{text_clause}. {COMPOSITION_BASE}, "
        f"{COMPOSITION_NO_TEXT if no_text else COMPOSITION_TEXT}, {COMPOSITION_TAIL}"
    )
    return prompt


def main():
    parser = argparse.ArgumentParser(
        description="隨機產生 ScreenGate 遮擋畫面用的 9:16 圖片 Prompt"
    )
    parser.add_argument(
        "-n", "--num", type=int, default=10,
        help="要產生的 Prompt 數量 / 行數 (預設: 10)"
    )
    parser.add_argument(
        "-l", "--lang", choices=["mix", "zh", "en", "ja"], default="mix",
        help="畫面文字語系: mix=中英日隨機混合, zh=繁中, en=英文, ja=日文 (預設: mix)"
    )
    parser.add_argument(
        "--no-text", action="store_true",
        help="產生無文字純圖版 Prompt (適合在 Android App 內動態疊加倒數計時文字)"
    )
    parser.add_argument(
        "-o", "--output", type=str, default="gatekeeper_prompts.txt",
        help="輸出的 txt 檔案路徑 (預設: gatekeeper_prompts.txt)"
    )
    parser.add_argument(
        "--seed", type=int, default=None,
        help="指定隨機種子碼以便重現結果 (可選)"
    )

    args = parser.parse_args()

    if args.seed is not None:
        random.seed(args.seed)

    lines = [build_prompt(args.lang, args.no_text) for _ in range(args.num)]

    out_path = Path(args.output)
    out_path.write_text("\n".join(lines) + "\n", encoding="utf-8")

    print(f"已成功產生 {len(lines)} 條 Prompt (每行一張圖) -> {out_path.resolve()}\n")
    for idx, line in enumerate(lines[:3], 1):
        print(f"[預覽 {idx}] {line}\n")
    if len(lines) > 3:
        print(f"... 其餘 {len(lines) - 3} 條已完整寫入檔案。")


if __name__ == "__main__":
    main()