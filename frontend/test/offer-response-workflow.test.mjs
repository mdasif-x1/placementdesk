import { describe, it, before, after } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { transformWithOxc } from 'vite';
import fs from 'node:fs';
import path from 'node:path';

describe('T46: Student Offer Response & Revision Workflow UI Verification', () => {
  let StudentOffersPage;
  const tempDir = path.resolve('test/.test-cache-offer-response');

  before(async () => {
    if (!fs.existsSync(tempDir)) {
      fs.mkdirSync(tempDir, { recursive: true });
    }

    const pagePath = path.resolve('src/routes/StudentOffersPage.jsx');
    let pageSrc = fs.readFileSync(pagePath, 'utf8');
    pageSrc = pageSrc.replace("import './StudentOffersPage.css';", '// css omitted for node test');
    pageSrc = pageSrc.replace("from '../api/authApi';", "from '../helpers/mockAuthApi.mjs';");

    const pageTransformed = await transformWithOxc(pageSrc, 'StudentOffersPage.jsx');
    const pageCompiledPath = path.join(tempDir, 'StudentOffersPage.mjs');
    fs.writeFileSync(pageCompiledPath, pageTransformed.code, 'utf8');
    const pageMod = await import('file:///' + pageCompiledPath.replace(/\\/g, '/'));
    StudentOffersPage = pageMod.default;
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

  it('T46: Renders Student My Placement Offers header and description', () => {
    const html = renderToString(React.createElement(StudentOffersPage));
    assert.ok(html.includes('My Placement Offers'), 'Must render student offers title');
    assert.ok(html.includes('Review formal job offers issued to you'), 'Must render description');
  });

  it('T46: Displays Informational Compensation Transparency notice for students', () => {
    const html = renderToString(React.createElement(StudentOffersPage));
    assert.ok(html.includes('Compensation Transparency'), 'Must display compensation transparency card');
    assert.ok(html.includes('informational purposes only'), 'Must clarify figures are informational');
  });

  it('T46: Renders refresh button and page controls', () => {
    const html = renderToString(React.createElement(StudentOffersPage));
    assert.ok(html.includes('btn-refresh'), 'Must render refresh button');
    assert.ok(html.includes('Refresh'), 'Must display Refresh text');
  });
});
