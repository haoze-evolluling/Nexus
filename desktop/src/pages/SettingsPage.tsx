import { Button } from '../components/ui/Button';
import { Icon } from '../components/Icon';
import { PageHeader } from '../components/ui/PageHeader';
import { SeedPicker } from '../components/ui/SeedPicker';
import { SegmentedChoice } from '../components/ui/SegmentedChoice';
import { SettingsGroup } from '../components/ui/SettingsGroup';
import { SettingsRow } from '../components/ui/SettingsRow';
import { useI18n } from '../lib/i18n';
import type { usePreferences } from '../hooks/usePreferences';
import type { AuthorizedDevice, LanguagePref, ThemeMode } from '../types';

type PreferencesApi = ReturnType<typeof usePreferences>;

interface SettingsPageProps {
  preferences: PreferencesApi;
  notify: (message: string, tone?: 'error' | 'info') => void;
}

const SECTIONS = [
  { id: 'appearance', key: 'settings.appearance.title' },
  { id: 'language', key: 'settings.language.title' },
  { id: 'time', key: 'settings.time.title' },
  { id: 'trusted', key: 'settings.trusted.title' },
  { id: 'local', key: 'settings.local.title' },
] as const;

export function SettingsPage({ preferences, notify }: SettingsPageProps) {
  const { t, pref: language, setPref } = useI18n();
  const prefs = preferences.preferences;

  const removeTrusted = async (device: AuthorizedDevice) => {
    const ok = await preferences.removeAuthorized(device);
    if (!ok) notify(t('status.removeFailed'), 'error');
  };

  const jump = (id: string) => {
    document
      .getElementById(`settings-${id}`)
      ?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  };

  return (
    <>
      <PageHeader title={t('settings.title')} subtitle={t('settings.subtitle')} />

      <nav className="section-nav" aria-label={t('settings.title')}>
        {SECTIONS.map((section) => (
          <button
            key={section.id}
            type="button"
            className="chip"
            onClick={() => jump(section.id)}
          >
            {t(section.key)}
          </button>
        ))}
      </nav>

      <div className="settings-column">
        <SettingsGroup
          title={t('settings.appearance.title')}
          hint={t('settings.appearance.hint')}
          id={`settings-appearance`}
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

        <SettingsGroup
          title={t('settings.language.title')}
          hint={t('settings.language.desc')}
          id={`settings-language`}
        >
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
          title={t('settings.time.title')}
          hint={t('settings.time.hint')}
          id={`settings-time`}
        >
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
          id={`settings-trusted`}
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
          title={t('settings.local.title')}
          hint={t('settings.local.hint')}
          id={`settings-local`}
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
