"""Render the CHR logo (same shapes as the in-app SVG) into Android launcher + Play icons."""
import math
import os

from PIL import Image, ImageDraw, ImageFont

ROOT = r"C:\Users\HP\chrjobs-app"
RES = os.path.join(ROOT, r"android\CHRJobs\app\src\main\res")
PLAY = os.path.join(ROOT, r"playstore-screenshots\play-icon-512.png")
PREVIEW = os.path.join(ROOT, r"playstore-screenshots\launcher-preview.png")
FONT = r"C:\Windows\Fonts\georgiab.ttf"

BG = (253, 250, 247, 255)    # #FDFAF7
DARK = (78, 52, 46, 255)     # #4E342E
GOLD = (241, 196, 15, 255)   # #F1C40F

# Logo bounds in SVG viewBox units (dome + knob + base plate)
LOGO_MIN_X, LOGO_MAX_X = 20.0, 80.0
LOGO_MIN_Y, LOGO_MAX_Y = 20.0, 75.0
SS = 4  # supersampling


def cubic(p0, p1, p2, p3, n=64):
    pts = []
    for i in range(n + 1):
        t = i / n
        mt = 1 - t
        x = mt**3 * p0[0] + 3 * mt**2 * t * p1[0] + 3 * mt * t**2 * p2[0] + t**3 * p3[0]
        y = mt**3 * p0[1] + 3 * mt**2 * t * p1[1] + 3 * mt * t**2 * p2[1] + t**3 * p3[1]
        pts.append((x, y))
    return pts


def quad(p0, p1, p2, n=48):
    pts = []
    for i in range(n + 1):
        t = i / n
        mt = 1 - t
        pts.append((mt * mt * p0[0] + 2 * mt * t * p1[0] + t * t * p2[0],
                    mt * mt * p0[1] + 2 * mt * t * p1[1] + t * t * p2[1]))
    return pts


def stroke(draw, pts, width, color):
    # Thick lines in PIL leave jagged seams; stamp round dots densely along the path instead.
    r = width / 2
    step = max(r / 6, 0.5)
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        dist = math.hypot(x1 - x0, y1 - y0)
        n = max(1, int(dist / step))
        for i in range(n + 1):
            t = i / n
            x = x0 + (x1 - x0) * t
            y = y0 + (y1 - y0) * t
            draw.ellipse((x - r, y - r, x + r, y + r), fill=color)


def draw_logo(size, logo_width, bg=None):
    """Return RGBA image `size`x`size` with the logo centred, `logo_width` px wide."""
    big = size * SS
    img = Image.new("RGBA", (big, big), bg if bg else (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    scale = logo_width * SS / (LOGO_MAX_X - LOGO_MIN_X)
    cx_units = (LOGO_MIN_X + LOGO_MAX_X) / 2
    cy_units = (LOGO_MIN_Y + LOGO_MAX_Y) / 2

    def P(x, y):
        return ((x - cx_units) * scale + big / 2, (y - cy_units) * scale + big / 2)

    # Base plate: M20 70 H80 C80 70 75 75 50 75 C25 75 20 70 20 70 Z
    plate = [P(20, 70), P(80, 70)]
    plate += [P(*p) for p in cubic((80, 70), (80, 70), (75, 75), (50, 75))]
    plate += [P(*p) for p in cubic((50, 75), (25, 75), (20, 70), (20, 70))]
    d.polygon(plate, fill=DARK)

    # Dome: M25 68 C25 40 35 30 50 30 C65 30 75 40 75 68 (stroke 8, round caps)
    dome = [P(*p) for p in cubic((25, 68), (25, 40), (35, 30), (50, 30))]
    dome += [P(*p) for p in cubic((50, 30), (65, 30), (75, 40), (75, 68))][1:]
    stroke(d, dome, 8 * scale, DARK)

    # Knob: circle cx50 cy25 r5
    kx, ky = P(50, 25)
    r = 5 * scale
    d.ellipse((kx - r, ky - r, kx + r, ky + r), fill=GOLD)

    # Gold arc: M40 45 Q50 38 60 45 (stroke 3)
    arc = [P(*p) for p in quad((40, 45), (50, 38), (60, 45))]
    stroke(d, arc, 3 * scale, GOLD)

    # "CHR" text, baseline-ish at y=58, size 14 units
    font = ImageFont.truetype(FONT, int(14 * scale))
    tx, ty = P(50, 58)
    d.text((tx, ty), "CHR", font=font, fill=DARK, anchor="ms")

    return img.resize((size, size), Image.Resampling.LANCZOS)


def circle_mask(size):
    m = Image.new("L", (size * SS, size * SS), 0)
    ImageDraw.Draw(m).ellipse((0, 0, size * SS - 1, size * SS - 1), fill=255)
    return m.resize((size, size), Image.Resampling.LANCZOS)


def main():
    legacy = {"mipmap-mdpi": 48, "mipmap-hdpi": 72, "mipmap-xhdpi": 96,
              "mipmap-xxhdpi": 144, "mipmap-xxxhdpi": 192}
    adaptive = {"mipmap-mdpi": 108, "mipmap-hdpi": 162, "mipmap-xhdpi": 216,
                "mipmap-xxhdpi": 324, "mipmap-xxxhdpi": 432}

    for folder, size in legacy.items():
        out = os.path.join(RES, folder)
        os.makedirs(out, exist_ok=True)
        square = draw_logo(size, size * 0.72, BG)
        square.save(os.path.join(out, "ic_launcher.png"))
        round_icon = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        round_icon.paste(draw_logo(size, size * 0.66, BG), (0, 0), circle_mask(size))
        round_icon.save(os.path.join(out, "ic_launcher_round.png"))

    # Adaptive foreground: 108dp canvas, logo kept inside the 66dp safe zone
    for folder, size in adaptive.items():
        fg = draw_logo(size, size * 0.46)
        fg.save(os.path.join(RES, folder, "ic_launcher_foreground.png"))

    draw_logo(512, 512 * 0.72, BG).convert("RGB").save(PLAY)

    # Preview of what launchers show (circle + squircle masks over the adaptive layers)
    tile = 432
    fg = draw_logo(tile, tile * 0.46)
    base = Image.new("RGBA", (tile, tile), BG)
    base.alpha_composite(fg)
    crop = base.crop((tile // 6, tile // 6, tile - tile // 6, tile - tile // 6))  # 72/108 visible
    vis = crop.size[0]
    preview = Image.new("RGBA", (vis * 3 + 80, vis + 40), (40, 40, 40, 255))
    preview.paste(crop, (20, 20), circle_mask(vis))
    sq = Image.new("L", (vis * SS, vis * SS), 0)
    ImageDraw.Draw(sq).rounded_rectangle((0, 0, vis * SS - 1, vis * SS - 1), radius=vis * SS // 4, fill=255)
    preview.paste(crop, (vis + 40, 20), sq.resize((vis, vis), Image.Resampling.LANCZOS))
    preview.paste(Image.open(PLAY).convert("RGBA").resize((vis, vis)), (vis * 2 + 60, 20))
    preview.convert("RGB").save(PREVIEW)
    print("icons OK")


if __name__ == "__main__":
    main()
