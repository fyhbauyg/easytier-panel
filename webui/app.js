(function () {
  'use strict';
  const MODULE = '/data/adb/modules/easytier_magisk';
  const CLI = MODULE + '/easytier-cli';
  const $ = id => document.getElementById(id);
  const bridge = typeof ksu !== 'undefined' && typeof ksu.exec === 'function';
  let busy = false;
  let timer = null;
  let latest = { node: null, peers: [], status: {} };

  let callbackSeq = 0;
  function run(cmd) {
    if (!bridge) return Promise.resolve({ errno: -1, stdout: '', stderr: 'no bridge' });
    return new Promise(resolve => {
      const name = '__et_webui_cb_' + (++callbackSeq);
      let settled = false;
      const finish = result => {
        if (settled) return;
        settled = true;
        try { delete window[name]; } catch (e) { window[name] = undefined; }
        resolve(result);
      };
      window[name] = (errno, stdout, stderr) => finish({ errno: Number(errno), stdout: String(stdout == null ? '' : stdout), stderr: String(stderr == null ? '' : stderr) });
      try { ksu.exec(cmd, name); } catch (e) { finish({ errno: -1, stdout: '', stderr: String(e) }); }
    });
  }
  function esc(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  }
  function dash(v) { return v === undefined || v === null || v === '' ? '—' : String(v); }
  function parseJson(text, fallback) {
    if (!text) return fallback;
    try { return JSON.parse(text); } catch (e) { return fallback; }
  }
  function redact(text) {
    return String(text || '')
      .replace(/etk_[A-Za-z0-9_-]+/g, 'etk_••••••••')
      .replace(/(network_secret\s*=\s*)["'][^"']*["']/gi, '$1"••••••••"')
      .replace(/(local_private_key\s*=\s*)["'][^"']*["']/gi, '$1"••••••••"')
      .replace(/((?:password|secret|token)\s*[:=]\s*)[^\s"']+/gi, '$1••••••••');
  }
  async function readStatus() {
    const result = await run(
      "M=" + MODULE + "; " +
      "P=$(/system/bin/pidof easytier-core 2>/dev/null); echo RUN=${P:-0}; " +
      "echo ENABLED=$([ -f $M/disable ] && echo 0 || echo 1); " +
      "echo MODE=$([ -f $M/config/command_args ] && echo command_args || echo config.toml); " +
      "echo HOTSPOT=$([ -f $M/enable_IP_rule ] && echo 1 || echo 0); " +
      "echo DESC=$(grep '^description=' $M/module.prop | cut -d= -f2-); " +
      "echo VERSION=$(grep '^version=' $M/module.prop | cut -d= -f2-)"
    );
    const status = {};
    result.stdout.trim().split('\n').forEach(line => {
      const at = line.indexOf('=');
      if (at > 0) status[line.slice(0, at)] = line.slice(at + 1).trim();
    });
    return status;
  }
  function renderStatus(status, node, peers) {
    const running = status.RUN === '' || Number(status.RUN) > 0;
    const enabled = status.ENABLED !== '0';
    const pill = $('statusPill');
    pill.textContent = running ? '运行中' : enabled ? '正在启动' : '模块已停用';
    pill.className = 'pill ' + (running ? 'ok' : enabled ? 'warn' : 'down');
    $('modeBadge').textContent = status.MODE || '—';
    $('moduleVersion').textContent = dash(status.VERSION);
    $('coreState').textContent = running ? '运行中' : enabled ? '未运行' : '已停用';
    $('coreDetail').textContent = running ? 'PID ' + status.RUN + ' · 模块已启用' : '模块状态 ' + (enabled ? '已启用' : '已停用');
    const host = node && node.hostname ? node.hostname : '等待节点信息…';
    $('hostname').textContent = host;
    const id = node && (node.peer_id || node.peer_id_str);
    const cfgName = networkName(node);
    $('networkName').textContent = dash(cfgName || (id ? 'Peer ' + id : 'EasyTier'));
    $('virtualIp').textContent = node ? dash(node.ipv4_addr || (node.ipv4 ? node.ipv4 : '')) : '—';
    const localPeer = peers.find(p => String(p.cost || '').toLowerCase() === 'local');
    $('natType').textContent = (localPeer && localPeer.nat_type) || (node && node.stun_info ? normalizeNat(node.stun_info.udp_nat_type) : '—');
    const pub = node && node.stun_info && node.stun_info.public_ip;
    $('publicIp').textContent = Array.isArray(pub) ? pub.join(' · ') : dash(pub);
    $('coreVersion').textContent = node && node.version ? 'easytier-core ' + node.version : '—';
    $('peerCount').textContent = peers.length ? String(peers.length) : '0';
    const direct = peers.filter(p => p && p.hostname !== (node && node.hostname) && String(p.cost || '').toLowerCase() !== 'local').length;
    $('directCount').textContent = direct + ' 个远端节点已连接';
  }
  function networkName(node) {
    if (!node || typeof node.config !== 'string') return '';
    const match = node.config.match(/\[network_identity\][\s\S]*?network_name\s*=\s*"([^"]+)"/);
    return match ? match[1] : '';
  }
  function normalizeNat(value) {
    if (value === undefined || value === null) return '—';
    if (typeof value === 'string') {
      if (/^\d+$/.test(value)) return natNames[Number(value)] || value;
      return value.replace(/([a-z])([A-Z])/g, '$1 $2');
    }
    return natNames[Number(value)] || String(value);
  }
  const natNames = { 0:'Unknown', 1:'Open Internet', 2:'No PAT', 3:'Full Cone', 4:'Restricted', 5:'Port Restricted', 6:'Symmetric' };
  function renderPeers(peers, node) {
    const body = $('nodesBody');
    if (!peers.length) {
      body.innerHTML = '<tr><td colspan="8" class="empty">暂无节点数据</td></tr>';
      $('nodesHint').textContent = 'easytier-cli peer 未返回节点';
      return;
    }
    $('nodesHint').textContent = peers.length + ' 条节点记录 · 延迟 / 丢包率 / 路由 / NAT';
    body.innerHTML = peers.map(p => {
      const local = String(p.cost || '').toLowerCase() === 'local';
      const loss = String(p.loss_rate || '—');
      const lossNum = parseFloat(loss);
      const lossCls = loss === '—' || loss === '-' ? '' : lossNum >= 5 ? ' err' : lossNum > 0 ? ' warn' : ' ok';
      const latency = p.lat_ms && p.lat_ms !== '-' ? p.lat_ms + ' ms' : '—';
      const cost = dash(p.cost);
      const costCls = /p2p|direct|relay/i.test(cost) ? ' ok' : '';
      return '<tr>' +
        '<td class="name">' + (local ? '<span style="color:var(--accent)">● </span>' : '') + esc(dash(p.hostname)) + '</td>' +
        '<td class="ip">' + esc(dash(p.ipv4 ? p.ipv4 + (p.cidr && p.cidr.indexOf('/') >= 0 ? p.cidr.slice(p.cidr.indexOf('/')) : '') : p.cidr)) + '</td>' +
        '<td><span class="tag ' + costCls + '">' + esc(cost) + '</span></td>' +
        '<td>' + esc(latency) + '</td>' +
        '<td><span class="tag' + lossCls + '">' + esc(loss === '-' ? '—' : loss) + '</span></td>' +
        '<td class="mono">' + esc(dash(p.tunnel_proto)) + '</td>' +
        '<td>' + esc(dash(p.nat_type)) + '</td>' +
        '<td class="mono" style="color:var(--muted)">' + esc(dash(p.version)) + '</td></tr>';
    }).join('');
  }
  function renderDetails(node, status, peers) {
    const rows = [
      ['主机名', node.hostname], ['Peer ID', node.peer_id], ['实例 ID', node.inst_id],
      ['虚拟 IPv4', node.ipv4_addr], ['核心版本', node.version],
      ['运行模式', status.MODE], ['模块版本', status.VERSION], ['热点转发', status.HOTSPOT === '1' ? '已激活' : '已禁用'],
      ['监听地址', Array.isArray(node.listeners) ? node.listeners.join('\n') : node.listeners],
      ['代理网段', Array.isArray(node.proxy_cidrs) && node.proxy_cidrs.length ? node.proxy_cidrs.join(', ') : '—'],
      ['模块描述', status.DESC], ['节点数', String(peers.length)]
    ];
    $('detailsGrid').innerHTML = rows.map(r => '<div class="detail"><div class="k">' + esc(r[0]) + '</div><div class="v">' + esc(dash(r[1])) + '</div></div>').join('');
  }
  async function refresh() {
    if (busy) return;
    busy = true;
    $('refreshBtn').classList.add('spin');
    try {
      if (!bridge) { $('bridgeError').classList.remove('hidden'); return; }
      const status = await readStatus();
      const [nodeResult, peersResult, logsResult] = await Promise.all([
        run(CLI + ' -o json node 2>/dev/null'),
        run(CLI + ' -o json peer 2>/dev/null'),
        run("tail -n 100 " + MODULE + "/log.log 2>/dev/null")
      ]);
      const node = parseJson(nodeResult.stdout.trim(), {});
      let peers = parseJson(peersResult.stdout.trim(), []);
      if (!Array.isArray(peers)) peers = [];
      latest = { node, peers, status };
      renderStatus(status, node, peers);
      renderPeers(peers, node);
      renderDetails(node || {}, status, peers);
      const modeFile = status.MODE === 'command_args' ? 'command_args' : 'config.toml';
      $('configHint').textContent = '当前生效：' + modeFile + ' · 只读预览 · 敏感字段已遮盖';
      const configResult = await run("cat " + MODULE + "/config/" + modeFile + " 2>/dev/null");
      $('configView').textContent = redact(configResult.stdout.trim()) || '当前生效配置文件为空或不可读';
      const logs = logsResult.stdout.trim();
      $('logsHint').textContent = '末尾 ' + (logs ? logs.split('\n').length : 0) + ' 行 · 令牌与密钥已遮盖';
      $('logsView').textContent = redact(logs) || '暂无日志';
      $('updatedAt').textContent = '更新于 ' + new Date().toLocaleTimeString('zh-CN', { hour12: false });
    } finally {
      busy = false;
      setTimeout(() => $('refreshBtn').classList.remove('spin'), 420);
    }
  }
  document.querySelectorAll('.tab').forEach(btn => btn.addEventListener('click', () => {
    document.querySelectorAll('.tab').forEach(b => b.classList.toggle('active', b === btn));
    document.querySelectorAll('.tab-panel').forEach(p => p.classList.toggle('active', p.id === 'tab-' + btn.dataset.tab));
  }));
  $('refreshBtn').addEventListener('click', refresh);
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) { clearInterval(timer); timer = null; }
    else { refresh(); if (!timer) timer = setInterval(refresh, 3000); }
  });
  if (bridge) {
    try { if (ksu.fullScreen) ksu.fullScreen(true); } catch (e) {}
    refresh();
    timer = setInterval(refresh, 3000);
  } else {
    $('bridgeError').classList.remove('hidden');
    $('statusPill').textContent = '未连接';
  }
})();
