# 无线音频编码方案评估

本文记录 Nexus 在拆分“扬声器模式 / 麦克风模式”时对编码方案的比较与取舍。
结论先行：**继续使用 Opus**，并针对两个方向分别优化编码参数和音频链路；
没有找到在音质、延迟、CPU 和局域网带宽四项上同时优于 Opus 的替代方案。

## 评估前提

- 传输介质：同一局域网（Wi-Fi 5/6 或千兆有线），UDP 单播。
- 采样率：48 kHz。
- 扬声器模式：立体声，10/20 ms 帧，64–192 kbps。
- 麦克风模式：单声道，20 ms 帧，48 kbps。
- 目标：端到端额外延迟尽量低于 150 ms，弱 Wi-Fi 下可降码率但不中断。
- 两端：Android（Kotlin + NDK libopus）与 Windows（Rust + vendored libopus）。

## 候选方案对比

| 方案 | 音质（目标码率） | 算法/打包延迟 | CPU | 带宽 | 丢包恢复 | 结论 |
| --- | --- | --- | --- | --- | --- | --- |
| **Opus** | 48 kbps 单声道语音优秀；128–192 kbps 立体声音乐接近透明 | 2.5–26.5 ms（10/20 ms 帧） | 低，桌面/手机都有成熟实现 | 48 kbps–192 kbps | 内置 in-band FEC、PLC、DTX | **保留** |
| LC3 / LC3plus | 语音好，音乐在高码率下不如 Opus | 约 7.5–10 ms（10 ms 帧） | 中 | 16–320 kbps | 无内置 FEC，需要额外冗余 | 不采用：Android 无系统编码 API，两端都要新增库；音乐音质不占优 |
| AAC-LC / HE-AAC | 128 kbps 以上好；48 kbps 语音不如 Opus | 编码器/解码器前后延迟通常 20–40 ms | 中 | 48–256 kbps | 无内置 FEC | 不采用：专利/许可复杂、延迟高、低码率差 |
| Lyra / SoundStream 等神经编码 | 3–9 kbps 可懂，但 48 kbps 下细节不如 Opus | 20–100 ms（模型帧） | 高（手机 NPU/CPU 占用明显） | 3–9 kbps | 依赖模型与丢包策略 | 不采用：本场景不缺带宽，CPU 与延迟换来的收益很小 |
| 原始 PCM（16-bit） | 无损 | ≈0（仅打包） | 极低 | 768 kbps 单声道 / 1536 kbps 立体声 | 无，需要应用层冗余 | 仅作为可选实验：好 LAN 上音质最好，但弱 Wi-Fi 下拥塞和抖动风险高 |

### 为什么不是 LC3

LC3 的优势是蓝牙 LE Audio 的低码率语音和较低帧延迟，但 Nexus 是局域网
UDP，不是蓝牙链路；在 48 kbps 单声道语音上 Opus 的 VOIP 模式已经非常成熟，
而在 128 kbps 以上的音乐上 LC3 不占优。引入 LC3 还需要 Android 端新增
编码库、桌面端新增解码库和协议分支，收益不足以抵消复杂度。

### 为什么不是原始 PCM

48 kHz 立体声 16-bit 原始 PCM 约 1.5 Mbps，单声道约 768 kbps。家庭 Wi-Fi
在 2.4 GHz 拥塞、隔墙或多人同时使用时很难稳定保证这个速率；一旦拥塞，
没有 FEC/PLC 的 PCM 会出现明显爆音。Opus 在 128 kbps 下已经接近透明，
因此 PCM 只适合作为未来可选的“有线/理想 LAN 无损模式”，不作为默认路径。

## Opus 优化（已实施）

### 麦克风方向（手机 → 电脑）

`android/app/src/main/cpp/opus_jni.c` 与 `AudioMicUplink.kt`：

- `OPUS_APPLICATION_VOIP`：启用语音高通与语音调优。
- `OPUS_SIGNAL_VOICE`、`OPUS_SET_COMPLEXITY(10)`、VBR。
- 48 kbps 单声道、20 ms 帧、in-band FEC、DTX、10% 期望丢包。
- 非阻塞 `AudioRecord` 读取 + 5 秒无数据判定，避免停止时被原生阻塞拖住。
- 保留 AEC/NS，并新增 best-effort AGC；失败不影响采集。
- 上行目标地址从电脑心跳/时间同步报文获取，麦克风模式没有下行音频也能
  在 1 秒内建立上行链路。

### 扬声器方向（电脑 → 手机）

`desktop/src-tauri/src/opus.rs`：

- `OPUS_APPLICATION_AUDIO` + `OPUS_SIGNAL_MUSIC`。
- 复杂度 10、VBR、LSB depth 16、in-band FEC、DTX、10% 期望丢包。
- 保留 10/20 ms 帧与按接收端反馈的码率自适应。

### 音频链路

- `capture.rs`：把 WASAPI 混音格式转换到 48 kHz 的线性插值替换为
  4 点 Catmull-Rom 插值。常见的 44.1 kHz 端点不再把高频折叠成可闻失真。
- `mic.rs`：解码后的抖动缓冲上限从 2 秒收紧到目标 40 ms + 100 ms，
  避免手机采集时钟与电脑渲染时钟长期漂移造成延迟累积；同时输出平滑的
  输入电平供桌面端电平表显示。
- 手机端 `PacketJitterBuffer` 仍保持 2 个包的目标深度，配合
  `SynchronizedPlayer` 的 ±0.2% 播放速率微调吸收声卡漂移；不引入更大的
  固定缓冲，以保持低延迟。

### 关于“借鉴 MicYou 的 XOR FEC”

MicYou 在 Opus in-band FEC 之外，每 12 个包生成一个 XOR 冗余包。该方案对
突发丢包有效，但冗余包要等一组 12 个包（20 ms 帧约 240 ms）发完才有意义，
对 Nexus 这种以低延迟为先的扬声器同步播放并不合适：真正需要恢复的包通常
已经错过播放时刻。因此 Nexus 保留 Opus 自带的 in-band FEC（利用下一包的
冗余信息恢复上一包）与 PLC，不增加组级 XOR 冗余。

## 后续可选实验

1. 增加“有线/理想 LAN 无损 PCM”开关，仅在用户明确选择时启用，默认关闭。
2. 为麦克风上行增加基于电脑反馈的自适应码率（当前固定 48 kbps 已足够
   抵御常见 Wi-Fi 抖动）。
3. 在桌面端加入更完整的 AEC/降噪链（MicYou 使用 PureVox6/AEC7 模型），
   但这会显著增加依赖与 CPU，暂不纳入本次改动。
