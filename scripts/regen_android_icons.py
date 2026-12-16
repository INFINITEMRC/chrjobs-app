from PIL import Image
import os

src_path = r"C:\Users\HP\chrjobs-app\icon-512.png"
src = Image.open(src_path).convert("RGBA")
w, h = src.size
pixels = src.load()

minx, miny, maxx, maxy = w, h, 0, 0
for y in range(h):
    for x in range(w):
        r, g, b, a = pixels[x, y]
        if a > 40 and not (r > 235 and g > 235 and b > 230):
            minx = min(minx, x)
            miny = min(miny, y)
            maxx = max(maxx, x)
            maxy = max(maxy, y)

logo = src.crop((minx, miny, maxx + 1, maxy + 1))
print("cropped", logo.size)

BG = (79, 52, 46, 255)  # brand brown


def make_full(size, scale=0.78):
    canvas = Image.new("RGBA", (size, size), BG)
    target = int(size * scale)
    lw, lh = logo.size
    ratio = min(target / lw, target / lh)
    nw, nh = max(1, int(lw * ratio)), max(1, int(lh * ratio))
    resized = logo.resize((nw, nh), Image.Resampling.LANCZOS)
    x = (size - nw) // 2
    y = (size - nh) // 2
    canvas.alpha_composite(resized, (x, y))
    return canvas


def make_fg(size, scale=0.62):
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    target = int(size * scale)
    lw, lh = logo.size
    ratio = min(target / lw, target / lh)
    nw, nh = max(1, int(lw * ratio)), max(1, int(lh * ratio))
    resized = logo.resize((nw, nh), Image.Resampling.LANCZOS)
    x = (size - nw) // 2
    y = (size - nh) // 2
    canvas.alpha_composite(resized, (x, y))
    return canvas


densities = {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}
fg_densities = {
    "mipmap-mdpi": 108,
    "mipmap-hdpi": 162,
    "mipmap-xhdpi": 216,
    "mipmap-xxhdpi": 324,
    "mipmap-xxxhdpi": 432,
}

base = r"C:\Users\HP\chrjobs-app\android\CHRJobs\app\src\main\res"
for folder, size in densities.items():
    out_dir = os.path.join(base, folder)
    os.makedirs(out_dir, exist_ok=True)
    full = make_full(size, 0.78)
    full.save(os.path.join(out_dir, "ic_launcher.png"))
    full.save(os.path.join(out_dir, "ic_launcher_round.png"))

for folder, size in fg_densities.items():
    out_dir = os.path.join(base, folder)
    fg = make_fg(size, 0.62)
    fg.save(os.path.join(out_dir, "ic_launcher_foreground.png"))

play = make_full(512, 0.78).convert("RGB")
play.save(r"C:\Users\HP\chrjobs-app\playstore-screenshots\play-icon-512.png")
print("icons regenerated OK")
