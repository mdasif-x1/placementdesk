import { describe, it, before, after } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { transformWithOxc } from 'vite';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

describe('Manual Scheduling Allocation & Deterministic Proposal UI', () => {
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  let TpoSchedulingPage;
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-queue-proposal');

  before(async () => {
    if (!fs.existsSync(tempDir)) {
      fs.mkdirSync(tempDir, { recursive: true });
    }

    const pagePath = path.resolve(frontendRoot, 'src/routes/TpoSchedulingPage.jsx');
    let pageSrc = fs.readFileSync(pagePath, 'utf8');
    pageSrc = pageSrc.replace("import './TpoSchedulingPage.css';", '// css import omitted for node test');
    pageSrc = pageSrc.replace("from '../api/authApi';", "from '../helpers/mockAuthApi.mjs';");
    pageSrc = pageSrc.replace(
      "import { useSearchParams, Link } from 'react-router-dom';",
      "import React from 'react'; const useSearchParams = () => [new URLSearchParams('tab=allocations&driveId=1&roundId=1'), () => {}]; const Link = ({children, ...props}) => React.createElement('a', props, children);"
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

  it('T37 & T38: Renders Candidate Scheduling Queue and Proposal Generation action', () => {
    const html = renderToString(React.createElement(TpoSchedulingPage));
    assert.ok(html.includes('Candidate Scheduling Queue'), 'Must display candidate scheduling queue heading');
    assert.ok(html.includes('Generate Proposal'), 'Must render Generate Proposal button');
    assert.ok(html.includes('+ Schedule Interview'), 'Must render manual Schedule Interview button');
  });

  it('T37 Privacy: Confirmed allocations are tagged as Draft Version 1 (Unpublished)', () => {
    const html = renderToString(React.createElement(TpoSchedulingPage));
    assert.ok(html.includes('Draft Version 1 (Unpublished)'), 'Must display draft unpublished badge in allocations view');
  });

  it('T37 Navigation: Tab list includes Panels, Rooms, Availability, and Interview Allocations', () => {
    const html = renderToString(React.createElement(TpoSchedulingPage));
    assert.ok(html.includes('Interview Panels'), 'Must contain panels tab');
    assert.ok(html.includes('Rooms &amp; Locations'), 'Must contain rooms tab');
    assert.ok(html.includes('Availability Slots'), 'Must contain availability tab');
    assert.ok(html.includes('Interview Allocations'), 'Must contain allocations tab');
  });
});
