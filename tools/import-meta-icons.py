import os, re, sys
from PIL import Image
SRC = sys.argv[1] if len(sys.argv) > 1 else r"D:\Download"
DST = sys.argv[2] if len(sys.argv) > 2 else r"C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard\docs\meta-icons"
os.makedirs(DST, exist_ok=True)
n = 0
for dirpath, _, files in os.walk(SRC):
    for f in files:
        m = re.search(r'blockmachines(?:_\d+)?_(\d+)\.(webp|png)$', f, re.I)
        if not m:
            continue
        meta = m.group(1)
        src = os.path.join(dirpath, f)
        try:
            im = Image.open(src).convert("RGBA")
        except Exception:
            continue
        if max(im.size) > 256:
            s = max(im.size); im = im.resize((256, round(im.size[1]*256/s)), Image.LANCZOS)
        im.save(os.path.join(DST, meta + ".png"), "PNG")
        n += 1
print("converted", n, "->", DST)