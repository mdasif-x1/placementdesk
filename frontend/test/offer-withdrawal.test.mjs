import { describe, it, before, after } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { transformWithOxc } from 'vite';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

describe('T47: Offer Withdrawal and Audit History UI Verification', () => {
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  let TpoOffersPage;
  let StudentOffersPage;
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-offer-withdrawal');

  before(async () => {
    if (!fs.existsSync(tempDir)) {
      fs.mkdirSync(tempDir, { recursive: true });
    }

    // Compile TpoOffersPage
    const tpoPagePath = path.resolve(frontendRoot, 'src/routes/TpoOffersPage.jsx');
    let tpoSrc = fs.readFileSync(tpoPagePath, 'utf8');
    tpoSrc = tpoSrc.replace("import './TpoOffersPage.css';", '// css omitted for node test');
    tpoSrc = tpoSrc.replace("from '../api/authApi';", "from '../helpers/mockAuthApi.mjs';");

    const tpoTransformed = await transformWithOxc(tpoSrc, 'TpoOffersPage.jsx');
    const tpoCompiledPath = path.join(tempDir, 'TpoOffersPage.mjs');
    fs.writeFileSync(tpoCompiledPath, tpoTransformed.code, 'utf8');
    const tpoMod = await import('file:///' + tpoCompiledPath.replace(/\\/g, '/'));
    TpoOffersPage = tpoMod.default;

    // Compile StudentOffersPage
    const studentPagePath = path.resolve(frontendRoot, 'src/routes/StudentOffersPage.jsx');
    let studentSrc = fs.readFileSync(studentPagePath, 'utf8');
    studentSrc = studentSrc.replace("import './StudentOffersPage.css';", '// css omitted for node test');
    studentSrc = studentSrc.replace("from '../api/authApi';", "from '../helpers/mockAuthApi.mjs';");

    const studentTransformed = await transformWithOxc(studentSrc, 'StudentOffersPage.jsx');
    const studentCompiledPath = path.join(tempDir, 'StudentOffersPage.mjs');
    fs.writeFileSync(studentCompiledPath, studentTransformed.code, 'utf8');
    const studentMod = await import('file:///' + studentCompiledPath.replace(/\\/g, '/'));
    StudentOffersPage = studentMod.default;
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

  it('T47 TPO UI: Renders Placement Offer Management header and tabs', () => {
    const html = renderToString(React.createElement(TpoOffersPage));
    assert.ok(html.includes('Placement Offer Management'), 'Must render offer management title');
    assert.ok(html.includes('Selected Candidates'), 'Must render selected candidates tab');
    assert.ok(html.includes('Issued Offers'), 'Must render issued offers tab');
  });

  it('T47 TPO UI: Offers table filters include WITHDRAWN status filter support', () => {
    const html = renderToString(React.createElement(TpoOffersPage));
    assert.ok(html.includes('WITHDRAWN'), 'Must support filtering by WITHDRAWN status');
  });

  it('T47 Student UI: Renders Student My Placement Offers with transparency notice', () => {
    const html = renderToString(React.createElement(StudentOffersPage));
    assert.ok(html.includes('My Placement Offers'), 'Must render student offers title');
    assert.ok(html.includes('Compensation Transparency'), 'Must display transparency policy');
  });
});

