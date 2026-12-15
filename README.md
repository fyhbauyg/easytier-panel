# EasyTier 面板 v2.6.1

项目仓库：[fyhbauyg/easytier-panel](https://github.com/fyhbauyg/easytier-panel) · [Releases](https://github.com/fyhbauyg/easytier-panel/releases)


## v2.6.1 修复事件日志重复键崩溃

修复 Android 16 / OnePlus 上事件日志弹窗崩溃：Key "11:20:17-659418050" was already used。根因是 LazyColumn 使用 timeLabel + hashCode 作为 key，同一秒记录两条完全相同的应用内错误时碰撞。现改用唯一的列表位置键，新增 EventLogKeyTest 回归；v2.6.0 的模块控制重启核心按钮保留。
## v2.6.0 重启核心按钮

模块与网络控制卡新增“重启核心”按钮：仅运行中可用，点击后弹出二次确认；确认后发送 SIGTERM，由 watchdog 拉起新核心，ViewModel 轮询并核对新 PID，成功后提示新的核心 PID 并刷新数据。真机 Redmi 实测 PID 10806 → 26971，tun0 与节点连接恢复。

独立实现的 Kotlin + Jetpack Compose 应用，包名 `com.congge.easytierpanel`。

![v2.3.0 图形化编辑 command_args](docs/screenshots/v230-command-args-gui.png)

> 独立第三方应用，不是 EasyTier 官方发布，未复制官方前端资源。官方项目及其前端遵循 LGPL-3.0。

## 模块 WebUI

模块 WebUI 已独立维护：[fyhbauyg/easytier-webui](https://github.com/fyhbauyg/easytier-webui)，不再随 APK 绑定版本。当前 v2.6.0，支持本机监控、可写图形配置和重启核心等，详见该仓库 README；本仓库中的 webui 目录为早期历史版本。
## 1. 当前交付

| 文件 | 说明 |
| --- | --- |
| [dist/EasyTierPanel-v2.6.0.apk](dist/EasyTierPanel-v2.6.0.apk) | 当前交付的 signed release APK，11,158,336 字节 |
| [app/src/main](app/src/main) | 完整源码，Kotlin + Compose Material3 + libsu |
| [app/src/test](app/src/test) | 48 个 JVM 单测与脱敏 fixture |
| [docs/screenshots](docs/screenshots) | 真机截图：菜单、事件日志导出、设置、显示内容、丢包率 |
| [README.md](README.md) | 本文件 |

v2.6.1 APK：

- 包名 `com.congge.easytierpanel`，versionCode `10`，versionName `2.6.1`
- minSdk 26，targetSdk 34，compileSdk 36
- 使用个人发布签名密钥 `C:\Users\congge\Documents\dsh\my-release.jks`，别名 `wiwi`，PKCS12，RSA 2048，证书主体 `CN=congge, C=CN`
- 签名证书 SHA-256：`D1:AD:59:41:93:95:1C:00:D5:73:1E:8C:60:AC:43:18:62:80:09:4D:C9:13:4A:62:F9:DC:CE:4F:CE:3E:77:36`
- APK Signature Scheme v2 验证通过
- APK SHA-256：`9bd9d465aafa49422d780aa0b74e1bb04de051c700fb7905730dab675d435062`
- 旧版 v2.2.0 使用原项目自签证书 `967f07e2…004f48`，仅作历史归档，不再用于新构建
- 本地签名配置位于 `keystore.properties` 与 `signing/easytier-panel-signing.properties.bak`，均由 `.gitignore` 排除，不随交付泄露

### 备用 Redmi 安装记录

adb 连接的是备用 Redmi M2007J22C。其模块列表与 LSPosed 作用域中未发现可生效的核心破解模块，ADB 与 MIUI 安装器均拒绝不同签名覆盖。按用户授权执行卸载旧签名应用、安装 wiwi 签名新 APK，重新启动后在 Magisk 弹窗授予新 UID 永久 Root，仪表盘恢复正常。主手机如启用核心破解，可直接用同一 APK 覆盖安装。卸载重装会清空应用私有采样与显示偏好，当前为默认设置。

最终设备状态：模块启用、无 `disable`、`easytier-core` PID 23920 存活、`tun0=192.168.100.6/24`。`command_args` 126 字节、权限 0644、SHA-256 `5db1595268170c2da75ad1cbe445541648799a69080c50cc182936110c75d9c7`；`config.toml` 717 字节、权限 0777、SHA-256 `974a9267ba093d28ded20b829859aa950d32d5c92c03ded498069e2a87dc0ffd`。测试产生的备份与下载文件均已清理。

## 2. 三点菜单

![三点菜单](docs/screenshots/v222-menu.png)

菜单仅保留：立即刷新、设置、关于与使用说明。导入导出 config.toml 与日志导出均不在三点菜单里，避免被误解为应用设置或应用数据备份。

## 3. 图形化配置编辑与启动选项切换

点击节点表下方的“编辑运行配置”打开图形化表单。原始文本输入框已移除，不再要求手写命令行或 TOML。编辑器只操作当前生效文件：

- `config/command_args` 存在：启动参数模式，模块忽略 `config.toml`。当前 Redmi 即该模式。
- `command_args` 不存在且 `config.toml` 存在：本地配置模式，编辑器显示 `config.toml`。

### 3.1 command_args 图形表单

`command_args` 模式显示可折叠分组，当前真机实际配置直接映射为“配置服务器地址”和“Machine ID”输入框。配置服务器地址整段以密码圆点遮蔽，点“显示”才临时展开；截图默认保持遮罩。其他分组包括：

- 基础网络：主机名、实例名称、网络名称、网络密钥、虚拟 IPv4、虚拟 IPv6、DHCP 开关、默认协议、MTU。
- 连接与监听：初始 Peers、Listeners、映射监听器、代理网段、出口节点的逐条添加和删除；作为出口节点、不开启监听开关。
- 协议与安全：禁用加密、加密算法、压缩算法、延迟优先、P2P 模式、UPnP、中继 RPC、IPv6 开关。
- TUN 与系统：TUN 名称、不创建 TUN、smoltcp、多线程、线程数、SOCKS5 端口。

键盘输入经过图形控件过滤，数字字段仅接收数字。未识别的高级参数原样保留在命令行末尾并在表单提示数量。保存时生成规范化的 `--flag value` 启动参数，继续通过原有字符白名单与长度校验。

![config.toml 图形表单](docs/screenshots/v230-config-toml-gui.png)

### 3.2 config.toml 图形表单

`config.toml` 模式显示面向网络配置的表单：

- 基础设置：实例名称、主机名、虚拟 IPv4、虚拟 IPv6、DHCP、RPC 门户。
- 网络身份：网络名称、网络密钥。网络密钥同样默认遮罩并可点“显示”。
- 初始 Peers：逐条增删每个 `[[peer]]` 的 `uri`。
- 监听与出口：Listeners、映射监听器、出口节点列表，允许作为出口节点开关。
- 协议与安全：默认协议、TUN 名称、启用加密、启用 IPv6、MTU、延迟优先、smoltcp、中继网络白名单、P2P、RPC 中继及 UDP/TCP 打洞开关。

未识别的根字段、网络身份字段、flags 字段与额外 TOML 段原样保留。已知字段保存时按结构化模型重新输出，因此注释、空行及原排版会被规范化，空数组会写为 `key = []`；保存前可展开各分组确认。TOML 值字符串会正确转义引号、反斜杠和控制字符。仍是同一原子保存、权限 0600、`.panel.bak` 备份、校验、重启或保存后等待启用的流程。

### 3.3 编辑模式锁与生效模式保护

- 打开“编辑运行配置”时默认是**只读预览**，表单所有字段、开关与列表操作均禁用，保存按钮也不可用；必须先点“切换到编辑模式”才能修改。
- 编辑模式只解锁**当前生效文件**：`command_args` 生效时仅可编辑 command_args，`config.toml` 保持只读；切换到 `config.toml` 启动并重新加载后，才解锁 config.toml，同时 command_args 只读。模式或文件变化会重新锁定。
- 未发生修改时可再次点状态条“锁定为只读”。已有未保存修改时必须先处理草稿，不能锁定或切换启动项。
- 后端保存仍有二次保护：仓库写入前检查目标文件与当前生效模式一致，模式已变化直接拒绝，清理临时文件，不会误写另一份配置。

![打开编辑器默认只读锁定](docs/screenshots/v240-locked.png)

![显式切换到编辑模式后才解锁](docs/screenshots/v240-edit-mode.png)

### 3.4 启动选项切换

底部固定启动选项切换按钮，文案只保留动作，不附加括号解释：

- `command_args` 模式显示“切换到 config.toml 启动”。点击后 `mv -f command_args command_args.bak`，保留原文件字节与权限，重新读取并将编辑器刷新为 `config.toml`，向核心发 SIGTERM 由 watchdog 重启。
- `config.toml` 模式且 `command_args.bak` 存在时显示“切回 command_args 启动”。点击后 `mv -f command_args.bak command_args` 并重启。
- 草稿未保存时切换按钮禁用；缺少目标文件时显示简短错误。
- “恢复上次备份”按钮和入口已移除。保存仍自动保留同目录 `.panel.bak`，权限 0600；面板不再提供一键恢复。

保存流程保持 Base64 传递、私有临时文件、`chown 0:0`、`chmod 0600`、原子 `mv`、`sync`，随后 SIGTERM。`command_args` 校验安全 ASCII 集合并拒绝 shell 元字符；`config.toml` 校验大小、基本结构与 NUL/控制字符。

真机往返验证：切换后 `command_args` 消失，`command_args.bak` 126 字节且哈希与原文件一致；编辑器显示 `config.toml` 并可再次切回。Redmi 上模块自带的示例 `config.toml` 会导致 v2.6.4 核心启动失败，切回 `command_args` 后 watchdog 自动重启并恢复隧道。要实际使用 `config.toml` 模式，该文件必须是有效 EasyTier 配置。

图形化保存真机验证：

- `command_args` 表单的“主机名”填入 `Redmi-M2007J22C` 后保存，生成 153 字节、SHA-256 `ad520bcf…c29b`，备份为原 126 字节 `5db15952…d9c7`，核心以新 PID 8313 启动并恢复 `tun0`。测试后用备份还原原始 126 字节并重新拉核心。
- 切到 `config.toml` 模式后，基础设置表单将实例名从 `default` 改为 `default2` 并保存，生成 655 字节规范化 TOML，旧文件 717 字节备份为 `config.toml.panel.bak`。生成内容包含正确的监听器数组、网络身份、Peers 和 flags 数值与布尔。该模式核心仍因自带示例配置失败，随后用备份恢复原 717 字节 `config.toml`、恢复 `command_args`，核心自动启动并恢复 `tun0=192.168.100.6/24`。

## 4. 导入导出只针对 config.toml

“模块与网络控制”卡片在“编辑运行配置”下方提供“导入 config.toml”和“导出 config.toml”两个按钮，按钮名明确写出文件名，且只操作模块 `/data/adb/modules/easytier_magisk/config/config.toml`，不读取或替换 `command_args`，也不导出应用偏好或应用数据。卡片底部说明同样写明只操作模块 config.toml。

![模块控制卡片内导入导出 config.toml](docs/screenshots/v222-config-buttons.png)

### 4.1 导出 config.toml

系统 `CreateDocument` 使用 `application/toml`，默认文件名 `EasyTier-config-年月日-时分秒.toml`。应用通过 root `base64 config.toml` 读取原始字节，再 Base64 解码写入用户选择的文档，避免文本通道裁掉末尾换行。

真机结果：即使当前启动模式是 `command_args`，导出仍是 `config.toml`。导出文件 717 字节，SHA-256 `974a9267…0ffd`，与模块内 `config.toml` 逐字节一致，扩展名 `.toml`。`config.toml` 可能含网络密钥或令牌，应妥善保管。

### 4.2 导入 config.toml

系统 `OpenDocument` 选择文件后，应用执行：

1. 有界读取，最大 262144 字节，拒绝 NUL、二进制和超过限制的文件。
2. 严格 UTF-8 解码，接受并去除 UTF-8 BOM，非法 UTF-8 拒绝。
3. 使用 `ConfigValidator` 的 TOML 规则校验，不把启动参数当作 TOML 接受。
4. 原子写入 `config.toml`，旧文件备份为 `config.toml.panel.bak`，权限 0600。
5. 只有当前生效模式本来就是 `config.toml` 且核心运行中时才发送 SIGTERM 重启。当前使用 `command_args` 时，导入只更新 `config.toml`，不重启核心，不修改 `command_args`，提示“config.toml 已导入并备份；当前使用 command_args，切换启动项后生效”。

真机结果：在 `command_args` 模式下导入刚才导出的 `.toml`。`config.toml` 仍为 717 字节、SHA-256 `974a9267…0ffd`、权限 0600；`config.toml.panel.bak` 717 字节且哈希相同、权限 0600；无 `.panel.tmp`。`command_args` 哈希保持 `5db15952…d9c7`，核心 PID 23920 未重启，`tun0` 不变。随后删除测试备份与下载文件，并恢复 `config.toml` 原权限 0777。

## 5. 日志导出位于事件日志弹窗

打开首页“事件日志”后，弹窗标题下右侧有“导出日志”按钮；三点菜单已无此项。

![事件日志弹窗内导出日志](docs/screenshots/v221-event-log.png)

点击后通过系统 `CreateDocument` 保存 `EasyTier-logs-年月日-时分秒.txt`。导出内容为纯 UTF-8：

```text
EasyTier Panel 日志导出
导出时间: ...
应用版本: 2.3.0
模块日志 N 行；应用内错误 M 条。
令牌与拓扑标识已由面板掩码。

===== 模块日志 =====
...
===== 面板应用内错误 =====
...
```

模块日志读取 `log.log` 末尾 100 行，再次脱敏后输出；应用错误按时间倒序附后。真机在 v2.2.1 从弹窗按钮导出 10614 字节，包含 43 行模块日志与 0 条应用内错误；v2.2.2 只调整 config.toml 按钮入口，日志导出代码与位置不变。扫描确认输出没有完整原始 `etk_` 令牌或长十六进制解析标识；日志仍可能包含 IP、实例 UUID、Peer ID 等运行信息，分享前自行检查。测试导出文件已删除。

## 6. 设置页面

![设置顶部](docs/screenshots/v22-settings-top.png)

设置入口位于三点菜单，分为“采样与统计”和“显示内容”，中间区域滚动，底部固定取消与应用。偏好存入应用私有 SharedPreferences `easytier_panel_settings`，进程重启与同签名覆盖升级保留。

### 6.1 采样与统计

| 设置 | 范围 | 默认 | 行为 |
| --- | --- | --- | --- |
| 实时速率刷新（ms） | 16 ~ 5000 | 2000 | 前台每轮采样后按该间隔延时，实际周期不短于一轮 CLI 查询耗时。改间隔清空速率基线与旧曲线。 |
| 曲线采样点 | 10 ~ 2000 | 120 | 历史与图表最多保留该点数；只改点数立即保留或裁剪历史。 |

输入只接受十进制整数，非法值实时提示且不可应用，不静默截断。曲线 Canvas 动态点数，横轴窗口为 `间隔 × 点数`：默认 2000 ms × 120 = 240 秒，左下角 `-240 秒`。改为 500 ms、30 点后窗口 `-15 秒`，采样徽标“每 500 ms 采样”。提示明确说明高频对 CPU、耗电、RPC 的压力。

真机验证：界面改为 `500 ms / 30 点`，应用后徽标、横轴和数据密度变化正确；强制停止并重启后 SharedPreferences 仍保持。最终恢复默认。

### 6.2 显示内容

![显示内容开关](docs/screenshots/v22-settings-display.png)

共 23 个独立开关，默认全部开启：

- 设备卡片：网络名称、运行状态、实例 ID、主机名与虚拟 IP、NAT 等级。
- 速率与操作：采样间隔标签、上传速率、下载速率、速率曲线、节点详细信息、VPN 门户配置、事件日志。
- 节点信息表：节点信息表整体、虚拟 IPv4、主机名、路由、协议、NAT 等级、延迟、丢包率、上传速率、下载速率。
- 其他：模块与网络控制卡片。

点击“应用设置”立即生效并持久化。设备卡片全部字段关闭时刷新与三点按钮仍保留。速率与图表隐藏只影响显示，不停止采样，重新开启可看到历史。节点表表头和数据动态计算宽度，只显示启用的列并可横向滚动；整表或全部列关闭时隐藏。

真机验证：关闭“网络名称”“NAT 等级”“上传速率”后，首页对应标题、NAT 行、上传指标和绿色曲线消失，仅保留下载指标和蓝色曲线。SharedPreferences 的 `hidden_display_items` 记录三个隐藏键。最终恢复全部开启。截图：[隐藏效果](docs/screenshots/v22-display-hidden.png)、[列开关](docs/screenshots/v22-settings-columns.png)。

## 7. NAT 等级与丢包率

### 7.1 NAT 等级

按纠正意见，节点信息表保留独立“NAT 等级”列，同时顶部设备卡片的 NAT 胶囊保留不删。点击节点的 Node 详情仍有 UDP NAT/TCP NAT。

数据来自本机 `node info.stun_info.udp_nat_type`，缺失回退本机 peer 的 NAT 名称。解析器兼容 v2.6.4 数字枚举和新版名称字符串，名称大小写、空格、连字符归一化，例如 `Full Cone` → `FullCone`。枚举包括 Unknown、OpenInternet、NoPAT、FullCone、Restricted、PortRestricted、Symmetric、SymmetricEasyInc、SymmetricEasyDec。绿色表示开放或全锥，青色表示受限，琥珀色表示对称型，未知灰色。Redmi 实机为 `FullCone`。

### 7.2 丢包率

节点信息表新增独立“丢包率”列，与延迟分开；数据来自本机 `peer list.loss_rate`。本地行 CLI 返回 `-` 显示 `—`，远端有数值保留一位小数：0.0% 绿色，大于 0 且低于 5% 琥珀色，5% 及以上红色。Peer/Route 详情使用同一格式化函数。

真机结果：节点表横向滚动后可见“丢包率”，5 个远端节点均为 `0.0%`；本机为 `—`。同表保留延迟、上传、下载。截图：[节点表丢包率](docs/screenshots/v22-node-loss.png)。

## 8. Pro 风格设备详情

点击任意节点行打开底部运行状态面板，含 Node / Peer / Route / Proxy / ACL。本机 Node 显示身份、版本、实例、网络、NAT/STUN、公网地址、监听器、CIDR、功能开关但不显示私钥；Peer 显示协议、NAT、延迟、丢包、累计与实时速率；Route 显示下一跳、跳数、路径延迟；Proxy 懒加载 `proxy` 与脱敏 connector；ACL 显示规则、跟踪与缓存统计。

远程行仅展示本机可见摘要与路由。v2.6.4 CLI 不暴露 Pro 控制台逐连接 noise 公钥、conn_id、rx_packets 等远端字段，面板不伪造。截图：[Node](docs/screenshots/v2-details-node.png)、[Peer](docs/screenshots/v2-details-peer.png)、[Proxy](docs/screenshots/v2-details-proxy.png)、[ACL](docs/screenshots/v2-details-acl.png)。

## 9. 模块控制与原有监控

- 禁用网络、断开全部连接、停用模块统一写 Magisk `disable`，二次确认后 watchdog 停止唯一核心并持久停用。实测 `tun0` 消失、核心退出、页面已停用。
- 启用模块恢复网络移除 `disable`，二次确认后 watchdog 启动并重连。实测恢复 `tun0=192.168.100.6/24`。
- 单实例模块未提供单独踢出某 peer 的按钮。截图：[控制卡](docs/screenshots/v2-control-card.png)、[确认框](docs/screenshots/v2-confirm-disable.png)、[停用](docs/screenshots/v2-stopped.png)、[恢复](docs/screenshots/v2-recovered.png)。
- 前台采样，离开前台停止并重置差分基线；libsu 5 秒 Future 超时；失败保留上次快照与图线并显示错误；应用内错误环 40 条；日志与 VPN 密钥展示掩码。

## 10. 工程结构新增

```text
app/src/main/java/com/congge/easytierpanel/
├── data/
│   ├── SamplingSettings.kt       # 采样范围、严格输入校验、横轴标签、持久化
│   ├── DisplaySettings.kt        # 23 个显示开关、空分组判断、隐藏键持久化
│   ├── DocumentText.kt           # 导入严格 UTF-8、BOM、大小与二进制拒绝
│   ├── EasyTierRepository.kt     # CLI、原子保存、config.toml 原字节导出、启动项切换
│   └── Models.kt / EasyTierJsonParser.kt / NodeListBuilder.kt / ByteSize.kt ...
└── ui/
    ├── SettingsDialog.kt         # 采样与显示内容设置页
    ├── PanelDialogs.kt           # 事件日志与弹窗内导出日志
    ├── PanelViewModel.kt         # 轮询、显示状态、config.toml 导入导出、日志导出
    ├── EasyTierPanelScreen.kt    # 三点菜单、SAF launchers、显示开关渲染
    ├── ControlComponents.kt      # 模块控制、配置编辑器与启动切换按钮
    ├── DeviceDetailSheet.kt
    └── components/SpeedChart.kt  # 可选系列、动态窗口与点数
```

依赖保持 AGP 8.13.0、Kotlin 2.1.0、Compose BOM 2024.12.01、libsu 6.0.0、kotlinx-serialization-json 1.8.0、JUnit 4。文档读写使用系统 Storage Access Framework 与 ContentResolver。

## 11. 构建与测试

```powershell
cd C:\Users\congge\Documents\dsh\easytier-panel
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
.\gradlew.bat clean testDebugUnitTest assembleRelease --no-daemon --console=plain
Copy-Item app\build\outputs\apk\release\app-release.apk dist\EasyTierPanel-v2.4.0.apk -Force
```

release 签名由根目录 `keystore.properties` 指向 `../my-release.jks`，别名 `wiwi`。本机使用缓存 Gradle 8.14.3 加 `--offline --no-daemon` 构建。最终 **48 个 JVM 单测全部通过，0 失败/错误/跳过**：

- `ControlAndStateTest` 12：配置校验、运行时状态机、采样默认范围与严格拒绝、动态历史、编辑器状态、显示开关与空分组、丢包格式化。
- `DocumentTextTest` 4：UTF-8/BOM、TOML 模板与校验、启动参数不能当作 TOML、NUL、超大、非法 UTF-8 拒绝。
- `FixtureParserTest` 12：fixture、NAT 数字与名称归一化、Proxy/ACL/Connector 掩码。
- `TrafficAndNodesTest` 12：字节解析、速率差分、路由、历史上限、失败保留旧数据、日志脱敏。
- `GraphicalConfigTest` 5：command_args 当前形态与图形编辑序列化、重复列表参数、未知参数保留；config.toml 模板结构化解析与幂等往返、Peers/Flags 编辑、未知字段与额外 TOML 段保留。
- `UpdateVersionTest` 3：数字段语义版本比较、v 前缀与预发布后缀、两位段号按数值而非字典序比较。

真机执行：wiwi 签名验证、旧签名卸载与重装、Magisk 重新授权、启动选项往返切换、采样修改与持久化、显示开关隐藏与恢复、`config.toml` 原字节 SAF 导出、`config.toml` SAF 导入备份且不重启 `command_args` 模式、事件日志弹窗内导出日志并检查脱敏、节点表丢包率与 NAT 列表。APK 内无测试 fixture 或真实令牌/私钥。

v2.2.2 追加真机检查：三点菜单只显示立即刷新、设置、关于与使用说明；模块与网络控制卡片显示“导入 config.toml”“导出 config.toml”按钮，点击分别打开系统选择文件的 PickActivity，未写入额外测试文件。wiwi 签名 v2.2.1 被同签名 v2.2.2 直接 `adb install -r` 覆盖，应用数据与 Root 授权保留。

### 11.1 在线更新与仓库信息

- 仓库与 Release 地址公开写在本 README 顶部；“关于 EasyTier 面板”页面显示可点击的 `https://github.com/fyhbauyg/easytier-panel` 链接，点击用系统浏览器打开。
- 在线更新使用 GitHub Releases 官方接口 `https://api.github.com/repos/fyhbauyg/easytier-panel/releases/latest`，比较 `tag_name` 与当前 versionName，采用数字段语义比较。启动时至多每 24 小时静默检查一次，发现新版本才弹提示；关于页面可手动“检查更新”。
- 提示弹窗显示当前版本、最新版本和 Release 说明，按钮为“立即更新”“以后再说”“打开发布页”。点“立即更新”自动下载 Release 中最大的 `EasyTierPanel-*.apk` 到应用缓存 `cache/update`，弹窗内显示百分比进度；下载完成后通过应用私有只读 `UpdateApkProvider` 的 `content://` URI 拉起系统安装器，由用户确认安装。应用不做静默安装。
- 不硬编码任何 GitHub 凭据到 APK；只访问公开 Release API 和资产地址。仅新增 `INTERNET` 与 `REQUEST_INSTALL_PACKAGES` 权限。下载失败、仓库无 Release、无 APK 资产或网络不可达时给出中文错误，原配置文件和现有运行不受影响。

![关于页面仓库链接与在线更新](docs/screenshots/v240-about.png)

设备 v2.4.0 真机验证：打开编辑器默认显示“只读预览 · 编辑已锁定”，所有配置输入为 disabled，保存不可用；点按切换到编辑模式后仅当前生效的 command_args 输入变为 enabled，未修改时再次点按可恢复只读，取消后两份配置哈希均未变化。关于页面真机显示仓库链接与更新区，点击仓库链接成功跳到系统浏览器 Via；应用实际请求 GitHub API 得到“已是最新版本 v2.4.0”。正式 Release 资产经桌面代理下载回读为 11,141,952 字节，SHA-256 与本地发布 APK 完全一致。

GitHub 仓库初始提交与正式 v2.4.0 Release 同步发布，后续发版只需上传新的 `EasyTierPanel-x.y.z.apk` 并在应用内检查更新。

## 12. 已知限制

- 远程设备仅本机可见摘要，没有远程管理通道。
- 模块禁用为持久整模块停用；没有逐 peer 断开。
- 切换到 `config.toml` 后核心能否启动取决于该文件内容；Redmi 自带示例文件实测启动失败，切回 `command_args` 恢复。
- 导入只替换 `config.toml`，不自动切换启动模式；当前 `command_args` 生效时必须手动点启动切换按钮。导入保存为应用管理的权限 0600，备份为 `config.toml.panel.bak`；不提供应用内恢复按钮。
- 导出 `config.toml` 与应用日志均由用户通过系统文件选择器决定位置；应用不会自动删除用户导出文件。测试产生的导出文件已清理。
- 配置导出为明文敏感文件，可能含网络密钥或令牌。日志脱敏针对令牌、密钥、解析标识，不保证匿名化 IP、实例 UUID 或 Peer ID。
- 采样间隔可选 16 ms，但实际刷新受每轮 Root CLI 耗时限制；高频增加 CPU、耗电与核心 RPC 压力，修改间隔会清空历史。
- 显示开关仅影响首页展示，不改变后台采样和历史。应用标题、刷新与三点按钮始终保留。
- v2.4.0 继续使用 wiwi 签名，备用 Redmi 从同签名 v2.3.0 直接覆盖安装并保留应用设置与 Root 授权。首次迁移到 wiwi 时备用机因无生效核心破解执行了卸载重装；主手机核心破解环境可直接覆盖安装。在线更新下载依赖设备可访问 GitHub API 与资产域名；私有仓库或限流会返回错误提示。
- 图形化保存是结构化重写，不是原文本逐字符保留。config.toml 的注释、空行与原排版会规范化，未知的常见键与额外段尽力保留；保存前请查看各分组。command_args 未知参数追加保留，但已知参数会按统一顺序与 `--flag value` 形式输出。
