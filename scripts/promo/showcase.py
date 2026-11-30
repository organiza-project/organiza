"""Video 1, the showcase: every part of the app, one caption at a time. python3 showcase.py CLIPS_DIR OUT.mp4

The same style as the first reel: a title and a line over each emulator clip in a phone frame, between an
intro and an outro card. Clips come from record.sh; a missing clip is left out.
"""
import os
import sys

from PIL import ImageDraw

from motion import (ACCENT, INK, MUTED, W, ClipReader, ease_in_out, font, logo, phone, render, rise, span)

CLIPS = sys.argv[1]
PHONE = (180, 300, 720, 1600)
# Parts of a clip to cover, in the emulator's 1080x2400 pixels.
HIDE = {'metrics': (40, 1850, 1040, 2150)}

# name, start, speed, seconds shown, title, line
SHOTS = [
    ('onboard', 0.5, 1.6, 3.0, 'Set up in a minute', 'Every choice stays yours'),
    ('home', 0.0, 1.5, 3.2, 'Your day at a glance', 'Goals, focus sessions, what comes next'),
    ('focus', 0.5, 1.4, 3.2, 'Focus on demand', 'Pick a length and the apps to keep away'),
    ('block', 2.0, 1.0, 2.6, 'A pause, not a wall', 'Blocked apps and sites get a moment to think'),
    ('breathe', 1.8, 1.3, 2.8, 'Breathe first', 'Ten seconds, then you decide'),
    ('habits', 1.0, 1.8, 3.2, 'Habits that level you up', 'XP, health and ranks from level 1 to 100'),
    ('nudge', 1.8, 1.4, 3.6, 'Pauses for your habits', 'Optional: the phone stops until you tick one off'),
    ('notes', 1.5, 2.4, 3.2, 'Notes, typed or dictated', 'With reminders that nudge you'),
    ('calendar', 1.0, 1.3, 3.0, 'A calendar that guards focus', 'Events, reminders and focus blocks'),
    # Before the scroll, with the top apps covered: the emulator also runs apps that are not Organiza's to show.
    ('metrics', 2.4, 0.8, 2.6, 'See where your time goes', 'Screen time that never leaves your phone'),
    ('coach', 0.5, 1.6, 3.2, 'A coach on your own key', 'Optional AI, with names and links taken out first'),
    ('devices', 0.5, 1.4, 3.0, 'Every device in step', 'Habits and limits synced, sealed end to end'),
    ('widgets', 0.3, 1.2, 2.8, 'On your home screen', "Today's habits and your streak"),
]


def intro(img, t):
    logo(img, (W / 2, 640), 120, ease_in_out(span(t, 0.0, 0.7)))
    rise(img, 'Organiza', font(110, 'Bold'), INK, (W / 2, 920), t, 0.35)
    rise(img, 'Focus, habits and notes.', font(46, 'Regular'), MUTED, (W / 2, 1040), t, 0.6)
    rise(img, 'On your terms.', font(46, 'Regular'), MUTED, (W / 2, 1104), t, 0.75)


def outro(img, t):
    logo(img, (W / 2, 640), 120)
    rise(img, 'Organiza', font(110, 'Bold'), INK, (W / 2, 920), t, 0.0)
    rise(img, 'Free and open source. Forever.', font(46, 'SemiBold'), INK, (W / 2, 1040), t, 0.25)
    rise(img, 'Android · Linux · Windows', font(40, 'Regular'), MUTED, (W / 2, 1120), t, 0.45)
    rise(img, 'github.com/organiza-project/organiza', font(36, 'Medium'), ACCENT, (W / 2, 1240), t, 0.65)


def shot(name, start, speed, title, line):
    clip = {}

    def draw(img, t):
        if 'reader' not in clip:
            clip['reader'] = ClipReader(f'{CLIPS}/{name}.mp4', start, speed, PHONE[2:])
        rise(img, title, font(68, 'Bold'), INK, (W / 2, 130), t, 0.0, distance=18)
        rise(img, line, font(36, 'Regular'), MUTED, (W / 2, 222), t, 0.12, distance=18)
        frame = clip['reader'].next()
        if name in HIDE:
            frame = frame.copy()
            ImageDraw.Draw(frame).rectangle([v * PHONE[2] / 1080 for v in HIDE[name]], fill=(255, 255, 255))
        phone(img, frame, PHONE, radius=48)
    return draw


scenes = [(2.4, intro)]
scenes += [(seconds, shot(name, start, speed, title, line)) for name, start, speed, seconds, title, line in SHOTS if os.path.exists(f'{CLIPS}/{name}.mp4')]
scenes += [(3.6, outro)]
print(f'{sys.argv[2]}: {render(sys.argv[2], scenes, fade=0.3):.1f}s')
