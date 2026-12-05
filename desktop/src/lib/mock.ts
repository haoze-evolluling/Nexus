import type {
  AggregateStatus,
  AuthorizedDevice,
  ChannelRoute,
  ConnRequest,
  Device,
  DeviceStatus,
  Identity,
  MicOutputDevice,
  MicOutputSelection,
  NtpStatus,
} from '../types';
import type { EventMap } from './bridge';

/**
 * 仅用于设计预览：浏览器里带 `?mock=1` 打开时提供一组假数据，
 * 方便截图与交互走查；Tauri 内或生产构建不会启用。
 */
export function createMockBridge() {
  const listeners: Partial<Record<keyof EventMap, Set<(payload: unknown) => void>>> = {};
  let virtualInstalled = true;

  const virtualStatus = () =>
    virtualInstalled
      ? {
          available: true,
          deviceName: 'Steam Streaming Microphone',
          driverPresent: true,
          driverInstalled: true,
          selectedVirtual: true,
        }
      : {
          available: false,
          deviceName: '',
          driverPresent: false,
          driverInstalled: false,
          selectedVirtual: false,
        };

  const connected: Record<string, DeviceStatus> = {
    'phone-living': {
      deviceId: 'phone-living',
      name: 'Pixel 9 · 客厅',
      connected: true,
      message: 'nxmsg:streaming',
      mode: 'speaker',
      bitrate: 128000,
      frameMs: 10,
      phase: 2,
      channelRoute: 'stereo',
      micActive: false,
      micVolume: 800,
      micMuted: false,
      micLevel: 0,
    },
  };

  const devices: Device[] = [
    {
      name: 'Pixel 9 · 客厅',
      host: '192.168.1.23',
      port: 40125,
      id: 'phone-living',
      codec: 'opus',
      sampleRate: 48000,
      channels: 2,
      bitrate: 128000,
      frameMs: 10,
      supportedFrameMs: [10, 20],
      updatedAtMs: Date.now(),
      settingsDeviceId: 'desktop-a1b2c3',
      mode: 'speaker',
    },
    {
      name: 'Xiaomi 15 · 书房',
      host: '192.168.1.42',
      port: 40125,
      id: 'phone-study',
      codec: 'opus',
      sampleRate: 48000,
      channels: 2,
      bitrate: 128000,
      frameMs: 10,
      supportedFrameMs: [10, 20],
      updatedAtMs: Date.now(),
      settingsDeviceId: 'desktop-a1b2c3',
      mode: 'microphone',
    },
    {
      name: 'OnePlus 13 · 卧室',
      host: '192.168.1.57',
      port: 40125,
      id: 'phone-bedroom',
      codec: 'opus',
      sampleRate: 48000,
      channels: 2,
      bitrate: 128000,
      frameMs: 10,
      supportedFrameMs: [10],
      updatedAtMs: Date.now(),
      settingsDeviceId: 'desktop-a1b2c3',
      mode: 'speaker',
    },
  ];

  const authorized: AuthorizedDevice[] = [
    { id: 'phone-living', name: 'Pixel 9 · 客厅', addedAtMs: Date.now() - 86400000 },
    { id: 'tablet-desk', name: 'Tab S10 · 桌面', addedAtMs: Date.now() - 43200000 },
  ];

  function emit<K extends keyof EventMap>(event: K, payload: EventMap[K]) {
    listeners[event]?.forEach((handler) => handler(payload));
  }

  function on<K extends keyof EventMap>(event: K, handler: (payload: EventMap[K]) => void) {
    const key = handler as unknown as (payload: unknown) => void;
    const set = (listeners[event] ??= new Set());
    set.add(key);
    return Promise.resolve(() => set.delete(key));
  }

  const empty = new URLSearchParams(window.location.search).has('mockEmpty');

  function announce() {
    if (empty) return;
    devices.forEach((device, index) => {
      window.setTimeout(() => emit('device:found', device), 120 + index * 90);
    });
    window.setTimeout(() => {
      emit('calibration:progress', {
        deviceId: 'phone-living',
        name: 'Pixel 9 · 客厅',
        phase: 3,
        offsetMs: 2,
        rttMs: 7,
      });
      connected['phone-living'] = { ...connected['phone-living'], phase: 3 };
    }, 2600);
  }

  window.setTimeout(announce, 200);

  if (new URLSearchParams(window.location.search).has('mockRequest')) {
    window.setTimeout(() => {
      emit('conn:request', {
        requestId: 'req-1',
        deviceId: 'phone-new',
        name: 'vivo X200 · 阳台',
        host: '192.168.1.66',
      });
    }, 1400);
  }

  const statusOf = (deviceId: string): DeviceStatus | undefined => connected[deviceId];

  const api = {
    async identity(): Promise<Identity> {
      return { deviceId: 'desktop-a1b2c3', name: 'LEEHA-PC' };
    },
    async discover(): Promise<void> {
      announce();
    },
    async connect(device: Device): Promise<void> {
      connected[device.id] = {
        deviceId: device.id,
        name: device.name,
        connected: true,
        message: 'nxmsg:streaming',
        mode: device.mode,
        bitrate: device.bitrate,
        frameMs: device.frameMs,
        phase: 1,
        channelRoute: 'stereo',
        micActive: device.mode === 'microphone',
        micVolume: 800,
        micMuted: false,
        micLevel: device.mode === 'microphone' ? 420 : 0,
      };
      emit('stream:status', connected[device.id]);
      window.setTimeout(() => {
        const status = connected[device.id];
        if (!status) return;
        connected[device.id] = { ...status, phase: 2 };
        emit('stream:status', connected[device.id]);
      }, 900);
      window.setTimeout(() => {
        const status = connected[device.id];
        if (!status) return;
        connected[device.id] = { ...status, phase: 3 };
        emit('stream:status', connected[device.id]);
      }, 2100);
    },
    async disconnect(deviceId: string): Promise<void> {
      const current = connected[deviceId];
      delete connected[deviceId];
      if (current) {
        emit('stream:status', { ...current, connected: false, message: 'nxmsg:disconnected' });
      }
    },
    async status(): Promise<AggregateStatus> {
      const list = empty ? [] : Object.values(connected);
      return {
        connectedCount: list.length,
        message: list.length ? 'nxmsg:streaming' : 'nxmsg:idle',
        devices: list,
      };
    },
    async setChannelRoute(deviceId: string, route: ChannelRoute): Promise<void> {
      const current = statusOf(deviceId);
      if (current) {
        connected[deviceId] = { ...current, channelRoute: route };
        emit('stream:status', connected[deviceId]);
      }
    },
    async pendingRequests(): Promise<ConnRequest[]> {
      return [];
    },
    async saveLocalSettings(): Promise<void> {},
    async micOutputs(): Promise<MicOutputDevice[]> {
      return [
        { id: 'default', name: '系统默认输出', isDefault: true, isVirtual: false },
        { id: 'headset', name: 'WH-1000XM5', isDefault: false, isVirtual: false },
        ...(virtualInstalled
          ? [
              {
                id: 'cable',
                name: 'Steam Streaming Microphone',
                isDefault: false,
                isVirtual: true,
              },
            ]
          : []),
      ];
    },
    async getMicOutput(): Promise<MicOutputSelection> {
      return virtualInstalled
        ? {
            id: 'cable',
            name: 'Steam Streaming Microphone',
            auto: true,
            virtualMic: true,
          }
        : { id: null, name: '', auto: true, virtualMic: false };
    },
    async setMicOutput(): Promise<void> {},
    async virtualMicStatus() {
      return virtualStatus();
    },
    async installVirtualMic() {
      virtualInstalled = true;
      return virtualStatus();
    },
    async uninstallVirtualMic() {
      virtualInstalled = false;
      return virtualStatus();
    },
    async setMicVolume(deviceId: string, volume: number): Promise<void> {
      const current = statusOf(deviceId);
      if (current) {
        connected[deviceId] = { ...current, micVolume: volume };
        emit('stream:status', connected[deviceId]);
      }
    },
    async setMicMuted(deviceId: string, muted: boolean): Promise<void> {
      const current = statusOf(deviceId);
      if (current) {
        connected[deviceId] = { ...current, micMuted: muted };
        emit('stream:status', connected[deviceId]);
      }
    },
    async respondConnection(): Promise<void> {},
    async getNtp(): Promise<NtpStatus> {
      return { server: 'ntp.aliyun.com', offsetMs: 0, reachable: false };
    },
    async saveNtp(): Promise<void> {},
    async testNtp(): Promise<NtpStatus> {
      return { server: 'ntp.aliyun.com', offsetMs: 3, reachable: true };
    },
    async listAuthorized(): Promise<AuthorizedDevice[]> {
      return authorized;
    },
    async removeAuthorized(): Promise<void> {},
  };

  return { api, on };
}
