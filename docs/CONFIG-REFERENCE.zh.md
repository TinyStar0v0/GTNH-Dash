# 配置项详解（gtnhdash.cfg）

文件位置：`config/gtnhdash.cfg`。修改后**需要重启**服务器（部分只影响新会话的项除外）。

格式说明：`B:` 布尔、`I:` 整数、`S:` 字符串。括号内为默认值与取值范围。

---

## web —— 面板监听

| 键 | 类型 | 默认 | 范围 | 说明 |
|---|---|---|---|---|
| `enabled` | 布尔 | `true` | — | 是否启动内嵌的 HTTP 面板。关闭后其他 web 配置不起作用。 |
| `bindAddress` | 字符串 | `127.0.0.1` | IP 或 `0.0.0.0` | 监听地址。`127.0.0.1` 只允许本机访问；`0.0.0.0` 监听所有网卡，**公网必须配合密码**。 |
| `port` | 整数 | `8777` | 1024–65535 | HTTP 端口。被占用时若 `portAutoFallback=true` 会自动 +1 重试。 |
| `portAutoFallback` | 布尔 | `true` | — | 端口占用时自动向上寻找可用端口。关闭后占用即启动失败并写日志。 |
| `token` | 字符串 | 空 | — | 登录令牌。留空时首次启动自动生成，可用 `/gtnhdash token` 查看。适合不想设密码的临时访问。 |
| `startInMainMenu` | 布尔 | `true` | — | 主菜单就启动面板（单人游戏不必先进存档）。多人服务器忽略此项。 |

---

## security —— 访问控制

| 键 | 类型 | 默认 | 说明 |
|---|---|---|---|
| `password` | 字符串 | 空 | 面板登录密码。为空时只能靠令牌、IP 白名单或本机访问。**公网暴露必须设置。** |
| `allowIps` | 字符串 | 空 | CIDR 白名单，逗号分隔，如 `192.168.1.0/24,10.0.0.5`。列表内的来源免登录。 |
| `allowLoopback` | 布尔 | `true` | 本机（127.0.0.1）请求免登录。调试方便，但同机其他进程也能访问。 |
| `allowControl` | 布尔 | `true` | 是否允许修改状态：启停机器、AE 下单、模块写操作、控制台指令。`false` = 纯只读面板。 |
| `exposeInventories` | 布尔 | `false` | 旧版背包接口。界面已移除该功能，保持 `false` 即可。 |
| `sessionMinutes` | 整数 | `720` | 登录会话有效期（分钟）。到期需重新登录。 |

---

## performance —— 性能

| 键 | 类型 | 默认 | 范围 | 说明 |
|---|---|---|---|---|
| `scanIntervalTicks` | 整数 | `100` | 20–2000 | 机器扫描间隔（tick，20 tick = 1 秒）。机器多时调大能显著降低开销。 |
| `machineLimit` | 整数 | `1500` | 50–20000 | 单次快照最多收集多少台机器，超出截断。 |
| `historySampleTicks` | 整数 | `200` | 20–2000 | 电网历史采样间隔（tick）。越小曲线越细，内存占用越高。 |
| `historyPoints` | 整数 | `720` | 60–20000 | 历史环形缓冲长度（点数）。720 点 × 200 tick ≈ 2 小时。 |
| `aeScanPerTick` | 整数 | `48` | 4–500 | AE 样板扫描每 tick 处理多少个供应器。越小越平滑、扫描越慢。 |

---

## machines —— 机器过滤与本地化

| 键 | 类型 | 默认 | 说明 |
|---|---|---|---|
| `blacklist` | 字符串 | 空 | 类名关键字黑名单，逗号分隔。命中即从列表隐藏，例如 `TileEntitySuperTank,TileEntityQuantumChest`。 |
| `langMods` | 字符串 | 见文件 | 额外加载语言文件的模组 id，逗号分隔。用于让模组物品/机器显示中文名。 |

---

## mux —— 端口复用

| 键 | 类型 | 默认 | 说明 |
|---|---|---|---|
| `netty` | 布尔 | `false` | **在游戏端口上嗅探 HTTP**：不需要额外端口，浏览器直接访问 `http://地址:游戏端口/`。面板服只给一个端口时用这个。 |
| `enabled` | 布尔 | `false` | 端口转发模式：把 `listenPort` 的流量转发到 `backendPort`。 |
| `listenPort` | 整数 | `25565` | 转发模式下的对外端口（玩家连接用）。 |
| `backendPort` | 整数 | `25566` | 真实的 MC 服务端端口（`server.properties` 里的 `server-port`）。 |

> `netty` 与 `enabled` 是两种不同方案，通常**只开一个**。`netty` 更省事，`enabled` 适合需要独立端口的场景。

---

## alerts —— 告警推送

| 键 | 类型 | 默认 | 说明 |
|---|---|---|---|
| `webhook` | 字符串 | 空 | 告警推送地址。面板会 POST JSON，兼容 Telegram、Bark、Slack、自建服务。留空不推送。 |

---

## general —— 通用

| 键 | 类型 | 默认 | 说明 |
|---|---|---|---|
| `defaultOwnerName` | 字符串 | `TinyStar0v0` | 电量统计归属与 AE 下单使用的玩家名。 |

---

## 相关文件（不在 cfg 里，但可配置）

| 路径 | 作用 |
|---|---|
| `config/gtnhdash-ui.properties` | 主题、强调色、背景图 |
| `config/gtnhdash-machines.properties` | 机器分组与备注 |
| `config/gtnhdash-ae.properties` | AE 网络列表（在面板添加后自动生成） |
| `config/gtnhdash-alerts.log` | 告警历史 |
| `config/gtnhdash-icons/` | 自定义图标覆盖（放入 `<机器名>.png` 即可，无需重打包） |
| `config/gtnhdash-lang/` | 额外 `*.lang` 语言文件 |
| `config/gtnhdash-modules/` | 模块 jar（放进去后在「模块」页手动加载） |
| `config/gtnhdash-modules-data/` | 各模块自己的数据目录 |

---

## 常见组合

**本机自用**

```cfg
web { S:bindAddress=127.0.0.1  I:port=8777 }
security { B:allowLoopback=true }
```

**面板服只有一个游戏端口**

```cfg
web { S:bindAddress=127.0.0.1  I:port=8777 }
mux { B:netty=true }
security { S:password=换成你的密码  B:allowControl=false }
```

**公网独立端口**

```cfg
web { S:bindAddress=0.0.0.0  I:port=8777 }
security { S:password=换成你的密码  S:allowIps=  B:allowControl=false }
```

**机器很多、TPS 吃紧**

```cfg
performance { I:scanIntervalTicks=200  I:aeScanPerTick=16 }
```
