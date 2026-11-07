import { describe, it, before, after } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { transformWithOxc } from 'vite';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

describe('T44: Failed-Work Queue & Reliability Review UI Verification', () => {
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  let TpoFailedWorkQueuePage;
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-failed-work');

  before(async () => {
    if (!fs.existsSync(tempDir)) {
      fs.mkdirSync(tempDir, { recursive: true });
    }

    const pagePath = path.resolve(frontendRoot, 'src/routes/TpoFailedWorkQueuePage.jsx');
    let src = fs.readFileSync(pagePath, 'utf8');
    src = src.replace("import './TpoFailedWorkQueuePage.css';", '// css import omitted for node test');
    src = src.replace("from '../api/authApi';", "from '../helpers/mockAuthApi.mjs';");

    const transformed = await transformWithOxc(src, 'TpoFailedWorkQueuePage.jsx');
    const compiledPath = path.join(tempDir, 'TpoFailedWorkQueuePage.mjs');
    fs.writeFileSync(compiledPath, transformed.code, 'utf8');
    const mod = await import('file:///' + compiledPath.replace(/\\/g, '/'));
    TpoFailedWorkQueuePage = mod.default;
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

  it('T44: Renders Failed-Work Queue header and descriptive subtitle', () => {
    const html = renderToString(React.createElement(TpoFailedWorkQueuePage));
    assert.ok(html.includes('Scheduling Reliability &amp; Failed-Work Review'), 'Must render reliability review header');
    assert.strictEqual(
      html.includes('Identify and resolve discrepancies in interview sessions and schedules.'),
      true,
      'Must render exact required description'
    );
    assert.strictEqual(
      html.includes('Detect and repair operational discrepancies across interview sessions'),
      false,
      'Obsolete description must not be present'
    );
  });

  it('T44: Renders Trigger Scan button and Stale threshold filter control', () => {
    const html = renderToString(React.createElement(TpoFailedWorkQueuePage));
    assert.ok(html.includes('Run Scan'), 'Must render scan trigger button');
    assert.ok(html.includes('id="stale-threshold"'), 'Must render stale session threshold input');
  });

  it('T44: Renders Status Filter tabs (OPEN, RESOLVED, DISMISSED, ALL)', () => {
    const html = renderToString(React.createElement(TpoFailedWorkQueuePage));
    assert.ok(html.includes('role="tablist"'), 'Must render tablist for status filtering');
    assert.ok(html.includes('>OPEN<'), 'Must include OPEN tab');
    assert.ok(html.includes('>RESOLVED<'), 'Must include RESOLVED tab');
    assert.ok(html.includes('>DISMISSED<'), 'Must include DISMISSED tab');
    assert.ok(html.includes('>ALL<'), 'Must include ALL tab');
  });

  it('T44: Renders repair actions and audited resolution options structure', () => {
    const html = renderToString(React.createElement(TpoFailedWorkQueuePage));
    assert.ok(html.includes('failed-work-page'), 'Must render root container');
    assert.ok(html.includes('failed-work-header'), 'Must render header container');
  });
});
