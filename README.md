<div align="center">
  <img alt="logo" src="docs/image/logo.png" width="160">
  <h1 align="center" style="margin-top: 0">GTNH Dash</h1>
</div>

### 介绍

GTNH Dash 是一个跑在游戏进程内的网页面板，用于查看和管理 **GT: New Horizons**（Minecraft 1.7.10）里的机器、电网、玩家与 AE 网络。

面板本身是内嵌的 HTTP 服务，不需要额外进程、数据库或客户端模组；单人和专用服务器都能用。

### 功能

- [X] **机器列表**：GT / GT++ / GTNL / TST / GTSR 全部机器，进度、EU/t、电压、缓存、配方、停机原因
- [X] **机器控制**：单台启停、按分组批量操作，可整体设为只读
- [X] **电网页面**：无线 EU 余额、EU/t、历史曲线、续航估算
- [X] **电量页面**：发电 / 耗电趋势图 + 发电机表格
- [X] **玩家页面**：在线列表、维度、生命、饥饿
- [X] **告警**：跳电 / 机器卡死提醒，IC2 音效、日志、Webhook 推送
- [X] **机器分组与备注**：自己定义，保存在服务端
- [X] **AE 网络**：添加网络、查看物品与流体、样板供应器扫描、按现有样板下单、合成 CPU 状态
- [X] **图标系统**：从已安装模组实时读取贴图，支持 `config/gtnhdash-icons/` 覆盖
- [X] **高度客制化模块**：功能拆成独立 jar 放进 `config/gtnhdash-modules/`，热插拔、热重载、可自定义侧边栏入口与图标
- [X] **界面**：主题、强调色、背景图、手机布局、抽屉动画

### 安装

1. 把 `gtnhdash-1.0.0.jar` 放进 `mods/`
   - 单人：只放客户端即可（内置服务端会托管面板）
   - 专用服务器：只放服务端，玩家不需要装
2. 启动一次，生成 `config/gtnhdash.cfg`
3. 浏览器打开 `http://127.0.0.1:8777/`

可选的 `gtnhdash-textures-1.0.0.jar` 是机器图标库，不装也能用（面板会从模组 jar 里读取贴图）。

### 文档

- [配置与开设指南（中文）](docs/CONFIG.zh.md)
- [Configuration and hosting guide (English)](docs/CONFIG.en.md)
- [配置项详解（中文）](docs/CONFIG-REFERENCE.zh.md)
- [Configuration reference (English)](docs/CONFIG-REFERENCE.en.md)
- [模块接入指南（中文）](docs/MODULES.zh.md)
- [Module integration guide (English)](docs/MODULES.en.md)

### 开设方式

> 面板服只给一个端口？用端口复用就行。

- **本机自用**：默认配置，访问 `http://127.0.0.1:8777/`
- **只允许游戏端口**：`mux.netty=true`，面板会在游戏端口上识别 HTTP 请求，浏览器访问 `http://地址:游戏端口/`
- **正常服务器**：`bindAddress=0.0.0.0` + 设置密码，前面挂 Nginx/Caddy 做 HTTPS

详细步骤见上面两份文档。

### 高度客制化模块

本体只保留机器扫描、电网、AE、认证这些内核，其余功能都可以做成模块：

```
config/gtnhdash-modules/
├── push.jar      推送：Webhook 告警转发
├── uptime.jar    运行时长：在线时长、内存、负载
├── export.jar    图表导出：面板数据转存
└── chat.jar      聊天：玩家聊天与指令记录、面板广播、控制台指令
```

- **热插拔**：放进目录即加载，删除即卸载，不用重启游戏
- **热重载**：jar 一改自动重载；模块可 `dispose()` 释放资源、反注册事件
- **自定义侧边栏**：模块声明 `page()` 后自动多一个入口，图标由模块作者提供（内联 SVG，跟随主题变色）
- **独立数据**：每个模块有自己的 `store.properties` 与数据目录
- **失败隔离**：单个模块崩溃不影响面板本体，错误直接显示在「模块」页

写一个模块只需要一个类和一段 `module.json`，详见模块指南。

功能可以拆成独立模块加载，不用改动本体：

```
config/gtnhdash-modules/
└── my-module.jar        # 内含 module.json 与 DashModule 实现
```

- 放进目录就生效，改完 jar 自动热重载
- 模块可注册 `/api/ext/<id>/...` 接口、每秒执行一次 `tick()`
- 加载失败不影响面板本体，错误显示在设置页

详细写法见上面两份模块指南。

### 性能

- 机器扫描、AE 样板扫描、物品读取全部**分帧执行**，不会卡 tick
- 扫描频率可调：`scanIntervalTicks`、`aeScanPerTick`
- 页面数据没变化时不重绘，静态资源不缓存

### 版本支持

> 依赖 GregTech 5 Unofficial；GTSWN 可选（提供采样 EU/t）
>
> 面板编译目标为 Java 8 字节码

- GTNH 2.9.2（开发与测试环境）
- 其他 2.7+ 版本未逐一测试

### Q&A

> Q: 为什么面板打不开、提示 `ERR_EMPTY_RESPONSE`？
>
> A: 用了 `https://`。面板是纯 HTTP，改成 `http://`。

> Q: 为什么机器图标有一堆是同一个样子？
>
> A: 很多机器在游戏里就是用机壳渲染的，本身没有独立贴图。可以把自己的图放进 `config/gtnhdash-icons/` 覆盖。

> Q: AE 下单安全吗？
>
> A: 挂在 `security.allowControl` 下，关掉就是只读；下单使用配置里的玩家身份，成品回到网络存储。

### 许可

代码以 **AGPL-3.0** 发布，见 [LICENSE](LICENSE)。

随附贴图来自 GT5U（LGPL）/ GTNL、TST（GPL）/ GTSR（AGPL）等模组，归属与许可见 [NOTICE.md](NOTICE.md)。

### 致谢

- **GTNH 团队**：GT5 Unofficial、GT++贴图
- **Nxer**：Twist Space Technology贴图
- **MOKATZE**：GT Steam Reborn贴图
- **GTNotLeisure 团队**：GT Not Leisure贴图,https://github.com/GTNotLeisure/GT-Not-Leisure%EF%BC%9B
- **reobf**：Programmable Hatches贴图
- **UniMixins**：Mixin 加载支持
- GTNH 中文 wiki 与社区：机器图标参考
