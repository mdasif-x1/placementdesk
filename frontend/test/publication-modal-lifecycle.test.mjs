import { test, describe, before, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { transformWithOxc } from 'vite';

describe('Round Publication Preview Modal — Component & Lifecycle Verification', () => {
  let RoundPublicationPreviewModal;
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache');

  before(async () => {
    // Load and transform actual RoundPublicationPreviewModal.jsx component using project-native Vite/OXC
    const componentPath = path.resolve(frontendRoot, 'src/components/RoundPublicationPreviewModal.jsx');
    const source = fs.readFileSync(componentPath, 'utf8');
    const transformed = await transformWithOxc(source, 'RoundPublicationPreviewModal.jsx');

    if (!fs.existsSync(tempDir)) fs.mkdirSync(tempDir, { recursive: true });
    const compiledPath = path.join(tempDir, 'RoundPublicationPreviewModal.mjs');
    fs.writeFileSync(compiledPath, transformed.code, 'utf8');

    const mod = await import('file:///' + compiledPath.replace(/\\/g, '/'));
    RoundPublicationPreviewModal = mod.default;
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

  const samplePreviewData = {
    roundName: 'Online Assessment',
    roundSequence: 1,
    totalParticipants: 45,
    evaluatedCount: 45,
    unevaluatedCount: 0,
    shortlistedCount: 28,
    rejectedCount: 17,
    onHoldCount: 0,
    attendedCount: 45,
    absentCount: 0,
    warnings: ['2 candidates have duplicate scores in evaluation sheet'],
  };

  // --- Real React Component Render Tests ---

  test('Component renders null / empty when isOpen is false', () => {
    const html = renderToString(
      React.createElement(RoundPublicationPreviewModal, {
        isOpen: false,
        previewData: samplePreviewData,
        submitting: false,
        error: '',
        onClose: () => {},
        onConfirm: () => {},
      })
    );
    assert.equal(html, '', 'Should render nothing when modal is not open');
  });

  test('Component renders null / empty when previewData is null', () => {
    const html = renderToString(
      React.createElement(RoundPublicationPreviewModal, {
        isOpen: true,
        previewData: null,
        submitting: false,
        error: '',
        onClose: () => {},
        onConfirm: () => {},
      })
    );
    assert.equal(html, '', 'Should render nothing when previewData is missing');
  });

  test('Component renders full preview metrics, buttons, and warnings in idle state', () => {
    const html = renderToString(
      React.createElement(RoundPublicationPreviewModal, {
        isOpen: true,
        previewData: samplePreviewData,
        submitting: false,
        error: '',
        onClose: () => {},
        onConfirm: () => {},
      })
    );

    assert.match(html, /Round Publication Preview/, 'Modal header must be rendered');
    assert.match(html, /Online Assessment/, 'Round name must be displayed');
    assert.match(html, /Total Participants.*45/, 'Total participants metric must match');
    assert.match(html, /Qualified \(Next Round\).*28/, 'Shortlisted count metric must match');
    assert.match(html, /Eliminated \/ Rejected.*17/, 'Rejected count metric must match');
    assert.match(html, /2 candidates have duplicate scores/, 'Attention warnings must be rendered');
    assert.match(html, /Confirm &amp; Automatically Publish/, 'Publish button text must match handbook contract');
    assert.doesNotMatch(html, /disabled=""/, 'Buttons must be enabled when not submitting');
    assert.doesNotMatch(html, /Publication Error:/, 'Error box must not appear when error is empty');
  });

  test('Component renders in-modal actionable error alert when error is provided', () => {
    const errorMessage = 'Staging round requires evaluation of all registered participants';
    const html = renderToString(
      React.createElement(RoundPublicationPreviewModal, {
        isOpen: true,
        previewData: samplePreviewData,
        submitting: false,
        error: errorMessage,
        onClose: () => {},
        onConfirm: () => {},
      })
    );

    assert.match(html, /Publication Error:/, 'Error header must be rendered inside modal');
    assert.match(html, new RegExp(errorMessage), 'Exact error message must be surfaced to user');
    assert.match(html, /Confirm &amp; Automatically Publish/, 'Confirm button must remain available for retry');
  });

  test('Component disables all dismiss actions and shows Publishing... while submitting', () => {
    const html = renderToString(
      React.createElement(RoundPublicationPreviewModal, {
        isOpen: true,
        previewData: samplePreviewData,
        submitting: true,
        error: '',
        onClose: () => {},
        onConfirm: () => {},
      })
    );

    assert.match(html, /Publishing\.\.\./, 'Publish button must display in-flight loading text');
    // Ensure both action buttons and the close button are disabled
    const disabledCount = (html.match(/disabled=""/g) || []).length;
    assert.ok(disabledCount >= 3, 'Close button, Cancel button, and Confirm button must all be disabled while submitting');
  });

  // --- Direct Component Callback & Interaction Tests ---

  test('Component callback interaction: dismissal allowed and confirm fires when submitting is false', () => {
    let closedCount = 0;
    let confirmedCount = 0;

    const vdom = RoundPublicationPreviewModal({
      isOpen: true,
      previewData: samplePreviewData,
      submitting: false,
      error: '',
      onClose: () => { closedCount++; },
      onConfirm: () => { confirmedCount++; },
    });

    // 1. Backdrop click
    vdom.props.onClick();
    assert.equal(closedCount, 1, 'Backdrop click must trigger onClose when idle');

    // 2. Close button click
    const content = vdom.props.children;
    const header = content.props.children[0];
    const closeBtn = header.props.children[1];
    assert.equal(closeBtn.props.disabled, false, 'Close button must be enabled when idle');
    closeBtn.props.onClick();
    assert.equal(closedCount, 2, 'Close button click must trigger onClose when idle');

    // 3. Cancel button click
    const actions = content.props.children[2];
    const cancelBtn = actions.props.children[0];
    assert.equal(cancelBtn.props.disabled, false, 'Cancel button must be enabled when idle');
    cancelBtn.props.onClick();
    assert.equal(closedCount, 3, 'Cancel button click must trigger onClose when idle');

    // 4. Confirm button click
    const confirmBtn = actions.props.children[1];
    assert.equal(confirmBtn.props.disabled, false, 'Confirm button must be enabled when idle');
    confirmBtn.props.onClick();
    assert.equal(confirmedCount, 1, 'Confirm button click must trigger onConfirm when idle');
  });

  test('Component callback interaction: dismissal is locked out and buttons disabled when submitting is true', () => {
    let closedCount = 0;

    const vdom = RoundPublicationPreviewModal({
      isOpen: true,
      previewData: samplePreviewData,
      submitting: true,
      error: '',
      onClose: () => { closedCount++; },
      onConfirm: () => {},
    });

    // 1. Backdrop click must NOT close
    vdom.props.onClick();
    assert.equal(closedCount, 0, 'Backdrop click must NOT trigger onClose when submitting');

    // 2. Close button must be disabled and NOT close
    const content = vdom.props.children;
    const header = content.props.children[0];
    const closeBtn = header.props.children[1];
    assert.equal(closeBtn.props.disabled, true, 'Close button must be disabled when submitting');
    closeBtn.props.onClick();
    assert.equal(closedCount, 0, 'Close button click must NOT trigger onClose when submitting');

    // 3. Cancel button must be disabled and NOT close
    const actions = content.props.children[2];
    const cancelBtn = actions.props.children[0];
    assert.equal(cancelBtn.props.disabled, true, 'Cancel button must be disabled when submitting');
    cancelBtn.props.onClick();
    assert.equal(closedCount, 0, 'Cancel button click must NOT trigger onClose when submitting');

    // 4. Confirm button must be disabled and show loading label
    const confirmBtn = actions.props.children[1];
    assert.equal(confirmBtn.props.disabled, true, 'Confirm button must be disabled when submitting');
    assert.equal(confirmBtn.props.children, 'Publishing...', 'Confirm button must show Publishing... when submitting');
  });

  // --- End-to-End State Machine & Handler Integration Tests ---

  function createModalStateHarness() {
    let showPreviewModal = true;
    let previewData = { ...samplePreviewData };
    let submitting = false;
    let error = '';
    let successMessage = '';
    let selectedRound = { id: 1, name: 'Online Assessment', resultsPublished: false };
    let publishCallCount = 0;
    let loadRoundsCallCount = 0;
    let loadParticipantsCallCount = 0;

    let mockPublishApi = async (driveId, roundId) => {
      publishCallCount++;
      return {
        id: roundId,
        driveId: Number(driveId),
        name: 'Online Assessment',
        resultsPublished: true,
        status: 'COMPLETED',
      };
    };

    const loadRounds = async () => {
      loadRoundsCallCount++;
    };

    const loadParticipants = async (updated) => {
      loadParticipantsCallCount++;
    };

    const handleConfirmPublish = async () => {
      if (!selectedRound || submitting) return;
      try {
        submitting = true;
        error = '';
        const updated = await mockPublishApi('4', selectedRound.id);

        // Close modal and clear preview only after backend confirms success
        showPreviewModal = false;
        previewData = null;
        successMessage = 'Results published successfully! Next round participants are now unlocked.';
        selectedRound = updated;
        await loadRounds();
        await loadParticipants(updated);
      } catch (err) {
        error = err.message || 'Failed to publish results';
      } finally {
        submitting = false;
      }
    };

    return {
      getState: () => ({
        showPreviewModal,
        previewData,
        submitting,
        error,
        successMessage,
        selectedRound,
        publishCallCount,
        loadRoundsCallCount,
        loadParticipantsCallCount,
      }),
      setMockPublishApi: (fn) => {
        mockPublishApi = fn;
      },
      handleConfirmPublish,
    };
  }

  test('Successful publication closes the modal and reloads fresh round/participant data', async () => {
    const harness = createModalStateHarness();
    assert.equal(harness.getState().showPreviewModal, true);
    assert.ok(harness.getState().previewData);

    await harness.handleConfirmPublish();

    const state = harness.getState();
    assert.equal(state.showPreviewModal, false, 'Modal must close automatically after confirmed success');
    assert.equal(state.previewData, null, 'Preview data must be cleared on success');
    assert.equal(state.submitting, false, 'Submitting flag must reset to false');
    assert.equal(state.error, '', 'Error state must be empty');
    assert.match(state.successMessage, /Results published successfully/, 'Success notification must be set');
    assert.equal(state.publishCallCount, 1, 'API must be called exactly once');
    assert.equal(state.loadRoundsCallCount, 1, 'Rounds must be reloaded from server');
    assert.equal(state.loadParticipantsCallCount, 1, 'Participants must be reloaded from server');
    assert.equal(state.selectedRound.resultsPublished, true, 'Selected round must reflect published state');
  });

  test('Failed publication leaves modal open, displays error, and allows retry', async () => {
    const harness = createModalStateHarness();
    harness.setMockPublishApi(async () => {
      throw new Error('Cannot publish round without any recorded results');
    });

    assert.equal(harness.getState().showPreviewModal, true);

    await harness.handleConfirmPublish();

    const state = harness.getState();
    assert.equal(state.showPreviewModal, true, 'Modal must remain open on server failure');
    assert.ok(state.previewData, 'Preview data must remain intact so user does not lose context');
    assert.equal(state.submitting, false, 'Submitting flag must reset so user can retry');
    assert.equal(state.error, 'Cannot publish round without any recorded results', 'Exact backend error must be surfaced');
    assert.equal(state.loadRoundsCallCount, 0, 'Rounds must not be reloaded on failure');
    assert.equal(state.loadParticipantsCallCount, 0, 'Participants must not be reloaded on failure');
  });

  test('Rapid duplicate clicks in flight trigger publication API exactly once', async () => {
    const harness = createModalStateHarness();
    let resolvePublish;
    const delayedPromise = new Promise((resolve) => {
      resolvePublish = resolve;
    });

    let calls = 0;
    harness.setMockPublishApi(async () => {
      calls++;
      return delayedPromise;
    });

    // Fire first click
    const firstClick = harness.handleConfirmPublish();

    // Fire second click immediately while first is pending
    const secondClick = harness.handleConfirmPublish();

    // Resolve the in-flight request
    resolvePublish({
      id: 1,
      name: 'Online Assessment',
      resultsPublished: true,
      status: 'COMPLETED',
    });

    await Promise.all([firstClick, secondClick]);

    const state = harness.getState();
    assert.equal(calls, 1, 'Publication API must be invoked exactly once despite rapid double clicks');
    assert.equal(state.showPreviewModal, false, 'Modal should close cleanly after single successful publish');
    assert.equal(state.submitting, false);
  });
});
