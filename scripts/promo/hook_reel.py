"""Video 2, the hook reel: doomscrolling and broken promises, then the pause. python3 hook_reel.py CLIPS_DIR OUT.mp4

Motion graphics are drawn frame by frame; the app itself comes from emulator clips recorded by record.sh.
"""
import random
import sys

from PIL import Image, ImageDraw

from motion import (ACCENT, ALARM, DEEP, FLAME, H, INK, MUTED, STAGE, W, ClipReader, back_out, chip, ease_in_out, ease_out,
                    emoji, font, logo, paste, phone, pop, render, rise, shadowed, span, text, text_layer, wave)

CLIPS = sys.argv[1]
PHONE = (210, 380, 660, 1467)


def feed(img, t):
    """A feed flying past, the day's screen time climbing, and the question."""
    d = ImageDraw.Draw(img)
    rng = random.Random(4)
    cards = [(rng.randint(260, 520), rng.choice([(48, 48, 52), (40, 44, 54), (56, 46, 50)])) for _ in range(40)]
    speed = 900 + 2600 * ease_in_out(span(t, 0, 2.2))
    offset = (speed * t) % sum(h + 28 for h, _ in cards)
    y = -offset
    for height, color in cards * 2:
        if y > H:
            break
        if y + height > 0:
            d.rounded_rectangle((90, y, W - 90, y + height), radius=36, fill=color)
            d.ellipse((130, y + 34, 190, y + 94), fill=(80, 80, 88))
            d.rounded_rectangle((214, y + 44, 520, y + 66), radius=11, fill=(80, 80, 88))
            d.rounded_rectangle((130, y + 120, W - 130, y + height - 40), radius=22, fill=(66, 66, 72))
        y += height + 28
    # Darken the feed so the words read.
    img.alpha_composite(Image.new('RGBA', (W, H), (10, 10, 10, 150)))
    minutes = int(238 + 34 * ease_in_out(span(t, 0, 3.0)))
    text(img, 'SCREEN TIME TODAY', font(34, 'SemiBold'), MUTED, (W / 2, 210))
    text(img, f'{minutes // 60}h {minutes % 60:02d}m', font(120, 'Bold'), ALARM, (W / 2, 320))
    pop(img, 'Still', font(170, 'Bold'), INK, (W / 2, 860), t, 0.5)
    pop(img, 'scrolling?', font(170, 'Bold'), INK, (W / 2, 1060), t, 0.9)


def monday(img, t):
    """The Monday that was going to change everything, week after week."""
    rise(img, 'You said Monday', font(92, 'Bold'), INK, (W / 2, 640), t, 0.1)
    rise(img, "you'd start over.", font(92, 'Bold'), INK, (W / 2, 760), t, 0.45)
    for i in range(3):
        x = W / 2 + (i - 1) * 290
        p = back_out(span(t, 1.0 + i * 0.45, 0.35))
        card = Image.new('RGBA', (230, 250), (0, 0, 0, 0))
        cd = ImageDraw.Draw(card)
        cd.rounded_rectangle((0, 0, 229, 249), radius=28, fill=(38, 38, 42))
        cd.rounded_rectangle((0, 0, 229, 64), radius=28, fill=ALARM)
        cd.rectangle((0, 36, 229, 64), fill=ALARM)
        mon = text_layer('MON', font(40, 'Bold'), INK)
        card.alpha_composite(mon, ((230 - mon.width) // 2, 12))
        week = text_layer(f'week {i + 1}', font(36, 'Medium'), MUTED)
        card.alpha_composite(week, ((230 - week.width) // 2, 140))
        paste(img, card, (x, 1120), min(1, p * 2), max(0.01, 0.7 + 0.3 * p))
        # Each Monday is crossed out a moment after it lands.
        s = ease_out(span(t, 1.3 + i * 0.45, 0.25))
        if s > 0:
            ImageDraw.Draw(img).line((x - 100, 1010, x - 100 + 200 * s, 1010 + 220 * s), fill=ALARM, width=16)


def late(img, t):
    """It is past one in the morning, one more video at a time."""
    minute = 7 + int(5 * ease_in_out(span(t, 0.3, 1.8)))
    text(img, f'1:{minute:02d}', font(260, 'Bold'), INK, (W / 2 - 40, 820))
    text(img, 'AM', font(80, 'SemiBold'), MUTED, (W / 2 + 300, 880))
    rise(img, 'one more video...', font(64, 'Medium'), MUTED, (W / 2, 1080), t, 0.5)


def question(img, t):
    """A circle opens to the brand colour, and breathes behind the question."""
    r = 1400 * ease_out(span(t, 0, 0.55))
    ImageDraw.Draw(img).ellipse((W / 2 - r, H / 2 - r, W / 2 + r, H / 2 + r), fill=DEEP)
    breath = 230 + 120 * wave(t, 3.2)
    ring = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(ring).ellipse((W / 2 - breath, 1300 - breath, W / 2 + breath, 1300 + breath), fill=(255, 255, 255, 46))
    img.alpha_composite(ring)
    rise(img, 'What if your phone', font(88, 'Bold'), INK, (W / 2, 640), t, 0.35)
    rise(img, 'made you pause?', font(88, 'Bold'), INK, (W / 2, 760), t, 0.65)
    rise(img, 'breathe in', font(48, 'Medium'), (220, 232, 255), (W / 2, 1300), t, 1.2)


def app_scene(name, start, speed, title, extra):
    clip = {}

    def draw(img, t):
        if 'reader' not in clip:
            clip['reader'] = ClipReader(f'{CLIPS}/{name}.mp4', start, speed, PHONE[2:])
        rise(img, title, font(72, 'Bold'), INK, (W / 2, 200), t, 0.05, distance=24)
        phone(img, clip['reader'].next(), PHONE)
        extra(img, t)
    return draw


def breathe_badge(img, t):
    p = back_out(span(t, 0.5, 0.4))
    paste(img, shadowed(chip('Breathe first. Then decide.', font(44, 'SemiBold'), INK, STAGE)), (W / 2, 1770), min(1, p * 2), max(0.01, p))


def xp_badge(img, t):
    fill = ease_in_out(span(t, 0.6, 1.6))
    card = Image.new('RGBA', (760, 170), (0, 0, 0, 0))
    cd = ImageDraw.Draw(card)
    cd.rounded_rectangle((0, 0, 759, 169), radius=36, fill=INK)
    level = 7 if fill < 1 else 8
    cd.text((40, 28), f'Level {level}', font=font(48, 'Bold'), fill=STAGE)
    cd.text((560, 34), '+10 XP', font=font(40, 'SemiBold'), fill=DEEP)
    cd.rounded_rectangle((40, 112, 720, 138), radius=13, fill=(220, 224, 230))
    cd.rounded_rectangle((40, 112, 40 + max(28, 680 * fill), 138), radius=13, fill=ACCENT)
    p = back_out(span(t, 0.3, 0.4))
    paste(img, shadowed(card), (W / 2, 1760), min(1, p * 2), max(0.01, p))
    # A burst of XP floats up as the bar fills.
    q = span(t, 1.0, 0.9)
    if 0 < q < 1:
        text(img, '+10 XP', font(64, 'Bold'), ACCENT, (W / 2 + 230, 1600 - 220 * ease_out(q)), 1 - q)


def streak_badge(img, t):
    days = 1 + int(11 * ease_out(span(t, 0.5, 1.5)))
    p = back_out(span(t, 0.3, 0.4))
    badge = chip(f'{days}-day streak', font(52, 'Bold'), INK, STAGE, lead=emoji('🔥', 60))
    paste(img, shadowed(badge), (W / 2, 1770), min(1, p * 2), max(0.01, p))


def promises(img, t):
    rise(img, 'And it stays yours.', font(80, 'Bold'), INK, (W / 2, 520), t, 0.0)
    for i, words in enumerate(['No account', 'No ads', 'No tracking', 'Free forever']):
        p = back_out(span(t, 0.4 + i * 0.35, 0.35))
        fill = ACCENT if i == 3 else (44, 44, 48)
        ink = STAGE if i == 3 else INK
        paste(img, chip(words, font(64, 'Bold'), fill, ink, pad=(56, 30)), (W / 2, 800 + i * 190), min(1, p * 2), max(0.01, p))


def outro(img, t):
    logo(img, (W / 2, 700), 130, ease_in_out(span(t, 0.0, 0.8)))
    rise(img, 'Organiza', font(130, 'Bold'), INK, (W / 2, 1000), t, 0.5)
    rise(img, 'Free on Android, Linux and Windows', font(46, 'Medium'), MUTED, (W / 2, 1130), t, 0.8)
    rise(img, 'github.com/organiza-project/organiza', font(40, 'SemiBold'), ACCENT, (W / 2, 1230), t, 1.0)
    p = back_out(span(t, 1.4, 0.4))
    paste(img, chip('Link in bio', font(48, 'Bold'), INK, STAGE, pad=(48, 24)), (W / 2, 1420), min(1, p * 2), max(0.01, p))


scenes = [
    (3.2, feed),
    (3.0, monday),
    (2.4, late),
    (2.8, question),
    (3.6, app_scene('block', 2.0, 1.2, 'A pause, not a wall', breathe_badge)),
    (3.6, app_scene('habits', 1.0, 1.8, 'Habits that level you up', xp_badge)),
    (3.6, app_scene('nudge', 1.8, 1.4, 'It pauses you for them', streak_badge)),
    (3.0, promises),
    (3.8, outro),
]
print(f'{sys.argv[2]}: {render(sys.argv[2], scenes):.1f}s')
