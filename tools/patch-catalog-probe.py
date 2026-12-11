import io, re, sys

p = r"C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard\src\com\gtnhdash\web\WebServer.java"
t = io.open(p, encoding="utf-8").read()

changed = []

# 1) iconName for the catalog entry
tag_line = '                String tag = com.gtnhdash.data.MachineService.modTag(mte);'
if 'String iconName = com.gtnhdash.data.Lang.en(key);' not in t and tag_line in t:
    t = t.replace(tag_line, tag_line + "\n"
                  '                String iconName = com.gtnhdash.data.Lang.en(key);\n'
                  '                if (iconName == null || iconName.isEmpty()) iconName = name;')
    changed.append("iconName")

# 2) probe jar textures as well, so "icon" means "renders at all"
needle = '                arr.add(Json.obj().put("cls", cls).put("name", name)'
probe = ('                if (!has) {\n'
         '                    try {\n'
         '                        has = loadIcon(cls, iconName, itemId, metaId) != null;\n'
         '                    } catch (Throwable ignored) {}\n'
         '                }\n')
if 'has = loadIcon(cls' not in t and needle in t:
    t = t.replace(needle, probe + needle)
    changed.append("probe")

# 3) expose iconName in the json
if '.put("iconName", iconName)' not in t:
    m = re.search(r'\.put\("mod", tag\)\.put\("icon", has\)\.put\("item", itemId\)\.put\("meta", metaId\)', t)
    if m:
        t = t[:m.end()] + '.put("iconName", iconName)' + t[m.end():]
        changed.append("json")

io.open(p, "w", encoding="utf-8", newline="\n").write(t)
print("changed:", changed)
