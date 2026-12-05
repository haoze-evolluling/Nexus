export type ThemeMode = 'system' | 'light' | 'dark';
export type Locale = 'zh' | 'en';
export type LanguagePref = 'system' | Locale;
export type ChannelRoute = 'stereo' | 'left' | 'right';
export type AudioMode = 'speaker' | 'microphone';
export type Tab = 'devices' | 'audio' | 'settings' | 'about';

export interface AudioSettings {
  bitrate: number;
  frameMs: number;
  updatedAtMs: number;
  settingsDeviceId: string;
}

export interface Preferences {
  bitrate: number;
  frameMs: number;
  themeMode: ThemeMode;
  seed: number;
  updatedAtMs: number;
  deviceId: string;
}

export interface Device {
  name: string;
  host: string;
  port: number;
  id: string;
  codec: string;
  sampleRate: number;
  channels: number;
  bitrate: number;
  frameMs: number;
  supportedFrameMs: number[];
  updatedAtMs: number;
  settingsDeviceId: string;
  mode: AudioMode;
}

export interface DeviceStatus {
  deviceId: string;
  name: string;
  connected: boolean;
  message: string;
  mode: AudioMode;
  bitrate: number;
  frameMs: number;
  phase: number;
  channelRoute: ChannelRoute;
  micActive: boolean;
  micVolume: number;
  micMuted: boolean;
  micLevel: number;
}

export interface MicOutputDevice {
  id: string;
  name: string;
  isDefault: boolean;
  isVirtual: boolean;
}

export interface MicOutputSelection {
  id: string | null;
  name: string;
  auto: boolean;
  virtualMic: boolean;
}

export interface VirtualMicStatus {
  available: boolean;
  deviceName: string;
  driverPresent: boolean;
  driverInstalled: boolean;
  selectedVirtual: boolean;
}

export interface Calibration {
  phase: number;
  offsetMs: number;
  rttMs: number;
  updatedAt: number;
}

export interface ConnRequest {
  requestId: string;
  deviceId: string;
  name: string;
  host: string;
}

export interface AuthorizedDevice {
  id: string;
  name: string;
  addedAtMs: number;
}

export interface Identity {
  deviceId: string;
  name: string;
}

export interface NtpStatus {
  server: string;
  offsetMs: number;
  reachable: boolean;
}

export interface AggregateStatus {
  connectedCount: number;
  message: string;
  devices: DeviceStatus[];
}

export type StatusInfo =
  | { kind: 'key'; value: string; params?: Record<string, string | number> }
  | { kind: 'backend'; value: string }
  | null;
