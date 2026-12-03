import { useCallback, useEffect, useRef, useState } from 'react';

export type SnackTone = 'info' | 'error';

export interface SnackbarItem {
  id: number;
  message: string;
  tone: SnackTone;
}

const LIFETIME = 4200;

export function useSnackbar() {
  const [toasts, setToasts] = useState<SnackbarItem[]>([]);
  const timers = useRef(new Map<number, number>());
  const nextId = useRef(1);

  const dismiss = useCallback((id: number) => {
    const timer = timers.current.get(id);
    if (timer) window.clearTimeout(timer);
    timers.current.delete(id);
    setToasts((list) => list.filter((item) => item.id !== id));
  }, []);

  const notify = useCallback(
    (message: string, tone: SnackTone = 'info') => {
      if (!message) return;
      const id = nextId.current++;
      setToasts((list) => [...list.slice(-2), { id, message, tone }]);
      const timer = window.setTimeout(() => {
        timers.current.delete(id);
        setToasts((list) => list.filter((item) => item.id !== id));
      }, LIFETIME);
      timers.current.set(id, timer);
    },
    []
  );

  useEffect(() => {
    const map = timers.current;
    return () => {
      map.forEach((timer) => window.clearTimeout(timer));
      map.clear();
    };
  }, []);

  return { toast: toasts[toasts.length - 1] ?? null, notify, dismiss };
}
