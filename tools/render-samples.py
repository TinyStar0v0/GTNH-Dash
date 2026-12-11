import os, subprocess, zipfile
from PIL import Image, ImageDraw, ImageFont

ROOT = r"C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard"
GT = r"C:\Users\lenovo\AppData\Roaming\PrismLauncher\instances\GT_New_Horizons_2.9.2_Java_17-26\.minecraft\mods\gregtech-5.09.54.277.jar"
CASING = os.path.join(ROOT, "src", "assets", "gtnhdash", "casing", "t3.png")
OUT = os.path.join(ROOT, "docs", "render-samples")
os.makedirs(OUT, exist_ok=True)

MACHINES = [
    ("Large Chemical Reactor", "OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR.png"),
    ("Assembly Line", "OVERLAY_FRONT_ASSEMBLY_LINE.png"),
    ("Steam Alloy Smelter", "OVERLAY_FRONT_STEAM_ALLOY_SMELTER.png"),
]

java = r"D:\zulu25\bin\java.exe"
cp = os.path.join(ROOT, "out") + ";" + os.path.join(ROOT, "tools", "out")

rows = []
with zipfile.ZipFile(GT) as z:
    for name, overlay in MACHINES:
        entry = "assets/gregtech/textures/blocks/iconsets/" + overlay
        front = os.path.join(OUT, name.replace(" ", "_") + "_front.png")
        with open(front, "wb") as f:
            f.write(z.read(entry))
        render = os.path.join(OUT, name.replace(" ", "_") + "_render.png")
        subprocess.run([java, "-cp", cp, "IsoTest", front, "-", "-", CASING, render], check=True)
        rows.append((name, CASING, front, render))

# contact sheet: casing | front | render
cell, pad, label_h = 220, 16, 26
w = cell * 3 + pad * 4
h = (cell + label_h) * len(rows) + pad * (len(rows) + 1)
sheet = Image.new("RGBA", (w, h), (12, 16, 22, 255))
draw = ImageDraw.Draw(sheet)
font = ImageFont.load_default()

def paste(img_path, col, row):
    img = Image.open(img_path).convert("RGBA")
    img.thumbnail((cell, cell), Image.LANCZOS)
    x = pad + col * (cell + pad) + (cell - img.size[0]) // 2
    y = pad + row * (cell + label_h + pad) + label_h + (cell - img.size[1]) // 2
    sheet.alpha_composite(img, (x, y))

for i, (name, casing, front, render) in enumerate(rows):
    paste(casing, 0, i)
    paste(front, 1, i)
    paste(render, 2, i)
    y = pad + i * (cell + label_h + pad)
    draw.text((pad, y + 6), name, fill=(220, 230, 240, 255), font=font)
    for col, label in ((0, "casing"), (1, "front overlay"), (2, "rendered")):
        draw.text((pad + col * (cell + pad), y + 6), label, fill=(140, 160, 180, 255), font=font)

sheet.save(os.path.join(OUT, "sheet.png"))
print("sheet:", sheet.size)
print("files:", sorted(os.listdir(OUT)))
