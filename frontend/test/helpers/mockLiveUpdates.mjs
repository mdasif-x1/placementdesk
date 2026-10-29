export function useLiveUpdates() {
  return {
    isConnected: true,
    isPolling: false,
    lastEventTime: null,
    reconnect: () => {},
  };
}
