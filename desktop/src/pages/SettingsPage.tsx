import { Button } from '../components/ui/Button';
import { Icon } from '../components/Icon';
import { PageHeader } from '../components/ui/PageHeader';
import { SeedPicker } from '../components/ui/SeedPicker';
import { SegmentedChoice } from '../components/ui/SegmentedChoice';
import { MicOutputSettings } from '../components/settings/MicOutputSettings';
import { SettingsGroup } from '../components/ui/SettingsGroup';
import { SettingsRow } from '../components/ui/SettingsRow';
import { useI18n } from '../lib/i18n';
import type { useDevices } from '../hooks/useDevices';
import type { usePreferences } from '../hooks/usePreferences';
import type { AuthorizedDevice, LanguagePref, ThemeMode } from '../types';

type PreferencesApi = ReturnType<typeof usePreferences>;
type DevicesApi = ReturnType<typeof useDevices>;

interface SettingsPageProps {
  preferences: PreferencesApi;
  devices: DevicesApi;
  notify: (message: string, tone?: 'error' | 'info') => void;
}

const BITRATES = [64000, 96000, 128000, 192000];
const FRAMES = [10, 20];

export function SettingsPage({ preferences, devices, notify }: SettingsPageProps) {
  const { t, pref: language, setPref } = useI18n();
  const prefs = preferences.preferences;

  const removeTrusted = async (device: AuthorizedDevice) => {
    const ok = await preferences.removeAuthorized(device);
    if (!ok) notify(t('status.removeFailed'), 'error');
  };

  return (
    <>
      <PageHeader title={t('settings.title')} subtitle={t('settings.subtitle')} />

      <div className="settings-column">
        <SettingsGroup title={t('settings.audio.title')} hint={t('settings.audio.hint')}>
          <SettingsRow
            icon="graphic_eq"
            title={t('settings.bitrate.title')}
            description={t('settings.bitrate.desc')}
            trailing={
              <SegmentedChoice
                label={t('settings.bitrate.title')}
                showCheck
                value={prefs.bitrate}
                onChange={(bitrate) => preferences.touch({ bitrate })}
                options={BITRATES.map((bitrate) => ({
                  value: bitrate,
                  label: `${bitrate / 1000} kbps`,
                }))}
              />
            }
          />
          <SettingsRow
            icon="timer"
            title={t('settings.frame.title')}
            description={t('settings.frame.desc')}
            note={!devices.frameAvailable ? t('settings.frame.disabled') : undefined}
            noteTone="error"
            trailing={
              <SegmentedChoice
                label={t('settings.frame.title')}
                showCheck
                value={prefs.frameMs}
                onChange={(frameMs) => preferences.touch({ frameMs })}
                options={FRAMES.map((frame) => ({
                  value: frame,
                  label: `${frame} ms`,
                  disabled: !devices.supportedFrames.includes(frame),
                }))}
              />
            }
          />
        </SettingsGroup>

        <MicOutputSettings />

        <SettingsGroup title={t('settings.time.title')} hint={t('settings.time.hint')}>
          <div className="settings-row settings-row--field">
            <span className="settings-row__icon">
              <Icon name="schedule" size={24} />
            </span>
            <span className="settings-row__copy">
              <span className="settings-row__title">{t('settings.ntp.title')}</span>
              <span className="settings-row__desc">{t('settings.ntp.desc')}</span>
              {preferences.ntpResult ? (
                <span
                  className={`settings-row__note${
                    preferences.ntpTone === 'error'
                      ? ' settings-row__note--error'
                      : ''
                  }`}
                >
                  {preferences.ntpResult}
                </span>
              ) : null}
            </span>
            <span className="settings-row__trailing">
              <label className="text-field">
                <Icon name="dns" size={18} />
                <input
                  value={preferences.ntpServer}
                  placeholder={t('settings.ntp.placeholder')}
                  aria-label={t('settings.ntp.title')}
                  spellCheck={false}
                  onChange={(event) => preferences.setNtpServer(event.target.value)}
                  onBlur={() => void preferences.saveNtp()}
                  onKeyDown={(event) => {
                    if (event.key === 'Enter') event.currentTarget.blur();
                  }}
                />
              </label>
              <span className="settings-row__actions">
                <Button
                  variant="tonal"
                  small
                  disabled={preferences.testingNtp}
                  onClick={() => void preferences.testNtp()}
                >
                  {preferences.testingNtp ? (
                    <span className="spinner spinner--small" />
                  ) : null}
                  {preferences.testingNtp
                    ? t('settings.ntp.testing')
                    : t('settings.ntp.test')}
                </Button>
                <Button
                  variant="text"
                  small
                  onClick={() => void preferences.resetNtp()}
                >
                  {t('settings.ntp.reset')}
                </Button>
              </span>
            </span>
          </div>
        </SettingsGroup>

        <SettingsGroup
          title={t('settings.trusted.title')}
          hint={t('settings.trusted.hint')}
          count={
            preferences.authorized.length
              ? String(preferences.authorized.length)
              : undefined
          }
        >
          {preferences.authorized.length ? (
            preferences.authorized.map((device) => (
              <SettingsRow
                key={device.id}
                icon="devices"
                title={device.name || t('device.unknown')}
                description={<span className="mono">{device.id}</span>}
                trailing={
                  <Button
                    variant="text"
                    small
                    danger
                    onClick={() => void removeTrusted(device)}
                  >
                    {t('device.remove')}
                  </Button>
                }
              />
            ))
          ) : (
            <SettingsRow icon="verified_user" description={t('settings.trusted.empty')} />
          )}
        </SettingsGroup>

        <SettingsGroup
          title={t('settings.appearance.title')}
          hint={t('settings.appearance.hint')}
        >
          <SettingsRow
            icon="contrast"
            title={t('settings.theme.title')}
            description={t('settings.theme.desc')}
            trailing={
              <SegmentedChoice<ThemeMode>
                label={t('settings.theme.title')}
                value={prefs.themeMode}
                onChange={preferences.setThemeMode}
                options={[
                  { value: 'light', label: t('theme.light') },
                  { value: 'dark', label: t('theme.dark') },
                  { value: 'system', label: t('theme.system') },
                ]}
              />
            }
          />
          <SettingsRow
            icon="palette"
            title={t('settings.seed.title')}
            description={t('settings.seed.desc')}
            className="settings-row--seed"
          >
            <SeedPicker value={prefs.seed} onChange={preferences.setSeed} />
          </SettingsRow>
        </SettingsGroup>

        <SettingsGroup title={t('settings.language.title')} hint={t('settings.language.desc')}>
          <SettingsRow
            icon="language"
            title={t('settings.language.title')}
            trailing={
              <SegmentedChoice<LanguagePref>
                label={t('settings.language.title')}
                value={language}
                onChange={setPref}
                options={[
                  { value: 'system', label: t('language.system') },
                  { value: 'zh', label: t('language.zh') },
                  { value: 'en', label: t('language.en') },
                ]}
              />
            }
          />
        </SettingsGroup>

        <SettingsGroup
          title={t('settings.local.title')}
          hint={t('settings.local.hint')}
        >
          <SettingsRow
            icon="computer"
            title={t('settings.local.name')}
            trailing={
              <span className="settings-row__value">
                {preferences.identity.name || t('settings.local.unknown')}
              </span>
            }
          />
          <SettingsRow
            icon="fingerprint"
            title={t('settings.local.id')}
            trailing={
              <span className="settings-row__value settings-row__value--mono">
                {preferences.identity.deviceId || '—'}
              </span>
            }
          />
          <SettingsRow
            icon="graphic_eq"
            title={t('settings.local.codec')}
            trailing={<span className="settings-row__value">Opus · 48 kHz</span>}
          />
          <SettingsRow
            icon="swap_horiz"
            title={t('settings.local.transport')}
            trailing={
              <span className="settings-row__value">
                {t('settings.local.transportValue')}
              </span>
            }
          />
        </SettingsGroup>
      </div>
    </>
  );
}
