import { test, describe, before, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { transformWithOxc } from 'vite';

describe('Scheduling Resource Management Lifecycle Verification', () => {
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  let TpoSchedulingPage;
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-resource-lifecycle');

  before(async () => {
    if (!fs.existsSync(tempDir)) fs.mkdirSync(tempDir, { recursive: true });

    // Read TpoSchedulingPage.jsx source, strip css import and redirect authApi import to shared test mock helper
    const pagePath = path.resolve(frontendRoot, 'src/routes/TpoSchedulingPage.jsx');
    let pageSrc = fs.readFileSync(pagePath, 'utf8');

    // Replace CSS import with empty comment for Node SSR test
    pageSrc = pageSrc.replace("import './TpoSchedulingPage.css';", '// css import omitted for node test');
    // Replace authApi import with shared mock helper
    pageSrc = pageSrc.replace("from '../api/authApi';", "from '../helpers/mockAuthApi.mjs';");
    // Mock react-router-dom hooks and components for Node SSR
    pageSrc = pageSrc.replace(
      "import { useSearchParams, Link } from 'react-router-dom';",
      "import React from 'react'; const useSearchParams = () => [new URLSearchParams(), () => {}]; const Link = ({children, ...props}) => React.createElement('a', props, children);"
    );

    const transformed = await transformWithOxc(pageSrc, 'TpoSchedulingPage.jsx');
    const compiledPath = path.join(tempDir, 'TpoSchedulingPage.mjs');
    fs.writeFileSync(compiledPath, transformed.code, 'utf8');

    const mod = await import('file:///' + compiledPath.replace(/\\/g, '/'));
    TpoSchedulingPage = mod.default;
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

  test('TpoSchedulingPage renders main layout, header, tabs, and campus timezone note', () => {
    const html = renderToString(React.createElement(TpoSchedulingPage));
    
    // Header & title
    assert.ok(html.includes('Interview Scheduling Resources'), 'Should display header title');
    assert.strictEqual(
      html.includes('Manage rooms, panel rosters, interviewer assignments, and availability.'),
      true,
      'Should display concise subtitle'
    );
    assert.strictEqual(
      html.includes('Manage interview rooms, panel rosters, interviewer assignments, and calendar availability.'),
      false,
      'Obsolete verbose subtitle must not be present'
    );

    // Campus-local timezone pill
    assert.ok(html.includes('Campus Local Time (IST / UTC+5:30)'), 'Should display campus-local calendar time indicator');

    // 4 Primary Resource Tabs
    assert.ok(html.includes('Interview Panels &amp; Interviewers') || html.includes('Interview Panels & Interviewers'), 'Should have Panels tab');
    assert.ok(html.includes('Rooms &amp; Locations') || html.includes('Rooms & Locations'), 'Should have Rooms tab');
    assert.ok(html.includes('Availability Slots'), 'Should have Availability tab');
    assert.ok(html.includes('Interview Allocations'), 'Should have Allocations tab (T36)');
  });

  test('TpoSchedulingPage initial state shows panels tab with create button and active toggle', () => {
    const html = renderToString(React.createElement(TpoSchedulingPage));
    assert.ok(html.includes('+ Create Interview Panel'), 'Panels tab should have + Create Interview Panel button');
    assert.ok(html.includes('Show active panels only'), 'Should include active-only toggle checkbox');
    assert.ok(html.includes('No interview panels configured'), 'Initial state with 0 panels shows empty state prompt');
  });

  test('TpoSchedulingPage includes semantic elements and accessible navigation', () => {
    const html = renderToString(React.createElement(TpoSchedulingPage));
    assert.ok(html.includes('aria-label="Scheduling resource tabs"'), 'Should contain accessible nav label');
    assert.ok(html.includes('tpo-scheduling-breadcrumb'), 'Should render breadcrumb navigation');
  });

  test('TpoSchedulingPage has Interview Allocations navigation capability', () => {
    const html = renderToString(React.createElement(TpoSchedulingPage));
    assert.ok(html.includes('Interview Allocations'), 'Should render Interview Allocations tab button');
  });
});
