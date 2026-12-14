# EasyTier Magisk 模块 WebUI

面向已有 EasyTier Magisk 模块的轻量本机 WebUI。它不是 Web 服务器，不需要开机常驻进程、端口或账号：三个静态文件直接放在模块的 `webroot` 目录，由 root 管理器的模块 WebUI 宿主在 WebView 里打开，通过官方 `ksu.exec(cmd, callback)` Root 桥读取本机数据。

## 入口

文件位于手机：

```text
/data/adb/modules/easytier_magisk/webroot/index.html
/data/adb/modules/easytier_magisk/webroot/app.js
/data/adb/modules/easytier_magisk/webroot/style.css
```

root 管理器扫描到模块 `webroot/index.html` 后，模块卡片出现 WebUI 入口。本机已安装的 KsuWebUI 宿主已在 EasyTier_Magisk 卡片中识别并打开实测。Magisk 官方 App 的旧版 Action 按钮仍保留原来的热点转发开关行为，不用作 WebUI 入口。

## 功能

- 总览：虚拟网络名、本机 hostname、当前启动模式 `command_args` / `config.toml`、本机虚拟 IPv4、核心 PID 与运行状态、NAT 等级、公网出口摘要、在线节点数、模块版本、easytier-core 版本。
- 节点：读取 `easytier-cli -o json peer`，显示主机名、虚拟 IPv4/CIDR、路由 `Local/p2p/relay`、延迟、丢包率、隧道协议、NAT 类型、版本。横屏或宽屏可看全列，窄屏左右滑动。
- 本机：读取 `easytier-cli -o json node` 的白名单字段，显示 Peer ID、实例 ID、监听器、代理网段、热点转发状态、模块描述等。不会显示 node 返回的 `config` 私有材料。
- 配置预览：只读显示当前生效文件原文，令牌、`network_secret`、`local_private_key` 等敏感值在渲染前遮盖。不在 WebUI 内写配置，避免误操作导致断网。
- 运行日志：读取模块 `log.log` 末尾 100 行并遮盖令牌/密钥类字段。
- 每 3 秒自动刷新，页面隐藏时停止刷新；右上角可手动立即刷新。数据仅在 WebView 内处理，不向外部服务器上传。

## 实现说明

- 纯原生 HTML / CSS / JavaScript，无外部依赖、无外链字体、无 CDN、无后台服务、无新增权限。
- 使用 `ksu.exec(command, callbackName)` 异步 Root 桥，一次状态查询合并为少量命令并并行读取 node、peer、log，避免同步桥返回值截断。兼容已安装的 KsuWebUI 1.0（KernelSU WebUI 协议）。
- 所有节点名、版本、日志等按不可信文本做 HTML 转义后写入页面。
- 读取模块只涉及：`module.prop`、`disable`、`enable_IP_rule`、当前生效的 `config/command_args` 或 `config.toml`、`log.log`、`easytier-cli -o json node/peer`。不写配置、不启停核心、不修改防火墙。

## 安装到手机

在仓库根目录用 PowerShell：

```powershell
$adb = 'C:\WINDOWS\platform-tools\adb.exe'
$dst = '/data/adb/modules/easytier_magisk/webroot'
& $adb shell "su -c 'mkdir -p $dst'"
foreach ($f in 'index.html','app.js','style.css') {
  & $adb push "webui/$f" "/data/local/tmp/et-$f"
  & $adb shell "su -c 'cp /data/local/tmp/et-$f $dst/$f; chmod 644 $dst/$f; rm -f /data/local/tmp/et-$f'"
}
```

复制后无需重启、无需重启核心。重新打开 root 管理器的模块 WebUI 页面即可。

## 验证

- 设备 Redmi-M2007J22C，KsuWebUI 1.0，模块列表显示 EasyTier_Magisk，点击进入 WebUIActivity 正常渲染。
- 实测总览显示虚拟网络名、Redmi-M2007J22C、192.168.100.6/24、运行中 PID 10806、FullCone、6 条节点记录、模块 v2.6.4、easytier-core 2.6.4-8428a89d。
- 切换配置预览：显示 `--config-server tcp://…/etk_•••••••• --machine-id xixi`，DOM 扫描不含原始 token；日志页面 DOM 扫描不含原始 token。
- 静态检查：`node --check webui/app.js` 通过。

## 边界

当前为只读监控与配置预览，不含图形编辑、启停模块或热点转发开关。编辑配置请使用 Android 面板 v2.4.0 的只读锁与图形表单流程；热点转发仍在 Magisk 模块 Action 按钮切换。
