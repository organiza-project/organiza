"""Shared drawing for the promo videos: fonts, easing, the logo, text that animates, clips in a phone frame."""
import math
import os
import subprocess

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
FONT = os.path.join(ROOT, 'site', 'fonts', 'geist.ttf')
EMOJI = '/usr/share/fonts/truetype/noto/NotoColorEmoji.ttf'
W, H, FPS = 1080, 1920, 30
STAGE, INK, MUTED = (20, 20, 20), (242, 244, 247), (160, 166, 176)
ACCENT, DEEP, ALARM, FLAME = (110, 162, 242), (29, 95, 191), (235, 87, 87), (255, 149, 0)

_fonts = {}


def font(size, weight='Regular'):
    key = (size, weight)
    if key not in _fonts:
        f = ImageFont.truetype(FONT, size)
        f.set_variation_by_name(weight)
        _fonts[key] = f
    return _fonts[key]


def clamp(x, lo=0.0, hi=1.0):
    return max(lo, min(hi, x))


def ease_out(t):
    return 1 - (1 - clamp(t)) ** 3


def ease_in_out(t):
    t = clamp(t)
    return 4 * t ** 3 if t < 0.5 else 1 - (-2 * t + 2) ** 3 / 2


def back_out(t, s=1.8):
    t = clamp(t) - 1
    return 1 + (s + 1) * t ** 3 + s * t ** 2


def span(t, start, length):
    """0 before [start], 1 after [start] + [length], linear between."""
    return clamp((t - start) / length)


def text_layer(text, f, fill):
    box = f.getbbox(text)
    layer = Image.new('RGBA', (box[2] - box[0] + 8, box[3] - box[1] + 8), (0, 0, 0, 0))
    ImageDraw.Draw(layer).text((4 - box[0], 4 - box[1]), text, font=f, fill=fill)
    return layer


def paste(img, layer, center, alpha=1.0, scale=1.0):
    """Pastes an RGBA [layer] centred on [center], faded by [alpha] and scaled by [scale]."""
    if alpha <= 0 or scale <= 0:
        return
    if scale != 1.0:
        layer = layer.resize((max(1, int(layer.width * scale)), max(1, int(layer.height * scale))), Image.LANCZOS)
    if alpha < 1.0:
        layer = layer.copy()
        layer.putalpha(layer.getchannel('A').point(lambda a: int(a * alpha)))
    img.alpha_composite(layer, (int(center[0] - layer.width / 2), int(center[1] - layer.height / 2)))


def text(img, words, f, fill, center, alpha=1.0, scale=1.0):
    paste(img, text_layer(words, f, fill), center, alpha, scale)


def rise(img, words, f, fill, center, t, start, length=0.45, distance=40):
    """Text that fades in while rising into place, from [start] seconds."""
    p = ease_out(span(t, start, length))
    text(img, words, f, fill, (center[0], center[1] + distance * (1 - p)), p)


def pop(img, words, f, fill, center, t, start, length=0.4):
    """Text that springs in from small."""
    p = span(t, start, length)
    text(img, words, f, fill, center, clamp(p * 3), 0.6 + 0.4 * back_out(p))


def emoji(char, size):
    f = ImageFont.truetype(EMOJI, 109)
    layer = Image.new('RGBA', (136, 128), (0, 0, 0, 0))
    ImageDraw.Draw(layer).text((0, 0), char, font=f, embedded_color=True)
    return layer.crop(layer.getbbox()).resize((size, size), Image.LANCZOS)


def logo(img, center, radius, sweep=1.0, ring=INK, dot=ACCENT):
    """The Organiza mark: an open ring around a point of focus; [sweep] draws the ring in."""
    d = ImageDraw.Draw(img)
    cx, cy = center
    width = int(radius * 0.405)
    if sweep > 0:
        d.arc((cx - radius, cy - radius, cx + radius, cy + radius), start=-15, end=-15 + 300 * sweep, fill=ring, width=width)
    r = radius * 0.274 * clamp(sweep * 1.5)
    if r > 0:
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=dot)


def chip(words, f, fill, ink, pad=(36, 22), lead=None):
    """A rounded label, optionally led by an emoji or small image."""
    words_layer = text_layer(words, f, ink)
    lead_w = lead.width + 14 if lead is not None else 0
    w, h = words_layer.width + lead_w + pad[0] * 2, max(words_layer.height, lead.height if lead else 0) + pad[1] * 2
    layer = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    ImageDraw.Draw(layer).rounded_rectangle((0, 0, w - 1, h - 1), radius=h // 2, fill=fill)
    x = pad[0]
    if lead is not None:
        layer.alpha_composite(lead, (x, (h - lead.height) // 2))
        x += lead_w
    layer.alpha_composite(words_layer, (x, (h - words_layer.height) // 2))
    return layer


def shadowed(layer, blur=24, offset=12, strength=110):
    """[layer] over a soft shadow, for cards that float over the phone."""
    out = Image.new('RGBA', (layer.width + blur * 4, layer.height + blur * 4), (0, 0, 0, 0))
    shadow = Image.new('RGBA', out.size, (0, 0, 0, 0))
    shadow.paste((0, 0, 0, strength), (blur * 2, blur * 2 + offset, blur * 2 + layer.width, blur * 2 + layer.height + offset), layer.getchannel('A'))
    out.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(blur)))
    out.alpha_composite(layer, (blur * 2, blur * 2))
    return out


class ClipReader:
    """Frames of an emulator clip, sped up and scaled, one at a time; the last frame holds when it runs out."""

    def __init__(self, path, start, speed, size):
        self.size = size
        self.last = Image.new('RGB', size, STAGE)
        vf = f'setpts=(PTS-STARTPTS)/{speed},fps={FPS},scale={size[0]}:{size[1]}:flags=lanczos'
        self.proc = subprocess.Popen(
            ['ffmpeg', '-v', 'error', '-ss', str(start), '-i', path, '-vf', vf, '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-'],
            # A scene stops reading before the clip ends, which ffmpeg reports as a broken pipe.
            stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
        )

    def next(self):
        raw = self.proc.stdout.read(self.size[0] * self.size[1] * 3)
        if len(raw) == self.size[0] * self.size[1] * 3:
            self.last = clean_status(Image.frombytes('RGB', self.size, raw))
        return self.last

    def close(self):
        self.proc.kill()


def clean_status(frame):
    """Paints over the status bar icons beside the clock: other apps' notifications are not ours to show."""
    w, h = frame.size
    ground = frame.getpixel((int(w * 0.55), int(h * 0.015)))
    ImageDraw.Draw(frame).rectangle((w * 110 / 1080, 0, w * 250 / 1080, h * 70 / 2400), fill=ground)
    return frame


def phone(img, frame, box, radius=52, alpha=1.0):
    """Puts a clip [frame] into [box] with rounded corners and a thin bezel."""
    x, y, w, h = box
    mask = Image.new('L', (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w - 1, h - 1), radius=radius, fill=int(255 * alpha))
    ImageDraw.Draw(img).rounded_rectangle((x - 4, y - 4, x + w + 3, y + h + 3), radius=radius + 4, outline=(70, 70, 70, int(255 * alpha)), width=4)
    img.paste(frame, (x, y), mask)


class Writer:
    """Frames in, an H.264 MP4 out, at 1080x1920 and 30 frames a second."""

    def __init__(self, path):
        self.proc = subprocess.Popen(
            ['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{W}x{H}', '-r', str(FPS), '-i', '-',
             '-c:v', 'libx264', '-crf', '19', '-preset', 'slow', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', path],
            stdin=subprocess.PIPE,
        )
        self.frames = 0

    def write(self, img):
        self.proc.stdin.write(img.convert('RGB').tobytes())
        self.frames += 1

    def close(self):
        self.proc.stdin.close()
        self.proc.wait()
        if self.proc.returncode != 0:
            raise SystemExit('ffmpeg failed')


def render(path, scenes, fade=0.2):
    """Draws [scenes], each (seconds, draw(img, t)), cross-fading [fade] seconds into each new one."""
    out = Writer(path)
    previous = None
    for seconds, draw in scenes:
        frames = round(seconds * FPS)
        last = None
        for i in range(frames):
            t = i / FPS
            img = Image.new('RGBA', (W, H), STAGE + (255,))
            draw(img, t)
            if previous is not None and t < fade:
                img = Image.blend(previous, img, ease_in_out(t / fade))
            out.write(img)
            last = img
        previous = last
    out.close()
    return out.frames / FPS


def wave(t, period):
    return 0.5 - 0.5 * math.cos(2 * math.pi * t / period)
