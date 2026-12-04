import {
  createContext,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import type { LanguagePref, Locale } from '../types';

type Param = string | number;
type Values = Record<string, Param>;

const storageKey = 'nexus.desktop.language.v1';
const MSG_PREFIX = 'nxmsg:';

const zh = {
  'app.name': 'Nexus',
  'app.tagline': '桌面发送端',

  'nav.label': '主导航',
  'nav.devices': '接收端',
  'nav.settings': '设置',
  'nav.about': '关于',

  'titlebar.minimize': '最小化',
  'titlebar.maximize': '最大化',
  'titlebar.restore': '还原',
  'titlebar.close': '关闭',
  'titlebar.connected': '{n} 台已连接',
  'titlebar.idle': '未连接',

  'devices.title': '接收端',
  'devices.subtitle': '将这台电脑正在播放的声音，送往同一局域网内的 Nexus 设备。',
  'devices.nearby': '附近的接收端',
  'devices.count': '{n} 台在附近',
  'devices.rescan': '重新寻访',
  'devices.scanning': '正在寻访',
  'devices.empty.title': '还没有发现接收端',
  'devices.empty.hint':
    '请确认手机端 Nexus 已打开「无线音频」，并与这台电脑连着同一个 Wi-Fi。',
  'devices.empty.scanning': '正在寻找同一网络内的接收端…',
  'devices.inboundOnly': '通过连接请求接入',
  'devices.unsupported': '{frame} ms 音频帧不受支持',
  'devices.session.title': '{n} 台接收端同步播放',
  'devices.session.one': '正在向 1 台接收端发送电脑音频',
  'devices.session.many': '正在向 {n} 台接收端同步发送',
  'devices.session.meta': '48 kHz · {bitrate} kbps · {frame} ms · Opus',
  'devices.session.synced': '已合拍',
  'devices.session.syncing': '校准中',
  'devices.status.online': '在线，待连接',
  'devices.status.connecting': '正在连接…',
  'devices.status.awaiting': '等待接收端确认…',
  'devices.status.connected': '正在发送',
  'devices.status.failed': '连接失败',
  'devices.status.reconnecting': '正在重连…',
  'devices.channel': '声道',
  'devices.mode.speaker': '扬声器模式',
  'devices.mode.microphone': '麦克风模式',
  'devices.mic': '手机麦克风',
  'devices.micOff': '未开启',
  'devices.micMute': '静音',
  'devices.micUnmute': '取消静音',
  'devices.micVolume': '麦克风输出音量',
  'devices.micLevel': '输入电平',
  'devices.micHint': '电脑端已在“设置 → 手机麦克风”中选择虚拟麦克风输出',
  'devices.micPhysicalHint': '当前输出不是虚拟声卡，请在设置中改选“虚拟麦克风”',
  'device.connect': '连接',
  'device.disconnect': '断开',
  'device.remove': '移除',
  'device.waiting': '等待确认…',
  'device.supports': '支持 {frames} ms',
  'device.unknown': '未知设备',
  'common.close': '关闭',

  'channel.stereo': '立体声',
  'channel.left': '左声道',
  'channel.right': '右声道',

  'phase.calibrate': '校准',
  'phase.align': '对齐',
  'phase.play': '合拍',
  'sync.title': '正在校准多台设备',
  'sync.hint': '对齐各接收端的播放时钟，校准过程不会产生跳音。',
  'sync.doneTitle': '各设备已合拍',
  'sync.doneHint': '各接收端已按统一时间基准同步发声。',
  'sync.offset': '{name} 偏差 {offset} ms',
  'sync.rtt': '往返 {rtt} ms',

  'status.idle': '未连接接收端',
  'status.discoverFailed': '无法寻访接收端',
  'status.connectFailed': '连接失败：{detail}',
  'status.disconnectFailed': '断开连接失败',
  'status.getStatusFailed': '无法获取连接状态',
  'status.removeFailed': '移除授权失败',
  'status.frameUnsupported': '该接收端不支持 {frame} ms 音频帧',
  'status.waitingConfirm': '正在等待 {name} 确认…',
  'status.allowed': '已允许 {name} 连接',
  'status.micFailed': '调整麦克风监听失败',

  'modal.request.title': '连接请求',
  'modal.request.desc': '这台设备想接收此电脑的声音。',
  'modal.request.more': '还有 {n} 个请求在等待',
  'modal.request.remember': '以后直接允许这台设备',
  'modal.request.deny': '拒绝',
  'modal.request.allow': '允许',
  'modal.request.unknown': '未知设备',

  'settings.title': '设置',
  'settings.subtitle': '偏好保存在这台电脑，连接时生效。',
  'settings.audio.title': '音质',
  'settings.audio.hint': '初始参数，在下一次连接时生效。',
  'settings.bitrate.title': '初始 Opus 码率',
  'settings.bitrate.desc': '连接时按此码率开始传输，接收端会按网络情况自适应。',
  'settings.bitrate.recommended': '推荐',
  'settings.frame.title': '音频帧时长',
  'settings.frame.desc': '更短的帧降低延迟，更长的帧更耐抖动。',
  'settings.frame.10': '10 ms · 低延迟',
  'settings.frame.20': '20 ms · 更稳',
  'settings.frame.disabled': '已连接设备不支持',

  'settings.mic.title': '手机麦克风',
  'settings.mic.hint': '麦克风模式下，手机采集的音频写入所选虚拟设备。',
  'settings.mic.output': '麦克风输出设备',
  'settings.mic.outputDesc': '选择带录音端的虚拟声卡，会议/游戏软件才能把它当作麦克风。',
  'settings.mic.default': '系统默认输出',
  'settings.mic.auto': '自动选择虚拟麦克风（推荐）',
  'settings.mic.systemDefault': '系统默认',
  'settings.mic.virtual': '虚拟麦克风',
  'settings.mic.virtualReady': '已检测到：{name}',
  'settings.mic.driverPending': 'Steam Streaming 驱动已安装，但端点尚未就绪；请重启电脑或重新运行 Nexus 安装程序。',
  'settings.mic.noVirtual': '未检测到虚拟声卡。重新运行 Nexus 安装程序可安装 Steam Streaming Microphone；也可以手动安装 VB-Cable。',
  'settings.mic.physicalTitle': '当前输出不是虚拟声卡',
  'settings.mic.physicalDesc': '物理扬声器只能监听，其他软件无法把手机当作麦克风。请改选带“虚拟麦克风”标记的设备。',
  'settings.mic.useHint': '在会议/游戏软件的麦克风设置中选择“{name}”对应的录音端。',
  'settings.mic.installTitle': '安装虚拟麦克风',
  'settings.mic.installDesc': '将安装并配置 Valve Steam Streaming Microphone。点击后请在系统弹窗中允许管理员权限；也可以手动安装 VB-Cable。',
  'settings.mic.installAction': '安装',
  'settings.mic.installing': '正在安装并配置虚拟麦克风，请在系统弹窗中允许管理员权限…',
  'settings.mic.installingShort': '安装中…',
  'settings.mic.installReboot': '驱动已安装，但端点尚未就绪；请重启电脑，再回到这里点击一次“安装”。',
  'settings.mic.installFailed': '安装失败或被取消。请确认允许了管理员权限后重试；详情见 %APPDATA%\\Nexus\\steam-audio-install.log。',
  'settings.mic.echoHint': '建议使用耳机。若虚拟麦克风的录音端又被系统外放采集，可能产生自激。',
  'settings.mic.unavailable': '无法读取音频输出设备',

  'settings.time.title': '时间校准',
  'settings.time.hint': '多台接收端共用一条时间基准。',
  'settings.ntp.title': 'NTP 服务器',
  'settings.ntp.desc': '默认 ntp.aliyun.com；不可用时不影响局域网内同步。',
  'settings.ntp.placeholder': 'ntp.aliyun.com',
  'settings.ntp.test': '测试',
  'settings.ntp.testing': '测试中…',
  'settings.ntp.reset': '恢复默认',
  'settings.ntp.saved': '服务器已保存',
  'settings.ntp.invalid': '服务器地址无效',
  'settings.ntp.unavailable': '无法连接 NTP 服务器',
  'settings.ntp.offset': '本机时间偏移 {offset} ms',

  'settings.trusted.title': '已授权设备',
  'settings.trusted.hint': '这些设备连接这台电脑时无需再次确认。',
  'settings.trusted.empty': '暂无已授权设备。收到连接请求时可以选择记住它。',

  'settings.appearance.title': '外观',
  'settings.appearance.hint': '主题与主题色保存在本机。',
  'settings.theme.title': '明暗模式',
  'settings.theme.desc': '跟随系统时，窗口会随 Windows 设置切换。',
  'theme.light': '浅色',
  'theme.dark': '深色',
  'theme.system': '跟随系统',
  'settings.seed.title': '主题色',
  'settings.seed.desc': '与安卓端使用同一组种子色，实时生成完整色板。',
  'theme.seed.indigo': '经典靛蓝',
  'theme.seed.blue': '睡莲蓝',
  'theme.seed.cyan': '池水青',
  'theme.seed.green': '柳叶绿',
  'theme.seed.amber': '琥珀金',
  'theme.seed.orange': '落日橙',
  'theme.seed.pink': '暮霞粉',
  'theme.seed.purple': '鸢尾紫',
  'theme.seed.slate': '云石灰',

  'settings.language.title': '语言',
  'settings.language.desc': '跟随系统时使用 Windows 的区域设置。',
  'language.system': '跟随系统',
  'language.zh': '简体中文',
  'language.en': 'English',

  'settings.local.title': '本机',
  'settings.local.hint': '桌面端会以此身份广播到局域网。',
  'settings.local.name': '设备名称',
  'settings.local.id': '设备标识',
  'settings.local.codec': '编码',
  'settings.local.transport': '传输',
  'settings.local.transportValue': '48 kHz 立体声 Opus · UDP',
  'settings.local.unknown': '未命名',

  'about.title': '关于',
  'about.subtitle': '桌面发送端与 Android 接收端共享一套设计语言。',
  'about.version': '版本 {version}',
  'about.desc':
    '将 Windows 正在播放的声音，以低延迟 Opus 流送往同一局域网内的 Nexus 设备。',
  'about.design.title': '设计',
  'about.design.body':
    '沿用 Nexus Android 端的 Material 3 Expressive 体系：动态取色、分段卡片、悬浮导航与统一动效。',
  'about.credits.title': '开源致谢',
  'about.credit.bakasu': 'BakaSU · 界面结构与分段卡片',
  'about.credit.miuix': 'miuix · 界面结构与视觉参考',
  'about.credit.material': 'Material Color Utilities · 动态取色算法',
  'about.credit.opus': 'Opus · 低延迟音频编码',
  'about.credit.micyou': 'MicYou · 手机麦克风、虚拟声卡与音频处理参考 · GPL-3.0',
  'about.credit.lanaudio': 'lan-audio · WASAPI 环回与 mDNS 参考',
  'about.credit.tauri': 'Tauri / Rust / React · 应用运行时',
  'about.privacy.title': '隐私',
  'about.privacy.body': '音频只在局域网内传输，应用不上传任何内容，也不收集使用数据。',
  'about.footer': '© 2026 Nexus。音频编码与网络协议与 Android 端保持一致。',

  'footer.local': '本机',
  'footer.connected': '{n} 台已连接',
  'footer.tail': '局域网传输 · 48 kHz 立体声 Opus',

  'backend.streaming': '正在传输系统音频',
  'backend.disconnected': '已断开连接',
  'backend.idle': '未连接接收端',
  'backend.connected': '已连接 {p} 台接收端，正在发送电脑音频',
  'backend.receiver_unresponsive': '接收端无响应',
  'backend.receiver_dropped': '接收端长时间无响应，已断开',
  'backend.err_bitrate': '不支持的码率：{p} kbps',
  'backend.err_frame': '不支持的音频帧时长：{p} ms',
  'backend.err_frame_receiver': '接收端不支持 {p} ms 音频帧',
  'backend.err_codec': '接收端不支持 Opus（codec={p}）',
  'backend.err_frame_in_use': '已连接的接收端正在使用 {p} ms 音频帧，请先断开全部设备再更改',
  'backend.err_denied': '接收端未同意连接（对方拒绝了请求、长时间未确认或版本过旧）',
  'backend.err_opus_init': '初始化 Opus 编码器失败（{p}）',
  'backend.err_capture': '启动系统音频采集失败（{p}）',
  'backend.err_request_expired': '连接请求已过期或已处理',
  'backend.err_control': '控制通道不可用',
  'backend.err_respond': '发送授权结果失败（{p}）',
  'backend.err_connect': '连接失败：{p}',
  'backend.err_channel_route': '无效的声道路由：{p}',
  'backend.err_not_connected': '设备未连接',
  'backend.err_connecting': '正在连接该设备中，请稍候',
  'backend.err_ntp_server': 'NTP 服务器地址无效',
};

type MessageKey = keyof typeof zh;
type Dictionary = Record<MessageKey, string>;

const en: Dictionary = {
  'app.name': 'Nexus',
  'app.tagline': 'Desktop sender',

  'nav.label': 'Main navigation',
  'nav.devices': 'Receivers',
  'nav.settings': 'Settings',
  'nav.about': 'About',

  'titlebar.minimize': 'Minimize',
  'titlebar.maximize': 'Maximize',
  'titlebar.restore': 'Restore',
  'titlebar.close': 'Close',
  'titlebar.connected': '{n} connected',
  'titlebar.idle': 'Not connected',

  'devices.title': 'Receivers',
  'devices.subtitle': 'Send what this PC is playing to Nexus devices on the same network.',
  'devices.nearby': 'Nearby receivers',
  'devices.count': '{n} nearby',
  'devices.rescan': 'Search again',
  'devices.scanning': 'Searching',
  'devices.empty.title': 'No receivers yet',
  'devices.empty.hint':
    'Make sure Nexus is open on the phone with Wireless audio enabled, and both are on the same Wi-Fi.',
  'devices.empty.scanning': 'Looking for receivers on this network…',
  'devices.inboundOnly': 'Joined by connection request',
  'devices.unsupported': '{frame} ms frames unsupported',
  'devices.session.title': '{n} receivers playing in sync',
  'devices.session.one': 'Sending PC audio to 1 receiver',
  'devices.session.many': 'Sending PC audio to {n} receivers',
  'devices.session.meta': '48 kHz · {bitrate} kbps · {frame} ms · Opus',
  'devices.session.synced': 'In sync',
  'devices.session.syncing': 'Calibrating',
  'devices.status.online': 'Online, ready',
  'devices.status.connecting': 'Connecting…',
  'devices.status.awaiting': 'Waiting for the receiver…',
  'devices.status.connected': 'Streaming',
  'devices.status.failed': 'Connection failed',
  'devices.status.reconnecting': 'Reconnecting…',
  'devices.channel': 'Channel',
  'devices.mode.speaker': 'Speaker mode',
  'devices.mode.microphone': 'Microphone mode',
  'devices.mic': 'Phone mic',
  'devices.micOff': 'Off',
  'devices.micMute': 'Mute',
  'devices.micUnmute': 'Unmute',
  'devices.micVolume': 'Microphone output volume',
  'devices.micLevel': 'Input level',
  'devices.micHint': 'A virtual microphone output is selected in Settings → Phone microphone',
  'devices.micPhysicalHint': 'The selected output is not a virtual cable; choose a Virtual microphone in Settings',
  'device.connect': 'Connect',
  'device.disconnect': 'Disconnect',
  'device.remove': 'Remove',
  'device.waiting': 'Waiting…',
  'device.supports': 'Supports {frames} ms',
  'device.unknown': 'Unknown device',
  'common.close': 'Close',

  'channel.stereo': 'Stereo',
  'channel.left': 'Left',
  'channel.right': 'Right',

  'phase.calibrate': 'Measure',
  'phase.align': 'Align',
  'phase.play': 'Together',
  'sync.title': 'Calibrating receivers',
  'sync.hint': 'Aligning playback clocks; calibration never causes skips.',
  'sync.doneTitle': 'In step',
  'sync.doneHint': 'Every receiver is playing on one shared timebase.',
  'sync.offset': '{name} offset {offset} ms',
  'sync.rtt': 'RTT {rtt} ms',

  'status.idle': 'No receiver connected',
  'status.discoverFailed': 'Could not search for receivers',
  'status.connectFailed': 'Connection failed: {detail}',
  'status.disconnectFailed': 'Could not disconnect',
  'status.getStatusFailed': 'Could not read the connection status',
  'status.removeFailed': 'Could not remove the authorization',
  'status.frameUnsupported': 'This receiver does not support {frame} ms frames',
  'status.waitingConfirm': 'Waiting for {name} to confirm…',
  'status.allowed': 'Allowed {name} to connect',
  'status.micFailed': 'Could not adjust microphone monitoring',

  'modal.request.title': 'Connection request',
  'modal.request.desc': 'This device wants to receive audio from this PC.',
  'modal.request.more': '{n} more requests waiting',
  'modal.request.remember': 'Always allow this device',
  'modal.request.deny': 'Deny',
  'modal.request.allow': 'Allow',
  'modal.request.unknown': 'Unknown device',

  'settings.title': 'Settings',
  'settings.subtitle': 'Preferences stay on this PC and apply on the next connection.',
  'settings.audio.title': 'Sound',
  'settings.audio.hint': 'Starting values, used the next time you connect.',
  'settings.bitrate.title': 'Initial Opus bitrate',
  'settings.bitrate.desc': 'Streams start here; each receiver adapts to its network.',
  'settings.bitrate.recommended': 'Recommended',
  'settings.frame.title': 'Audio frame length',
  'settings.frame.desc': 'Shorter frames cut latency; longer frames ride out jitter.',
  'settings.frame.10': '10 ms · Low latency',
  'settings.frame.20': '20 ms · Steadier',
  'settings.frame.disabled': 'Unsupported while connected',

  'settings.mic.title': 'Phone microphone',
  'settings.mic.hint': 'In microphone mode, phone audio is written to the selected virtual device.',
  'settings.mic.output': 'Microphone output',
  'settings.mic.outputDesc': 'Pick a virtual cable with a recording endpoint so calls and games can use the phone as a microphone.',
  'settings.mic.default': 'System default output',
  'settings.mic.auto': 'Auto-select virtual microphone (recommended)',
  'settings.mic.systemDefault': 'System default',
  'settings.mic.virtual': 'Virtual microphone',
  'settings.mic.virtualReady': 'Detected: {name}',
  'settings.mic.driverPending': 'The Steam Streaming driver is installed but its endpoint is not ready. Restart the PC or run the Nexus installer again.',
  'settings.mic.noVirtual': 'No virtual audio device found. Run the Nexus installer again to install Steam Streaming Microphone, or install VB-Cable manually.',
  'settings.mic.physicalTitle': 'This output is not a virtual cable',
  'settings.mic.physicalDesc': 'A physical speaker can only monitor; other apps cannot use the phone as a microphone. Choose a device marked “Virtual microphone”.',
  'settings.mic.useHint': 'In your call or game app, select the recording endpoint that belongs to “{name}”.',
  'settings.mic.installTitle': 'Install a virtual microphone',
  'settings.mic.installDesc': 'Installs and configures Valve Steam Streaming Microphone. Approve the administrator prompt when it appears; VB-Cable also works if installed manually.',
  'settings.mic.installAction': 'Install',
  'settings.mic.installing': 'Installing and configuring the virtual microphone. Approve the administrator prompt…',
  'settings.mic.installingShort': 'Installing…',
  'settings.mic.installReboot': 'The driver is installed but its endpoint is not ready. Restart the PC, then click “Install” here once more.',
  'settings.mic.installFailed': 'Installation failed or was cancelled. Approve the administrator prompt and try again; see %APPDATA%\\Nexus\\steam-audio-install.log for details.',
  'settings.mic.echoHint': 'Headphones are recommended. If the recording endpoint is captured by the speakers again, feedback can occur.',
  'settings.mic.unavailable': 'Could not read audio output devices',

  'settings.time.title': 'Time',
  'settings.time.hint': 'One timebase shared by every receiver.',
  'settings.ntp.title': 'NTP server',
  'settings.ntp.desc': 'Defaults to ntp.aliyun.com; LAN sync works without it.',
  'settings.ntp.placeholder': 'ntp.aliyun.com',
  'settings.ntp.test': 'Test',
  'settings.ntp.testing': 'Testing…',
  'settings.ntp.reset': 'Restore default',
  'settings.ntp.saved': 'Server saved',
  'settings.ntp.invalid': 'Invalid server address',
  'settings.ntp.unavailable': 'Could not reach the NTP server',
  'settings.ntp.offset': 'Local clock offset {offset} ms',

  'settings.trusted.title': 'Authorized devices',
  'settings.trusted.hint': 'These devices connect without asking again.',
  'settings.trusted.empty': 'No authorized devices yet. You can remember a device when it asks.',

  'settings.appearance.title': 'Appearance',
  'settings.appearance.hint': 'Theme and accent are kept on this PC.',
  'settings.theme.title': 'Light or dark',
  'settings.theme.desc': 'Follow system keeps the window in step with Windows.',
  'theme.light': 'Light',
  'theme.dark': 'Dark',
  'theme.system': 'Follow system',
  'settings.seed.title': 'Accent color',
  'settings.seed.desc': 'The same seed colors as Android, expanded into a full palette.',
  'theme.seed.indigo': 'Indigo',
  'theme.seed.blue': 'Water lily',
  'theme.seed.cyan': 'Pool water',
  'theme.seed.green': 'Willow',
  'theme.seed.amber': 'Amber',
  'theme.seed.orange': 'Sunset',
  'theme.seed.pink': 'Dusk pink',
  'theme.seed.purple': 'Iris',
  'theme.seed.slate': 'Cloud slate',

  'settings.language.title': 'Language',
  'settings.language.desc': 'Follow system uses the Windows region setting.',
  'language.system': 'Follow system',
  'language.zh': '简体中文',
  'language.en': 'English',

  'settings.local.title': 'This PC',
  'settings.local.hint': 'This is how the desktop announces itself on the LAN.',
  'settings.local.name': 'Device name',
  'settings.local.id': 'Device ID',
  'settings.local.codec': 'Codec',
  'settings.local.transport': 'Transport',
  'settings.local.transportValue': '48 kHz stereo Opus · UDP',
  'settings.local.unknown': 'Unnamed',

  'about.title': 'About',
  'about.subtitle': 'The desktop sender shares one design language with the Android receiver.',
  'about.version': 'Version {version}',
  'about.desc':
    'Sends what Windows is playing to Nexus devices on the same network as a low-latency Opus stream.',
  'about.design.title': 'Design',
  'about.design.body':
    'Built on the same Material 3 Expressive system as Nexus for Android: dynamic color, segmented cards, floating navigation and shared motion.',
  'about.credits.title': 'Open source',
  'about.credit.bakasu': 'BakaSU · Layout structure and segmented cards',
  'about.credit.miuix': 'miuix · UI structure and visual reference',
  'about.credit.material': 'Material Color Utilities · Dynamic color',
  'about.credit.opus': 'Opus · Low-latency audio codec',
  'about.credit.micyou': 'MicYou · Phone microphone, virtual audio and DSP reference · GPL-3.0',
  'about.credit.lanaudio': 'lan-audio · WASAPI loopback and mDNS reference',
  'about.credit.tauri': 'Tauri / Rust / React · Application runtime',
  'about.privacy.title': 'Privacy',
  'about.privacy.body':
    'Audio stays on your local network. Nothing is uploaded and no usage data is collected.',
  'about.footer': '© 2026 Nexus. Codec and wire protocol match the Android app.',

  'footer.local': 'This PC',
  'footer.connected': '{n} connected',
  'footer.tail': 'LAN · 48 kHz stereo Opus',

  'backend.streaming': 'Streaming system audio',
  'backend.disconnected': 'Disconnected',
  'backend.idle': 'No receiver connected',
  'backend.connected': '{p} receivers connected, sending PC audio',
  'backend.receiver_unresponsive': 'Receiver not responding',
  'backend.receiver_dropped': 'Receiver stopped responding and was disconnected',
  'backend.err_bitrate': 'Unsupported bitrate: {p} kbps',
  'backend.err_frame': 'Unsupported frame length: {p} ms',
  'backend.err_frame_receiver': 'Receiver does not support {p} ms frames',
  'backend.err_codec': 'Receiver does not support Opus (codec={p})',
  'backend.err_frame_in_use':
    'A connected receiver is using {p} ms frames; disconnect all devices before changing it',
  'backend.err_denied': 'The receiver declined (denied, timed out, or too old)',
  'backend.err_opus_init': 'Could not initialize the Opus encoder ({p})',
  'backend.err_capture': 'Could not start system audio capture ({p})',
  'backend.err_request_expired': 'The request expired or was already handled',
  'backend.err_control': 'Control channel unavailable',
  'backend.err_respond': 'Could not send the authorization result ({p})',
  'backend.err_connect': 'Connection failed: {p}',
  'backend.err_channel_route': 'Invalid channel route: {p}',
  'backend.err_not_connected': 'Device is not connected',
  'backend.err_connecting': 'This device is already connecting',
  'backend.err_ntp_server': 'Invalid NTP server address',
};

const dictionaries: Record<Locale, Dictionary> = { zh, en };

interface I18nValue {
  locale: Locale;
  pref: LanguagePref;
  setPref: (pref: LanguagePref) => void;
  t: (key: string, params?: Values) => string;
  tb: (raw: string) => string;
}

const I18nContext = createContext<I18nValue | null>(null);

function detectLocale(): Locale {
  return navigator.language.toLowerCase().startsWith('zh') ? 'zh' : 'en';
}

function format(template: string, params?: Values): string {
  if (!params) return template;
  return template.replace(/\{(\w+)\}/g, (match, name: string) =>
    name in params ? String(params[name]) : match
  );
}

function loadPref(): LanguagePref {
  const raw = localStorage.getItem(storageKey);
  return raw === 'zh' || raw === 'en' ? raw : 'system';
}

export function I18nProvider({ children }: { children: ReactNode }) {
  const [pref, setPref] = useState<LanguagePref>(loadPref);
  const [systemLocale, setSystemLocale] = useState<Locale>(detectLocale);

  useEffect(() => {
    const media = window.matchMedia('(prefers-color-scheme: dark)');
    const onChange = () => setSystemLocale(detectLocale());
    window.addEventListener('languagechange', onChange);
    media.addEventListener('change', onChange);
    return () => {
      window.removeEventListener('languagechange', onChange);
      media.removeEventListener('change', onChange);
    };
  }, []);

  useEffect(() => {
    localStorage.setItem(storageKey, pref);
  }, [pref]);

  const locale = pref === 'system' ? systemLocale : pref;

  useEffect(() => {
    document.documentElement.lang = locale === 'zh' ? 'zh-CN' : 'en';
  }, [locale]);

  const value = useMemo<I18nValue>(() => {
    const dict = dictionaries[locale];
    const t = (key: string, params?: Values) => {
      const template = dict[key as MessageKey] ?? key;
      return format(template, params);
    };
    const tb = (raw: string) => {
      if (!raw) return '';
      if (!raw.startsWith(MSG_PREFIX)) return raw;
      const body = raw.slice(MSG_PREFIX.length);
      const split = body.indexOf(':');
      const code = split < 0 ? body : body.slice(0, split);
      const detail = split < 0 ? '' : body.slice(split + 1);
      const key = `backend.${code}`;
      if (!(key in dict)) return detail || body;
      return format(dict[key as MessageKey], { p: detail });
    };
    return { locale, pref, setPref, t, tb };
  }, [locale, pref]);

  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>;
}

export function useI18n(): I18nValue {
  const value = useContext(I18nContext);
  if (!value) throw new Error('useI18n must be used inside I18nProvider');
  return value;
}
