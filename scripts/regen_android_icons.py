"""Build solid CHR launcher icons (no white adaptive crop)."""
from PIL import Image
import os

SRC = r"C:\Users\HP\chrjobs-app\icon-512.png"
RES = r"C:\Users\HP\chrjobs-app\android\CHRJobs\app\src\main\res"
PLAY = r"C:\Users\HP\chrjobs-app\playstore-screenshots\play-icon-512.png"
BG = (79, 52, 46, 255)  # #4F342E brand brown


def extract_logo(src: Image.Image) -> Image.Image:
    w, h = src.size
    px = src.load()
    minx, miny, maxx, maxy = w, h, 0, 0
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            # Keep ink (brown/yellow/dark), drop near-white paper
            if a < 40:
                continue
            if r > 235 and g > 235 and b > 230:
                continue
            minx = min(minx, x)
            miny = min(miny, y)
            maxx = max(maxx, x)
            maxy = max(maxy, y)
    logo = src.crop((minx, miny, maxx + 1, maxy + 1)).convert("RGBA")
    # Make residual near-white pixels transparent so brown canvas shows through
    lp = logo.load()
    lw, lh = logo.size
    for y in range(lh):
        for x in range(lw):
            r, g, b, a = lp[x, y]
            if a > 0 and r > 235 and g > 235 and b > 230:
                lp[x, y] = (0, 0, 0, 0)
    return logo


def make_icon(size: int, logo: Image.Image, fill: float = 0.82) -> Image.Image:
    canvas = Image.new("RGBA", (size, size), BG)
    target = int(size * fill)
    lw, lh = logo.size
    ratio = min(target / lw, target / lh)
    nw, nh = max(1, int(lw * ratio)), max(1, int(lh * ratio))
    resized = logo.resize((nw, nh), Image.Resampling.LANCZOS)
    x = (size - nw) // 2
    y = (size - nh) // 2
    canvas.alpha_composite(resized, (x, y))
    return canvas


def main():
    src = Image.open(SRC).convert("RGBA")
    logo = extract_logo(src)
    print("logo", logo.size)

    densities = {
        "mipmap-mdpi": 48,
        "mipmap-hdpi": 72,
        "mipmap-xhdpi": 96,
        "mipmap-xxhdpi": 144,
        "mipmap-xxxhdpi": 192,
    }
    # Adaptive foreground = same solid icon (no transparency) so OEMs can't show white
    fg_sizes = {
        "mipmap-mdpi": 108,
        "mipmap-hdpi": 162,
        "mipmap-xhdpi": 216,
        "mipmap-xxhdpi": 324,
        "mipmap-xxxhdpi": 432,
    }

    for folder, size in densities.items():
        out = os.path.join(RES, folder)
        os.makedirs(out, exist_ok=True)
        icon = make_icon(size, logo, 0.84)
        icon.save(os.path.join(out, "ic_launcher.png"))
        icon.save(os.path.join(out, "ic_launcher_round.png"))

    for folder, size in fg_sizes.items():
        out = os.path.join(RES, folder)
        fg = make_icon(size, logo, 0.70)  # slightly smaller for adaptive safe zone
        fg.save(os.path.join(out, "ic_launcher_foreground.png"))

    play = make_icon(512, logo, 0.84).convert("RGB")
    play.save(PLAY)
    print("OK icons + play-icon-512")


if __name__ == "__main__":
    main()
