import { describe, it, before, after } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { transformWithOxc } from 'vite';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

describe('T42: Placement-Day Operations Board UI Verification', () => {
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  let TpoPlacementBoardPage;
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-placement-board');

  before(async () => {
    if (!fs.existsSync(tempDir)) {
      fs.mkdirSync(tempDir, { recursive: true });
    }

    const boardPagePath = path.resolve(frontendRoot, 'src/routes/TpoPlacementBoardPage.jsx');
    let boardSrc = fs.readFileSync(boardPagePath, 'utf8');
    boardSrc = boardSrc.replace("import './TpoPlacementBoardPage.css';", '// css import omitted for node test');
    boardSrc = boardSrc.replace("from '../api/authApi';", "from '../helpers/mockAuthApi.mjs';");
    boardSrc = boardSrc.replace("from '../hooks/useLiveUpdates';", "from '../helpers/mockLiveUpdates.mjs';");
    boardSrc = boardSrc.replace(
      "import { Link } from 'react-router-dom';",
      "import React from 'react'; const Link = ({children, ...props}) => React.createElement('a', props, children);"
    );

    const boardTransformed = await transformWithOxc(boardSrc, 'TpoPlacementBoardPage.jsx');
    const boardCompiledPath = path.join(tempDir, 'TpoPlacementBoardPage.mjs');
    fs.writeFileSync(boardCompiledPath, boardTransformed.code, 'utf8');
    const boardMod = await import('file:///' + boardCompiledPath.replace(/\\/g, '/'));
    TpoPlacementBoardPage = boardMod.default;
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

  it('T42: Renders Placement-Day Operations Board title and description', () => {
    const html = renderToString(React.createElement(TpoPlacementBoardPage));
    assert.ok(html.includes('Placement-Day Operations Board'), 'Must render board title');
    assert.ok(html.includes('Real-time check-in, queue orchestration'), 'Must render board subtitle');
  });

  it('T42: Renders Drive, Round, Panel, Room and Search filter controls', () => {
    const html = renderToString(React.createElement(TpoPlacementBoardPage));
    assert.ok(html.includes('drive-select'), 'Must render drive selector');
    assert.ok(html.includes('round-select'), 'Must render round selector');
    assert.ok(html.includes('panel-select'), 'Must render panel filter');
    assert.ok(html.includes('room-select'), 'Must render room filter');
    assert.ok(html.includes('candidate-search'), 'Must render search input');
  });

  it('T42: Renders Refresh Board button with accessible ARIA label', () => {
    const html = renderToString(React.createElement(TpoPlacementBoardPage));
    assert.ok(html.includes('Refresh Board'), 'Must render Refresh Board action button');
    assert.ok(html.includes('aria-label="Refresh board"'), 'Must have accessible aria-label');
  });
});
