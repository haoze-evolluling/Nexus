import { useCallback, useEffect, useState } from 'react';
import { ConnRequestDialog } from './components/devices/ConnRequestDialog';
import { ResizeHandles } from './components/shell/ResizeHandles';
import { Sidebar } from './components/shell/Sidebar';
import { TitleBar } from './components/shell/TitleBar';
import { Snackbar } from './components/ui/Snackbar';
import { useConnRequests } from './hooks/useConnRequests';
import { useDevices } from './hooks/useDevices';
import { usePreferences } from './hooks/usePreferences';
import { useSnackbar } from './hooks/useSnackbar';
import { useTheme } from './hooks/useTheme';
import { useWindowFrame } from './hooks/useWindowFrame';
import { I18nProvider, useI18n } from './lib/i18n';
import { AboutPage } from './pages/AboutPage';
import { AudioPage } from './pages/AudioPage';
import { DevicesPage } from './pages/DevicesPage';
import { SettingsPage } from './pages/SettingsPage';
import type { Tab } from './types';

const TABS: Tab[] = ['devices', 'audio', 'settings', 'about'];

function tabFromHash(): Tab {
  const raw = window.location.hash.replace(/^#\/?/, '');
  return TABS.includes(raw as Tab) ? (raw as Tab) : 'devices';
}

function AppFrame() {
  const { t } = useI18n();
  const { toast, notify, dismiss } = useSnackbar();
  const preferences = usePreferences();
  const devices = useDevices(
    preferences.preferences,
    notify,
    preferences.adoptFromDevice
  );
  const connections = useConnRequests((message) => notify(message, 'error'));
  const frame = useWindowFrame();
  const [tab, setTab] = useState<Tab>(tabFromHash);

  useTheme(preferences.preferences.themeMode, preferences.preferences.seed);

  useEffect(() => {
    const onHash = () => setTab(tabFromHash());
    window.addEventListener('hashchange', onHash);
    return () => window.removeEventListener('hashchange', onHash);
  }, []);

  // 这三页之外的数据在启动时已加载；只有设置页会用到授权列表的最新状态。
  useEffect(() => {
    if (tab !== 'settings') return;
    void preferences.refreshIdentity();
    void preferences.refreshAuthorized();
    void preferences.refreshNtp();
  }, [
    tab,
    preferences.refreshIdentity,
    preferences.refreshAuthorized,
    preferences.refreshNtp,
  ]);

  const selectTab = useCallback((next: Tab) => {
    setTab(next);
    if (window.location.hash !== `#${next}`) {
      window.history.replaceState(null, '', `#${next}`);
    }
  }, []);

  const respond = useCallback(
    async (allow: boolean) => {
      const current = connections.requests[0];
      const ok = await connections.respond(allow);
      if (allow && ok && current) {
        notify(
          t('status.allowed', {
            name: current.name || t('modal.request.unknown'),
          })
        );
      }
    },
    [connections, notify, t]
  );

  return (
    <div className="app" data-maximized={frame.maximized ? 'true' : 'false'}>
      <Sidebar
        tab={tab}
        onTab={selectTab}
        connectedCount={devices.connectedCount}
      />

      <div className="workspace">
        <TitleBar frame={frame} />
        <main className="main">
          <div className={`page page--${tab}`} key={tab}>
            {tab === 'devices' ? (
              <DevicesPage
                devices={devices}
                preferences={preferences.preferences}
              />
            ) : tab === 'audio' ? (
              <AudioPage preferences={preferences} devices={devices} />
            ) : tab === 'settings' ? (
              <SettingsPage
                preferences={preferences}
                notify={notify}
              />
            ) : (
              <AboutPage />
            )}
          </div>
        </main>
      </div>

      <ResizeHandles beginResize={frame.beginResize} />
      <Snackbar toast={toast} onDismiss={dismiss} />
      <ConnRequestDialog
        requests={connections.requests}
        remember={connections.remember}
        onRemember={connections.setRemember}
        onRespond={(allow) => void respond(allow)}
      />
    </div>
  );
}

export default function App() {
  return (
    <I18nProvider>
      <AppFrame />
    </I18nProvider>
  );
}
