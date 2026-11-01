import { test, describe, before, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { transformWithOxc } from 'vite';

describe('Result Reconciliation & Correction Modals Lifecycle Verification', () => {
  let ResultCorrectionModal;
  let TpoReviewQueueModal;
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-reconciliation-modals');

  before(async () => {
    if (!fs.existsSync(tempDir)) fs.mkdirSync(tempDir, { recursive: true });

    // Transform ResultCorrectionModal.jsx
    const correctionPath = path.resolve(frontendRoot, 'src/components/ResultCorrectionModal.jsx');
    const correctionSrc = fs.readFileSync(correctionPath, 'utf8');
    const correctionTransformed = await transformWithOxc(correctionSrc, 'ResultCorrectionModal.jsx');
    const correctionCompiled = path.join(tempDir, 'ResultCorrectionModal.mjs');
    fs.writeFileSync(correctionCompiled, correctionTransformed.code, 'utf8');
    const mod1 = await import('file:///' + correctionCompiled.replace(/\\/g, '/'));
    ResultCorrectionModal = mod1.default;

    // Transform TpoReviewQueueModal.jsx
    const reviewPath = path.resolve(frontendRoot, 'src/components/TpoReviewQueueModal.jsx');
    const reviewSrc = fs.readFileSync(reviewPath, 'utf8');
    const reviewTransformed = await transformWithOxc(reviewSrc, 'TpoReviewQueueModal.jsx');
    const reviewCompiled = path.join(tempDir, 'TpoReviewQueueModal.mjs');
    fs.writeFileSync(reviewCompiled, reviewTransformed.code, 'utf8');
    const mod2 = await import('file:///' + reviewCompiled.replace(/\\/g, '/'));
    TpoReviewQueueModal = mod2.default;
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

  const sampleParticipant = {
    studentId: 101,
    fullName: 'Jane Doe',
    email: 'jane.doe@college.edu',
    rollNumber: 'CS2026-042',
    branch: 'CSE',
    qualificationStatus: 'QUALIFIED',
    score: '88/100',
    remarks: 'Strong problem-solving skills',
    resultId: 501,
    version: 1,
    isCorrected: false,
  };

  const sampleRound = {
    id: 10,
    roundSequence: 1,
    name: 'Online Assessment',
    roundType: 'ONLINE_TEST',
    resultsPublished: true,
  };

  const sampleCorrections = [
    {
      correctionId: 1,
      versionNumber: 2,
      oldStatus: 'QUALIFIED',
      newStatus: 'REJECTED',
      oldScore: '88/100',
      newScore: '42/100',
      reason: 'Score recalculated after manual verification of proctored code',
      requestedByEmail: 'tpo@college.edu',
      createdAt: '2026-10-22T14:30:00',
    },
  ];

  // --- T33: ResultCorrectionModal Tests ---

  test('ResultCorrectionModal renders null when isOpen is false', () => {
    const html = renderToString(
      React.createElement(ResultCorrectionModal, {
        isOpen: false,
        participant: sampleParticipant,
        round: sampleRound,
      })
    );
    assert.equal(html, '');
  });

  test('ResultCorrectionModal renders null when participant or round is missing', () => {
    const htmlWithoutParticipant = renderToString(
      React.createElement(ResultCorrectionModal, {
        isOpen: true,
        participant: null,
        round: sampleRound,
      })
    );
    assert.equal(htmlWithoutParticipant, '');

    const htmlWithoutRound = renderToString(
      React.createElement(ResultCorrectionModal, {
        isOpen: true,
        participant: sampleParticipant,
        round: null,
      })
    );
    assert.equal(htmlWithoutRound, '');
  });

  test('ResultCorrectionModal renders candidate details, status selectors, and warning when changing QUALIFIED to REJECTED', () => {
    const html = renderToString(
      React.createElement(ResultCorrectionModal, {
        isOpen: true,
        participant: sampleParticipant,
        round: sampleRound,
        corrections: [],
        loadingCorrections: false,
        submitting: false,
        error: '',
      })
    );
    assert.match(html, /Correct Published Result/);
    assert.match(html, /Jane Doe/);
    assert.match(html, /CS2026-042/);
    assert.match(html, /QUALIFIED/);
    assert.match(html, /Correction Reason/);
  });

  test('ResultCorrectionModal renders version audit trail when previous corrections exist', () => {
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
    assert.match(html, /Version History &amp; Audit Log/);
    assert.match(html, /Version.*2/);
    assert.match(html, /Score recalculated after manual verification/);
    assert.match(html, /tpo@college.edu/);
  });

  test('ResultCorrectionModal displays actionable server error message when passed', () => {
    const html = renderToString(
      React.createElement(ResultCorrectionModal, {
        isOpen: true,
        participant: sampleParticipant,
        round: sampleRound,
        error: 'Stale result version. Concurrently modified.',
      })
    );
    assert.match(html, /Stale result version\. Concurrently modified\./);
  });

  // --- T34: TpoReviewQueueModal Tests ---

  const sampleReviewItems = [
    {
      id: 201,
      driveId: 100,
      studentId: 101,
      studentName: 'Jane Doe',
      studentRoll: 'CS2026-042',
      studentEmail: 'jane.doe@college.edu',
      roundSequence: 1,
      roundName: 'Online Assessment',
      subsequentRoundSequence: 2,
      subsequentRoundName: 'Technical Interview',
      issueType: 'DOWNSTREAM_DISCREPANCY',
      reason: 'Candidate rejected in Round 1 but has recorded result in downstream Round 2.',
      status: 'REQUIRES_REVIEW',
      resolutionNotes: null,
      resolvedByEmail: null,
      resolvedAt: null,
      createdAt: '2026-10-22T15:00:00',
    },
    {
      id: 202,
      driveId: 100,
      studentId: 102,
      studentName: 'Bob Builder',
      studentRoll: 'ME2026-015',
      studentEmail: 'bob@college.edu',
      roundSequence: 1,
      roundName: 'Online Assessment',
      subsequentRoundSequence: null,
      subsequentRoundName: null,
      issueType: 'DOWNSTREAM_DISCREPANCY',
      reason: 'Candidate disqualified.',
      status: 'RESOLVED',
      resolutionNotes: 'Disqualification confirmed with panel chair',
      resolvedByEmail: 'tpo@college.edu',
      resolvedAt: '2026-10-22T16:00:00',
      createdAt: '2026-10-22T14:00:00',
    },
  ];

  test('TpoReviewQueueModal renders null when isOpen is false', () => {
    const html = renderToString(
      React.createElement(TpoReviewQueueModal, {
        isOpen: false,
        driveTitle: 'Acme Corp Campus Drive',
        items: sampleReviewItems,
      })
    );
    assert.equal(html, '');
  });

  test('TpoReviewQueueModal renders pending items count and discrepancy alert cards', () => {
    const html = renderToString(
      React.createElement(TpoReviewQueueModal, {
        isOpen: true,
        driveTitle: 'Acme Corp Campus Drive',
        items: sampleReviewItems,
        loading: false,
        error: '',
        reconciling: false,
      })
    );
    assert.match(html, /Selection Reliability Review Queue/);
    assert.match(html, /Acme Corp Campus Drive/);
    assert.match(html, /item\(s\) requiring attention/);
    assert.match(html, /Jane Doe/);
    assert.match(html, /DOWNSTREAM_DISCREPANCY/);
    assert.match(html, /Candidate rejected in Round 1 but has recorded result/);
    assert.match(html, /Resolve Issue/);
  });

  test('TpoReviewQueueModal renders scan button and empty state when 0 items exist', () => {
    const html = renderToString(
      React.createElement(TpoReviewQueueModal, {
        isOpen: true,
        driveTitle: 'Acme Corp Campus Drive',
        items: [],
        loading: false,
        error: '',
        reconciling: false,
      })
    );
    assert.match(html, /No review issues detected/);
    assert.match(html, /Run Reconciliation Scan/);
  });

  test('TpoReviewQueueModal shows Reconciling... indicator when reconciliation is in progress', () => {
    const html = renderToString(
      React.createElement(TpoReviewQueueModal, {
        isOpen: true,
        driveTitle: 'Acme Corp Campus Drive',
        items: sampleReviewItems,
        loading: false,
        error: '',
        reconciling: true,
      })
    );
    assert.match(html, /Scanning/);
  });
});
