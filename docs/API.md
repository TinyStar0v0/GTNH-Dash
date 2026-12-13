# HTTP API

All responses are JSON unless noted. Control endpoints require `security.allowControl`.

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/state` | Full snapshot: machines, power, players, alerts, server info |
| GET | `/api/health` | Liveness probe |
| GET | `/api/machine?id=` | One machine with items, fluids, hatches and their contents |
| GET | `/api/machines/meta` | Icon / tier metadata for the machine list |
| POST | `/api/machines/control` | Start or stop machines (`id`, `action`) |
| GET | `/api/net` | EU balance, generation and consumption summary |
| GET | `/api/alerts` | Alert history |
| POST | `/api/alerts/test` | Fire a test alert |
| GET | `/api/catalog` | Machine catalog used by the UI |
| GET | `/api/tiers` | Voltage tier table |
| GET | `/api/ui` | Theme and background settings |
| POST | `/api/ui` | Save theme and background settings |
| GET | `/api/ui/background` | Current background image bytes |
| GET | `/api/icon?item=&meta=` | Item icon PNG |
| GET | `/api/session` | Current session (identity, permissions) |
| POST | `/api/login` | Password or token login |
| POST | `/api/logout` | Drop the session |
| GET | `/api/selfcheck` | Environment diagnostics |
| GET | `/api/mux/status` | Port multiplexing state |

## AE

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/ae/networks` | Configured networks with power, channels, CPU count |
| POST | `/api/ae/add` | Register a network (`dim,x,y,z,label`) |
| POST | `/api/ae/remove?id=` | Forget a network |
| GET | `/api/ae/detail?id=` | Device breakdown and CPU list |
| GET | `/api/ae/items?id=&kind=item|fluid&q=` | Network contents, read incrementally (`scanning=false` when done) |
| GET | `/api/ae/providers?id=&q=` | Craftable outputs found on pattern providers, scanned in slices |
| GET | `/api/ae/plan?id=&key=&amount=` | Start a crafting plan, returns a `token` |
| GET | `/api/ae/planpoll?id=&token=` | Poll the plan; `pending:true` until ready |
| POST | `/api/ae/order?id=&key=&amount=` | Submit the job, returns a `token` |
| GET | `/api/ae/orderpoll?id=&token=` | Poll the submission |
| GET | `/api/ae/tasks?id=` | Live crafting CPUs: output, progress, remaining, ingredients |
| POST | `/api/ae/cancel?id=&task=` | Cancel a job this panel submitted |

## Module pages (declarative)

Module pages are plain HTML; **they must not contain `<script>`**. Buttons carry attributes and the
panel binds the behaviour:

```html
<button data-mod-call="say" data-mod-method="POST" data-mod-input="text">发送广播</button>
<input id="text">
<pre id="out"></pre>
```

| Attribute | Meaning |
|---|---|
| `data-mod-call` | path after `/api/ext/<id>/` |
| `data-mod-method` | `GET` (default) or `POST` |
| `data-mod-input` | comma separated element ids whose values become query parameters |
| `#out` | result text is written here (JSON as-is) |
| `[data-mod-out]` / `#chatlog` | optional alternative output targets |

The panel performs the request with the session cookies already present and no CORS or CSP
complications, because the call is made by `/app.js`, not by module code.

## Modules

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/modules` | Module list, folder, `exists`, `readable`, `jarCount`, `loaded` |
| POST | `/api/modules/reload` | Reload one jar (`?jar=`) or everything; modules are never auto-reloaded |
| GET/POST | `/api/ext/<id>/<path>` | Handlers registered by a module |
| GET | `/api/ext/<id>/__view` | The module's `page.html` from its jar |

## Notes

- `machine` and `machineId` arguments are the panel's opaque ids, not block coordinates.
- `/api/ae/*` runs on the server thread; scans are sliced across ticks so no single tick stalls.
- Module routes live under `/api/ext/` and follow the module guide in `MODULES.md`.
