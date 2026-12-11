$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$root = 'C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard'

# make the mod tag helper public so the catalog can reuse it
$ms = Join-Path $root 'src\com\gtnhdash\data\MachineService.java'
$t = [System.IO.File]::ReadAllText($ms)
if ($t.Contains('private static String modTag')) {
    $t = $t.Replace('private static String modTag', 'public static String modTag')
    [System.IO.File]::WriteAllText($ms, $t, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output 'modTag public'
}

$w = Join-Path $root 'src\com\gtnhdash\web\WebServer.java'
$t = [System.IO.File]::ReadAllText($w)

if (-not $t.Contains('/api/catalog')) {
    $route = @'
        if ("/api/catalog".equals(path)) {
            catalog(ex);
            return;
        }

'@
    $t = $t.Replace('        if ("/api/alerts".equals(path)) {', $route + '        if ("/api/alerts".equals(path)) {')

    $method = @'
    /** Every registered GT-family machine with its Chinese name and whether an icon exists. */
    private void catalog(HttpExchange ex) throws IOException {
        Json.Obj root = Json.obj();
        Json.Arr arr = Json.arr();
        int missing = 0;
        try {
            for (Object c : gregtech.api.GregTechAPI.METATILEENTITIES) {
                if (!(c instanceof gregtech.api.metatileentity.MetaTileEntity)) continue;
                gregtech.api.metatileentity.MetaTileEntity mte = (gregtech.api.metatileentity.MetaTileEntity) c;
                String cls = mte.getClass().getSimpleName();
                String name = "";
                String key = "";
                try { name = mte.getLocalName(); } catch (Throwable ignored) {}
                try { key = mte.getLocalNameKey(); } catch (Throwable ignored) {}
                String zh = com.gtnhdash.data.Lang.zh(key);
                if (zh == null) zh = com.gtnhdash.data.Lang.byEnglish(name);
                String tag = com.gtnhdash.data.MachineService.modTag(mte);
                boolean has = false;
                if (zh != null && !zh.isEmpty()) {
                    has = readResource("/assets/gtnhdash/machines/zh/" + zh + "__" + tag + ".png") != null
                        || readResource("/assets/gtnhdash/machines/zh/" + zh + ".png") != null;
                }
                if (!has) missing++;
                arr.add(Json.obj().put("cls", cls).put("name", name).put("zh", zh == null ? "" : zh)
                    .put("mod", tag).put("icon", has));
            }
        } catch (Throwable ignored) {}
        root.put("machines", arr);
        root.put("missing", missing);
        sendJson(ex, Json.bytes(root));
    }

'@
    $t = $t.Replace('    private void uiEndpoint(HttpExchange ex, String method) throws IOException {', $method + '    private void uiEndpoint(HttpExchange ex, String method) throws IOException {')
    [System.IO.File]::WriteAllText($w, $t, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output 'catalog added'
}
Write-Output 'done'
