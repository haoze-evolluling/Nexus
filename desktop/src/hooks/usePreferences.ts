import { useCallback, useEffect, useState } from 'react';
import { api, on } from '../lib/bridge';
import { useI18n } from '../lib/i18n';
import { DEFAULT_SEED, THEME_SEEDS } from '../lib/theme';
import type {
  AudioSettings,
  AuthorizedDevice,
  Identity,
  NtpStatus,
  Preferences,
  ThemeMode,
} from '../types';

const settingsKey = 'nexus.desktop.preferences.v3';
const deviceIdKey = 'nexus.desktop.device_id';
const NTP_DEFAULT = 'ntp.aliyun.com';
const BITRATES = [64000, 96000, 128000, 192000];

const localDeviceId = (localStorage.getItem(deviceIdKey) ?? crypto.randomUUID())
  .replace(/-/g, '')
  .slice(0, 16);
localStorage.setItem(deviceIdKey, localDeviceId);

const defaults: Preferences = {
  bitrate: 128000,
  frameMs: 10,
  themeMode: 'system',
  seed: DEFAULT_SEED,
  updatedAtMs: 0,
  deviceId: localDeviceId,
};

function normalize(raw: unknown): Preferences {
  const value = raw as Partial<Preferences> | null;
  const seed = THEME_SEEDS.some((item) => item.argb === value?.seed)
    ? value!.seed!
    : defaults.seed;
  return {
    bitrate: BITRATES.includes(value?.bitrate ?? 0) ? value!.bitrate! : defaults.bitrate,
    frameMs: value?.frameMs === 20 ? 20 : 10,
    themeMode:
      value?.themeMode === 'light' ||
      value?.themeMode === 'dark' ||
      value?.themeMode === 'system'
        ? value.themeMode
        : defaults.themeMode,
    seed,
    updatedAtMs: Number(value?.updatedAtMs) || 0,
    deviceId:
      typeof value?.deviceId === 'string' && value.deviceId.length <= 16
        ? value.deviceId
        : localDeviceId,
  };
}

function load(): Preferences {
  try {
    return normalize(JSON.parse(localStorage.getItem(settingsKey) ?? 'null'));
  } catch {
    return { ...defaults };
  }
}

export function usePreferences() {
  const { t } = useI18n();
  const [preferences, setPreferences] = useState<Preferences>(load);
  const [identity, setIdentity] = useState<Identity>({ deviceId: '', name: '' });
  const [authorized, setAuthorized] = useState<AuthorizedDevice[]>([]);
  const [ntpServer, setNtpServer] = useState(NTP_DEFAULT);
  const [ntpResult, setNtpResult] = useState('');
  const [ntpTone, setNtpTone] = useState<'ok' | 'error' | ''>('');
  const [testingNtp, setTestingNtp] = useState(false);

  useEffect(() => {
    localStorage.setItem(settingsKey, JSON.stringify(preferences));
  }, [preferences]);

  useEffect(() => {
    api.saveLocalSettings({
      bitrate: preferences.bitrate,
      frameMs: preferences.frameMs,
      updatedAtMs: preferences.updatedAtMs,
      settingsDeviceId: preferences.deviceId,
    }).catch(() => {});
  }, [preferences.bitrate, preferences.frameMs, preferences.updatedAtMs, preferences.deviceId]);

  const touch = useCallback((next: Partial<Preferences>) => {
    setPreferences((prev) => ({
      ...prev,
      ...next,
      updatedAtMs: Math.max(Date.now(), prev.updatedAtMs + 1),
      deviceId: localDeviceId,
    }));
  }, []);

  useEffect(() => {
    let active = true;
    let unlisten: (() => void) | undefined;
    void on('settings:changed', (settings: AudioSettings) => {
      if (!active) return;
      setPreferences((prev) => ({
        ...prev,
        bitrate: settings.bitrate,
        frameMs: settings.frameMs,
        updatedAtMs: settings.updatedAtMs,
        deviceId: settings.settingsDeviceId,
      }));
    }).then((dispose) => {
      if (active) unlisten = dispose;
      else dispose();
    });
    return () => {
      active = false;
      unlisten?.();
    };
  }, []);

  const setThemeMode = useCallback((themeMode: ThemeMode) => {
    setPreferences((prev) => ({ ...prev, themeMode }));
  }, []);
  const setSeed = useCallback((seed: number) => {
    setPreferences((prev) => ({ ...prev, seed }));
  }, []);

  const refreshIdentity = useCallback(async () => {
    try {
      setIdentity(await api.identity());
    } catch {
      setIdentity({ deviceId: '', name: '' });
    }
  }, []);

  const refreshAuthorized = useCallback(async () => {
    try {
      setAuthorized(await api.listAuthorized());
    } catch {
      setAuthorized([]);
    }
  }, []);

  const removeAuthorized = useCallback(
    async (device: AuthorizedDevice) => {
      try {
        await api.removeAuthorized(device.id);
        await refreshAuthorized();
        return true;
      } catch {
        return false;
      }
    },
    [refreshAuthorized]
  );

  const refreshNtp = useCallback(async () => {
    try {
      const value: NtpStatus = await api.getNtp();
      setNtpServer(value.server || NTP_DEFAULT);
    } catch {
      setNtpServer(NTP_DEFAULT);
    }
  }, []);

  const saveNtp = useCallback(async () => {
    const server = ntpServer.trim() || NTP_DEFAULT;
    try {
      await api.saveNtp(server);
      setNtpServer(server);
      setNtpResult(t('settings.ntp.saved'));
      setNtpTone('ok');
      return true;
    } catch {
      setNtpResult(t('settings.ntp.invalid'));
      setNtpTone('error');
      return false;
    }
  }, [ntpServer, t]);

  const resetNtp = useCallback(async () => {
    try {
      await api.saveNtp(NTP_DEFAULT);
      setNtpServer(NTP_DEFAULT);
      setNtpResult(t('settings.ntp.saved'));
      setNtpTone('ok');
    } catch {
      setNtpResult(t('settings.ntp.invalid'));
      setNtpTone('error');
    }
  }, [t]);

  const testNtp = useCallback(async () => {
    setTestingNtp(true);
    setNtpResult('');
    setNtpTone('');
    const saved = await saveNtp();
    if (!saved) {
      setTestingNtp(false);
      return;
    }
    try {
      const result = await api.testNtp();
      setNtpResult(
        result.reachable
          ? t('settings.ntp.offset', { offset: Math.abs(result.offsetMs) })
          : t('settings.ntp.unavailable')
      );
      setNtpTone(result.reachable ? 'ok' : 'error');
    } catch {
      setNtpResult(t('settings.ntp.unavailable'));
      setNtpTone('error');
    } finally {
      setTestingNtp(false);
    }
  }, [saveNtp, t]);

  useEffect(() => {
    void refreshIdentity();
    void refreshNtp();
    void refreshAuthorized();
  }, [refreshIdentity, refreshNtp, refreshAuthorized]);

  return {
    preferences,
    identity,
    authorized,
    ntpServer,
    setNtpServer,
    ntpResult,
    ntpTone,
    testingNtp,
    touch,
    setThemeMode,
    setSeed,
    refreshIdentity,
    refreshAuthorized,
    removeAuthorized,
    refreshNtp,
    saveNtp,
    resetNtp,
    testNtp,
  };
}
