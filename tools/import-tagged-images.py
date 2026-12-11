import os, re, zipfile, collections
from PIL import Image

ROOT = r"C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard"
OUT = os.path.join(ROOT, "assets", "machines", "zh")
os.makedirs(OUT, exist_ok=True)

ZIPS = [
    (r"D:\Download\gtnh_gt_machines_images.zip", "gt"),
    (r"D:\Download\gtnh_images_tst.zip", "tst"),
    (r"D:\Download\gtnh_images_gtnl.zip", "gtnl"),
    (r"C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh_machines\miaokatze_gtsr_machines.zip", "gtsr"),
]

def fix_name(raw):
    try:
        return raw.encode("cp437").decode("gbk")
    except Exception:
        return raw

entries = collections.defaultdict(list)  # base -> [(tag, data)]
for path, tag in ZIPS:
    with zipfile.ZipFile(path) as z:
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
            entries[base].append((tag, z.read(info)))

# wipe old outputs first
for f in os.listdir(OUT):
    if f.endswith(".png"):
        os.remove(os.path.join(OUT, f))
tmp = os.path.join(OUT, "__tmp")

written = 0
for base, items in entries.items():
    tags = sorted({t for t, _ in items})
    for tag, data in items:
        with open(tmp, "wb") as fh:
            fh.write(data)
        try:
            im = Image.open(tmp).convert("RGBA")
        except Exception:
            continue
        m = max(im.size)
        if m > 256:
            im = im.resize((256, round(im.size[1] * 256 / m)), Image.LANCZOS)
        # duplicated across mods -> tag suffix so each mod keeps its own art
        name = base + ("__" + tag if len(tags) > 1 else "") + ".png"
        im.save(os.path.join(OUT, name), "PNG")
        written += 1

if os.path.exists(tmp):
    os.remove(tmp)
print("written:", written, "unique names:", len(entries))
print("tagged:", sum(1 for b, i in entries.items() if len({t for t, _ in i}) > 1))
