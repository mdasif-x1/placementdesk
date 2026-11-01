import { describe, it, before, after } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { transformWithOxc } from 'vite';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

describe('T41: Student Schedule Experience UI Verification', () => {
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  let StudentSchedulePage;
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-student-sched');

  before(async () => {
    if (!fs.existsSync(tempDir)) {
      fs.mkdirSync(tempDir, { recursive: true });
    }

    const studentPagePath = path.resolve(frontendRoot, 'src/routes/StudentSchedulePage.jsx');
    let studentSrc = fs.readFileSync(studentPagePath, 'utf8');
    studentSrc = studentSrc.replace("import './StudentSchedulePage.css';", '// css import omitted for node test');
    studentSrc = studentSrc.replace("from '../api/authApi';", "from '../helpers/mockAuthApi.mjs';");
    studentSrc = studentSrc.replace("from '../hooks/useLiveUpdates';", "from '../helpers/mockLiveUpdates.mjs';");

    const studentTransformed = await transformWithOxc(studentSrc, 'StudentSchedulePage.jsx');
    const studentCompiledPath = path.join(tempDir, 'StudentSchedulePage.mjs');
    fs.writeFileSync(studentCompiledPath, studentTransformed.code, 'utf8');
    const studentMod = await import('file:///' + studentCompiledPath.replace(/\\/g, '/'));
    StudentSchedulePage = studentMod.default;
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

  it('T41: Renders View Switcher controls (List View vs Calendar View)', () => {
    const html = renderToString(React.createElement(StudentSchedulePage));
    assert.ok(html.includes('List View'), 'Must display List View switch button');
    assert.ok(html.includes('Calendar View'), 'Must display Calendar View switch button');
  });

  it('T41: Renders Status Filters (All, Upcoming, Past, Cancelled)', () => {
    const html = renderToString(React.createElement(StudentSchedulePage));
    assert.ok(html.includes('Upcoming'), 'Must display Upcoming filter');
    assert.ok(html.includes('Past'), 'Must display Past filter');
    assert.ok(html.includes('Cancelled'), 'Must display Cancelled filter');
    assert.ok(html.includes('All'), 'Must display All filter');
  });

  it('T41: Renders Calendar feed export button (.ics) with accessible touch target', () => {
    const html = renderToString(React.createElement(StudentSchedulePage));
    assert.ok(html.includes('Export All (.ics)'), 'Must include top-level Export All (.ics) button');
    assert.ok(html.includes('Download calendar feed'), 'Must include accessible aria-label');
  });
});
