package com.congge.easytierpanel.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.congge.easytierpanel.data.CommandArgsModel
import com.congge.easytierpanel.data.ConfigFileMode
import com.congge.easytierpanel.data.GraphicalConfigCodec
import com.congge.easytierpanel.data.TomlConfigModel
import com.congge.easytierpanel.ui.theme.PanelColors

@Composable
fun GraphicalConfigEditor(
    mode: ConfigFileMode,
    draft: String,
    resetKey: String,
    enabled: Boolean,
    onDraftChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    key(mode, resetKey) {
        when (mode) {
            ConfigFileMode.COMMAND_ARGS -> CommandArgsForm(draft, enabled, onDraftChange, modifier)
            ConfigFileMode.CONFIG_TOML -> TomlConfigForm(draft, enabled, onDraftChange, modifier)
        }
    }
}

@Composable
private fun CommandArgsForm(
    draft: String,
    enabled: Boolean,
    onDraftChange: (String) -> Unit,
    modifier: Modifier,
) {
    var model by remember { mutableStateOf(GraphicalConfigCodec.parseCommandArgs(draft)) }
    fun update(next: CommandArgsModel) {
        model = next
        onDraftChange(GraphicalConfigCodec.serializeCommandArgs(next))
    }
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        GuiSection("配置服务器", "启动参数模式由配置服务器下发网络参数", initiallyExpanded = true) {
            GuiSecretField("配置服务器地址", model.configServer, enabled, "tcp://服务器:端口/令牌") { update(model.copy(configServer = it)) }
            GuiTextField("Machine ID", model.machineId, enabled, "用于断线后恢复配置，必须唯一且固定") { update(model.copy(machineId = it)) }
        }
        GuiSection("基础网络", "可选的本地手动参数", initiallyExpanded = true) {
            GuiTextField("主机名", model.hostname, enabled, "留空由模块自动追加") { update(model.copy(hostname = it)) }
            GuiTextField("实例名称", model.instanceName, enabled, "同机多个实例时用于区分") { update(model.copy(instanceName = it)) }
            GuiTextField("网络名称", model.networkName, enabled) { update(model.copy(networkName = it)) }
            GuiSecretField("网络密钥", model.networkSecret, enabled) { update(model.copy(networkSecret = it)) }
            GuiTextField("虚拟 IPv4", model.ipv4, enabled, "例如 10.126.126.1/24") { update(model.copy(ipv4 = it)) }
            GuiTextField("虚拟 IPv6", model.ipv6, enabled) { update(model.copy(ipv6 = it)) }
            GuiSwitch("自动分配地址 DHCP", model.dhcp, enabled) { update(model.copy(dhcp = it)) }
            GuiTextField("默认协议", model.defaultProtocol, enabled, "tcp、udp、quic、wg 等") { update(model.copy(defaultProtocol = it)) }
            GuiNumberField("MTU", model.mtu, enabled, "留空使用核心默认值") { update(model.copy(mtu = it)) }
        }
        GuiSection("连接与监听", "初始节点、监听器与代理网段", initiallyExpanded = false) {
            GuiStringListEditor("初始 Peers", model.peers, enabled, "tcp://主机:端口") { update(model.copy(peers = it)) }
            GuiStringListEditor("监听器 Listeners", model.listeners, enabled, "tcp://0.0.0.0:11010") { update(model.copy(listeners = it)) }
            GuiStringListEditor("映射监听器", model.mappedListeners, enabled, "tcp://公网地址:端口") { update(model.copy(mappedListeners = it)) }
            GuiStringListEditor("代理网段", model.proxyNetworks, enabled, "192.168.0.0/24") { update(model.copy(proxyNetworks = it)) }
            GuiStringListEditor("出口节点", model.exitNodes, enabled, "虚拟 IPv4 地址") { update(model.copy(exitNodes = it)) }
            GuiSwitch("允许作为出口节点", model.enableExitNode, enabled) { update(model.copy(enableExitNode = it)) }
            GuiSwitch("不开启任何监听", model.noListener, enabled) { update(model.copy(noListener = it)) }
        }
        GuiSection("协议与安全", "加密、P2P 与中继选项", initiallyExpanded = false) {
            GuiSwitch("禁用加密", model.disableEncryption, enabled) { update(model.copy(disableEncryption = it)) }
            GuiTextField("加密算法", model.encryptionAlgorithm, enabled, "aes-gcm、chacha20、xor 等") { update(model.copy(encryptionAlgorithm = it)) }
            GuiTextField("压缩算法", model.compression, enabled, "none、zstd") { update(model.copy(compression = it)) }
            GuiSwitch("延迟优先", model.latencyFirst, enabled) { update(model.copy(latencyFirst = it)) }
            GuiSwitch("仅允许 P2P 节点", model.p2pOnly, enabled) { update(model.copy(p2pOnly = it)) }
            GuiSwitch("按需建立 P2P", model.lazyP2p, enabled) { update(model.copy(lazyP2p = it)) }
            GuiSwitch("禁用自动 P2P", model.disableP2p, enabled) { update(model.copy(disableP2p = it)) }
            GuiSwitch("禁用 UPnP 端口映射", model.disableUpnp, enabled) { update(model.copy(disableUpnp = it)) }
            GuiSwitch("中继所有节点 RPC", model.relayAllPeerRpc, enabled) { update(model.copy(relayAllPeerRpc = it)) }
            GuiSwitch("禁用 IPv6", model.disableIpv6, enabled) { update(model.copy(disableIpv6 = it)) }
        }
        GuiSection("TUN 与系统", "网卡、SOCKS5 与线程", initiallyExpanded = false) {
            GuiTextField("TUN 名称", model.devName, enabled) { update(model.copy(devName = it)) }
            GuiSwitch("不创建 TUN 设备", model.noTun, enabled) { update(model.copy(noTun = it)) }
            GuiSwitch("启用 smoltcp", model.useSmoltcp, enabled) { update(model.copy(useSmoltcp = it)) }
            GuiSwitch("多线程运行时", model.multiThread, enabled) { update(model.copy(multiThread = it)) }
            GuiNumberField("线程数", model.multiThreadCount, enabled, "多线程开启后有效") { update(model.copy(multiThreadCount = it)) }
            GuiTextField("SOCKS5 端口", model.socks5, enabled, "例如 1080") { update(model.copy(socks5 = it)) }
        }
        if (model.extraArgs.isNotEmpty()) {
            GuiNotice("保留了 ${model.extraArgs.size} 个未识别参数，保存时原样保留。")
        }
    }
}

@Composable
private fun TomlConfigForm(
    draft: String,
    enabled: Boolean,
    onDraftChange: (String) -> Unit,
    modifier: Modifier,
) {
    var model by remember { mutableStateOf(GraphicalConfigCodec.parseToml(draft)) }
    fun update(next: TomlConfigModel) {
        model = next
        onDraftChange(GraphicalConfigCodec.serializeToml(next))
    }
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        GuiSection("基础设置", "当前实例与虚拟网卡", initiallyExpanded = true) {
            GuiTextField("实例名称", model.instanceName, enabled) { update(model.copy(instanceName = it)) }
            GuiTextField("主机名", model.hostname, enabled, "留空使用模块默认主机名") { update(model.copy(hostname = it)) }
            GuiTextField("虚拟 IPv4", model.ipv4, enabled, "例如 10.126.126.1/24") { update(model.copy(ipv4 = it)) }
            GuiTextField("虚拟 IPv6", model.ipv6, enabled) { update(model.copy(ipv6 = it)) }
            GuiSwitch("自动分配地址 DHCP", model.dhcp, enabled) { update(model.copy(dhcp = it)) }
            GuiTextField("RPC 门户", model.rpcPortal, enabled, "0.0.0.0:15888") { update(model.copy(rpcPortal = it)) }
        }
        GuiSection("网络身份", "加入同一个虚拟网络需要名称与密钥一致", initiallyExpanded = true) {
            GuiTextField("网络名称", model.networkName, enabled) { update(model.copy(networkName = it)) }
            GuiSecretField("网络密钥", model.networkSecret, enabled) { update(model.copy(networkSecret = it)) }
        }
        GuiSection("初始 Peers", "每个 peer 生成一段 [[peer]] uri", initiallyExpanded = true) {
            GuiStringListEditor("Peer URI", model.peers, enabled, "tcp://主机:端口") { update(model.copy(peers = it)) }
        }
        GuiSection("监听与出口", "监听地址、公网映射与出口节点", initiallyExpanded = false) {
            GuiStringListEditor("监听器 Listeners", model.listeners, enabled, "tcp://0.0.0.0:11010") { update(model.copy(listeners = it)) }
            GuiStringListEditor("映射监听器", model.mappedListeners, enabled, "tcp://公网地址:端口") { update(model.copy(mappedListeners = it)) }
            GuiStringListEditor("出口节点", model.exitNodes, enabled, "虚拟 IPv4 地址") { update(model.copy(exitNodes = it)) }
            GuiSwitch("允许作为出口节点", model.enableExitNode, enabled) { update(model.copy(enableExitNode = it)) }
        }
        GuiSection("协议与安全", "flags 表中的默认行为", initiallyExpanded = false) {
            GuiTextField("默认协议", model.defaultProtocol, enabled, "tcp、udp、quic、wg 等") { update(model.copy(defaultProtocol = it)) }
            GuiTextField("TUN 名称", model.devName, enabled) { update(model.copy(devName = it)) }
            GuiSwitch("启用加密", model.enableEncryption, enabled) { update(model.copy(enableEncryption = it)) }
            GuiSwitch("启用 IPv6", model.enableIpv6, enabled) { update(model.copy(enableIpv6 = it)) }
            GuiNumberField("MTU", model.mtu, enabled) { update(model.copy(mtu = it)) }
            GuiSwitch("延迟优先", model.latencyFirst, enabled) { update(model.copy(latencyFirst = it)) }
            GuiSwitch("不创建 TUN 设备", model.noTun, enabled) { update(model.copy(noTun = it)) }
            GuiSwitch("启用 smoltcp", model.useSmoltcp, enabled) { update(model.copy(useSmoltcp = it)) }
            GuiTextField("中继网络白名单", model.foreignNetworkWhitelist, enabled, "*、def*、net1 net2") { update(model.copy(foreignNetworkWhitelist = it)) }
            GuiSwitch("禁用自动 P2P", model.disableP2p, enabled) { update(model.copy(disableP2p = it)) }
            GuiSwitch("中继所有节点 RPC", model.relayAllPeerRpc, enabled) { update(model.copy(relayAllPeerRpc = it)) }
            GuiSwitch("禁用 UDP 打洞", model.disableUdpHolePunching, enabled) { update(model.copy(disableUdpHolePunching = it)) }
            GuiSwitch("禁用 TCP 打洞", model.disableTcpHolePunching, enabled) { update(model.copy(disableTcpHolePunching = it)) }
        }
        val preserved = model.extraRoot.size + model.extraIdentity.size + model.extraFlags.size + model.extraSections.size
        if (preserved > 0) GuiNotice("保留了 $preserved 项额外或高级配置，保存时原样保留。")
    }
}

@Composable
private fun GuiSection(
    title: String,
    subtitle: String,
    initiallyExpanded: Boolean,
    content: @Composable () -> Unit,
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = PanelColors.CardElevated.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, PanelColors.Border),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(horizontal = 13.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = PanelColors.TextPrimary, fontWeight = FontWeight.Bold)
                    if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = PanelColors.TextMuted)
                }
                Icon(
                    Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "收起" else "展开",
                    tint = PanelColors.Accent,
                    modifier = Modifier.rotate(if (expanded) 180f else 0f),
                )
            }
            if (expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 13.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) { content() }
            }
        }
    }
}

@Composable
private fun GuiTextField(
    label: String,
    value: String,
    enabled: Boolean,
    helper: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        label = { Text(label) },
        supportingText = helper?.takeIf { it.isNotBlank() }?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth(),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = PanelColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 13.sp),
        shape = RoundedCornerShape(11.dp),
        colors = guiFieldColors(),
    )
}

@Composable
private fun GuiNumberField(
    label: String,
    value: String,
    enabled: Boolean,
    helper: String? = null,
    onValueChange: (String) -> Unit,
) {
    GuiTextField(label, value, enabled, helper, KeyboardType.Number) { input ->
        onValueChange(input.filter(Char::isDigit).take(7))
    }
}

@Composable
private fun GuiSecretField(
    label: String,
    value: String,
    enabled: Boolean,
    placeholder: String? = null,
    onValueChange: (String) -> Unit,
) {
    var reveal by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = PanelColors.TextMuted, fontFamily = FontFamily.Monospace, fontSize = 12.sp) } },
        visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            TextButton(onClick = { reveal = !reveal }, enabled = enabled) {
                Text(if (reveal) "隐藏" else "显示", color = PanelColors.Accent, style = MaterialTheme.typography.labelMedium)
            }
        },
        modifier = Modifier.fillMaxWidth(),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = PanelColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 13.sp),
        shape = RoundedCornerShape(11.dp),
        colors = guiFieldColors(),
    )
}

@Composable
private fun guiFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = PanelColors.TextPrimary,
    unfocusedTextColor = PanelColors.TextPrimary,
    disabledTextColor = PanelColors.TextSecondary,
    focusedBorderColor = PanelColors.Accent,
    unfocusedBorderColor = PanelColors.BorderStrong,
    disabledBorderColor = PanelColors.Border,
    focusedLabelColor = PanelColors.Accent,
    unfocusedLabelColor = PanelColors.TextSecondary,
    cursorColor = PanelColors.Accent,
    focusedContainerColor = PanelColors.Background,
    unfocusedContainerColor = PanelColors.Background,
    disabledContainerColor = PanelColors.Background,
)

@Composable
private fun GuiSwitch(title: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp).clickable(enabled = enabled) { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = PanelColors.TextPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF042F2E),
                checkedTrackColor = PanelColors.Accent,
                uncheckedThumbColor = PanelColors.TextSecondary,
                uncheckedTrackColor = PanelColors.CardElevated,
                uncheckedBorderColor = PanelColors.BorderStrong,
            ),
        )
    }
}

@Composable
private fun GuiStringListEditor(
    title: String,
    items: List<String>,
    enabled: Boolean,
    placeholder: String,
    onChange: (List<String>) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = PanelColors.TextSecondary)
        items.forEachIndexed { index, item ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = item,
                    onValueChange = { next -> onChange(items.toMutableList().also { it[index] = next }) },
                    enabled = enabled,
                    singleLine = true,
                    placeholder = { Text(placeholder, color = PanelColors.TextMuted, fontSize = 12.sp) },
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = PanelColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                    shape = RoundedCornerShape(10.dp),
                    colors = guiFieldColors(),
                )
                Surface(
                    onClick = { onChange(items.toMutableList().also { it.removeAt(index) }) },
                    enabled = enabled,
                    shape = RoundedCornerShape(9.dp),
                    color = PanelColors.CardElevated,
                    border = BorderStroke(1.dp, PanelColors.Error.copy(alpha = 0.35f)),
                ) {
                    Text("删除", color = PanelColors.Error, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 9.dp, vertical = 10.dp))
                }
            }
        }
        Surface(
            onClick = { onChange(items + "") },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 38.dp),
            shape = RoundedCornerShape(10.dp),
            color = PanelColors.Background.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, PanelColors.Border),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("＋ 添加", color = PanelColors.Accent, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(vertical = 9.dp))
            }
        }
    }
}

@Composable
private fun GuiNotice(text: String) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = PanelColors.Accent.copy(alpha = 0.07f),
        border = BorderStroke(1.dp, PanelColors.Accent.copy(alpha = 0.2f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp), color = PanelColors.TextSecondary, modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp))
    }
}
