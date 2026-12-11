import os, re, shutil
from PIL import Image

SRC = r"D:\Download\新建文件夹"
ROOT = r"C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard"
META = os.path.join(ROOT, "src", "assets", "gtnhdash", "machines", "meta")
ZH = os.path.join(ROOT, "src", "assets", "gtnhdash", "machines", "zh")
os.makedirs(META, exist_ok=True)
os.makedirs(ZH, exist_ok=True)

n_meta = n_zh = 0
for f in os.listdir(SRC):
    p = os.path.join(SRC, f)
    if not os.path.isfile(p):
        continue
    base, ext = os.path.splitext(f)
    if ext.lower() not in (".webp", ".png", ".jpg", ".jpeg"):
        continue
    try:
        im = Image.open(p).convert("RGBA")
    except Exception:
        continue
    if max(im.size) > 256:
        s = max(im.size)
        im = im.resize((256, round(im.size[1] * 256 / s)), Image.LANCZOS)
    m = re.search(r'blockmachines(?:_\d+)?_(\d+)$', base, re.I)
    if m:
        im.save(os.path.join(META, m.group(1) + ".png"), "PNG")
        n_meta += 1
        continue
    # strip minecraft formatting codes and illegal chars
    name = re.sub(r'\u00a7.', '', base).strip()
    name = re.sub(r'[\\/:*?"<>|]', "_", name)
    if not name:
        continue
    im.save(os.path.join(ZH, name + ".png"), "PNG")
    n_zh += 1

print("meta:", n_meta, "zh:", n_zh)
