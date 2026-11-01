import { useState, useEffect, useRef, useCallback } from 'react';

/**
 * Custom React hook for Server-Sent Events (SSE) with robust polling fallback (T43).
 *
 * @param {Object} options
 * @param {string} options.url - Full URL or path to SSE stream
 * @param {boolean} [options.enabled=true] - Whether the live stream should be connected
 * @param {Function} options.onEvent - Callback triggered when an update event arrives
 * @param {number} [options.fallbackIntervalMs=15000] - Polling interval when SSE is disconnected
 * @returns {{ isConnected: boolean, isPolling: boolean, lastEventTime: number|null, reconnect: Function }}
 */
export function useLiveUpdates({
  url,
  enabled = true,
  onEvent,
  fallbackIntervalMs = 15000,
}) {
  const [isConnected, setIsConnected] = useState(false);
  const [isPolling, setIsPolling] = useState(false);
  const [lastEventTime, setLastEventTime] = useState(null);

  const eventSourceRef = useRef(null);
  const pollTimerRef = useRef(null);
  const reconnectTimerRef = useRef(null);
  const onEventRef = useRef(onEvent);
  const connectRef = useRef(null);

  // Keep latest callback ref to prevent unnecessary re-subscriptions
  useEffect(() => {
    onEventRef.current = onEvent;
  }, [onEvent]);

  const cleanupConnections = useCallback(() => {
    if (eventSourceRef.current) {
      try {
        eventSourceRef.current.close();
      } catch {
        // ignore close errors
      }
      eventSourceRef.current = null;
    }
    if (pollTimerRef.current) {
      clearInterval(pollTimerRef.current);
      pollTimerRef.current = null;
    }
    if (reconnectTimerRef.current) {
      clearTimeout(reconnectTimerRef.current);
      reconnectTimerRef.current = null;
    }
  }, []);

  const triggerEvent = useCallback((eventData) => {
    setLastEventTime(Date.now());
    if (onEventRef.current) {
      try {
        onEventRef.current(eventData);
      } catch (err) {
        console.error('[LiveUpdates] onEvent callback threw error:', err);
      }
    }
  }, []);

  const startPollingFallback = useCallback(() => {
    if (pollTimerRef.current) return;

    setIsConnected(false);
    setIsPolling(true);

    pollTimerRef.current = setInterval(() => {
      triggerEvent({ type: 'POLL_FALLBACK' });
    }, fallbackIntervalMs);
  }, [fallbackIntervalMs, triggerEvent]);

  const connect = useCallback(() => {
    if (!enabled || !url) {
      cleanupConnections();
      setIsConnected(false);
      setIsPolling(false);
      return;
    }

    cleanupConnections();

    // In browser environment, instantiate EventSource with credentials
    if (typeof window !== 'undefined' && typeof window.EventSource !== 'undefined') {
      try {
        const es = new window.EventSource(url, { withCredentials: true });
        eventSourceRef.current = es;

        es.onopen = () => {
          setIsConnected(true);
          setIsPolling(false);
          if (pollTimerRef.current) {
            clearInterval(pollTimerRef.current);
            pollTimerRef.current = null;
          }
        };

        es.onmessage = (e) => {
          try {
            const data = JSON.parse(e.data);
            triggerEvent(data);
          } catch {
            triggerEvent({ raw: e.data });
          }
        };

        // Specific schedule events
        const namedEvents = [
          'SESSION_UPDATED',
          'SCHEDULE_PUBLISHED',
          'SCHEDULE_RESCHEDULED',
          'SCHEDULE_CANCELLED',
          'SCHEDULE_ACKNOWLEDGED',
        ];

        namedEvents.forEach((eventType) => {
          es.addEventListener(eventType, (e) => {
            try {
              const data = JSON.parse(e.data);
              triggerEvent(data);
            } catch {
              triggerEvent({ type: eventType, raw: e.data });
            }
          });
        });

        es.addEventListener('ping', () => {
          setLastEventTime(Date.now());
        });

        es.onerror = () => {
          if (eventSourceRef.current) {
            eventSourceRef.current.close();
            eventSourceRef.current = null;
          }
          startPollingFallback();

          // Attempt reconnect after 5s backoff
          reconnectTimerRef.current = setTimeout(() => {
            connectRef.current?.();
          }, 5000);
        };
      } catch (err) {
        console.warn('[LiveUpdates] EventSource creation failed, activating polling fallback:', err);
        startPollingFallback();
      }
    } else {
      // Non-browser or SSR environment: use polling fallback
      startPollingFallback();
    }
  }, [enabled, url, cleanupConnections, startPollingFallback, triggerEvent]);

  useEffect(() => {
    connectRef.current = connect;
  });

  useEffect(() => {
    connect();
    return () => {
      cleanupConnections();
    };
  }, [connect, cleanupConnections]);

  return {
    isConnected,
    isPolling,
    lastEventTime,
    reconnect: connect,
  };
}
