import { describe, it, before, after } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { MemoryRouter } from 'react-router-dom';
import { transformWithOxc } from 'vite';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

describe('T48: Drive Completion & Cross-Module Reconciliation UI Verification', () => {
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  let TpoDriveDraftsPage;
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-drive-completion');

  before(async () => {
    if (!fs.existsSync(tempDir)) {
      fs.mkdirSync(tempDir, { recursive: true });
    }

    const draftsPath = path.resolve(frontendRoot, 'src/routes/TpoDriveDraftsPage.jsx');
    let draftsSrc = fs.readFileSync(draftsPath, 'utf8');
    draftsSrc = draftsSrc.replace("import './TpoDriveDraftsPage.css';", '// css omitted for node test');
    draftsSrc = draftsSrc.replace("from '../api/authApi';", "from '../helpers/mockAuthApi.mjs';");
    draftsSrc = draftsSrc.replace("from '../hooks/useModalFocus';", "from '../../src/hooks/useModalFocus.js';");

    const draftsTransformed = await transformWithOxc(draftsSrc, 'TpoDriveDraftsPage.jsx');
    const draftsCompiledPath = path.join(tempDir, 'TpoDriveDraftsPage.mjs');
    fs.writeFileSync(draftsCompiledPath, draftsTransformed.code, 'utf8');
    const draftsMod = await import('file:///' + draftsCompiledPath.replace(/\\/g, '/'));
    TpoDriveDraftsPage = draftsMod.default;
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

  it('T48 TPO UI: Renders Drive Administration page header and draft creation sections', () => {
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        null,
        React.createElement(TpoDriveDraftsPage)
      )
    );
    assert.ok(html.includes('Placement drive management'), 'Must render placement drive management header');
    assert.ok(html.includes('Saved drafts'), 'Must render saved drafts heading');
  });

  it('T48 TPO UI: Renders published drives lifecycle management section', () => {
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        null,
        React.createElement(TpoDriveDraftsPage)
      )
    );
    assert.ok(html.includes('Drive lifecycle'), 'Must render drive lifecycle section');
    assert.ok(html.includes('COMPLETED'), 'Must include COMPLETED status in lifecycle filters');
  });

  it('T48 TPO UI: Renders search and company filter controls for drives', () => {
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        null,
        React.createElement(TpoDriveDraftsPage)
      )
    );
    assert.ok(html.includes('Filter by company'), 'Must render company filter');
    assert.ok(html.includes('Search drafts'), 'Must render search drafts filter');
  });
});
