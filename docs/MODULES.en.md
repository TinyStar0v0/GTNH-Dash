# Module Integration Guide

The panel can load features as **standalone modules**: drop a plain jar into a folder and it is picked up, no `mods/` entry and no restart.

## 1. Folders

```
config/gtnhdash-modules/           put module jars here
config/gtnhdash-modules-data/<id>/ per-module data directory
```

The panel checks the folder every 2 seconds; when a jar's modified time changes it unloads the old copy and loads the new one.

## 2. Manifest

Put `module.json` in the jar root:

```json
{
  "id": "machine-uptime",
  "main": "com.example.UptimeModule"
}
```

| Field | Required | Meaning |
|---|---|---|
| `id` | yes | Unique, lower case, used in routes: `/api/ext/<id>/...` |
| `main` | yes | Fully qualified entry class implementing `DashModule` |

## 3. Entry class

```java
package com.example;

import com.gtnhdash.module.DashModule;

public class UptimeModule implements DashModule {

    @Override
    public String id() {
        return "machine-uptime";
    }

    @Override
    public String name() {
        return "Machine uptime";
    }

    @Override
    public void init(ModuleContext ctx) throws Exception {
        ctx.log("loaded, data dir = " + ctx.dataDirectory());
        ctx.route("summary", (method, query) -> "{\"ok\":true}");
    }

    @Override
    public void tick() {
        // once per second, on the server thread
    }

    @Override
    public void dispose() {
        // release resources before unload
    }

    @Override
    public String status() {
        return "running";
    }
}
```

## 3.5 Sidebar entry and icon

A module can add its own sidebar button:

```java
@Override
public NavPage page() {
    return new NavPage("push", "Push",
        "<svg viewBox='0 0 24 24' fill='none' stroke='currentColor' stroke-width='1.7' stroke-linejoin='round'><path d='M4 10.5 20 4l-6 16-2.5-6z'/></svg>");
}
```

- The entry appears above "Modules" after loading and disappears on unload;
- A `page.html` inside the jar becomes the page body (`/api/ext/<id>/__view`);
- Icon rules: `viewBox="0 0 24 24"`, stroke only, `currentColor`, width `1.7`, rendered 20x20;
- Built-in names also work: `grid / bolt / battery / cog / cube / user / gear / plugin`; empty falls back to the plugin glyph.

## 4. ModuleContext

| Method | Meaning |
|---|---|
| `File dataDirectory()` | Module-private directory, created for you |
| `long tickIntervalMs()` | Tick interval, currently 1000 |
| `boolean allowControl()` | Whether the panel may change state (`security.allowControl`) |
| `void log(String)` | Writes `[gtnhdash] [<id>] ...` to the game log |
| `void route(String path, RouteHandler)` | Registers `/api/ext/<id>/<path>`; a trailing `/` means prefix match |
| `Store store()` | Persistent key-value store (`get/put/save`, backed by `store.properties`) |

`RouteHandler`:

```java
String handle(String method, String query, String body) throws Exception;
```

- `body` is the UTF-8 decoded request body;
- returning `null` means 404;

- The returned string is sent as the HTTP body (JSON recommended);
- `null` means 404;
- A thrown exception becomes `{"error": "..."}`;
- `query` is the raw query string (`a=1&b=2`); parse it yourself.

## 5. Lifecycle

```
jar appears -> read module.json -> new URLClassLoader -> instantiate -> init()
   | (mtime checked every 2s)
jar changes -> dispose() -> close old loader -> new loader -> new instance -> init()
   |
jar deleted -> dispose() -> close loader
```

`tick()` runs once per second; exceptions are caught and shown on the settings page.

## 6. Reloading

| Trigger | Action |
|---|---|
| Automatic | Replace the jar (any write updates the mtime) |
| Manual | Settings page -> Modules -> Reload / Reload all |
| HTTP | `POST /api/modules/reload?jar=xxx.jar`, or without the parameter to reload everything |

## 7. Endpoints

| Path | Method | Meaning |
|---|---|---|
| `/api/modules` | GET | Module list: id, name, jar, loaded flag, error, route count |
| `/api/modules/reload` | POST | Reload modules |
| `/api/ext/<id>/<path>` | GET/POST | Handlers registered by the module |

Example response:

```json
{
  "folder": ".../config/gtnhdash-modules",
  "modules": [
    {"jar":"uptime.jar","id":"machine-uptime","name":"Machine uptime","ok":true,"error":"","status":"running","routes":1,"size":4096}
  ]
}
```

## 7.5 Version declaration

Add `"api": "1"` to `module.json`. The host speaks API version 1; modules declaring another version are rejected with a visible reason instead of failing later with `NoSuchMethodError`.

## 8. Ground rules

- **Class visibility**: modules can use panel classes (`com.gtnhdash.*`) plus Minecraft/Forge/GT classes, because the host loader is the parent class loader. Do not bundle panel classes in your jar.
- **Threads**: `tick()` runs on the server thread, `RouteHandler.handle()` runs on an HTTP thread. Never touch the world or inventories from the HTTP thread; use the panel's `state.call(...)` mechanism when needed.
- **Dependencies**: only rely on libraries the game already ships (fastutil, guava, ...). Do not shade your own copies.
- **Performance**: `tick()` is once per second, keep it tiny; spread heavy work over ticks.
- **Permissions**: check `ctx.allowControl()` before mutating anything.
- **Isolation**: a failing module does not affect other modules or the panel itself.

## 9. Compiling

```bash
javac -cp gtnhdash-1.0.0.jar -d out src/com/example/UptimeModule.java
jar cf uptime.jar -C out . -C meta module.json
```

Adding `gtnhdash-1.0.0.jar` to the classpath is enough to compile against `DashModule`.

## 10. Module pages (declarative UI)

Module pages are plain HTML; **never add `<script>`**. Buttons declare their behaviour and the panel binds it:

```html
<button data-mod-call="say" data-mod-method="POST" data-mod-input="text">Broadcast</button>
<input id="text">
<pre id="out"></pre>
```

| Attribute | Meaning |
|---|---|
| `data-mod-call` | route after `/api/ext/<id>/` |
| `data-mod-method` | `GET` (default) or `POST` |
| `data-mod-input` | comma separated element ids whose values become query parameters |
| `#out` | result is written here |
| `#chatlog` | optional, renders chat rows as a list |

The request is issued by the panel's own `/app.js`, so CSP, CORS and stale module scripts can no
longer break it.
