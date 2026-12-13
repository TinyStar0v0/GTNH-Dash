# Chat and console (example module)

A complete example module that records player chat and executed commands, broadcasts messages and
runs console commands from the panel.

## What it demonstrates

- Host-forwarded events: `onChat(player, message)` and `onCommand(sender, command)`
  (modules never register on Forge's event bus, so unloading cannot leave a dead listener behind)
- A ring buffer of recent entries exposed as JSON
- Parameter parsing from the query string (`URLDecoder`)
- Writing actions through `MinecraftServer` (`say`, command execution as CONSOLE)
- A declarative page with three inputs and one list (`data-mod-call`, `#out`, `#chatlog`)

## Routes

| Route | Method | Parameters | Result |
|---|---|---|---|
| `log` | GET | – | `[{"t":..,"kind":"chat|cmd|out","who":"..","text":".."}]` |
| `say` | POST | `text` | broadcasts `[面板] text` to every player |
| `console` | POST | `cmd` | runs the command as the server console, returns captured output |

## Files

| File | Purpose |
|---|---|
| `src/mods/chat/ChatModule.java` | the module |
| `module.json` | manifest (`id`, `main`, `api`, `version`) |
| `page.html` | declarative UI: broadcast, console, chat log |

## Build

```bash
javac --release 8 -encoding UTF-8 \
  -cp gtnhdash-1.0.0.jar \
  -d out src/mods/chat/ChatModule.java

jar cf chat.jar -C out . -C . module.json -C . page.html
```

Drop `chat.jar` into `config/gtnhdash-modules/`, open **Modules**, press **Reload**.

## Notes

- `say` and `console` check `ctx.allowControl()`; set `security.allowControl=false` to make the
  panel read-only while chat logging keeps working.
- Only chat and commands that pass through Forge events are visible; private mod channels are not.
- Command arguments are logged verbatim, including anything sensitive you typed.
