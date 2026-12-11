# HTTP API

Base: `http://127.0.0.1:8777`（默认，仅本机）。

## 认证

浏览器**不需要在页面里填令牌**，四种身份任一即可通过：

| 方式 | 触发 | 说明 |
| --- | --- | --- |
| 本机 | 来源是 `127.0.0.1`/`::1`（`allowLoopback=true`） | 免登录 |
| IP 白名单 | 来源命中 `security.allowIps` 的 IP/CIDR | 免登录 |
| Cookie 会话 | `POST /api/login` 或 `GET /?token=...` | HttpOnly + SameSite=Strict，HMAC 签名 |
| Bearer | `Authorization: Bearer <token>` | 给脚本/curl 用 |

`GET /?token=<令牌>` 会写入 Cookie 并 **303** 到 `/`，地址栏不会留下令牌。

用 Cookie 认证时，所有 `POST` 必须额外带：

```
X-GTNH-Dash: 1
```

（防 CSRF；跨站表单无法设置自定义头。）

`?token=<令牌>` 的查询参数也接受，作为无法设置请求头时的回退。

响应均为 UTF-8 JSON；`/api/state` 支持 `ETag` + `If-None-Match`（304）和 gzip。
请求体上限 64 KiB，方法仅 `GET` / `HEAD` / `POST`。

---

## GET /api/session

登录态自检，**不需要认证**，UI 启动时先调它。

```json
{
  "authenticated": true,
  "via": "ip",
  "passwordConfigured": false,
  "allowLoopback": true,
  "allowIps": "",
  "remote": "127.0.0.1",
  "canControl": true
}
```

`via`：`ip` / `cookie` / `token` / `none`。

## POST /api/login

```json
{ "password": "..." }
```

成功返回 `{"ok":true}` 并 `Set-Cookie: gtnhdash_session=...; HttpOnly; SameSite=Strict`。
失败：`401 bad-password`、`400 password-not-configured`、同 IP 60 秒内 6 次失败后 `429`。

## POST /api/logout

清除 Cookie，返回 `{"ok":true}`。

---

## GET /api/state

全量快照，服务端每 `performance.scanIntervalTicks`（默认 40t = 2s）重建一次，HTTP 线程直接读缓存。

```json
{
  "generatedAt": 1765000000000,
  "revision": 42,
  "server": {
    "tps": 19.87,
    "tickMs": 1.6,
    "uptimeTicks": 402133,
    "players": 3,
    "modVersion": "1.0.0",
    "gtswn": true,
    "gtswnVersion": "v2.1.55",
    "allowControl": true,
    "exposeInventories": true,
    "scanIntervalTicks": 40,
    "controls": 17,
    "worldTime": 128000
  },
  "dims": [{ "dim": 0, "name": "Overworld" }],
  "network": { },
  "summary": {
    "machines": 8, "running": 5, "idle": 2, "stopped": 1, "unformed": 0,
    "euT": 46112, "buffer": 26100000
  },
  "machines": [ ],
  "players": [ ]
}
```

### network

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `owner` | string | 账户 UUID（队伍 leader 归一后的） |
| `ownerName` | string | 在线玩家名，未知为空 |
| `eu` | **string** | 精确 EU 总额（BigInteger 十进制字符串，前端用 BigInt 解析） |
| `eut` | number | 瞬时 EU/t（正=充能，负=放电） |
| `avgEut` | number | 窗口平均 EU/t；`hasAvg=false` 时无意义 |
| `source` | `"gtswn"` \| `"native"` | 数据来源 |
| `online` | boolean | GTSWN 数据集是否仍在采样（5 分钟活跃窗口） |
| `sampleTick` | number | 最近采样点 tick |
| `window` / `windowName` | number / string | 0–7 → 5m/1h/8h/24h/7d/1M/3M/1Y |
| `points` | array | `[tick, eu, rate]` 三元组，旧→新，最多 61 点（GTSWN）或本机环形缓冲 |
| `ticksBetweenTransfer` | number | GT 原生无线电网的搬运节奏（默认 2000t） |
| `energyAdditions` | number | GT 原生缓冲次数（默认 4） |
| `error` | string? | `no-owner` / `gt-unavailable` |

### machines[]

| 字段 | 说明 |
| --- | --- |
| `id` | `dim:x:y:z`，控制接口用它 |
| `name` | 本地化机器名（`getLocalName()`，服务端语言） |
| `nameZh` | 从 `GregTech_zh_CN.lang` 解析出的中文名，取不到时等于 `name` |
| `kind` | `multi` / `single` |
| `tier` / `tierName` | 电压等级索引 / `ULV…UXV` |
| `voltage` / `amps` | 额定电压（V）与电流（A），多方块取 `getMaxInputVoltage/Amps` |
| `recipe` | 当前配方（产出物，或 `getInfoData()` 第一条） |
| `shutdownId` | 停机原因 ID，如 `power_loss`、`structure_incomplete` |
| `status` | `running` / `idle` / `stopped` / `unformed` / `disabled` |
| `active` / `enabled` / `formed` | `isActive()` / `isAllowedToWork()` / 结构成型 |
| `progress` / `total` | 已运行 tick / 总 tick（`total=0` 表示没有在做配方） |
| `euT` | 当前 EU/t（`mEUt`） |
| `buffer` / `capacity` | 内部 EU 缓存 / 上限 |
| `output` | 当前产出物（`mOutputItems` 第一个非空项） |
| `shutdown` | 最近一次停机原因（`getLastShutDownReason().getDisplayString()`） |
| `info` | `getInfoData()` 的前 6 行（机器自己的状态文案） |
| `owner` / `ownerName` | 机器主人 |

剩余时间由前端算：`(total - progress) / 20` 秒，随页面上的时钟递减。

### alerts[] / alertSeq

跳电事件（只在停机原因变化且为断电类时追加，最多保留 30 条）：

```json
{ "seq": 7, "machine": "0:66:70:17", "name": "蒸馏塔", "reason": "Power loss",
  "shutdownId": "power_loss", "at": 1765000000000, "dim": 0, "x": 66, "y": 70, "z": 17 }
```

前端首次加载只把 `alertSeq` 记为基线，之后 `alertSeq` 增长才响铃/弹提示，避免刷新页面时重复报警。

### players[]

| 字段 | 说明 |
| --- | --- |
| `uuid` / `name` | 玩家标识 |
| `dim` / `x` / `y` / `z` | 位置 |
| `health` / `maxHealth` / `food` / `armor` | 状态 |
| `gamemode` / `op` / `flying` / `creative` | 模式与权限 |
| `inventory` | `{ main: Item[36], armor: Item[4], selected }`，`exposeInventories=false` 时省略 |

`Item`：`{ id: "modid:name" \| null, name, count, damage, maxDamage, custom }`，空格子为 `{ "id": null }`。

---

## GET /api/network?window=0..7

在服务端主线程现算指定窗口的数据，顺便唤醒 GTSWN 采样。返回结构与 `state.network` 相同。

```bash
curl -s -H "Authorization: Bearer $TOKEN" 'http://127.0.0.1:8777/api/network?window=3'
```

## POST /api/network/activate

让 GTSWN 的数据集保持活跃（等价于有一块信息屏在持续请求）。返回 `{"ok":true}`；没装 GTSWN 时为 `false`。

## POST /api/machines/control

```json
{ "ids": ["0:10:64:-20", "-1:128:40:12"], "action": "start" }
```

`action` 为 `start` 或 `stop`（JSON 里出现 `"start"` 即视为启动）。返回：

```json
{
  "action": "stop",
  "ok": 1,
  "total": 2,
  "results": [
    { "id": "0:10:64:-20", "ok": true, "message": "ok" },
    { "id": "-1:128:40:12", "ok": false, "message": "维度 -1 未加载" }
  ]
}
```

错误码：

| 情况 | 返回 |
| --- | --- |
| 未开控制 | `{"ok":0,"error":"control-disabled"}` |
| 服务端 5s 内没执行 | `{"ok":0,"error":"server-timeout"}` |
| 无 id / 请求体过大 | 400 `no-ids` / 413 `body-too-large` |

控制路径是 `BaseMetaTileEntity.enableWorking() / disableWorking()`，与软锤同一入口。

## GET /api/icon?item=&lt;modid:name&gt;

从运行中客户端的资源包直接取 16×16 贴图：

```
GET /api/icon?item=minecraft:iron_ingot     -> 200 image/png
GET /api/icon?item=gregtech:gt.metaitem.01  -> 404（模组 meta 变体无稳定映射）
```

查找顺序 `assets/<mod>/textures/items/<name>.png` → `assets/<mod>/textures/blocks/<name>.png`；
命中后 `Cache-Control: public, max-age=86400`。专用服没有资源包时统一 404，前端回落占位块。

## GET /api/players/&lt;uuid&gt;/inventory

单个玩家的完整背包（`players[]` 里的精简版 + 背包），返回该玩家的 player 对象。

## GET /api/health

```json
{ "ok": true, "revision": 12345 }
```

只验证令牌与连通性，不读世界。

---

## 状态码约定

| 码 | 含义 |
| --- | --- |
| 200 | 正常 |
| 304 | `If-None-Match` 命中，无变化 |
| 401 | 缺少/错误凭据（带 `WWW-Authenticate: Bearer`） |
| 403 | Cookie 会话的 POST 缺少 `X-GTNH-Dash: 1`（CSRF 拦截） |
| 404 | 未知路由 |
| 405 | 方法不允许 |
| 413 | 请求体超过 64 KiB |
| 429 | 并发超过 8 |
| 500 | 服务端内部异常（已记日志） |
