# 配置与开设指南（中文）

## 1. 文件位置

```
config/gtnhdash.cfg                  服务端配置（重启生效）
config/gtnhdash-ui.properties        面板主题/背景
config/gtnhdash-machines.properties  机器分组与备注
config/gtnhdash-ae.properties        AE 网络列表（面板里添加后自动生成）
config/gtnhdash-alerts.log           告警历史
config/gtnhdash-icons/               自定义图标（可覆盖一切，无需重打包）
config/gtnhdash-lang/                额外语言文件（*.lang）
```

## 2. 配置项详解

### web：监听

| 键 | 默认 | 说明 |
|---|---|---|
| `enabled` | true | 是否启动面板 |
| `bindAddress` | `127.0.0.1` | 监听地址。`0.0.0.0` = 所有网卡；公网必须配密码 |
| `port` | 8777 | 面板端口 |
| `portAutoFallback` | true | 端口被占用时自动 +1 重试 |
| `token` | 空 | 一次性登录令牌；留空则用密码/IP 白名单 |
| `startInMainMenu` | true | 主菜单就启动（单人游戏也能提前访问） |

### security：访问控制

| 键 | 默认 | 说明 |
|---|---|---|
| `password` | 空 | 面板登录密码；公网必填 |
| `allowIps` | 空 | CIDR 白名单，逗号分隔，如 `192.168.1.0/24,10.0.0.5` |
| `allowLoopback` | true | 本机免登录 |
| `allowControl` | true | 是否允许启停机器、AE 下单。`false` = 纯只读 |
| `exposeInventories` | true | 旧版背包接口（界面已移除，建议留 false） |
| `sessionMinutes` | 720 | 登录会话有效期（分钟） |

### performance：性能

| 键 | 默认 | 说明 |
|---|---|---|
| `scanIntervalTicks` | 100 | 机器扫描间隔（tick）。机器多就调大 |
| `machineLimit` | 1500 | 单次快照最多多少台 |
| `historySampleTicks` | 200 | 电网历史采样间隔 |
| `historyPoints` | 720 | 历史点数量 |
| `aeScanPerTick` | 48 | AE 样板扫描每 tick 处理多少个供应器，越小越平滑 |

### machines：过滤与翻译

| 键 | 默认 | 说明 |
|---|---|---|
| `blacklist` | 空 | 类名关键字，逗号分隔，隐藏这些机器 |
| `langMods` | 一长串 | 额外加载语言文件的模组 id |

### mux：端口复用

| 键 | 默认 | 说明 |
|---|---|---|
| `netty` | false | **在游戏端口上嗅探 HTTP**，不需要额外端口 |
| `enabled` | false | 端口代理模式（把面板挂到另一个端口转发） |
| `listenPort` | 0 | 代理监听端口 |
| `backendPort` | 0 | 代理后端端口（通常是面板端口） |

### 其他

| 键 | 说明 |
|---|---|
| `alerts.webhook` | 告警推送 URL（Telegram / Bark / Slack / 自定义） |
| `general.defaultOwnerName` | 电网统计与 AE 下单使用的玩家名 |

## 3. 三种开设方式

### 方式 A：本机自用（默认）

什么都不用改，直接访问 `http://127.0.0.1:8777/`。

### 方式 B：面板服 / 只允许转发游戏端口

很多面板服（如 simpfun、MCSManager 托管）**只给一个端口**。用 Netty 端口复用：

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

- 面板会**在 Minecraft 游戏端口上**识别 HTTP 请求并转发给内部面板；
- 浏览器访问 `http://<你的服务器地址>:<游戏端口>/` 即可；
- 玩家客户端不受影响（非 HTTP 流量原样透传）；
- 需要额外的安全设置：`security.password` 必填，`security.allowControl` 建议 `false`。

### 方式 C：正常服务器（可开额外端口）

```cfg
web {
    S:bindAddress=0.0.0.0
    I:port=8777
}
security {
    S:password=你的密码
    B:allowControl=false
}
```

- 在防火墙/安全组放行 8777；
- 有域名的话**强烈建议**前面挂一层 Nginx/Caddy 做 HTTPS，不要裸 HTTP 暴露公网；
- 只在内网用可以把 `allowIps` 设成内网段，免密码。

Nginx 反代示例：

```nginx
location / {
    proxy_pass http://127.0.0.1:8777;
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
}
```

## 4. 性能建议

- 机器扫描造成 TPS 波动：`scanIntervalTicks` 调到 200；
- AE 扫描卡顿：`aeScanPerTick` 降到 16；
- 面板只在需要时打开，浏览器标签页在后台时会自动停刷；
- 静态资源不缓存，所以每次更新 jar 后刷新页面即可看到新版。

## 5. AE 功能说明

- AE 卡片右上角「添加网络」：填控制器/接入点坐标（可带小数）；
- 「查看物品」分帧读取，>5000 种也能显示；
- 「样板 / 下单」手动扫描供应器，列出可合成产物；
- 下单前会计算库存、CPU、原料，确认后提交到空闲 CPU；
- 「网络详情」里能看到每个合成 CPU 正在做什么。

## 6. 常见问题

| 现象 | 原因 / 处理 |
|---|---|
| 浏览器报 `ERR_EMPTY_RESPONSE` | 用了 `https://`。面板是纯 HTTP，改 `http://` |
| 一直 401 | 密码未设置且非本机；设 `security.password` 或加 `allowIps` |
| 面板打不开但服务器正常 | 检查 `web.port` 是否放行，或改用 `mux.netty=true` |
| TPS 掉 | 调大 `scanIntervalTicks`、调小 `aeScanPerTick` |
| AE 添加网络超时 | 单人游戏窗口失焦会暂停服务端，按 F3+P 关闭暂停 |
| 图标缺失 | 机器本身无独立贴图；可放入 `config/gtnhdash-icons/` |

## 7. 许可

代码 AGPL-3.0；随附贴图来自 GT5U/GTNL/TST/GTSR 等模组，归属与许可见 `NOTICE.md`。
