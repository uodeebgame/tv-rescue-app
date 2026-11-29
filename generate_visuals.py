#!/usr/bin/env python3
"""
TV Rescue — Visual Asset Generator
Generates all Play Console and app visual assets from the brand logo.
Brand colors:
  Background: #0D1014 (dark obsidian)
  Accent/Gold: #C2A470 (from logo)
  Logo: ic_launcher_logo_foreground.png
"""

import os
from PIL import Image, ImageDraw, ImageFont, ImageOps

BASE = os.path.dirname(os.path.abspath(__file__))

BRAND_BG = (13, 16, 20)      # #0D1014
BRAND_GOLD = (194, 164, 112) # #C2A470
BRAND_GOLD_LIGHT = (252, 233, 167)  # #F2E9A7

# Load source logo
LOGO_SRC = os.path.join(BASE, 'app/src/main/res/drawable/ic_launcher_logo_foreground.png')
logo = Image.open(LOGO_SRC).convert('RGBA')
print(f"Source logo: {logo.size}")

def get_font(size, bold=False):
    """Try to find a suitable font on Windows."""
    font_paths = [
        r'C:\Windows\Fonts\segoeui.ttf',
        r'C:\Windows\Fonts\segoeuib.ttf',
        r'C:\Windows\Fonts\arial.ttf',
        r'C:\Windows\Fonts\arialbd.ttf',
        r'C:\Windows\Fonts\calibri.ttf',
        r'C:\Windows\Fonts\calibrib.ttf',
    ]
    for path in font_paths:
        if os.path.exists(path):
            try:
                return ImageFont.truetype(path, size)
            except Exception:
                continue
    return ImageFont.load_default()


def center_on_canvas(canvas, img, position='center'):
    """Center an image on a canvas, optionally with offset."""
    cw, ch = canvas.size
    iw, ih = img.size
    if position == 'center':
        x = (cw - iw) // 2
        y = (ch - ih) // 2
    elif position == 'top':
        x = (cw - iw) // 2
        y = int(ch * 0.25)
    elif position == 'bottom':
        x = (cw - iw) // 2
        y = ch - ih - int(ch * 0.15)
    canvas.paste(img, (x, y), img)


# ============================================================
# 1. APP ICONS (mipmap) — adaptive icon with foreground + background
# ============================================================
def generate_app_icons():
    """Generate adaptive launcher icons for all densities."""
    densities = {
        'mdpi': 48,
        'hdpi': 72,
        'xhdpi': 96,
        'xxhdpi': 144,
        'xxxhdpi': 192,
    }

    # Foreground: logo centered on transparent, scaled to 82% of canvas
    # Background: solid #0D1014

    for density, size in densities.items():
        out_dir = os.path.join(BASE, f'app/src/main/res/mipmap-{density}')
        os.makedirs(out_dir, exist_ok=True)

        # Adaptive icon: background + foreground
        canvas = Image.new('RGBA', (size, size), BRAND_BG + (255,))

        # Scale logo to fit 72% of canvas (leaving safe zone)
        logo_scale = 0.72
        target = int(size * logo_scale)
        logo_resized = logo.resize((target, target), Image.LANCZOS)
        center_on_canvas(canvas, logo_resized)

        # Save regular icon
        canvas.save(os.path.join(out_dir, 'ic_launcher.png'), 'PNG')

        # Round icon: same but with circular mask
        round_canvas = Image.new('RGBA', (size, size), BRAND_BG + (255,))
        # Create circular mask
        mask = Image.new('L', (size, size), 0)
        draw = ImageDraw.Draw(mask)
        draw.ellipse([0, 0, size, size], fill=255)
        # Composite logo onto circle
        fg = Image.new('RGBA', (size, size), BRAND_BG + (255,))
        center_on_canvas(fg, logo_resized)
        round_canvas = Image.composite(fg, round_canvas, mask)
        round_canvas.save(os.path.join(out_dir, 'ic_launcher_round.png'), 'PNG')

        print(f"Generated ic_launcher {density}: {size}x{size}")

    print("✓ App icons generated\n")


# ============================================================
# 2. PLAY CONSOLE APP ICON (512x512 PNG)
# ============================================================
def generate_play_icon():
    """512x512 app icon for Play Console."""
    out_dir = os.path.join(BASE, 'android/app/src/main/play/images/icon')
    os.makedirs(out_dir, exist_ok=True)

    canvas = Image.new('RGBA', (512, 512), BRAND_BG + (255,))
    # Scale logo to fit 78% of canvas
    target = int(512 * 0.78)
    logo_resized = logo.resize((target, target), Image.LANCZOS)
    center_on_canvas(canvas, logo_resized)
    canvas.save(os.path.join(out_dir, 'ic_launcher.png'), 'PNG')
    print("✓ Play Console app icon: 512x512\n")


# ============================================================
# 3. FEATURE GRAPHIC (1024x500 PNG)
# ============================================================
def generate_feature_graphic():
    """1024x500 feature graphic for Play Console."""
    out_dir = os.path.join(BASE, 'android/app/src/main/play/images/featureGraphic')
    os.makedirs(out_dir, exist_ok=True)

    W, H = 1024, 500
    canvas = Image.new('RGBA', (W, H), BRAND_BG + (255,))

    # Add subtle gold accent line at top
    draw = ImageDraw.Draw(canvas)
    draw.rectangle([0, 0, W, 6], fill=BRAND_GOLD + (255,))

    # Logo centered-left
    logo_w = int(W * 0.34)
    logo_h = int(logo_w * logo.size[1] / logo.size[0])
    logo_resized = logo.resize((logo_w, logo_h), Image.LANCZOS)
    logo_x = int(W * 0.09)
    logo_y = (H - logo_h) // 2
    canvas.paste(logo_resized, (logo_x, logo_y), logo_resized)

    # "TV Rescue" text to the right of logo
    text_x = logo_x + logo_w + int(W * 0.05)
    font = get_font(72, bold=True)
    draw.text((text_x, H // 2 - 60), "TV Rescue", font=font, fill=BRAND_GOLD + (255,), anchor='lm')

    # Subtitle
    sub_font = get_font(32)
    draw.text((text_x, H // 2 + 30), "Android TV System Maintenance", font=sub_font, fill=(200, 200, 200, 255), anchor='lm')

    canvas.save(os.path.join(out_dir, 'feature_graphic.png'), 'PNG')
    print("✓ Feature graphic: 1024x500\n")


# ============================================================
# 4. TV SCREENSHOTS (1920x1080) — styled promotional screens
# ============================================================
def generate_tv_screenshots():
    """Generate TV screenshot promotional images."""
    out_dir = os.path.join(BASE, 'android/app/src/main/play/images/tvScreenshots')
    os.makedirs(out_dir, exist_ok=True)

    W, H = 1920, 1080

    screens = [
        ('tv_screenshot_01.png', 'Home Screen', 'System diagnostics at a glance'),
        ('tv_screenshot_02.png', 'Deep Scan', 'Full system analysis in progress'),
        ('tv_screenshot_03.png', 'Storage Clean', 'Free up space on your TV'),
        ('tv_screenshot_04.png', 'Bloatware Removal', 'Remove unwanted system apps'),
        ('tv_screenshot_05.png', 'Settings', 'Configure your TV Rescue preferences'),
    ]

    for filename, title, subtitle in screens:
        canvas = Image.new('RGBA', (W, H), BRAND_BG + (255,))
        draw = ImageDraw.Draw(canvas)

        # Decorative gold corner accents
        draw.rectangle([0, 0, W, 8], fill=BRAND_GOLD + (255,))
        draw.rectangle([0, H - 8, W, H], fill=BRAND_GOLD + (255,))
        draw.rectangle([0, 0, 8, H], fill=BRAND_GOLD + (255,))
        draw.rectangle([W - 8, 0, W, H], fill=BRAND_GOLD + (255,))

        # Logo in top-left
        logo_w = 320
        logo_h = int(logo_w * logo.size[1] / logo.size[0])
        logo_resized = logo.resize((logo_w, logo_h), Image.LANCZOS)
        canvas.paste(logo_resized, (80, 80), logo_resized)

        # Title text
        title_font = get_font(110, bold=True)
        draw.text((80, H // 2 - 120), title, font=title_font, fill=(255, 255, 255, 255))

        # Subtitle
        sub_font = get_font(56)
        draw.text((80, H // 2 - 10), subtitle, font=sub_font, fill=BRAND_GOLD + (255,))

        # Decorative line
        draw.rectangle([80, H // 2 + 60, 80 + 400, H // 2 + 66], fill=BRAND_GOLD + (255,))

        canvas.save(os.path.join(out_dir, filename), 'PNG')
        print(f"✓ Generated {filename}: {W}x{H}")

    print("✓ TV screenshots generated\n")


# ============================================================
# 5. PHONE SCREENSHOTS (1080x2400 / 9:16)
# ============================================================
def generate_phone_screenshots():
    """Generate phone screenshot promotional images."""
    out_dir = os.path.join(BASE, 'android/app/src/main/play/images/phoneScreenshots')
    os.makedirs(out_dir, exist_ok=True)

    W, H = 1080, 2400

    screens = [
        ('phone_screenshot_01.png', 'Deep Scan', 'Full system analysis'),
        ('phone_screenshot_02.png', 'Rescue Scan Orbit', 'TV Rescue scanning your system'),
    ]

    for filename, title, subtitle in screens:
        canvas = Image.new('RGBA', (W, H), BRAND_BG + (255,))
        draw = ImageDraw.Draw(canvas)

        # Top gold accent bar
        draw.rectangle([0, 0, W, 12], fill=BRAND_GOLD + (255,))

        # Logo centered top third
        logo_w = int(W * 0.55)
        logo_h = int(logo_w * logo.size[1] / logo.size[0])
        logo_resized = logo.resize((logo_w, logo_h), Image.LANCZOS)
        canvas.paste(logo_resized, ((W - logo_w) // 2, int(H * 0.18)), logo_resized)

        # Title
        title_font = get_font(90, bold=True)
        draw.text((W // 2, int(H * 0.52)), title, font=title_font, fill=(255, 255, 255, 255), anchor='mm')

        # Subtitle
        sub_font = get_font(48)
        draw.text((W // 2, int(H * 0.59)), subtitle, font=sub_font, fill=BRAND_GOLD + (255,), anchor='mm')

        canvas.save(os.path.join(out_dir, filename), 'PNG')
        print(f"✓ Generated {filename}: {W}x{H}")

    print("✓ Phone screenshots generated\n")


# ============================================================
# Main
# ============================================================
if __name__ == '__main__':
    print("=" * 60)
    print("TV Rescue — Visual Asset Generator")
    print("=" * 60)
    print()

    generate_app_icons()
    generate_play_icon()
    generate_feature_graphic()
    generate_tv_screenshots()
    generate_phone_screenshots()

    print("=" * 60)
    print("All visual assets generated successfully!")
    print("=" * 60)
