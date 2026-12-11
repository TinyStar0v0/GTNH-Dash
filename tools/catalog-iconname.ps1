$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$root = 'C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard'
$w = Join-Path $root 'src\com\gtnhdash\web\WebServer.java'
$t = [System.IO.File]::ReadAllText($w)

$old = @'
                String tag = com.gtnhdash.data.MachineService.modTag(mte);
                boolean has = false;
                if (zh != null && !zh.isEmpty()) {
                    has = readResource("/assets/gtnhdash/machines/zh/" + zh + "__" + tag + ".png") != null
                        || readResource("/assets/gtnhdash/machines/zh/" + zh + ".png") != null;
                }
'@
$new = @'
                String tag = com.gtnhdash.data.MachineService.modTag(mte);
                String iconName = com.gtnhdash.data.Lang.en(key);
                if (iconName == null || iconName.isEmpty()) iconName = name;
                boolean has = false;
                if (zh != null && !zh.isEmpty()) {
                    has = readResource("/assets/gtnhdash/machines/zh/" + zh + "__" + tag + ".png") != null
                        || readResource("/assets/gtnhdash/machines/zh/" + zh + ".png") != null;
                }
'@
if ($t.Contains($old)) {
    $t = $t.Replace($old, $new)
    $t = $t.Replace('.put("mod", tag).put("icon", has).put("item", itemId).put("meta", metaId));',
                    '.put("mod", tag).put("icon", has).put("item", itemId).put("meta", metaId)' + "`n" +
                    '                        .put("iconName", iconName));')
    [System.IO.File]::WriteAllText($w, $t, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output 'catalog iconName added'
} else {
    Write-Output 'catalog anchor not found'
}
