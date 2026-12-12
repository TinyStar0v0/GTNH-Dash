# GTNH Dash

A web dashboard for **GT New Horizons** (Minecraft 1.7.10) that runs inside the
game server and exposes machines, power, players and inventories through a
browser UI.

The panel is an embedded HTTP server (`com.sun.net.httpserver`), so there is no
separate process, no external database and no client mod requirement.

## Features

| Area | What you get |
|---|---|
| Machines | Every registered GregTech machine (GT, GT++, GTNL, TST, GTSR), steam/electric tabs, card and table views, progress, EU/t, voltage/amperage, buffer, current recipe, last shutdown reason |
| Control | Start / stop a single machine, a whole group, or everything; optional read-only mode |
| Power | Wireless EU balance, EU/t, history chart, runtime estimate (balance / draw) |
| Energy | Generation vs. consumption chart plus a table of generators with their output and tier |
| Alerts | Power-loss / stalled-machine alerts with an IC2 interrupt sound, on-disk alert log and optional webhook push (Telegram, Bark, Slack, custom) |
| Players | Online list, dimension, health, inventory contents (can be disabled) |
| Groups | Player-defined machine groups and per-machine notes, all stored server side |
| UI | Themes (dark / light / midnight / forest), accent colour, background image, drawer and page animations, phone layout |
| Icons | Real machine icons resolved from the installed mods at runtime, with a drop-in override folder |

## Requirements

- Minecraft 1.7.10 + Forge
- GregTech 5 Unofficial (required)
- GTSWN (optional, provides sampled EU/t and 8 history windows)
- Java 8+ (the panel is compiled for Java 8 bytecode)

## Install

1. Put `gtnhdash-1.0.0.jar` into `mods/`.
   - Single player: client only (the integrated server hosts the panel).
   - Dedicated server: server only; clients do not need the mod.
2. Start the game/server once to generate `config/gtnhdash.cfg`.
3. Open `http://127.0.0.1:8777/`.

Two jars are published in the release:

- `gtnhdash-1.0.0.jar`: the mod itself (required).
- `gtnhdash-textures-1.0.0.jar`: optional machine icon library (LGPL/GPL/AGPL
  artwork from the mods listed in [NOTICE.md](NOTICE.md)). Without it the panel
  still renders machine icons from the textures already inside the installed
  mods.

## Documentation

- [Configuration and hosting guide (English)](docs/CONFIG.en.md)
- [配置与开设指南（中文）](docs/CONFIG.zh.md)

## Configuration

`config/gtnhdash.cfg` (restart required after editing):

| Section | Keys |
|---|---|
| `web` | `enabled`, `bindAddress`, `port`, `portAutoFallback`, `token`, `startInMainMenu` |
| `security` | `password`, `allowIps`, `allowLoopback`, `allowControl`, `exposeInventories`, `sessionMinutes` |
| `performance` | `scanIntervalTicks`, `machineLimit`, `historySampleTicks`, `historyPoints` |
| `machines` | `blacklist` (class-name substrings to hide), `langMods` (extra mod ids for translations) |
| `mux` | `netty` (sniff HTTP on the game port), `enabled` / `listenPort` / `backendPort` (proxy mode) |
| `alerts` | `webhook` |
| `general` | `defaultOwnerName` |

Other files created next to it:

```
config/gtnhdash-ui.properties       theme / accent / background / animation
config/gtnhdash-machines.properties groups and notes
config/gtnhdash-alerts.log          alert history
config/gtnhdash-icons/              drop-in icon overrides
```

## Networking

Three ways to reach the panel:

1. **Loopback** (default): `127.0.0.1:8777`, no login needed on the same machine.
2. **LAN / reverse proxy**: set `bindAddress=0.0.0.0`, keep `security.password`
   set and put TLS in front if the panel is exposed to the internet.
3. **Game port multiplexing**: `mux.netty=true` sniffs the first bytes on
   Minecraft's own listening port: HTTP requests are relayed to the panel,
   everything else is passed through untouched. No extra port, no
   `server.properties` change. Useful on hosts that only forward the game port.

## Security

- HttpOnly session cookies, optional password login, one-time token links and
  CIDR allow-lists.
- State-changing requests from cookie sessions require the `X-GTNH-Dash` header
  (CSRF protection).
- `security.allowControl=false` makes the panel read-only.
- The panel binds to loopback by default; exposing it publicly is opt-in.

## Icons

Icon resolution order:

1. `config/gtnhdash-icons/<meta>.png`
2. `config/gtnhdash-icons/meta/<meta>.png`
3. `config/gtnhdash-icons/<row>.png` (row of `docs/icon-index.csv`)
4. `config/gtnhdash-icons/<class>.png` and `<class>_<meta>.png`
5. `config/gtnhdash-icons/en/<English name>.png`
6. `config/gtnhdash-icons/zh/<Chinese name>.png`
7. `<class>.png` bundled in the jar, bronze casing, Chinese/English name tables
8. textures inside the installed mods (`OVERLAY_FRONT_*`, `<class>_OFF.png`, ...)
9. tier casing rendered as an isometric cube

Files under `config/gtnhdash-icons/` always win and need no rebuild.

## Building

```powershell
powershell -ExecutionPolicy Bypass -File .\build.ps1 -Install
```

`build.ps1` requires a JDK 8+ (`-JdkHome`) and a source of Minecraft/Forge
classes (`-Tools`, defaults to `.\libs` then `..\scterm\tools`).

The jar is produced as `gtnhdash-1.0.0.jar`. The repository intentionally does
not contain third-party textures; builds made from a clean clone ship without
the icon library.

## HTTP API

`/api/session`, `/api/login`, `/api/logout`, `/api/state`, `/api/health`,
`/api/machines/control`, `/api/machines/meta`, `/api/catalog`, `/api/machine`,
`/api/ui`, `/api/ui/background`, `/api/tiers`, `/api/network`,
`/api/network/activate`, `/api/alerts`, `/api/net`.

See `docs/API.md` for details.

## License

**AGPL-3.0**: see [LICENSE](LICENSE). You may use, modify and redistribute this
project, including commercially, provided you keep the notices, ship the
corresponding source and do not add restrictions.

Because the panel is a network service, AGPL section 13 applies: if you deploy
it for others to use, offer them the source (a footer link is enough; the panel
already shows one).

Third-party textures are distributed under the same AGPL-3.0 work where their
original licenses allow it; see [NOTICE.md](NOTICE.md) for the upstream license
table.

## Acknowledgements

- **GTNH team**: GT5 Unofficial, GT++ (now maintained by the GTNH team)
- **Nxer**: Twist Space Technology
- **reobf**: Programmable Hatches
- **MIAOKATZE**: GT Steam Reborn
- **GTNotLeisure team**: GT Not Leisure
- **UniMixins**: mixin loading support
- GTNH wiki and community: machine artwork references
