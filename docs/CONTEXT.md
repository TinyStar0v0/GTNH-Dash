# GTNH 2.9.2 三套接口速查（电网/机器 · GTSWN · 玩家）

一个文件装下：GT5U 无线电网与机器管理、GTSWN 监控 API、玩家/背包接口。
全部按 **GT5U 5.09.54.277 + GTSWN 2.1.55 + MC 1.7.10 SRG** 实测校对过（javap / 反编译常量池）。
写代码时可直接把本文件当上下文用。

> 约定：本项目用 **SRG 成员名**编译（GTNH 的 mod 都是 SRG 名发布），所以 vanilla 部分是 `func_/field_`；
> GT 与 GTSWN 的部分是它们自己的 MCP 风格名字。

---

## 1. GT5U：无线电网（EU 池）

类：`gregtech.common.misc.WirelessNetworkManager`（全静态，无实例）

```java
BigInteger getUserEU(UUID user);                          // 任意队员 → 队伍总额，缺省 ZERO，不建号
boolean addEUToGlobalEnergyMap(UUID user, BigInteger EU); // 负数=扣；结果为负则 false 且不生效
boolean addEUToGlobalEnergyMap(UUID user, long/int EU);
void    setUserEU(UUID user, BigInteger EU);              // 覆盖，危险
void    clearGlobalEnergyInformationMaps();               // 清全服，极危险
void    strongCheckOrAddUser(UUID user);                  // 确保队伍/map 条目存在
long    totalStorage(long tierEuPerTick);                 // = tier*2000*4
UUID    processInitialSettings(IGregTechTileEntity mte);   // 建队伍，返回 owner
static long ticks_between_energy_addition;                // 2000（可改）
static long number_of_energy_additions;                   // 4（可改）
```

存储与持久化：

| 项 | 内容 |
|---|---|
| 内存 | `gregtech.common.misc.GlobalVariableStorage.GlobalEnergy : HashMap<UUID, BigInteger>`（**勿直接读写**） |
| 账户键 | **队伍 leader 的 UUID**，`SpaceProjectManager.getLeader(uuid)` 归一 |
| 落盘 | `gregtech.common.misc.GlobalEnergyWorldSavedData`，名字 `GregTech_WirelessEUWorldSavedData`，主世界 |
| NBT | `GregTech_GlobalEnergy_MapNBTTag`（Java 序列化 HashMap 字节数组）+ 旧队伍映射 `GregTech_GlobalEnergyTeam_MapNBTTag` |

要点：BigInteger 运算慢，**按 2000t 批量结算**，别每 tick 调；`getUserEU` 不创建账户。
⚠️ 版本漂移：GT5U master 已换成 GTNHLib `TeamManager` + `WirelessTeamData`（`DATA_KEY="wirelessNetwork"`，NBT `energy` 字符串）。
2.9.2 仍是老的 `GlobalEnergy` 方案，别照 master 写。

---

## 2. GT5U：机器管理与状态

所有 GT 方块实体都是 `gregtech.api.interfaces.tileentity.IGregTechTileEntity`；
控制/读数在实现类 `gregtech.api.metatileentity.BaseMetaTileEntity` 上。

### 2.1 启停（和软锤同一条路径）

```java
BaseMetaTileEntity b = (BaseMetaTileEntity) tile;
b.disableWorking();          // 停机
b.enableWorking();           // 启动
boolean on = b.isAllowedToWork();   // 当前是否允许工作（= 软锤状态）
boolean active = b.isActive();      // 是否正在处理配方
```

其他：`isTickDisabled() / tryDisableTicking() / enableTicking()`、
`wasShutdown()`、`setShutdownStatus(boolean)`（只写 `mWasShutdown` 标志，**不是**启停开关）、
`setShutDownReason(ShutDownReason)`、`getLastShutDownReason()`。

### 2.2 状态字段

| 用途 | 多方块 `MTEMultiBlockBase` | 单方块 `MTEBasicMachine` |
|---|---|---|
| 结构成型 | `public boolean mMachine` | 恒 true |
| 进度 | `mProgresstime` / `getProgresstime()` | 同左 |
| 总时长 | `mMaxProgresstime` / `getMaxProgresstime()` / `maxProgresstime()` | `maxProgresstime()` |
| 耗电 EU/t | `public int mEUt` | `public int mEUt` |
| 产出 | `mOutputItems` / `mOutputFluids` | `mOutputItems` |
| 电压/电流 | `getMaxInputVoltage()` / `getMaxInputAmps()` / `getMaxInputEu()` | `maxEUInput()` / `maxAmperesIn()` |
| 维护 | `mMaintenanceHatches`、`getRepairStatus()` | — |
| 状态文案 | `getInfoData()`（本地化行，WAILA 用同一份） | 同左 |

通用（`MetaTileEntity`）：`getLocalName()`、`getLocalNameKey()`、`getInfoData()`、
`getStackForm(long)`、`getEUVar()/setEUVar(long)`、`maxEUStore()`、`getBaseMetaTileEntity()`。

电压等级：`gregtech.api.enums.GTValues.V[]`（ULV=8 起），名称 `GTValues.VN[]` → `"ULV","LV",...,"UXV"`。

### 2.3 停机原因

`gregtech.api.util.shutdown.ShutDownReason`：`getID()`、`getDisplayString()`、`wasCritical()`、`getKey()`。
`ShutDownReasonRegistry` 里的 ID（实测字符串）：

```
power_loss  pollution_fail  fluid_output_failed  item_output_failed  structure_incomplete
no_repair   no_turbine      no_rotor             wind_low            wind_high
no_machine_part  none  insufficient_dynamo  overheat_fail
```

**注意**：很多多方块断电时**不写停机原因**，只是 `active=false` 停住 → 只按 `power_loss` 判断会漏报，
需要补一条「上一轮 running + 进度没动 + 缓存 < 1 tick 耗电」的卡死判定。

### 2.4 贴图

| 需求 | 方法 |
|---|---|
| 物品图标（含 GT 元物品） | `assets/gregtech/textures/items/<item>/<meta>.png` |
| 一般物品/方块 | `assets/<mod>/textures/items|blocks/<name>.png` |
| 机器正面 | 客户端 `ItemStack.func_77954_c()`（= `getIconIndex`）→ `IIcon.func_94215_i()` → `"gregtech:blocks/..."` |
| 机器外壳 | **没有单文件**：GT 用 ISBRH 渲染，`Block.func_149691_a(side,meta)` 对机器返回 null；只能按等级取 casing（如 `iconsets/INTEGRAL_FRAMEWORK_<TIER>.png`） |

`iconsets/OVERLAY_FRONT_*` 是**所有机器共用**的同一张通用前面板（16×16，231 字节），别指望它区分机型。

---

## 3. GTSWN：监控与数据集

入口：`com.miaokatze.gtswn.api.monitor.GtswnApi`（静态单例，无需注册）

```java
IGtswnMonitorApi        api     = GtswnApi.getMonitorApi();     // 只读
IGtswnMonitorControlApi control = GtswnApi.getControlApi();     // 受控
```

### 3.1 只读查询（返回 Optional，缺失即 empty，不抛异常）

```java
Optional<NetworkSnapshot>     getNetworkSnapshot(UUID owner);
Optional<HistoryWindow>       getNetworkHistory(UUID owner, int windowId);      // 0..7
Optional<Double>              getNetworkAverageEut(UUID owner, int windowId);   // 窗口内 eut 均值
Optional<AEMonitorSnapshot>   getAEMonitorSnapshot(World world, String panelKey);
Optional<HistoryWindow>       getAEMonitorHistory(World world, String panelKey, String subKey, int windowId);
```

### 3.2 受控

```java
boolean activateNetworkDataset(UUID owner);   // 续命采样（信息屏等价），5 分钟内有效
boolean requestNetworkSample(UUID owner);      // 立即采一点（内部 100t 采样锁，抢不到返回 false）
```

### 3.3 数据结构

| 类型 | 字段 |
|---|---|
| `NetworkSnapshot` | `ownerUuid, sampleTick, sampleTimeMs, euStored(BigInteger), eut(double，正=充), online(boolean=采样活跃)` |
| `HistoryWindow` | `windowId, samples(List<HistorySample>，旧→新，≤61 点)` |
| `HistorySample` | `tick, timeMs, value(BigInteger), rate(double)`；电网 rate=EU/t，AE rate=每 1200t 变化量 |
| `AEMonitorSnapshot` | `panelKey(dim:x:y:z), currentAmounts, averageRates, spanTicks, legacyKeys, monitoredKeys` |

窗口：`0=5m 1=1h 2=8h 3=24h 4=7d 5=1M 6=3M 7=1Y`。

### 3.4 语义/线程

- **仅服务端主线程**（ServerTick 内）调用；客户端侧返回 empty/false，不抛异常。
- 调度器每 **100t（5s）** 采样；数据集 5 分钟无请求即停采（历史保留）。
- 数据落盘：overworld `perWorldStorage` 的 `gtswn_network_info_data` / `gtswn_ae_monitor_data`。
- 无 GTSWN 时的兜底：`WirelessNetworkManager.getUserEU()`（只有余额，没有 EU/t 与历史）。

### 3.5 GTSWN 自带只读 HTTP（与本项目面板无关，供参考）

`GET /api/snapshots`，Bearer，服务端只存 SHA-256（env `GTSWN_WEB_TOKEN_SHA256`），**只绑回环**，
`{"dashboards":[{id,title,revision,status,sampleTick,cards:[{label,value,unit,history[]}],...}]}`，
响应 ≤256KB、卡片 ≤128、history ≤120、发布租约 10s。**只读，不能启停机器**。

---

## 4. 玩家 / 背包（MC 1.7.10，SRG 名）

```java
MinecraftServer srv = MinecraftServer.func_71276_C();        // 静态 getServer，客户端/主菜单为 null
List<?> players     = srv.func_71203_ab().field_72404_b;     // ServerConfigurationManager.playerEntityList
World[] worlds      = srv.field_71305_c;                     // 各维度
World world         = srv.func_71218_a(dim);
List<TileEntity> te = world.field_147482_g;                  // loadedTileEntityList
TileEntity te       = world.func_147438_o(x, y, z);
int dim             = world.field_73011_w.field_76574_g;     // WorldProvider.dimensionId
String dimName      = world.field_73011_w.func_80007_l();
```

玩家（`EntityPlayerMP`）：

| 用途 | 成员 |
|---|---|
| 名字 / UUID | `func_70005_c_()` / `func_110124_au()` |
| 维度 / 坐标 | `field_71093_bK` / `field_70165_t, field_70163_u, field_70161_v` |
| 生命 / 上限 | `func_110143_aJ()` / `func_110138_aP()` |
| 饱食 | `func_71024_bL().func_75116_a()`（FoodStats） |
| 护甲 | `func_70658_aO()` |
| 模式 | `field_71134_c.func_73081_b().func_77149_b()`（ItemInWorldManager→GameType） |
| 飞行/创造 | `field_71075_bZ.field_75100_b` / `.field_75098_d`（PlayerCapabilities） |
| OP | `func_70003_b(2, "perm")` |
| 背包 | `field_71071_by.field_70462_a`（36 主）/ `.field_70460_b`（4 甲）/ `.field_70461_c`（选中格） |

物品（`ItemStack`）：`func_77973_b()` 物品、`field_77994_a` 数量、`func_77960_j()` 损伤、
`func_77958_k()` 最大耐久、`func_82833_r()` 显示名、`func_82837_s()` 是否有自定义名、`func_77954_c()` 图标。
注册名：`GameRegistry.findUniqueIdentifierFor(item)` → `modId + ":" + name`。

图标相关：`Item.func_77617_a(meta)` → `IIcon.func_94215_i()`；`Block.func_149634_a(item)`、`Block.func_149691_a(side,meta)`。

---

## 5. 集成模式（照抄即可）

### 5.1 线程模型

```java
// HTTP/后台线程 → 只能读 volatile 快照；要读世界就往队列里塞任务，由 ServerTick 执行
Json.Obj result = state.call(() -> doSomethingOnServerThread(), 5000L);
```

```java
@SubscribeEvent
public void onServerTick(TickEvent.ServerTickEvent e) {   // TickEvent 在 FML 总线
    if (e.phase != TickEvent.Phase.END) return;
    state.tick(MinecraftServer.func_71276_C());
}
// 注册：FMLCommonHandler.instance().bus().register(handler)
```

### 5.2 可选依赖不能炸

```java
if (Loader.isModLoaded("gtswn")) {                 // 先探
    try { /* 调 GtswnApi */ } catch (Throwable t) { /* 降级到原生 EU */ }
}
```

### 5.3 扫描机器的正确姿势

```java
for (World w : srv.field_71305_c) {
    for (Object o : new ArrayList<>(w.field_147482_g)) {   // 必须拷贝，避免 CME
        if (!(o instanceof IGregTechTileEntity)) continue;
        IMetaTileEntity m = ((IGregTechTileEntity) o).getMetaTileEntity();
        if (!(m instanceof MTEBasicMachine) && !(m instanceof MTEMultiBlockBase)) continue; // 跳过仓/管
        // 每台都 try/catch：单台机器抛异常不能中断整份快照
    }
}
```

### 5.4 常用判定

```java
boolean running = b.isActive() && mte.getMaxProgresstime() > 0;
int remainTicks = Math.max(0, mte.getMaxProgresstime() - mte.getProgresstime());
int tier        = tierOf(maxInputVoltage);            // 见 GTValues.V
boolean powerLoss = "power_loss".equals(reasonId);    // 或文案含 power loss / no power / 电力
```

---

## 6. 踩坑清单

1. `addEUToGlobalEnergyMap` 每次都 `markDirty`，**禁止每 tick 调用**。
2. `getUserEU` 返回 ZERO ≠ 账户存在（队伍没初始化时静默为 0）。
3. 多方块**断电常常不写 shutdown reason**，要补卡死判定，否则跳电告警漏报。
4. 机器只能扫**已加载区块**；未加载的既看不到也控制不了。
5. `setShutdownStatus()` 只是标志位，**不能用来停机**；停机用 `disableWorking()`。
6. GTSWN 的 `getNetworkSnapshot` 依赖采样调度：不 `activateNetworkDataset` 又没信息屏 → 5 分钟后 `online=false`。
7. GTSWN 的 AE key 有版本化语义，旧 key 只能查 `legacy:` 归档，不能自动续接新系列。
8. `TickEvent` 在 **FML 总线**（`FMLCommonHandler.instance().bus()`），不是 `MinecraftForge.EVENT_BUS`。
9. 客户端/专用服差异：图标注册表、`Minecraft.getMinecraft()` 只在客户端；专用服走资源包路径与静态映射。
10. 1.7.10 mod 用 SRG 名发布；写代码时 vanilla 成员必须用 `func_/field_`，否则编译期就过不了。

---

## 7. 参考实现（本仓库）

`gtnh-remote-dashboard` 就是按上面三套接口拼起来的：

| 层 | 文件 | 说明 |
|---|---|---|
| GT 适配 | `src/com/gtnhdash/mc/Mc.java` | 唯一出现 `func_/field_` 的地方 |
| 机器扫描/控制 | `data/MachineService.java` | `isAllowedToWork` / `enableWorking` / 进度 / EU/t |
| 电网 | `data/NetworkService.java`、`data/SwnBridge.java` | GTSWN 优先，原生兜底 |
| 玩家 | `data/PlayerService.java` | 在线列表 + 背包 + 头像 |
| 快照 | `data/DashboardState.java` | 服务端线程缓存 + 跳电判定 + 控制队列 |
| HTTP | `web/WebServer.java` | 会话认证、`/api/*`、图标、端口复用 |
