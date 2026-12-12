# Configuration and Hosting Guide (English)

## 1. Where the files live

```
config/gtnhdash.cfg                  server config (restart to apply)
config/gtnhdash-ui.properties        theme / background
config/gtnhdash-machines.properties  machine groups and notes
config/gtnhdash-ae.properties        AE networks (created when you add one)
config/gtnhdash-alerts.log           alert history
config/gtnhdash-icons/               drop-in icon overrides (no rebuild needed)
config/gtnhdash-lang/                extra *.lang files
```

## 2. Configuration reference

### web

| Key | Default | Meaning |
|---|---|---|
| `enabled` | true | Start the panel |
| `bindAddress` | `127.0.0.1` | Listen address; `0.0.0.0` for all interfaces |
| `port` | 8777 | Panel port |
| `portAutoFallback` | true | Try port+1 when the port is busy |
| `token` | empty | One-time login token; leave empty to use password / IP allow-list |
| `startInMainMenu` | true | Start while the main menu is open (single player) |

### security

| Key | Default | Meaning |
|---|---|---|
| `password` | empty | Panel password; required when exposed publicly |
| `allowIps` | empty | CIDR allow-list, comma separated, e.g. `192.168.1.0/24,10.0.0.5` |
| `allowLoopback` | true | No login for local requests |
| `allowControl` | true | Allow start/stop and AE ordering; `false` = read-only |
| `exposeInventories` | true | Legacy inventory endpoint (UI removed; keep false) |
| `sessionMinutes` | 720 | Session lifetime in minutes |

### performance

| Key | Default | Meaning |
|---|---|---|
| `scanIntervalTicks` | 100 | Machine scan interval in ticks; raise it on big bases |
| `machineLimit` | 1500 | Max machines per snapshot |
| `historySampleTicks` | 200 | Power history sampling interval |
| `historyPoints` | 720 | History ring size |
| `aeScanPerTick` | 48 | AE pattern providers handled per tick; lower = smoother |

### machines

| Key | Default | Meaning |
|---|---|---|
| `blacklist` | empty | Class-name substrings to hide, comma separated |
| `langMods` | long list | Extra mod ids to load language files from |

### mux (port multiplexing)

| Key | Default | Meaning |
|---|---|---|
| `netty` | false | **Sniff HTTP on the game port**; no extra port needed |
| `enabled` | false | Proxy mode |
| `listenPort` | 0 | Proxy listen port |
| `backendPort` | 0 | Proxy backend port (usually the panel port) |

### other

| Key | Meaning |
|---|---|
| `alerts.webhook` | Alert push URL (Telegram / Bark / Slack / custom) |
| `general.defaultOwnerName` | Player name used for power stats and AE ordering |

## 3. Three ways to host it

### A. Local use (default)

Nothing to change; open `http://127.0.0.1:8777/`.

### B. Panel hosts that expose only the game port

Many hosting panels give you a single port. Use Netty multiplexing:

```cfg
web {
    B:enabled=true
    S:bindAddress=127.0.0.1
    I:port=8777
}
mux {
    B:netty=true
}
```

- The panel inspects the first bytes on the **Minecraft port** and relays HTTP to the internal web server;
- Open `http://<host>:<game port>/` in a browser;
- Game clients are unaffected (non-HTTP traffic is passed through unchanged);
- Set `security.password` and consider `security.allowControl=false`.

### C. Normal server with extra ports

```cfg
web {
    S:bindAddress=0.0.0.0
    I:port=8777
}
security {
    S:password=change-me
    B:allowControl=false
}
```

- Open 8777 in the firewall / security group;
- Put Nginx or Caddy in front for HTTPS; never expose plain HTTP to the internet;
- For LAN-only use, set `allowIps` to your subnet and skip the password.

Nginx example:

```nginx
location / {
    proxy_pass http://127.0.0.1:8777;
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
}
```

## 4. Performance notes

- TPS dips while scanning: raise `scanIntervalTicks` to 200;
- AE scans feel heavy: lower `aeScanPerTick` to 16;
- Background browser tabs stop polling automatically;
- Static assets are not cached, so a page refresh always picks up a new jar.

## 5. AE features

- "Add network": enter the controller/access-point coordinates (decimals are fine);
- "View items": incremental read, works with more than 5000 item types;
- "Patterns / order": manual scan of all pattern providers, then order from what exists;
- The plan step shows stock, free CPUs and required ingredients before you confirm;
- "Network detail" lists what every crafting CPU is working on.

## 6. Troubleshooting

| Symptom | Cause / fix |
|---|---|
| `ERR_EMPTY_RESPONSE` | You used `https://`; the panel serves plain HTTP |
| Always 401 | No password and not loopback; set `security.password` or `allowIps` |
| Panel unreachable, server fine | Port not open; or use `mux.netty=true` |
| TPS drops | Raise `scanIntervalTicks`, lower `aeScanPerTick` |
| AE add-network times out | Single player pauses the server when unfocused; press F3+P |
| Missing icons | That machine has no dedicated texture; drop a PNG into `config/gtnhdash-icons/` |

## 7. License

Code is AGPL-3.0. Bundled textures come from GT5U / GTNL / TST / GTSR; see `NOTICE.md`.
