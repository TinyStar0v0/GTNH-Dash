import os, re, zipfile, sys
from PIL import Image

OUT = r"C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard\assets\machines\zh"
os.makedirs(OUT, exist_ok=True)

ZIPS = [
    (r"D:\Download\gtnh_gt_machines_images.zip", "gt"),
    (r"D:\Download\gtnh_images_tst.zip", "tst"),
    (r"D:\Download\gtnh_images_gtnl.zip", "gtnl"),
]

def fix_name(raw):
    # zipfile decodes non-UTF8 entries as cp437; Chinese zips are usually GBK
    try:
        return raw.encode("cp437").decode("gbk")
    except Exception:
        return raw

stats = {}
seen = {}
for path, tag in ZIPS:
    n = 0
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
            key = base.lower()
            if key in seen:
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
            maxside = max(im.size)
            if maxside > 256:
                im = im.resize((256, round(im.size[1] * 256 / maxside)), Image.LANCZOS)
            out = os.path.join(OUT, base + ".png")
            im.save(out, "PNG")
            os.remove(tmp)
            seen[key] = tag
            n += 1
    stats[tag] = n

print("stats:", stats)
print("total png:", len(seen))
