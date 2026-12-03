import { useEffect, useState } from 'react';
import { api, errorText, on } from '../lib/bridge';
import type { ConnRequest } from '../types';

export function useConnRequests(onError?: (message: string) => void) {
  const [requests, setRequests] = useState<ConnRequest[]>([]);
  const [remember, setRemember] = useState(true);

  useEffect(() => {
    let cancelled = false;
    const unlisteners: Array<() => void> = [];
    const keep = (fn: () => void) => {
      if (cancelled) fn();
      else unlisteners.push(fn);
    };

    (async () => {
      keep(
        await on('conn:request', (request) => {
          if (!request.requestId) return;
          setRequests((list) =>
            list.some((item) => item.requestId === request.requestId)
              ? list
              : [...list, request]
          );
          setRemember(true);
        })
      );
      keep(
        await on('conn:cancelled', (requestId) => {
          setRequests((list) => list.filter((item) => item.requestId !== requestId));
        })
      );

      try {
        const pending = await api.pendingRequests();
        if (!cancelled && pending.length) {
          setRequests((list) => {
            const seen = new Set(list.map((item) => item.requestId));
            return [...list, ...pending.filter((item) => !seen.has(item.requestId))];
          });
        }
      } catch {
        // Older backend or browser preview: nothing to recover.
      }
    })();

    return () => {
      cancelled = true;
      unlisteners.forEach((fn) => fn());
    };
  }, []);

  const respond = async (allow: boolean): Promise<boolean> => {
    const request = requests[0];
    if (!request) return false;
    setRequests((list) => list.slice(1));
    try {
      await api.respondConnection(request.requestId, allow, remember && allow);
      return true;
    } catch (error) {
      onError?.(errorText(error));
      return false;
    }
  };

  return { requests, remember, setRemember, respond };
}
