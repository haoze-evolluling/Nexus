import { invoke, isTauri } from '@tauri-apps/api/core';
import { listen, type UnlistenFn } from '@tauri-apps/api/event';
import type {
  AudioSettings,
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
  VirtualMicStatus,
} from '../types';
import { createMockBridge } from './mock';

export const runningInTauri = isTauri();

export const mockMode =
  !runningInTauri &&
  import.meta.env.DEV &&
  new URLSearchParams(window.location.search).has('mock');

const mock = mockMode ? createMockBridge() : null;

const real = {
  identity: () => invoke<Identity>('get_identity'),
  discover: () => invoke<void>('discover_devices'),
  connect: (device: Device) => invoke<void>('connect', { device }),
  disconnect: (deviceId: string) => invoke<void>('disconnect', { deviceId }),
  status: () => invoke<AggregateStatus>('get_status'),
  setChannelRoute: (deviceId: string, route: ChannelRoute) =>
    invoke<void>('set_channel_route', { deviceId, route }),
  pendingRequests: () => invoke<ConnRequest[]>('get_pending_requests'),
  saveLocalSettings: (settings: AudioSettings) =>
    invoke<void>('save_local_settings', { settings }),
  micOutputs: () => invoke<MicOutputDevice[]>('list_mic_outputs'),
  getMicOutput: () => invoke<MicOutputSelection>('get_mic_output'),
  setMicOutput: (deviceId: string | null) =>
    invoke<void>('set_mic_output', { deviceId }),
  virtualMicStatus: () => invoke<VirtualMicStatus>('get_virtual_mic_status'),
  installVirtualMic: () =>
    invoke<VirtualMicStatus>('install_virtual_mic'),
  uninstallVirtualMic: () =>
    invoke<VirtualMicStatus>('uninstall_virtual_mic'),
  setMicVolume: (deviceId: string, volume: number) =>
    invoke<void>('set_mic_volume', { deviceId, volume }),
  setMicMuted: (deviceId: string, muted: boolean) =>
    invoke<void>('set_mic_muted', { deviceId, muted }),
  respondConnection: (requestId: string, allow: boolean, remember: boolean) =>
    invoke<void>('respond_connection', { requestId, allow, remember }),
  getNtp: () => invoke<NtpStatus>('get_ntp_settings'),
  saveNtp: (server: string) => invoke<void>('save_ntp_server', { server }),
  testNtp: () => invoke<NtpStatus>('test_ntp_server'),
  listAuthorized: () => invoke<AuthorizedDevice[]>('list_authorized_devices'),
  removeAuthorized: (deviceId: string) =>
    invoke<void>('remove_authorized_device', { deviceId }),
};

export type EventMap = {
  'device:found': Device;
  'device:lost': string;
  'stream:status': DeviceStatus;
  'calibration:progress': {
    deviceId: string;
    name: string;
    phase: number;
    offsetMs: number;
    rttMs: number;
  };
  'conn:request': ConnRequest;
  'conn:cancelled': string;
  'settings:changed': AudioSettings;
};

export const api = mock ? mock.api : real;

export function on<K extends keyof EventMap>(
  event: K,
  handler: (payload: EventMap[K]) => void
): Promise<UnlistenFn> {
  if (mock) return mock.on(event, handler);
  return listen<EventMap[K]>(event, (e) => handler(e.payload));
}

/** 把命令异常转成可显示的文本。 */
export function errorText(error: unknown): string {
  if (typeof error === 'string') return error;
  if (error instanceof Error) return error.message;
  return String(error ?? '');
}
