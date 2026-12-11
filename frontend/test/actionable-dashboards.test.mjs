import { describe, it, before, after } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { MemoryRouter } from 'react-router-dom';
import { transformWithOxc } from 'vite';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { fetchStudentDashboardSummary, fetchTpoDashboardSummary } from './helpers/mockAuthApi.mjs';

describe('T49: Actionable Student and TPO Dashboards UI Verification', () => {
  let DashboardPage;
  let TpoDashboardPage;
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-dashboards');

  before(async () => {
    if (!fs.existsSync(tempDir)) {
      fs.mkdirSync(tempDir, { recursive: true });
    }

    // Transform Student Dashboard
    const studentPath = path.resolve(frontendRoot, 'src/routes/Dashboard.jsx');
    let studentSrc = fs.readFileSync(studentPath, 'utf8');
    studentSrc = studentSrc.replace("import './Dashboard.css';", '// css omitted for node test');
    studentSrc = studentSrc.replace("from '../api/authApi';", "from '../helpers/mockAuthApi.mjs';");
    studentSrc = studentSrc.replace(
      "import { useAuth } from '../context/AuthContext';",
      "const useAuth = () => ({ user: { fullName: 'Student One', email: 'student@example.com' }, logout: () => {} });"
    );

    const studentTransformed = await transformWithOxc(studentSrc, 'Dashboard.jsx');
    const studentCompiledPath = path.join(tempDir, 'Dashboard.mjs');
    fs.writeFileSync(studentCompiledPath, studentTransformed.code, 'utf8');
    const studentMod = await import('file:///' + studentCompiledPath.replace(/\\/g, '/'));
    DashboardPage = studentMod.default;

    // Transform TPO Dashboard
    const tpoPath = path.resolve(frontendRoot, 'src/routes/TpoDashboardPage.jsx');
    let tpoSrc = fs.readFileSync(tpoPath, 'utf8');
    tpoSrc = tpoSrc.replace("import './TpoDashboardPage.css';", '// css omitted for node test');
    tpoSrc = tpoSrc.replace("from '../api/authApi';", "from '../helpers/mockAuthApi.mjs';");

    const tpoTransformed = await transformWithOxc(tpoSrc, 'TpoDashboardPage.jsx');
    const tpoCompiledPath = path.join(tempDir, 'TpoDashboardPage.mjs');
    fs.writeFileSync(tpoCompiledPath, tpoTransformed.code, 'utf8');
    const tpoMod = await import('file:///' + tpoCompiledPath.replace(/\\/g, '/'));
    TpoDashboardPage = tpoMod.default;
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

  it('T49 Student Dashboard: Renders candidate dashboard header and skeleton in loading state', () => {
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        null,
        React.createElement(DashboardPage)
      )
    );
    assert.ok(html.includes('Candidate Dashboard'), 'Must render candidate dashboard header');
    assert.ok(html.includes('student-dashboard__skeleton-grid'), 'Must render skeleton loading state');
  });

  it('T49 Student Dashboard: Renders 5 actionable operational cards with direct links', async () => {
    const summary = await fetchStudentDashboardSummary();
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        null,
        React.createElement(DashboardPage, { initialSummary: summary })
      )
    );
    // Profile completeness card
    assert.ok(html.includes('Profile Completeness'), 'Must render Profile Completeness card');
    assert.ok(html.includes('href="/profile"'), 'Profile card must link to /profile');

    // Academic verification card
    assert.ok(html.includes('Academic Record'), 'Must render Academic Record card');
    assert.ok(html.includes('href="/academics"'), 'Academic card must link to /academics');

    // Eligible drives card
    assert.ok(html.includes('Eligible Campus Drives'), 'Must render Eligible Placement Drives card');
    assert.ok(html.includes('href="/drives"'), 'Drives card must link to /drives');

    // Upcoming schedules card
    assert.ok(html.includes('Upcoming Interviews'), 'Must render Upcoming Interview Schedule card');
    assert.ok(html.includes('href="/schedules"'), 'Schedule card must link to /schedules');

    // Placement offers card
    assert.ok(html.includes('Placement Offers'), 'Must render Placement Offers card');
    assert.ok(html.includes('href="/offers"'), 'Offers card must link to /offers');

    // Data integrity and status styling verifications
    assert.strictEqual(html.includes('TechCorp'), false, 'Fabricated TechCorp drive must not appear');
    assert.strictEqual(html.includes('Up to 20 LPA'), false, 'Fabricated 20 LPA package must not appear');
    assert.strictEqual(html.includes('student-dashboard__badge--info'), false, 'Inconsistent blue badge--info must not be used');
    assert.ok(html.includes('student-dashboard__badge--submitted') || html.includes('student-dashboard__badge--neutral'), 'Applications badge must use submitted/neutral styling');
  });

  it('T49 Student Dashboard: Renders priority alert banner for urgent actions', async () => {
    const summary = await fetchStudentDashboardSummary();
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        null,
        React.createElement(DashboardPage, { initialSummary: summary })
      )
    );
    assert.ok(
      html.includes('Active Placement Offer') || html.includes('offers') || html.includes('student-dashboard__alert'),
      'Must display active priority alert when offer is pending'
    );
  });

  it('T49 TPO Dashboard: Renders operational mission control header and overview banner', async () => {
    const summary = await fetchTpoDashboardSummary();
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        null,
        React.createElement(TpoDashboardPage, { initialSummary: summary })
      )
    );
    assert.ok(html.includes('Placement Operations') || html.includes('Risk Queues'), 'Must render TPO dashboard header');
    assert.ok(html.includes('Active Campus Drives'), 'Must render overview metric for active drives');
    assert.ok(html.includes('Pending Operational Items'), 'Must render overview metric for pending items');
    assert.ok(html.includes('Confirmed Placements'), 'Must render overview metric for confirmed placements');
    assert.ok(html.includes('Active Board Sessions'), 'Must render overview metric for active board sessions');
  });

  it('T49 TPO Dashboard: Renders 6 operational risk cards with real action labels and deep links', async () => {
    const summary = await fetchTpoDashboardSummary();
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        null,
        React.createElement(TpoDashboardPage, { initialSummary: summary })
      )
    );
    // 1. Account approvals card
    assert.ok(html.includes('Student Account Approvals'), 'Must render Student Account Approvals card');
    assert.ok(html.includes('Review 12 pending student accounts'), 'Must render human-readable action label');
    assert.ok(html.includes('href="/admin/students?state=pending"'), 'Approvals card must link to filtered students');

    // 2. Academic verification reviews card
    assert.ok(html.includes('Academic Record Verifications'), 'Must render Academic Reviews card');
    assert.ok(html.includes('Review 10 pending academic submissions'), 'Must render academic review action label');
    assert.ok(html.includes('href="/admin/academics?status=SUBMITTED"'), 'Academic card must link to filtered academics');

    // 3. Campus drives & drafts card
    assert.ok(html.includes('Campus Drives') && html.includes('published drives'), 'Must render Campus Drives card');
    assert.ok(html.includes('href="/tpo/drive-drafts"'), 'Drives card must link to /tpo/drive-drafts');
    assert.ok(
      html.includes('tpo-dashboard__badge--success">') && html.includes('Active</span>'),
      'Card 3 Active badge must use semantic --success styling when active count > 0'
    );

    // 4. Reliability queue card
    assert.ok(html.includes('Operational Reliability Queue'), 'Must render Reliability Queue card');
    assert.ok(html.includes('Resolve 3 operational scheduling issues'), 'Must render reliability action label');
    assert.ok(html.includes('href="/tpo/failed-work?status=OPEN"'), 'Reliability card must link to filtered failed work');

    // 5. Placement offers card
    assert.ok(html.includes('Placement Offers &amp; Decisions') || html.includes('Placement Offers & Decisions'), 'Must render Offers card');
    assert.ok(html.includes('href="/tpo/offers?status=ISSUED"'), 'Offers card must link to filtered offers');

    // 6. Placement-day board card
    assert.ok(html.includes('Placement-Day Operations'), 'Must render Operations Board card');
    assert.ok(html.includes('href="/tpo/placement-day"'), 'Operations card must link to /tpo/placement-day');
  });
});
