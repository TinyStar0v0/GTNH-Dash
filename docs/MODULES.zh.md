# 模块接入指南

面板支持把功能做成**独立模块**：一个普通 jar 放进目录即可生效，不占 `mods/`，改完自动热重载。

## 1. 目录

```
config/gtnhdash-modules/           模块 jar 放这里
config/gtnhdash-modules-data/<id>/ 模块自己的数据目录
```

面板每 2 秒检查一次目录，jar 的修改时间变化就会卸载旧版本、加载新版本。

## 2. 模块清单

jar 根目录放 `module.json`：

```json
{
  "id": "machine-uptime",
  "main": "com.example.UptimeModule"
}
```

| 字段 | 必填 | 说明 |
|---|---|---|
| `id` | 是 | 唯一标识，小写，路由里用它：`/api/ext/<id>/...` |
| `main` | 是 | 入口类全名，必须实现 `DashModule` |

## 3. 入口类

```java
package com.example;

import com.gtnhdash.module.DashModule;

public class UptimeModule implements DashModule {

    private ModuleContext ctx;

    @Override
    public String id() {
        return "machine-uptime";
    }

    @Override
    public String name() {
        return "机器运行时长";
    }

    @Override
    public void init(ModuleContext ctx) throws Exception {
        this.ctx = ctx;
        ctx.log("loaded, data dir = " + ctx.dataDirectory());
        ctx.route("summary", (method, query) -> "{\"ok\":true}");
    }

    @Override
    public void tick() {
        // 每秒一次，在服务端线程上执行
    }

    @Override
    public void dispose() {
        // 卸载前调用，释放资源
    }

    @Override
    public String status() {
        return "运行中";
    }
}
```

## 3.5 侧边栏入口与图标

模块可以给自己的功能加一个侧边栏按钮：

```java
@Override
public NavPage page() {
    return new NavPage("push", "推送",
        "<svg viewBox='0 0 24 24' fill='none' stroke='currentColor' stroke-width='1.7' stroke-linejoin='round'><path d='M4 10.5 20 4l-6 16-2.5-6z'/></svg>");
}
```

- 加载后侧边栏「模块」上方自动多一个入口，卸载后自动移除；
- jar 里放 `page.html` 会作为该页面的内容（`/api/ext/<id>/__view`）；
- 图标规范：`viewBox="0 0 24 24"`、只用 `stroke`、颜色 `currentColor`、线宽 `1.7`、渲染 20×20；
- 也可以填内置图标名：`grid / bolt / battery / cog / cube / user / gear / plugin`；留空用默认插件图标。

## 4. ModuleContext

| 方法 | 说明 |
|---|---|
| `File dataDirectory()` | 模块专属目录，自动创建 |
| `long tickIntervalMs()` | tick 间隔，目前固定 1000 |
| `boolean allowControl()` | 面板是否允许修改状态（对应 `security.allowControl`） |
| `void log(String)` | 写入游戏日志，前缀 `[gtnhdash] [<id>]` |
| `void route(String path, RouteHandler)` | 注册 `/api/ext/<id>/<path>`；以 `/` 结尾表示前缀匹配 |
| `Store store()` | 持久化键值存储（`get/put/save`，落 `store.properties`） |

`RouteHandler`：

```java
String handle(String method, String query, String body) throws Exception;
```

- `body` 是已按 UTF-8 解码的请求体；
- 返回 `null` 视为 404；

- 返回字符串会原样作为 HTTP 响应体（建议 JSON）；
- 返回 `null` 视为 404；
- 抛异常时面板会返回 `{"error": "..."}`；
- `query` 是原始查询串（如 `a=1&b=2`），需要自己解析。

## 5. 生命周期

```
放置 jar → 读取 module.json → 新建 URLClassLoader → 实例化 → init()
   ↓（每 2 秒检查修改时间）
jar 变化 → dispose() → 关闭旧 loader → 新 loader → 新实例 → init()
   ↓
删除 jar → dispose() → 关闭 loader
```

`tick()` 每秒调用一次；异常会被捕获并显示在设置页。

## 6. 热重载

| 触发方式 | 操作 |
|---|---|
| 自动 | 修改 jar 文件（哪怕只覆盖同名文件） |
| 手动 | 设置页 → 模块 → 重载 / 重新加载全部 |
| 接口 | `POST /api/modules/reload?jar=xxx.jar`，不带参数则全部重载 |

## 7. 接口

| 路径 | 方法 | 说明 |
|---|---|---|
| `/api/modules` | GET | 列出模块：id、名称、jar、是否加载成功、错误、路由数 |
| `/api/modules/reload` | POST | 重载模块 |
| `/api/ext/<id>/<path>` | GET/POST | 模块注册的处理函数 |

`/api/modules` 返回示例：

```json
{
  "folder": ".../config/gtnhdash-modules",
  "modules": [
    {"jar":"uptime.jar","id":"machine-uptime","name":"机器运行时长","ok":true,"error":"","status":"运行中","routes":1,"size":4096}
  ]
}
```

## 7.5 版本声明

`module.json` 里加 `"api": "1"`。面板当前 API 版本为 1，不匹配的模块会被拒绝加载并显示原因，避免接口演进后旧模块炸在 `NoSuchMethodError`。

## 8. 注意事项

- **类可见性**：模块能直接使用面板的类（`com.gtnhdash.*`）和 Minecraft/Forge/GT 的类，因为加载器把面板的 classloader 当父加载器；不要把面板类打进模块 jar。
- **线程**：`tick()` 在服务端线程执行，`RouteHandler.handle()` 在 HTTP 线程执行。HTTP 线程里不要直接操作世界/物品栏，需要的话用面板已有的 `state.call(...)` 机制。
- **依赖**：模块 jar 只能依赖游戏里已有的库（fastutil、guava 等），不要打包自己的依赖。
- **性能**：`tick()` 每秒一次，别做重活；扫描世界请分帧。
- **权限**：涉及修改状态的操作要先检查 `ctx.allowControl()`。
- **失败隔离**：单个模块加载失败或抛异常不会影响其他模块和面板本体。

## 9. 编译

```bash
javac -cp gtnhdash-1.0.0.jar -d out src/com/example/UptimeModule.java
jar cf uptime.jar -C out . -C meta module.json
```

把 `gtnhdash-1.0.0.jar` 放进 classpath 就能引用 `DashModule`。

## 10. 模块页面（声明式 UI）

模块页面是纯 HTML，**不要写 `<script>`**。按钮通过属性声明行为，面板负责绑定：

```html
<button data-mod-call="say" data-mod-method="POST" data-mod-input="text">发送广播</button>
<input id="text">
<pre id="out"></pre>
```

| 属性 | 说明 |
|---|---|
| `data-mod-call` | `/api/ext/<id>/` 之后的路由 |
| `data-mod-method` | `GET`（默认）或 `POST` |
| `data-mod-input` | 逗号分隔的控件 id，值会作为查询参数带上 |
| `#out` | 结果写到这里（原样显示 JSON） |
| `#chatlog` | 可选，聊天记录会渲染成列表 |

这样请求由面板的 `/app.js` 发起，不存在 CSP、跨域、缓存导致的脚本不执行问题。
