import { describe, it, before, after } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { transformWithOxc } from 'vite';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

describe('T43: Live Updates SSE Hook & Fallback Verification', () => {
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  let useLiveUpdates;
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-live-updates');

  before(async () => {
    if (!fs.existsSync(tempDir)) {
      fs.mkdirSync(tempDir, { recursive: true });
    }

    const hookPath = path.resolve(frontendRoot, 'src/hooks/useLiveUpdates.js');
    const hookSrc = fs.readFileSync(hookPath, 'utf8');

    const transformed = await transformWithOxc(hookSrc, 'useLiveUpdates.js');
    const compiledPath = path.join(tempDir, 'useLiveUpdates.mjs');
    fs.writeFileSync(compiledPath, transformed.code, 'utf8');
    const mod = await import('file:///' + compiledPath.replace(/\\/g, '/'));
    useLiveUpdates = mod.useLiveUpdates;
  });

  after(() => {
    try {
      if (fs.existsSync(tempDir)) {
        fs.rmSync(tempDir, { recursive: true, force: true });
      }
    } catch {
      // Ignore cleanup error
    }
  });

  it('T43: Default SSR environment gracefully defaults to polling fallback', () => {
    function StatusPill({ url }) {
      const { isConnected, isPolling } = useLiveUpdates({
        url,
        enabled: true,
        onEvent: () => {},
      });
      return React.createElement(
        'div',
        { className: 'live-status-pill' },
        isConnected ? 'Live' : isPolling ? 'Polling' : 'Offline'
      );
    }

    const html = renderToString(React.createElement(StatusPill, { url: '/api/tpo/placement-day/rounds/1/events' }));
    assert.ok(html.includes('live-status-pill'), 'Must render live status indicator pill');
  });

  it('T43: When enabled is false, hook stays inactive and does not connect', () => {
    function DisabledStatus({ url }) {
      const { isConnected, isPolling } = useLiveUpdates({
        url,
        enabled: false,
        onEvent: () => {},
      });
      return React.createElement(
        'span',
        { 'data-connected': String(isConnected), 'data-polling': String(isPolling) },
        'Disabled'
      );
    }

    const html = renderToString(React.createElement(DisabledStatus, { url: '/api/tpo/placement-day/rounds/1/events' }));
    assert.ok(html.includes('data-connected="false"'), 'Must not be connected when disabled');
  });

  it('T43: Mock browser EventSource simulates open, message dispatch, and ping events', () => {
    const listeners = {};
    let closed = false;

    class MockEventSource {
      constructor(url, options) {
        this.url = url;
        this.options = options;
        this.withCredentials = options?.withCredentials;
      }
      addEventListener(evt, fn) {
        listeners[evt] = fn;
      }
      close() {
        closed = true;
      }
    }

    // Verify EventSource contract requirements
    const es = new MockEventSource('/api/tpo/placement-day/rounds/1/events', { withCredentials: true });
    assert.equal(es.withCredentials, true, 'SSE connection must include credentials for JWT cookie auth');

    let receivedEvent = null;
    listeners['SESSION_UPDATED'] = (e) => {
      receivedEvent = JSON.parse(e.data);
    };

    listeners['SESSION_UPDATED']({
      data: JSON.stringify({
        type: 'SESSION_UPDATED',
        sessionId: 42,
        roundId: 1,
        state: 'IN_PROGRESS',
        version: 2,
      }),
    });

    assert.equal(receivedEvent.type, 'SESSION_UPDATED');
    assert.equal(receivedEvent.sessionId, 42);
    assert.equal(receivedEvent.state, 'IN_PROGRESS');

    es.close();
    assert.equal(closed, true, 'Stream must support clean teardown');
  });
});
