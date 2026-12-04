import { useCallback, useEffect, useRef, useState } from 'react';
import { api, errorText, on } from '../lib/bridge';
import { useI18n } from '../lib/i18n';
import type {
  Calibration,
  ChannelRoute,
  Device,
  DeviceStatus,
  Preferences,
  StatusInfo,
} from '../types';

function isNewer(
  a: { updatedAtMs: number; deviceId: string },
  b: { updatedAtMs: number; deviceId: string }
) {
  return (
    a.updatedAtMs > b.updatedAtMs ||
    (a.updatedAtMs === b.updatedAtMs && a.deviceId > b.deviceId)
  );
}

export function useDevices(
  preferences: Preferences,
  notify: (message: string, tone?: 'error' | 'info') => void,
  onNewerSettings?: (device: Device) => void
) {
  const { t, tb } = useI18n();
  const i18nRef = useRef({ t, tb, notify });
  i18nRef.current = { t, tb, notify };
  const [devices, setDevices] = useState<Device[]>([]);
  const [connected, setConnected] = useState<Record<string, DeviceStatus>>({});
  const [connecting, setConnecting] = useState<Record<string, boolean>>({});
  const [calibration, setCalibration] = useState<Record<string, Calibration>>({});
  const [notice, setNotice] = useState<StatusInfo>(null);
  const [scanning, setScanning] = useState(false);
  const [nowTick, setNowTick] = useState(Date.now());
  const [syncFlash, setSyncFlash] = useState(false);

  const preferencesRef = useRef(preferences);
  preferencesRef.current = preferences;
  const onNewerRef = useRef(onNewerSettings);
  onNewerRef.current = onNewerSettings;
  const connectedRef = useRef(connected);
  connectedRef.current = connected;

  const showError = useCallback(
    (prefixKey: string, error: unknown) => {
      const message = errorText(error);
      const text = message.startsWith('nxmsg:')
        ? tb(message)
        : t(prefixKey, { detail: message });
      setNotice({ kind: 'key', value: prefixKey, params: { detail: message } });
      notify(text, 'error');
    },
    [notify, t, tb]
  );

  const discover = useCallback(async () => {
    setScanning(true);
    setDevices([]);
    setNotice(null);
    try {
      await api.discover();
    } catch {
      setNotice({ kind: 'key', value: 'status.discoverFailed' });
      i18nRef.current.notify(i18nRef.current.t('status.discoverFailed'), 'error');
    } finally {
      window.setTimeout(() => setScanning(false), 1200);
    }
  }, []);

  useEffect(() => {
    let cancelled = false;
    const unlisteners: Array<() => void> = [];
    const keep = (unlisten: () => void) => {
      if (cancelled) unlisten();
      else unlisteners.push(unlisten);
    };

    (async () => {
      try {
        const aggregate = await api.status();
        if (cancelled) return;
        const entries: Record<string, DeviceStatus> = {};
        const calib: Record<string, Calibration> = {};
        for (const item of aggregate.devices ?? []) {
          if (item.connected && item.deviceId) {
            entries[item.deviceId] = item;
            calib[item.deviceId] = {
              phase: item.phase,
              offsetMs: 0,
              rttMs: 0,
              updatedAt: Date.now(),
            };
          }
        }
        if (Object.keys(entries).length) {
          setConnected(entries);
          setCalibration(calib);
        } else if (aggregate.message && aggregate.message !== 'nxmsg:streaming') {
          setNotice({ kind: 'backend', value: aggregate.message });
        }
      } catch {
        setNotice({ kind: 'key', value: 'status.getStatusFailed' });
      }

      keep(
        await on('device:found', (device) => {
          if (device.updatedAtMs) {
            const current = preferencesRef.current;
            if (
              isNewer(
                {
                  updatedAtMs: device.updatedAtMs,
                  deviceId: device.settingsDeviceId || current.deviceId,
                },
                current
              )
            ) {
              onNewerRef.current?.(device);
            }
          }
          setDevices((list) => {
            const index = list.findIndex((item) => item.id === device.id);
            if (index < 0) return [...list, device];
            const next = list.slice();
            next[index] = device;
            return next;
          });
        })
      );

      keep(
        await on('device:lost', (deviceId) => {
          if (!deviceId || connectedRef.current[deviceId]) return;
          setDevices((list) => list.filter((item) => item.id !== deviceId));
        })
      );

      keep(
        await on('stream:status', (status) => {
          if (!status.deviceId) return;
          if (status.connected) {
            setDevices((list) =>
              list.some((d) => d.id === status.deviceId)
                ? list
                : [
                    ...list,
                    {
                      name: status.name || i18nRef.current.t('devices.inboundOnly'),
                      host: '',
                      port: 40125,
                      id: status.deviceId,
                      codec: 'opus',
                      sampleRate: 48000,
                      channels: 2,
                      bitrate: status.bitrate || 128000,
                      frameMs: status.frameMs || 10,
                      supportedFrameMs: [10, 20],
                      updatedAtMs: 0,
                      settingsDeviceId: '',
                      mode: status.mode || 'speaker',
                    },
                  ]
            );
            setConnected((prev) => ({ ...prev, [status.deviceId]: status }));
            setCalibration((prev) => ({
              ...prev,
              [status.deviceId]: {
                phase: status.phase,
                offsetMs: prev[status.deviceId]?.offsetMs ?? 0,
                rttMs: prev[status.deviceId]?.rttMs ?? 0,
                updatedAt: Date.now(),
              },
            }));
          } else {
            setConnected((prev) => {
              const next = { ...prev };
              delete next[status.deviceId];
              return next;
            });
            setCalibration((prev) => {
              const next = { ...prev };
              delete next[status.deviceId];
              return next;
            });
            setDevices((list) =>
              list.filter((item) => item.id !== status.deviceId || item.host)
            );
            if (status.message && status.message !== 'nxmsg:disconnected') {
              setNotice({ kind: 'backend', value: status.message });
              i18nRef.current.notify(i18nRef.current.tb(status.message), 'error');
            }
          }
        })
      );

      keep(
        await on('calibration:progress', (progress) => {
          if (!progress.deviceId) return;
          setCalibration((prev) =>
            prev[progress.deviceId]
              ? {
                  ...prev,
                  [progress.deviceId]: {
                    phase: Math.min(3, Math.max(0, progress.phase || 0)),
                    offsetMs: progress.offsetMs || 0,
                    rttMs: progress.rttMs || 0,
                    updatedAt: Date.now(),
                  },
                }
              : prev
          );
        })
      );

      if (!cancelled) void discover();
    })();

    const tick = window.setInterval(() => setNowTick(Date.now()), 1000);
    return () => {
      cancelled = true;
      window.clearInterval(tick);
      unlisteners.forEach((unlisten) => unlisten());
    };
  }, [discover]);

  const connectedCount = Object.keys(connected).length;
  const connectedDevices = devices.filter((device) => connected[device.id]);

  const devicePhase = useCallback(
    (device: Device) => {
      const entry = calibration[device.id];
      if (!entry) return 3;
      if (entry.phase === 0 && nowTick - entry.updatedAt > 6000) return 3;
      return entry.phase;
    },
    [calibration, nowTick]
  );

  const calibratingCount = connectedDevices.filter(
    (device) => connected[device.id] && devicePhase(device) < 3
  ).length;

  const allCalibrated =
    connectedCount > 0 && connectedDevices.every((device) => devicePhase(device) >= 3);

  useEffect(() => {
    if (!allCalibrated) {
      setSyncFlash(false);
      return;
    }
    setSyncFlash(true);
    const timer = window.setTimeout(() => setSyncFlash(false), 4500);
    return () => window.clearTimeout(timer);
  }, [allCalibrated]);

  const showSyncPanel = calibratingCount > 0 || (syncFlash && connectedCount > 0);

  const clearNotice = useCallback(() => setNotice(null), []);

  const supportedFrames = (() => {
    if (connectedDevices.length) {
      return connectedDevices.reduce(
        (acc: number[], device) =>
          acc.filter((frame) => device.supportedFrameMs.includes(frame)),
        [10, 20]
      );
    }
    return devices.length
      ? Array.from(
          new Set(devices.flatMap((device) => device.supportedFrameMs))
        ).sort((a, b) => a - b)
      : [10, 20];
  })();

  const frameAvailable = connectedDevices.every((device) =>
    device.supportedFrameMs.includes(preferences.frameMs)
  );

  const connect = useCallback(
    async (device: Device) => {
      if (connected[device.id] || connecting[device.id]) return;
      const current = preferencesRef.current;
      if (!device.supportedFrameMs.includes(current.frameMs)) {
        notify(
          t('status.frameUnsupported', { frame: current.frameMs }),
          'error'
        );
        setNotice({
          kind: 'key',
          value: 'status.frameUnsupported',
          params: { frame: current.frameMs },
        });
        return;
      }
      setConnecting((prev) => ({ ...prev, [device.id]: true }));
      setNotice(null);
      try {
        await api.connect({
          ...device,
          bitrate: current.bitrate,
          frameMs: current.frameMs,
          updatedAtMs: current.updatedAtMs,
        });
      } catch (error) {
        showError('status.connectFailed', error);
      } finally {
        setConnecting((prev) => {
          const next = { ...prev };
          delete next[device.id];
          return next;
        });
      }
    },
    [connected, connecting, notify, setConnecting, showError, t]
  );

  const disconnect = useCallback(
    async (device: Device) => {
      try {
        await api.disconnect(device.id);
        setConnected((prev) => {
          const next = { ...prev };
          delete next[device.id];
          return next;
        });
        setCalibration((prev) => {
          const next = { ...prev };
          delete next[device.id];
          return next;
        });
      } catch {
        notify(t('status.disconnectFailed'), 'error');
      }
    },
    [notify, t]
  );

  const setChannelRoute = useCallback(
    async (deviceId: string, route: ChannelRoute) => {
      const previous = connected[deviceId];
      if (previous) {
        setConnected((prev) => ({
          ...prev,
          [deviceId]: { ...previous, channelRoute: route },
        }));
      }
      try {
        await api.setChannelRoute(deviceId, route);
      } catch (error) {
        if (previous) {
          setConnected((prev) => ({ ...prev, [deviceId]: previous }));
        }
        showError('status.connectFailed', error);
      }
    },
    [connected, showError]
  );

  const setMicVolume = useCallback(
    async (deviceId: string, volume: number) => {
      const clamped = Math.max(0, Math.min(1000, Math.round(volume)));
      setConnected((prev) =>
        prev[deviceId]
          ? { ...prev, [deviceId]: { ...prev[deviceId], micVolume: clamped } }
          : prev
      );
      try {
        await api.setMicVolume(deviceId, clamped);
      } catch {
        notify(t('status.micFailed'), 'error');
      }
    },
    [notify, t]
  );

  const setMicMuted = useCallback(
    async (deviceId: string, muted: boolean) => {
      setConnected((prev) =>
        prev[deviceId]
          ? { ...prev, [deviceId]: { ...prev[deviceId], micMuted: muted } }
          : prev
      );
      try {
        await api.setMicMuted(deviceId, muted);
      } catch {
        notify(t('status.micFailed'), 'error');
      }
    },
    [notify, t]
  );

  return {
    devices,
    connected,
    connecting,
    calibration,
    notice,
    clearNotice,
    scanning,
    connectedCount,
    connectedDevices,
    supportedFrames,
    frameAvailable,
    calibratingCount,
    allCalibrated,
    showSyncPanel,
    devicePhase,
    discover,
    connect,
    disconnect,
    setChannelRoute,
    setMicVolume,
    setMicMuted,
  };
}
