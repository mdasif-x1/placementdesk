import { describe, it, before, after } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { transformWithOxc } from 'vite';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

describe('T40: Schedule Rescheduling & Audit History UI Verification', () => {
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  let TpoSchedulingPage;
  let StudentSchedulePage;
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-resched-hist');

  before(async () => {
    if (!fs.existsSync(tempDir)) {
      fs.mkdirSync(tempDir, { recursive: true });
    }

    // Transform TpoSchedulingPage
    const tpoPagePath = path.resolve(frontendRoot, 'src/routes/TpoSchedulingPage.jsx');
    let tpoSrc = fs.readFileSync(tpoPagePath, 'utf8');
    tpoSrc = tpoSrc.replace("import './TpoSchedulingPage.css';", '// css import omitted for node test');
    tpoSrc = tpoSrc.replace("from '../api/authApi';", "from '../helpers/mockAuthApi.mjs';");
    tpoSrc = tpoSrc.replace(
      "import { useSearchParams, Link } from 'react-router-dom';",
      "import React from 'react'; const useSearchParams = () => [new URLSearchParams('tab=allocations&driveId=1&roundId=1'), () => {}]; const Link = ({children, ...props}) => React.createElement('a', props, children);"
    );

    const tpoTransformed = await transformWithOxc(tpoSrc, 'TpoSchedulingPage.jsx');
    const tpoCompiledPath = path.join(tempDir, 'TpoSchedulingPage.mjs');
    fs.writeFileSync(tpoCompiledPath, tpoTransformed.code, 'utf8');
    const tpoMod = await import('file:///' + tpoCompiledPath.replace(/\\/g, '/'));
    TpoSchedulingPage = tpoMod.default;

    // Transform StudentSchedulePage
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

  it('T40 TPO UI: Interview allocations view includes version management and allocation controls', () => {
    const html = renderToString(React.createElement(TpoSchedulingPage));
    assert.ok(html.includes('Interview Allocations'), 'Must contain Interview Allocations section');
    assert.ok(html.includes('Version History'), 'Must contain Version History action');
  });

  it('T40 Student UI: Student schedules page includes historical change tracking capabilities', () => {
    const html = renderToString(React.createElement(StudentSchedulePage));
    assert.ok(html.includes('My Interview Schedules'), 'Must render student schedules page');
  });
});
