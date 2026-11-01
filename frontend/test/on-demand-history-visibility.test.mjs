import { test, describe, before, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { transformWithOxc } from 'vite';

describe('On-Demand History Visibility Verification', () => {
  let HistoryViewer;
  let ResultCorrectionModal;
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-history-visibility');

  before(async () => {
    if (!fs.existsSync(tempDir)) fs.mkdirSync(tempDir, { recursive: true });

    // Transform HistoryViewer.jsx
    const hvPath = path.resolve(frontendRoot, 'src/components/HistoryViewer/HistoryViewer.jsx');
    let hvSrc = fs.readFileSync(hvPath, 'utf8');
    hvSrc = hvSrc.replace(/import\s+['"][^'"]+\.css['"];?/g, '// css omitted');
    const hvTransformed = await transformWithOxc(hvSrc, 'HistoryViewer.jsx');
    const hvCompiled = path.join(tempDir, 'HistoryViewer.mjs');
    fs.writeFileSync(hvCompiled, hvTransformed.code, 'utf8');
    const mod1 = await import('file:///' + hvCompiled.replace(/\\/g, '/'));
    HistoryViewer = mod1.default;

    // Transform ResultCorrectionModal.jsx
    const correctionPath = path.resolve(frontendRoot, 'src/components/ResultCorrectionModal.jsx');
    let correctionSrc = fs.readFileSync(correctionPath, 'utf8');
    correctionSrc = correctionSrc.replace(/import\s+['"][^'"]+\.css['"];?/g, '// css omitted');
    const correctionTransformed = await transformWithOxc(correctionSrc, 'ResultCorrectionModal.jsx');
    const correctionCompiled = path.join(tempDir, 'ResultCorrectionModal.mjs');
    fs.writeFileSync(correctionCompiled, correctionTransformed.code, 'utf8');
    const mod2 = await import('file:///' + correctionCompiled.replace(/\\/g, '/'));
    ResultCorrectionModal = mod2.default;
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

  test('HistoryViewer renders collapsed by default with View History button and hidden panel', () => {
    const html = renderToString(
      React.createElement(
        HistoryViewer,
        { title: 'Audit Trail', count: 4 },
        React.createElement('div', { id: 'test-event-1' }, 'Event Details')
      )
    );

    assert.ok(html.includes('View History (4)'), 'Must render View History label with count');
    assert.ok(html.includes('aria-expanded="false"'), 'Toggle must advertise aria-expanded=false when collapsed');
    assert.ok(html.includes('hidden=""') || html.includes('hidden'), 'Content container must be hidden by default');
    assert.ok(html.includes('display:none'), 'Content container must have display:none when collapsed');
  });

  test('HistoryViewer renders expanded with Hide History label when defaultExpanded is true', () => {
    const html = renderToString(
      React.createElement(
        HistoryViewer,
        { title: 'Change Log', defaultExpanded: true },
        React.createElement('div', { id: 'test-event-2' }, 'Visible Log Event')
      )
    );

    assert.ok(html.includes('Hide History'), 'Must render Hide History when expanded');
    assert.ok(html.includes('aria-expanded="true"'), 'Toggle must advertise aria-expanded=true when expanded');
    assert.ok(!html.includes('display:none'), 'Content must not have display:none when expanded');
    assert.ok(html.includes('Visible Log Event'), 'Child historical content must be visible in markup');
  });

  test('HistoryViewer displays loading indicator when loading is true', () => {
    const html = renderToString(
      React.createElement(HistoryViewer, {
        title: 'Async History',
        defaultExpanded: true,
        loading: true,
      })
    );

    assert.ok(html.includes('Loading history records...'), 'Must render loading message');
  });

  test('HistoryViewer displays error message and retry button when error is passed', () => {
    const html = renderToString(
      React.createElement(HistoryViewer, {
        title: 'Failed History',
        defaultExpanded: true,
        error: 'Network timeout loading audit log',
        onRetry: () => {},
      })
    );

    assert.ok(html.includes('Network timeout loading audit log'), 'Must render human-readable error');
    assert.ok(html.includes('Retry'), 'Must render retry button');
  });

  test('ResultCorrectionModal renders history collapsed by default with on-demand toggle button', () => {
    const sampleParticipant = {
      resultId: 101,
      studentName: 'Aarav Sharma',
      qualificationStatus: 'QUALIFIED',
      score: '94',
    };
    const sampleRound = { id: 1, name: 'Technical Round 1' };
    const sampleCorrections = [
      {
        correctionId: 201,
        versionNumber: 2,
        oldStatus: 'REJECTED',
        newStatus: 'QUALIFIED',
        reason: 'Score recalculated',
        requestedByEmail: 'tpo@college.edu',
      },
    ];

    const html = renderToString(
      React.createElement(ResultCorrectionModal, {
        isOpen: true,
        participant: sampleParticipant,
        round: sampleRound,
        corrections: sampleCorrections,
        loadingCorrections: false,
        submitting: false,
        error: '',
      })
    );

    assert.ok(html.includes('Version History &amp; Audit Log'), 'Must render section title');
    assert.ok(html.includes('View History (1)'), 'Must render on-demand View History toggle button');
    assert.ok(html.includes('aria-expanded="false"'), 'Toggle must be aria-expanded=false by default');
    assert.ok(html.includes('id="result-correction-audit-log"'), 'Must have associated content container');
  });

  test('StudentAcademicCorrectionPage enforces on-demand toggle pattern in code', () => {
    const filePath = path.resolve(frontendRoot, 'src/routes/StudentAcademicCorrectionPage.jsx');
    const content = fs.readFileSync(filePath, 'utf8');

    assert.ok(content.includes('showHistory'), 'Must define showHistory state');
    assert.ok(content.includes('btn-history-toggle'), 'Must use btn-history-toggle class');
    assert.ok(content.includes('View History'), 'Must render View History label');
    assert.ok(content.includes('Hide History'), 'Must render Hide History label');
    assert.ok(content.includes('aria-expanded={showHistory}'), 'Must bind aria-expanded to showHistory state');
  });

  test('TpoAnnouncementsPage enforces on-demand toggle pattern in code', () => {
    const filePath = path.resolve(frontendRoot, 'src/routes/TpoAnnouncementsPage.jsx');
    const content = fs.readFileSync(filePath, 'utf8');

    assert.ok(content.includes('showHistory'), 'Must define showHistory state');
    assert.ok(content.includes('btn-history-toggle'), 'Must use btn-history-toggle class');
    assert.ok(content.includes('View History'), 'Must render View History label');
    assert.ok(content.includes('Hide History'), 'Must render Hide History label');
    assert.ok(content.includes('aria-expanded={showHistory}'), 'Must bind aria-expanded to showHistory state');
  });

  test('TpoDriveDraftsPage provides on-demand View and Hide History toggle', () => {
    const filePath = path.resolve(frontendRoot, 'src/routes/TpoDriveDraftsPage.jsx');
    const content = fs.readFileSync(filePath, 'utf8');

    assert.ok(content.includes("historyDriveId === drive.id ? 'Hide History' : 'View History'"), 'Must toggle between Hide and View History');
    assert.ok(content.includes('setHistoryDriveId(null)'), 'Must collapse history on second click');
    assert.ok(content.includes('aria-expanded={historyDriveId === drive.id}'), 'Must set aria-expanded state');
  });

  test('TpoFailedWorkQueuePage provides on-demand resolution history toggle for resolved items', () => {
    const filePath = path.resolve(frontendRoot, 'src/routes/TpoFailedWorkQueuePage.jsx');
    const content = fs.readFileSync(filePath, 'utf8');

    assert.ok(content.includes('expandedHistoryId'), 'Must define expandedHistoryId state');
    assert.ok(content.includes("expandedHistoryId === issue.id ? 'Hide History' : 'View History'"), 'Must toggle between Hide and View History');
    assert.ok(content.includes('aria-expanded={expandedHistoryId === issue.id}'), 'Must set aria-expanded state');
  });

  test('StudentApplicationsPage and TpoApplicantsPage use View History label for audit history', () => {
    const studentAppPath = path.resolve(frontendRoot, 'src/routes/StudentApplicationsPage.jsx');
    const studentAppContent = fs.readFileSync(studentAppPath, 'utf8');
    assert.ok(studentAppContent.includes('View History'), 'Student applications cards must use View History label');
    assert.ok(studentAppContent.includes('showModalAuditHistory'), 'Audit events in modal must use on-demand toggle');

    const tpoAppPath = path.resolve(frontendRoot, 'src/routes/TpoApplicantsPage.jsx');
    const tpoAppContent = fs.readFileSync(tpoAppPath, 'utf8');
    assert.ok(tpoAppContent.includes('View History'), 'TPO applicants table and cards must use View History label');
  });

  test('Offer pages use View History label for revision history actions', () => {
    const studentOffersPath = path.resolve(frontendRoot, 'src/routes/StudentOffersPage.jsx');
    const studentOffersContent = fs.readFileSync(studentOffersPath, 'utf8');
    assert.ok(studentOffersContent.includes('View History'), 'Student offer cards must use View History label');

    const tpoOffersPath = path.resolve(frontendRoot, 'src/routes/TpoOffersPage.jsx');
    const tpoOffersContent = fs.readFileSync(tpoOffersPath, 'utf8');
    assert.ok(tpoOffersContent.includes('title="View History"'), 'TPO offers actions must provide View History title');
  });
});
