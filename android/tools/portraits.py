#!/usr/bin/env python3
"""Generate the bundled sample people for Homebodies (offline demo profiles).

Illustrated, not photographic: the offline build ships people images that are
unmistakably placeholders, carry no license or EXIF baggage (PIL writes JFIF
only) and still read as human at card size.  Deterministic, so re-running
reproduces the same set.

    python3 tools/portraits.py [out_dir]

Writes photo_01..photo_12 (portrait cards) and photo_couple (auth hero) as
720x900 JPEGs into out_dir (default: app/src/main/res/drawable-nodpi).

Anatomy rules learned the hard way, keep them:
  * the skull is a rounded jaw shape, never a plain circle;
  * hair is an ellipse concentric with the skull, with the face punched out of
    it lower down, so the hairline follows the head and can never detach;
  * the hairline gets strands on the forehead and the mass gets low-contrast
    sheen arcs -- a bare ring around a bald face reads as a helmet or hoodie;
  * expressions are warm (open or curved mouths); a straight line mouth reads
    as dead;
  * ears only show for short hair; a bun is anchored with a band or it reads
    as a ball glued to the crown (ponytails hang behind the shoulder instead).
"""
from __future__ import annotations

import math
import os
import random
import sys

from PIL import Image, ImageDraw, ImageFilter

W, H = 720, 900
SS = 3  # shapes are drawn at 3x and downscaled: that is our antialiasing
SW, SH = W * SS, H * SS
RS = Image.Resampling.LANCZOS

# Backdrops stay dark: the deck card paints name + stats over the photo, so the
# lower half has to keep white text legible (see vignette()).
BACKDROPS = [
    ((40, 24, 46), (16, 10, 20)),
    ((24, 36, 48), (10, 18, 26)),
    ((48, 26, 30), (20, 11, 13)),
    ((24, 42, 38), (11, 22, 20)),
    ((46, 34, 20), (19, 15, 10)),
    ((34, 26, 50), (15, 12, 24)),
    ((20, 40, 44), (10, 21, 23)),
    ((50, 24, 40), (22, 12, 18)),
]
SKIN = [
    (231, 197, 168), (208, 160, 124), (178, 124, 90), (142, 94, 63),
    (106, 68, 47), (247, 224, 199), (190, 140, 105), (124, 80, 55),
]
HAIR = [
    (34, 28, 26), (76, 47, 33), (126, 87, 54), (200, 172, 131),
    (60, 46, 68), (152, 62, 60), (22, 24, 28), (98, 98, 106),
    (40, 58, 92), (110, 40, 66),
]
TOPS = [
    (204, 64, 100), (54, 92, 132), (112, 98, 172), (66, 118, 106),
    (192, 150, 90), (80, 80, 98), (164, 84, 126), (46, 110, 142),
    (138, 60, 92), (36, 96, 128),
]
WRAPS = [(120, 66, 118), (58, 92, 120), (112, 84, 60), (78, 60, 108), (48, 104, 96)]
STYLES = ["short", "fade", "bob", "long", "ponytail", "curls", "waves", "wrap"]
SHORT_STYLES = ("short", "fade", "curls", "ponytail")


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def tone_for(skin, hair, t=0.5):
    return lerp(lerp(hair, skin, 0.25), (12, 10, 14), t)


def backdrop(rng, top, bottom):
    img = Image.new("RGB", (SW, SH))
    d = ImageDraw.Draw(img)
    for y in range(SH):
        d.line([(0, y), (SW, y)], fill=lerp(top, bottom, y / SH))
    glow = Image.new("L", (SW // 4, SH // 4), 0)
    gd = ImageDraw.Draw(glow)
    gd.ellipse((SW // 16, SH // 22, SW * 3 // 4, SH * 5 // 6), fill=118)
    glow = glow.filter(ImageFilter.GaussianBlur(SW // 22)).resize((SW, SH), RS)
    lift = Image.new("RGB", (SW, SH), (255, 250, 252))
    return Image.composite(lift, img, glow.point(lambda v: v // 3))


def vignette(img):
    """Press the lower half down so white card text stays legible over it."""
    grad = Image.new("L", (SW, SH), 0)
    gd = ImageDraw.Draw(grad)
    for y in range(SH):
        t = max(0.0, (y - SH * 0.50) / (SH * 0.50))
        gd.line([(0, y), (SW, y)], fill=int(158 * t))
    return Image.composite(Image.new("RGB", (SW, SH), (10, 8, 14)), img, grad)


class Figure:
    """One person on a transparent full-tile layer.

    Paint order: back hair mass, shoulders, neck, skull, hair mass + face
    window, fringe/strands, ears, face features, accessories.
    """

    def __init__(self, rng, skin, hair, top, style, cx, head_r, head_cy,
                 scale=1.0, tilt=0, fabric=None, warm=True):
        self.rng, self.skin, self.hair, self.top = rng, skin, hair, top
        self.style, self.cx, self.fabric = style, cx, fabric or top
        self.head_r, self.head_cy, self.scale, self.tilt = head_r, head_cy, scale, tilt
        self.warm = warm
        self.rx = head_r
        self.ry = int(head_r * rng.uniform(1.12, 1.20))
        self.hr = int(head_r * 1.16)
        self.back = Image.new("RGBA", (SW, SH), (0, 0, 0, 0))
        self.layer = Image.new("RGBA", (SW, SH), (0, 0, 0, 0))
        self.show_ears = style in SHORT_STYLES

    # -- skull geometry: cranium ellipse + rounded jaw ----------------------
    def face_box(self, dy=0):
        cx, cy, rx, ry = self.cx, self.head_cy, self.rx, self.ry
        return [cx - rx, cy - int(ry * 1.0) + dy, cx + rx, cy + ry + dy]

    def draw_jaw(self, d, box, fill, ry=None):
        """Cranium ellipse plus a heavily rounded lower rect = a jaw."""
        rx, ry = self.rx, self.ry
        cx = (box[0] + box[2]) // 2
        top_of_jaw = box[1] + int((box[3] - box[1]) * 0.42)
        d.ellipse(box, fill=fill)
        d.rounded_rectangle([box[0] + int(rx * 0.04), top_of_jaw,
                             box[2] - int(rx * 0.04), box[3]],
                            radius=int(rx * 0.86), fill=fill)

    def draw_back(self):
        d = ImageDraw.Draw(self.back)
        cx, cy, hr, ry = self.cx, self.head_cy, self.hr, self.ry
        if self.style in ("long", "waves"):
            drop = int(SH * (0.30 if self.style == "long" else 0.24))
            d.rounded_rectangle([cx - hr, cy - int(hr * 0.86), cx + hr, cy + ry + drop],
                                radius=int(hr * 0.62), fill=self.hair + (255,))
        elif self.style == "ponytail":
            side = 1 if self.rng.random() < 0.5 else -1
            px = cx + side * int(hr * 0.92)
            d.rounded_rectangle(
                [px - int(hr * 0.3), cy - int(hr * 0.2),
                 px + int(hr * 0.3), cy + ry + int(SH * 0.20)],
                radius=int(hr * 0.28), fill=self.hair + (255,))
        elif self.style == "wrap":
            d.rounded_rectangle([cx - hr, cy - int(hr * 1.0), cx + hr, cy + ry + int(SH * 0.14)],
                                radius=int(hr * 0.58), fill=self.fabric + (255,))

    def draw_body(self):
        d = ImageDraw.Draw(self.layer)
        cx, cy, rx, ry = self.cx, self.head_cy, self.rx, self.ry
        shoulder = int(SW * 0.94 * self.scale)
        body_top = cy + int(ry * 0.90)
        neck_w = int(rx * 0.42)
        d.rounded_rectangle([cx - shoulder // 2, body_top, cx + shoulder // 2, SH + SS * 60],
                            radius=int(SW * 0.30), fill=self.top + (255,))
        d.ellipse([cx - int(neck_w * 1.7), body_top - int(SW * 0.02),
                   cx + int(neck_w * 1.7), body_top + int(SW * 0.10)],
                  fill=lerp(self.top, (0, 0, 0), 0.10) + (255,))
        d.rounded_rectangle([cx - neck_w, cy + int(ry * 0.44), cx + neck_w, body_top + SS * 8],
                            radius=neck_w // 2, fill=lerp(self.skin, (0, 0, 0), 0.16) + (255,))

    def draw_hair_mass_and_face(self):
        d = ImageDraw.Draw(self.layer)
        cx, cy, hr, ry = self.cx, self.head_cy, self.hr, self.ry
        if self.style == "wrap":
            # Head fabric: a soft shell, then the face opening.
            self.draw_jaw(d, self.face_box(dy=int(ry * 0.16)), self.skin + (255,))
            d.ellipse([cx - hr, cy - int(hr * 1.02), cx + hr, cy + int(hr * 1.02)],
                      outline=lerp(self.fabric, (255, 255, 255), 0.14) + (255,),
                      width=SS * 14)
            return
        # Hair = full ellipse; the face is punched out of it lower down.
        d.ellipse([cx - hr, cy - int(hr * 1.04), cx + hr, cy + int(hr * 1.04)],
                  fill=self.hair + (255,))
        if self.style == "curls":
            for _ in range(34):
                a = self.rng.uniform(-math.pi * 1.04, -math.pi * 0.0)
                r = int(hr * self.rng.uniform(0.15, 0.24))
                px = cx + int(hr * 0.98 * math.cos(a))
                py = cy + int(hr * 0.98 * math.sin(a))
                d.ellipse([px - r, py - r, px + r, py + r], fill=self.hair + (255,))
            for _ in range(10):  # curls framing the cheeks
                a = self.rng.choice((-0.25, 3.35)) + self.rng.uniform(-0.25, 0.25)
                r = int(hr * self.rng.uniform(0.12, 0.18))
                px = cx + int(hr * 0.9 * math.cos(a))
                py = cy + int(hr * 0.55 * math.sin(a))
                d.ellipse([px - r, py - r, px + r, py + r], fill=self.hair + (255,))
        if self.style == "bob":
            for side in (-1, 1):
                sx = cx + side * int(self.rx * 0.84)
                d.rounded_rectangle([sx - int(self.rx * 0.3), cy - int(ry * 0.3),
                                     sx + int(self.rx * 0.3), cy + int(ry * 1.06)],
                                    radius=int(self.rx * 0.28), fill=self.hair + (255,))
        # The face window, offset down so a band of hair survives on top.
        self.draw_jaw(d, self.face_box(dy=int(ry * self.rng.uniform(0.20, 0.30))),
                      self.skin + (255,))
        # Sheen: low-contrast arcs that follow the skull, not a bright rim.
        sheen = lerp(self.hair, (255, 255, 255), 0.12 if self.style != "fade" else 0.20)
        # Stay inside the hair mass: long/bob hair tops out at 0.86 hr, and an
        # arc cut to the skull circle drifts off it as a floating stroke.
        mass_top = 0.80 if self.style in ("long", "bob") else 0.94
        for k in range(2 if self.style in ("fade", "short") else 3):
            inset = int(hr * (0.06 + 0.11 * k))
            d.arc([cx - int(hr * mass_top) + inset, cy - int(hr * mass_top) + inset,
                   cx + int(hr * mass_top) - inset, cy + int(hr * mass_top) - inset],
                  215 + 12 * k, 320 - 12 * k, fill=sheen + (255,), width=SS * 5)

    def draw_hairline(self):
        """Strands over the forehead: a bare ellipse face reads as a mannequin."""
        if self.style == "wrap":
            return
        d = ImageDraw.Draw(self.layer)
        cx, cy, rx, ry, hr = self.cx, self.head_cy, self.rx, self.ry, self.hr
        part = self.rng.choice((-1, 1))
        fringe_low = cy - int(ry * 0.28) + self.rng.randint(-SS * 10, SS * 10)
        # The sweep must stay under the hair mass, or its peak sticks out of the
        # silhouette as two strokes ending in mid-air (long/bob top out lower).
        mass_top = cy - int(hr * (0.78 if self.style in ("long", "bob") else 0.92))
        peak = min(cy - int(ry * 1.02), mass_top)
        d.polygon(
            [(cx - int(rx * 0.98), cy - int(ry * 0.34)),
             (cx - int(rx * 0.2), peak),
             (cx + int(rx * 0.9), cy - int(ry * 0.5)),
             (cx + int(rx * 0.98), fringe_low),
             (cx + int(rx * 0.1), cy - int(ry * 0.42)),
             (cx - int(rx * 0.9), fringe_low + int(ry * 0.10))],
            fill=self.hair + (255,))
        for i in range(3):  # strand separations, subtle
            off = int(rx * (0.30 + 0.34 * i)) * (1 if part < 0 else -1)
            # Clamp the arc's half-width inside the hair mass, or its tips are
            # left floating in the background on either side of the crown.
            hw = min(abs(off) + int(rx * 0.2), int(hr * 0.86))
            d.arc([cx - hw, cy - int(ry * 1.0),
                   cx + hw, fringe_low + int(ry * 0.2)],
                  235, 315, fill=lerp(self.hair, (0, 0, 0), 0.18) + (255,), width=SS * 4)
        if self.style in SHORT_STYLES:  # temple hair + sideburns
            for side in (-1, 1):
                tx = cx + side * int(rx * 0.92)
                d.rounded_rectangle([tx - int(rx * 0.1), cy - int(ry * 0.42),
                                     tx + int(rx * 0.1), cy + int(ry * 0.16)],
                                    radius=int(rx * 0.1), fill=self.hair + (255,))

    def draw_ears(self):
        if not self.show_ears:
            return
        d = ImageDraw.Draw(self.layer)
        cx, cy, rx, ry = self.cx, self.head_cy, self.rx, self.ry
        for side in (-1, 1):
            ex = cx + side * int(rx * 0.98)
            d.ellipse([ex - SS * 11, cy - SS * 6, ex + SS * 11, cy + SS * 30],
                      fill=lerp(self.skin, (0, 0, 0), 0.10) + (255,))

    def draw_face(self, forced_mouth=None):
        d = ImageDraw.Draw(self.layer)
        cx, cy, rx, ry = self.cx, self.head_cy, self.rx, self.ry
        tone = tone_for(self.skin, self.hair)
        eye_y = cy + int(ry * 0.10)
        gap = int(rx * self.rng.uniform(0.36, 0.42))
        style = self.rng.choice(("dot", "arc", "almond"))
        for side in (-1, 1):
            ex = cx + side * gap
            if style == "arc":
                d.arc([ex - SS * 22, eye_y - SS * 15, ex + SS * 22, eye_y + SS * 15],
                      205, 335, fill=tone + (255,), width=SS * 6)
            elif style == "dot":
                r = SS * 9
                d.ellipse([ex - r, eye_y - r, ex + r, eye_y + r], fill=tone + (255,))
            else:  # almond: a slit of white behind the pupil, the warmest read
                d.ellipse([ex - SS * 17, eye_y - SS * 9, ex + SS * 17, eye_y + SS * 9],
                          fill=(252, 248, 246, 255))
                r = SS * 8
                d.ellipse([ex - r, eye_y - r, ex + r, eye_y + r], fill=tone + (255,))
            # brows lift the face; a face without them reads dead
            d.arc([ex - SS * 24, eye_y - SS * 42, ex + SS * 24, eye_y - SS * 12],
                  220, 320, fill=lerp(self.hair, (0, 0, 0), 0.10) + (255,), width=SS * 5)
        mouth = forced_mouth or self.rng.choice(
            ("small", "wide", "open", "smirk") if self.warm else ("small", "flat"))
        mw = int(rx * self.rng.uniform(0.24, 0.34))
        my = cy + int(ry * self.rng.uniform(0.44, 0.54))
        warm_tone = lerp(self.skin, (124, 30, 38), 0.62)  # must read on every skin
        if mouth == "flat":
            d.line([cx - mw, my, cx + mw, my], fill=warm_tone + (255,), width=SS * 6)
        elif mouth == "open":
            d.pieslice([cx - mw, my - int(mw * 0.8), cx + mw, my + int(mw * 0.8)],
                       15, 165, fill=lerp(warm_tone, (20, 8, 10), 0.5) + (255,))
        elif mouth == "smirk":
            d.arc([cx - mw, my - SS * 18, cx + mw, my + SS * 22], 35, 150,
                  fill=warm_tone + (255,), width=SS * 7)
        else:
            depth = SS * (34 if mouth == "wide" else 20)
            d.arc([cx - mw, my - depth // 2, cx + mw, my + depth // 2],
                  20, 160, fill=warm_tone + (255,), width=SS * 7)
        if self.rng.random() < 0.24:
            for side in (-1, 1):
                ex = cx + side * gap
                d.rounded_rectangle([ex - SS * 36, eye_y - SS * 30, ex + SS * 36, eye_y + SS * 28],
                                    radius=SS * 12, outline=(26, 22, 28, 226), width=SS * 5)
            d.line([cx - gap + SS * 36, eye_y - SS * 2, cx + gap - SS * 36, eye_y - SS * 2],
                   fill=(26, 22, 28, 226), width=SS * 5)
        if self.show_ears and self.rng.random() < 0.24:
            side = self.rng.choice((-1, 1))
            ex = cx + side * int(rx * 0.94)
            r = SS * 7
            d.ellipse([ex - r, cy + SS * 26, ex + r, cy + SS * 40], fill=(214, 180, 110, 255))

    def compose(self):
        out = Image.alpha_composite(self.back, self.layer)
        if self.tilt:
            out = out.rotate(self.tilt, resample=Image.Resampling.BICUBIC,
                             center=(self.cx, self.head_cy + SS * 90))
        return out

    def paint(self, img, forced_mouth=None):
        self.draw_back()
        self.draw_body()
        self.draw_hair_mass_and_face()
        self.draw_hairline()
        self.draw_ears()
        self.draw_face(forced_mouth)
        layer = self.compose()
        img.paste(layer, (0, 0), layer)


def portrait(seed):
    rng = random.Random(seed)
    top, bottom = BACKDROPS[rng.randrange(len(BACKDROPS))]
    img = backdrop(rng, top, bottom)
    style = STYLES[rng.randrange(len(STYLES))]
    f = Figure(
        rng=rng,
        skin=SKIN[rng.randrange(len(SKIN))],
        hair=HAIR[rng.randrange(len(HAIR))],
        top=TOPS[rng.randrange(len(TOPS))],
        style=style,
        fabric=WRAPS[rng.randrange(len(WRAPS))],
        cx=SW // 2 + rng.randint(-int(SW * 0.04), int(SW * 0.04)),
        head_r=int(SW * (0.300 if rng.random() < 0.4 else 0.262)),
        head_cy=int(SH * (0.352 if rng.random() < 0.4 else 0.378)),
        scale=1.30 if rng.random() < 0.4 else 1.16,
        tilt=rng.choice([0, 0, -3, 3]),
    )
    f.paint(img)
    return vignette(img).resize((W, H), RS)


def couple():
    """Two people, side by side, one stepped slightly back. Both warm."""
    rng = random.Random(7001)
    top, bottom = BACKDROPS[3]
    img = backdrop(rng, top, bottom)
    for cx_f, hr_f, cy_f, skin, hair, top_c, style, tilt, mouth in (
        (0.315, 0.200, 0.452, SKIN[1], HAIR[1], TOPS[0], "long", -3, "wide"),
        (0.700, 0.216, 0.428, SKIN[5], HAIR[0], TOPS[7], "bob", 3, "small"),
    ):
        f = Figure(rng, skin, hair, top_c, style, cx=int(SW * cx_f),
                   head_r=int(SW * hr_f), head_cy=int(SH * cy_f),
                   scale=0.80, tilt=tilt)
        f.paint(img, forced_mouth=mouth)
    return vignette(img).resize((W, H), RS)


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
        os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
        "app", "src", "main", "res", "drawable-nodpi")
    os.makedirs(out, exist_ok=True)
    for i in range(1, 13):
        portrait(1000 + i * 37).save(
            os.path.join(out, f"photo_{i:02d}.jpg"), "JPEG", quality=88, optimize=True)
    couple().save(os.path.join(out, "photo_couple.jpg"), "JPEG", quality=88, optimize=True)
    print("wrote 13 images to", out)


if __name__ == "__main__":
    main()
