# TPS Monitor (example module)

A complete example module: samples server TPS once per second and draws a live chart in the panel.

## What it demonstrates

- `DashModule` lifecycle: `init`, `tick`, `status`, `page`
- `NavPage` with an inline SVG icon (24x24, stroke only, `currentColor`)
- A module route: `series` -> `{"points":[{"t":..,"tps":..,"ms":..}],"avg":..,"min":..}`
- A declarative page: no `<script>`, the panel binds `data-mod-call` and `data-mod-chart`
- Reading `MinecraftServer` tick times through reflection

## Files

| File | Purpose |
|---|---|
| `src/mods/tps/TpsModule.java` | the module |
| `module.json` | manifest (`id`, `main`, `api`, `version`) |
| `page.html` | declarative UI: canvas chart + three counters |

## Build

```bash
javac --release 8 -encoding UTF-8 \
  -cp gtnhdash-1.0.0.jar \
  -d out src/mods/tps/TpsModule.java

jar cf tps.jar -C out . -C . module.json -C . page.html
```

Drop `tps.jar` into `config/gtnhdash-modules/`, open the panel, go to **Modules**, press
**Reload**, and a "TPS Monitor" entry appears in the sidebar.

## Notes

- `tick()` runs on the server thread once per second; keep it cheap.
- The chart is drawn by the panel (`data-mod-chart`), so the module never ships JavaScript.
- TPS comes from the server's 100-tick history; a paused server reports 20.
