import { useCallback, useEffect, useState } from 'react';
import { getCurrentWindow } from '@tauri-apps/api/window';
import { runningInTauri } from '../lib/bridge';

export type ResizeEdge =
  | 'North'
  | 'South'
  | 'East'
  | 'West'
  | 'NorthEast'
  | 'NorthWest'
  | 'SouthEast'
  | 'SouthWest';

export function useWindowFrame() {
  const [maximized, setMaximized] = useState(false);

  useEffect(() => {
    if (!runningInTauri) return;
    const win = getCurrentWindow();
    let unlisten: (() => void) | undefined;
    let cancelled = false;

    void win.isMaximized().then((value) => {
      if (!cancelled) setMaximized(value);
    });
    void win
      .onResized(() => {
        void win.isMaximized().then((value) => {
          if (!cancelled) setMaximized(value);
        });
      })
      .then((fn) => {
        if (cancelled) fn();
        else unlisten = fn;
      });

    return () => {
      cancelled = true;
      unlisten?.();
    };
  }, []);

  const minimize = useCallback(() => {
    if (runningInTauri) void getCurrentWindow().minimize().catch(() => {});
  }, []);

  const toggleMaximize = useCallback(() => {
    if (runningInTauri) void getCurrentWindow().toggleMaximize().catch(() => {});
  }, []);

  const close = useCallback(() => {
    if (runningInTauri) void getCurrentWindow().close().catch(() => {});
  }, []);

  const beginResize = useCallback(
    (edge: ResizeEdge) => {
      if (!runningInTauri || maximized) return;
      void getCurrentWindow().startResizeDragging(edge).catch(() => {});
    },
    [maximized]
  );

  return { maximized, minimize, toggleMaximize, close, beginResize };
}
