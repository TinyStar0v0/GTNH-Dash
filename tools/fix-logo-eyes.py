from collections import deque
from PIL import Image

SRC = r"C:\Users\lenovo\.dsh\attachments\v1\objects\3d\3df9f83557dfe70b72e5501b3868b41b99fcb320f0bd0d331f9c2b8e0a4244c8"
DST = r"C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard\src\assets\gtnhdash\web\logo.png"

img = Image.open(SRC).convert("RGBA")
w, h = img.size
px = img.load()

# flood fill the outer white background only, so the eye whites stay opaque
def light(x, y):
    r, g, b, a = px[x, y]
    return min(r, g, b) >= 232

seen = [[False] * w for _ in range(h)]
q = deque()
for x in range(w):
    for y in (0, h - 1):
        if light(x, y) and not seen[y][x]:
            seen[y][x] = True
            q.append((x, y))
for y in range(h):
    for x in (0, w - 1):
        if light(x, y) and not seen[y][x]:
            seen[y][x] = True
            q.append((x, y))

while q:
    x, y = q.popleft()
    r, g, b, a = px[x, y]
    px[x, y] = (r, g, b, 0)
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        nx, ny = x + dx, y + dy
        if 0 <= nx < w and 0 <= ny < h and not seen[ny][nx] and light(nx, ny):
            seen[ny][nx] = True
            q.append((nx, ny))

# soften the boundary: pixels next to the removed area that are still light get partial alpha
for y in range(h):
    for x in range(w):
        if seen[y][x]:
            continue
        r, g, b, a = px[x, y]
        mn = min(r, g, b)
        touch = False
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, ny = x + dx, y + dy
            if 0 <= nx < w and 0 <= ny < h and seen[ny][nx]:
                touch = True
                break
        if touch and mn >= 215:
            px[x, y] = (r, g, b, int(255 * (232 - mn) / 17.0) if mn < 232 else 0)

bbox = img.getbbox()
if bbox:
    img = img.crop(bbox)
side = max(img.size)
canvas = Image.new("RGBA", (side, side), (0, 0, 0, 0))
canvas.paste(img, ((side - img.size[0]) // 2, (side - img.size[1]) // 2))
canvas.resize((160, 160), Image.LANCZOS).save(DST, "PNG")
print("logo rewritten", canvas.size, "bbox", bbox)
