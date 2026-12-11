import os, re, zipfile, collections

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

by_name = collections.defaultdict(list)      # name -> [(tag, entry)]
per_zip_dupe = collections.defaultdict(list) # tag -> [names]

for path, tag in ZIPS:
    seen = collections.Counter()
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
            seen[base] += 1
            by_name[base].append((tag, info.filename))
    for n, c in seen.items():
        if c > 1:
            per_zip_dupe[tag].append((n, c))

print("unique names overall:", len(by_name))
print("\n== same name in more than one mod ==")
cross = {n: v for n, v in by_name.items() if len(set(t for t, _ in v)) > 1}
print("count:", len(cross))
for n, v in list(cross.items())[:40]:
    print(" ", n, "->", ",".join(sorted(set(t for t, _ in v))))

print("\n== duplicates inside one zip ==")
for tag, items in per_zip_dupe.items():
    print(f" {tag}: {len(items)}")
    for n, c in items[:10]:
        print("   ", n, "x", c)
