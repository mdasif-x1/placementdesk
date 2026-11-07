import { describe, it, before, after } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { transformWithOxc } from 'vite';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

describe('T45: Placement Offer Issuance UI Verification', () => {
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  let TpoOffersPage;
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-offer-issuance');

  before(async () => {
    if (!fs.existsSync(tempDir)) {
      fs.mkdirSync(tempDir, { recursive: true });
    }

    const pagePath = path.resolve(frontendRoot, 'src/routes/TpoOffersPage.jsx');
    let pageSrc = fs.readFileSync(pagePath, 'utf8');
    pageSrc = pageSrc.replace("import './TpoOffersPage.css';", '// css omitted for node test');
    pageSrc = pageSrc.replace("from '../api/authApi';", "from '../helpers/mockAuthApi.mjs';");

    const pageTransformed = await transformWithOxc(pageSrc, 'TpoOffersPage.jsx');
    const pageCompiledPath = path.join(tempDir, 'TpoOffersPage.mjs');
    fs.writeFileSync(pageCompiledPath, pageTransformed.code, 'utf8');
    const pageMod = await import('file:///' + pageCompiledPath.replace(/\\/g, '/'));
    TpoOffersPage = pageMod.default;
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

  it('T45: Renders Placement Offer Management page title and description', () => {
    const html = renderToString(React.createElement(TpoOffersPage));
    assert.ok(html.includes('Placement Offer Management'), 'Must render page title');
    assert.strictEqual(
      html.includes('Manage candidate offers, revisions, and responses.'),
      true,
      'Must render exact required description'
    );
    assert.strictEqual(
      html.includes('Issue formal offers to candidates who cleared final evaluation rounds'),
      false,
      'Obsolete description must not be present'
    );
  });

  it('T45: Renders drive selector and tab switches for candidates and issued offers', () => {
    const html = renderToString(React.createElement(TpoOffersPage));
    assert.ok(html.includes('drive-select'), 'Must render drive selector');
    assert.ok(html.includes('Selected Candidates'), 'Must render Selected Candidates tab');
    assert.ok(html.includes('Issued Offers'), 'Must render Issued Offers tab');
  });

  it('T45: Displays Compensation Transparency policy banner (informational non-blocker)', () => {
    const html = renderToString(React.createElement(TpoOffersPage));
    assert.ok(html.includes('Compensation Transparency Policy'), 'Must render policy banner');
    assert.ok(html.includes('purely informational'), 'Must state CTC is purely informational');
    assert.ok(html.includes('block student placement eligibility'), 'Must state CTC does not block student eligibility');
  });

  it('T45: Renders search input, status filter and refresh action button', () => {
    const html = renderToString(React.createElement(TpoOffersPage));
    assert.ok(html.includes('Search by student name or roll number'), 'Must render search bar');
    assert.ok(html.includes('status-select'), 'Must render status filter dropdown');
    assert.ok(html.includes('btn-refresh'), 'Must render refresh button');
  });
});
