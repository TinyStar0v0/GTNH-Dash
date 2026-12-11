import os, re, zipfile
from PIL import Image

ROOT = r"C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard"
OUT = os.path.join(ROOT, "assets", "machines", "zh")
os.makedirs(OUT, exist_ok=True)

ZIP = r"C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh_machines\miaokatze_gtsr_machines.zip"

def fix_name(raw):
    try:
        return raw.encode("cp437").decode("gbk")
    except Exception:
        return raw

added = 0
skipped = 0
with zipfile.ZipFile(ZIP) as z:
    for info in z.infolist():
        if info.is_dir():
            continue
        name = fix_name(info.filename)
        base, ext = os.path.splitext(name)
        if ext.lower() not in (".webp", ".png", ".jpg", ".jpeg"):
            continue
        base = re.sub(r'[\\/:*?"<>|]', "_", base).strip()
        if not base:
            continue
        out = os.path.join(OUT, base + ".png")
        if os.path.exists(out):
            skipped += 1
            continue
        data = z.read(info)
        tmp = os.path.join(OUT, "__tmp")
        with open(tmp, "wb") as f:
            f.write(data)
        try:
            im = Image.open(tmp).convert("RGBA")
        except Exception:
            os.remove(tmp)
            continue
        m = max(im.size)
        if m > 256:
            im = im.resize((256, round(im.size[1] * 256 / m)), Image.LANCZOS)
        im.save(out, "PNG")
        os.remove(tmp)
        added += 1

print("gtsr added:", added, "skipped(existing):", skipped)

# ---- logo: white background -> transparent, trimmed, resized
SRC = r"C:\Users\lenovo\.dsh\attachments\v1\objects\3d\3df9f83557dfe70b72e5501b3868b41b99fcb320f0bd0d331f9c2b8e0a4244c8"
WEB = os.path.join(ROOT, "src", "assets", "gtnhdash", "web")
img = Image.open(SRC).convert("RGBA")
px = img.load()
w, h = img.size
for y in range(h):
    for x in range(w):
        r, g, b, a = px[x, y]
        mn = min(r, g, b)
        if mn >= 240:
            a = 0
        elif mn >= 215:
            a = int(a * (240 - mn) / 25.0)
        px[x, y] = (r, g, b, a)

bbox = img.getbbox()
if bbox:
    img = img.crop(bbox)

side = max(img.size)
canvas = Image.new("RGBA", (side, side), (0, 0, 0, 0))
canvas.paste(img, ((side - img.size[0]) // 2, (side - img.size[1]) // 2))
logo = canvas.resize((160, 160), Image.LANCZOS)
logo.save(os.path.join(WEB, "logo.png"), "PNG")
print("logo:", logo.size, "bbox:", bbox)
