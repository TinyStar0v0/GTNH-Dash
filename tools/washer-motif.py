import os, subprocess
from PIL import Image, ImageDraw, ImageFont, ImageChops

ROOT = r"C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard"
OUT = os.path.join(ROOT, "docs", "render-samples")
SRC = r"C:\Users\lenovo\.dsh\attachments\v1\objects\58\58056bfa3260c3c0c49197686c2f9b1236e350dc5e5beae165527a62e580dc3f"
CS = os.path.join(ROOT, "src", "assets", "gtnhdash", "casing")

# 1) extract the left face of the source render
im = Image.open(SRC).convert("RGBA")
w, h = im.size
a = im.split()[3].load()
def span(y):
    xs = [x for x in range(w) if a[x, y] > 8]
    return (min(xs), max(xs)) if xs else None
rows = [y for y in range(h) if span(y)]
ymin = min(rows)
widest = max(rows, key=lambda y: (span(y)[1] - span(y)[0]))
L = (span(widest)[0], widest); R = (span(widest)[1], widest)
cx = (L[0] + R[0]) // 2
B = (cx, 2 * widest - ymin)
sideH = max(rows) - B[1]
quad = (L[0], L[1], B[0], B[1], B[0], B[1] + sideH, L[0], L[1] + sideH)
face = im.transform((64, 64), Image.QUAD, quad, Image.BICUBIC)

# 2) keep only what differs from the surrounding casing colour
px = face.load()
base = px[4, 32][:3]
mask = Image.new("L", (64, 64), 0)
mp = mask.load()
for y in range(64):
    for x in range(64):
        r, g, b, _ = px[x, y]
        d = max(abs(r - base[0]), abs(g - base[1]), abs(b - base[2]))
        if d > 22:
            mp[x, y] = 255
mask = mask.filter(ImageFilterMax(1)) if False else mask
bb = mask.getbbox()
print("motif bbox", bb, "base", base)
motif = face.crop(bb)
motif = motif.transpose(Image.FLIP_LEFT_RIGHT)   # the extracted face was mirrored
alpha = mask.crop(bb).transpose(Image.FLIP_LEFT_RIGHT)
motif.putalpha(alpha)
motif.save(os.path.join(OUT, "washer_motif.png"))

# 3) paste the motif onto each tier casing and render
tiers = ["LV", "MV", "HV", "EV", "IV", "LuV", "ZPM", "UV"]
cp = os.path.join(ROOT, "out") + ";" + os.path.join(ROOT, "tools", "out")
filled = []
for i, name in enumerate(tiers, start=1):
    casing_path = os.path.join(CS, "t%d.png" % i)
    casing = Image.open(casing_path).convert("RGBA").resize((64, 64), Image.NEAREST)
    front = casing.copy()
    # centre the motif where the source had it
    mx = (64 - motif.size[0]) // 2 + 2
    my = (64 - motif.size[1]) // 2
    front.alpha_composite(motif, (mx, my))
    fp = os.path.join(OUT, "washer_front_%s.png" % name)
    front.save(fp)
    dst = os.path.join(OUT, "SimpleWasher_%s.png" % name)
    subprocess.run([r"D:\zulu25\bin\java.exe", "-cp", cp, "IsoTest", fp, casing_path, casing_path,
                    casing_path, dst], check=True)
    filled.append((name, dst))

# 4) contact sheet
cell, pad, lab = 170, 14, 22
cols = 4
rows = (len(filled) + cols - 1) // cols
W = cols * (cell + pad) + pad
H = rows * (cell + lab + pad) + pad
sheet = Image.new("RGBA", (W, H), (10, 14, 20, 255))
d = ImageDraw.Draw(sheet)
font = None
for f in ("C:/Windows/Fonts/msyh.ttc", "C:/Windows/Fonts/segoeui.ttf"):
    try:
        font = ImageFont.truetype(f, 14); break
    except Exception:
        pass
if font is None:
    font = ImageFont.load_default()
for i, (name, path) in enumerate(filled):
    im2 = Image.open(path).convert("RGBA")
    im2.thumbnail((cell, cell), Image.LANCZOS)
    c = i % cols; r = i // cols
    x = pad + c * (cell + pad) + (cell - im2.size[0]) // 2
    y = pad + r * (cell + lab + pad) + lab
    sheet.alpha_composite(im2, (x, y))
    d.text((pad + c * (cell + pad), pad + r * (cell + lab + pad) + 4), "简易洗矿池 " + name,
           fill=(220, 232, 244, 255), font=font)
sheet.save(os.path.join(OUT, "washer_tiers.png"))
print("done", sheet.size)
