# Configuration Reference (gtnhdash.cfg)

File: `config/gtnhdash.cfg`. Changes take effect after a **server restart**.

Prefixes: `B:` boolean, `I:` integer, `S:` string. Defaults and ranges are shown in parentheses.

---

## web — listener

| Key | Type | Default | Range | Meaning |
|---|---|---|---|---|
| `enabled` | bool | `true` | — | Start the embedded HTTP panel. When false the other web keys are ignored. |
| `bindAddress` | string | `127.0.0.1` | IP or `0.0.0.0` | Listen address. Loopback only by default; `0.0.0.0` exposes every interface and **requires a password**. |
| `port` | int | `8777` | 1024–65535 | HTTP port. With `portAutoFallback` the panel retries port+1 when busy. |
| `portAutoFallback` | bool | `true` | — | Walk upwards when the port is taken instead of failing to start. |
| `token` | string | empty | — | Login token. Empty generates one on first start; read it with `/gtnhdash token`. Useful when you do not want a password. |
| `startInMainMenu` | bool | `true` | — | Start the panel at the main menu so single-player worlds do not need to be loaded first. Ignored on servers. |

---

## security — access control

| Key | Type | Default | Meaning |
|---|---|---|---|
| `password` | string | empty | Panel password. When empty only tokens, the IP allow-list or loopback access can sign in. **Required for public exposure.** |
| `allowIps` | string | empty | CIDR allow-list, comma separated, e.g. `192.168.1.0/24,10.0.0.5`. Matching sources skip the login. |
| `allowLoopback` | bool | `true` | Requests from 127.0.0.1 bypass login. Convenient locally, but any local process can then reach the panel. |
| `allowControl` | bool | `true` | Allow state changes: machine start/stop, AE ordering, module writes, console commands. `false` makes the panel read-only. |
| `exposeInventories` | bool | `false` | Legacy inventory endpoint. The UI no longer uses it; keep it false. |
| `sessionMinutes` | int | `720` | Session lifetime in minutes before re-login. |

---

## performance

| Key | Type | Default | Range | Meaning |
|---|---|---|---|---|
| `scanIntervalTicks` | int | `100` | 20–2000 | Machine scan interval in ticks (20 ticks = 1 s). Raise it on large bases. |
| `machineLimit` | int | `1500` | 50–20000 | Maximum machines collected per snapshot. |
| `historySampleTicks` | int | `200` | 20–2000 | Power history sampling interval. Smaller means finer curves and more memory. |
| `historyPoints` | int | `720` | 60–20000 | History ring buffer length. 720 points at 200 ticks is roughly 2 hours. |
| `aeScanPerTick` | int | `48` | 4–500 | AE pattern providers processed per tick. Lower is smoother but slower to finish. |

---

## machines

| Key | Type | Default | Meaning |
|---|---|---|---|
| `blacklist` | string | empty | Class-name substrings to hide, comma separated, e.g. `TileEntitySuperTank,TileEntityQuantumChest`. |
| `langMods` | string | see file | Extra mod ids to load language files from, comma separated. Used for Chinese names of machines and items. |

---

## mux — port multiplexing

| Key | Type | Default | Meaning |
|---|---|---|---|
| `netty` | bool | `false` | **Sniff HTTP on the game port.** No extra port needed; browse to `http://host:gameport/`. Use this when your host only gives one port. |
| `enabled` | bool | `false` | Proxy mode: forward `listenPort` to `backendPort`. |
| `listenPort` | int | `25565` | Public port in proxy mode (what players connect to). |
| `backendPort` | int | `25566` | Real server port from `server.properties`. |

> `netty` and `enabled` are two different approaches; enable only one. `netty` is simpler, `enabled` suits setups that need a dedicated port.

---

## alerts

| Key | Type | Default | Meaning |
|---|---|---|---|
| `webhook` | string | empty | Alert push URL. The panel POSTs JSON, compatible with Telegram, Bark, Slack or your own service. Empty disables push. |

---

## general

| Key | Type | Default | Meaning |
|---|---|---|---|
| `defaultOwnerName` | string | `TinyStar0v0` | Player name used for power statistics ownership and AE ordering. |

---

## Related files (outside the cfg)

| Path | Purpose |
|---|---|
| `config/gtnhdash-ui.properties` | Theme, accent colour, background image |
| `config/gtnhdash-machines.properties` | Machine groups and notes |
| `config/gtnhdash-ae.properties` | AE network list, created when you add one |
| `config/gtnhdash-alerts.log` | Alert history |
| `config/gtnhdash-icons/` | Icon overrides (`<machine>.png`), no rebuild needed |
| `config/gtnhdash-lang/` | Extra `*.lang` files |
| `config/gtnhdash-modules/` | Module jars, loaded manually from the Modules page |
| `config/gtnhdash-modules-data/` | Per-module data directories |

---

## Common profiles

**Local only**

```cfg
web { S:bindAddress=127.0.0.1  I:port=8777 }
security { B:allowLoopback=true }
```

**Hosting panel with a single game port**

```cfg
web { S:bindAddress=127.0.0.1  I:port=8777 }
mux { B:netty=true }
security { S:password=change-me  B:allowControl=false }
```

**Public dedicated port**

```cfg
web { S:bindAddress=0.0.0.0  I:port=8777 }
security { S:password=change-me  S:allowIps=  B:allowControl=false }
```

**Many machines, TPS sensitive**

```cfg
performance { I:scanIntervalTicks=200  I:aeScanPerTick=16 }
```
