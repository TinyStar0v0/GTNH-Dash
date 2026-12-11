import os, re, csv, zipfile, shutil
from PIL import Image

ROOT = r"C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard"
MISS = os.path.join(ROOT, "docs", "missing-icons.txt")
OUT = os.path.join(ROOT, "assets", "machines", "class")
os.makedirs(OUT, exist_ok=True)

JARS = {
    "tst": r"C:\Users\lenovo\AppData\Roaming\PrismLauncher\instances\GT_New_Horizons_2.9.2_Java_17-26\.minecraft\mods\TwistSpaceTechnology-0.8.5.jar",
    "gtnl": r"C:\Users\lenovo\AppData\Roaming\PrismLauncher\instances\GT_New_Horizons_2.9.2_Java_17-26\.minecraft\mods\sciencenotleisure-0.2.7.jar",
    "gtsr": r"C:\Users\lenovo\AppData\Roaming\PrismLauncher\instances\GT_New_Horizons_2.9.2_Java_17-26\.minecraft\mods\gtsr-v2.1.73.jar",
}

def tokens(s):
    s = re.sub(r'([a-z])([A-Z])', r'\1 \2', s)
    return [t for t in re.split(r'[^A-Za-z0-9]+', s.lower()) if t and t not in
            ("overlay", "front", "off", "on", "active", "glow", "top", "side", "bottom", "png", "mte")]

def score(name_tokens, file_tokens, cls_lower):
    if not file_tokens:
        return 0.0
    common = len(set(name_tokens) & set(file_tokens))
    base = common / max(len(set(name_tokens)), len(set(file_tokens)))
    if cls_lower and cls_lower in "_".join(file_tokens):
        base += 0.3
    return base

rows = []
with open(MISS, encoding="utf-8") as f:
    for line in f:
        parts = line.rstrip("\n").split("\t")
        if len(parts) < 3:
            continue
        cls, zh, icon_name = parts[0], parts[1], parts[2]
        mod = parts[5] if len(parts) > 5 else ""
        rows.append((cls, zh, icon_name, mod))

# index textures per jar
textures = {}
for mod, path in JARS.items():
    if not os.path.isfile(path):
        continue
    items = []
    with zipfile.ZipFile(path) as z:
        for n in z.namelist():
            if not n.lower().endswith(".png"):
                continue
            if "textures/blocks" not in n.lower():
                continue
            items.append(n)
    textures[mod] = items
    print(mod, "textures:", len(items))

mapping = []
for cls, zh, icon_name, mod in rows:
    if mod not in textures:
        continue
    nt = tokens(icon_name or cls)
    best, best_score = None, 0.0
    for n in textures[mod]:
        ft = tokens(os.path.basename(n))
        s = score(nt, ft, cls.lower())
        if s > best_score:
            best, best_score = n, s
    if best and best_score >= 0.5:
        mapping.append((cls, zh, icon_name, mod, best, round(best_score, 2)))

print("matched:", len(mapping))
for m in mapping[:20]:
    print("  ", m[0], "->", m[4], m[5])

# extract + convert
written = 0
for cls, zh, icon_name, mod, entry, s in mapping:
    path = JARS[mod]
    with zipfile.ZipFile(path) as z:
        data = z.read(entry)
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
    im.save(os.path.join(OUT, cls + ".png"), "PNG")
    os.remove(tmp)
    written += 1

with open(os.path.join(ROOT, "docs", "icon-mapping.csv"), "w", encoding="utf-8", newline="") as f:
    w = csv.writer(f)
    w.writerow(["class", "name_zh", "name_en", "mod", "texture", "score"])
    for row in mapping:
        w.writerow(row)
print("written:", written)
