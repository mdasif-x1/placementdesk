import { X, AlertTriangle, History } from 'lucide-react';
import React, { useState, useEffect, useRef } from 'react';
import useModalFocus from '../hooks/useModalFocus.js';

const CORRECTION_STATUS_OPTIONS = [
  { value: 'QUALIFIED', label: 'Qualified (Advance candidate)' },
  { value: 'REJECTED', label: 'Eliminated / Rejected' },
  { value: 'ON_HOLD', label: 'On Hold' },
  { value: 'ATTENDED', label: 'Attended' },
  { value: 'ABSENT', label: 'Absent' },
];

/**
 * ResultCorrectionModal
 * T33: Auditable workflow for correcting published results.
 * Enforces mandatory reason, status change validation, cascade warning,
 * and displays historical version audit trail.
 * T51: Accessible focus trapping, Escape dismissal, and form label/error associations.
 */
export default function ResultCorrectionModal({
  isOpen,
  participant,
  round,
  corrections = [],
  loadingCorrections = false,
  submitting = false,
  error = '',
  onClose,
  onSubmit,
}) {
  const [newStatus, setNewStatus] = useState('');
  const [newScore, setNewScore] = useState('');
  const [reason, setReason] = useState('');
  const [validationError, setValidationError] = useState('');
  const [showHistory, setShowHistory] = useState(false);
  const modalRef = useRef(null);

  const isModalActive = Boolean(isOpen && participant && round);

  useModalFocus({
    isOpen: isModalActive,
    onClose: !submitting ? onClose : undefined,
    modalRef,
    closeOnEscape: !submitting,
  });

  useEffect(() => {
    if (participant) {
      // Default new status to opposite or distinct state
      const current = participant.qualificationStatus || 'PENDING';
      const defaultReplacement = current === 'QUALIFIED' ? 'REJECTED' : 'QUALIFIED';
      setNewStatus(defaultReplacement);
      setNewScore(participant.score || '');
      setReason('');
      setValidationError('');
    }
  }, [participant]);

  if (!isModalActive) {
    return null;
  }

  const currentStatus = participant.qualificationStatus || 'PENDING';
  const isRejectingPreviouslyQualified =
    currentStatus === 'QUALIFIED' && (newStatus === 'REJECTED' || newStatus === 'ABSENT');

  const handleSubmit = (e) => {
    e.preventDefault();
    setValidationError('');

    if (!newStatus) {
      setValidationError('Please select a replacement status.');
      return;
    }
    if (newStatus === currentStatus) {
      setValidationError(`Replacement status must be different from current status (${currentStatus}).`);
      return;
    }
    const trimmedReason = reason.trim();
    if (!trimmedReason || trimmedReason.length < 5) {
      setValidationError('Correction reason is mandatory (minimum 5 characters).');
      return;
    }

    if (onSubmit) {
      onSubmit({
        newStatus,
        newScore: newScore.trim() || null,
        reason: trimmedReason,
      });
    }
  };

  return (
    <div
      className="modal-backdrop"
      onClick={() => {
        if (!submitting && onClose) onClose();
      }}
    >
      <div
        ref={modalRef}
        className="modal-content"
        style={{ maxWidth: '640px', width: '100%' }}
        onClick={(e) => e.stopPropagation()}
        role="dialog"
        aria-modal="true"
        aria-labelledby="correction-modal-title"
      >
        <div className="modal-header">
          <h3 id="correction-modal-title">Correct Published Result</h3>
          <button
            type="button"
            className="close-btn"
            onClick={() => {
              if (!submitting && onClose) onClose();
            }}
            disabled={submitting}
            aria-label="Close dialog"
          >
            <X size={18} />
          </button>
        </div>

        <div className="modal-body" style={{ padding: '16px 20px' }}>
          {error && (
            <div
              className="alert alert-error"
              role="alert"
              id="correction-server-error"
              style={{
                background: 'var(--color-danger-light)',
                border: '1px solid var(--color-danger-border)',
                color: 'var(--color-danger-text)',
                padding: '10px 14px',
                borderRadius: '6px',
                marginBottom: '16px',
              }}
            >
              <strong>Error:</strong> {error}
            </div>
          )}

          {validationError && (
            <div
              className="alert alert-warning"
              role="alert"
              id="correction-validation-error"
              style={{
                background: 'var(--color-warning-light)',
                border: '1px solid var(--color-warning-border)',
                color: 'var(--color-warning-text)',
                padding: '10px 14px',
                borderRadius: '6px',
                marginBottom: '16px',
              }}
            >
              <strong>Validation:</strong> {validationError}
            </div>
          )}

          {/* Candidate & Round Summary Card */}
          <div
            style={{
              background: 'var(--color-surface-muted)',
              border: '1px solid var(--color-border)',
              borderRadius: '6px',
              padding: '12px 16px',
              marginBottom: '16px',
            }}
          >
            <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '6px' }}>
              <div>
                <strong>{participant.fullName}</strong> ({participant.email})
              </div>
              <div style={{ color: 'var(--color-text-muted)', fontSize: '0.9em' }}>
                Roll: {participant.rollNumber || '—'}
              </div>
            </div>
            <div style={{ fontSize: '0.9em', color: 'var(--color-text-secondary)' }}>
              <span>Round {round.roundSequence}: {round.name}</span>
              <span style={{ margin: '0 8px' }}>•</span>
              <span>
                Current Status:{' '}
                <strong className={`status-pill ${currentStatus.toLowerCase()}`}>
                  {currentStatus}
                </strong>
              </span>
              {participant.score && (
                <>
                  <span style={{ margin: '0 8px' }}>•</span>
                  <span>Score: {participant.score}</span>
                </>
              )}
            </div>
          </div>

          <form onSubmit={handleSubmit} noValidate>
            <div style={{ marginBottom: '14px' }}>
              <label
                htmlFor="correction-new-status"
                style={{ display: 'block', fontWeight: 600, marginBottom: '6px' }}
              >
                Replacement Status <span style={{ color: 'var(--color-danger)' }}>*</span>
              </label>
              <select
                id="correction-new-status"
                value={newStatus}
                onChange={(e) => {
                  setNewStatus(e.target.value);
                  setValidationError('');
                }}
                disabled={submitting}
                className="status-select"
                aria-required="true"
                style={{ width: '100%', padding: '8px 10px', borderRadius: '6px', border: '1px solid var(--color-input-border)', background: 'var(--color-input-bg)', color: 'var(--color-text-primary)' }}
              >
                {CORRECTION_STATUS_OPTIONS.map((opt) => (
                  <option key={opt.value} value={opt.value} disabled={opt.value === currentStatus}>
                    {opt.label} {opt.value === currentStatus ? '(Current)' : ''}
                  </option>
                ))}
              </select>
            </div>

            <div style={{ marginBottom: '14px' }}>
              <label
                htmlFor="correction-new-score"
                style={{ display: 'block', fontWeight: 600, marginBottom: '6px' }}
              >
                Score / Marks (optional)
              </label>
              <input
                id="correction-new-score"
                type="text"
                value={newScore}
                onChange={(e) => setNewScore(e.target.value)}
                disabled={submitting}
                placeholder="e.g. 78/100"
                style={{ width: '100%', padding: '8px 10px', borderRadius: '6px', border: '1px solid var(--color-input-border)', background: 'var(--color-input-bg)', color: 'var(--color-text-primary)' }}
              />
            </div>

            <div style={{ marginBottom: '14px' }}>
              <label
                htmlFor="correction-reason"
                style={{ display: 'block', fontWeight: 600, marginBottom: '6px' }}
              >
                Correction Reason <span style={{ color: 'var(--color-danger)' }}>*</span>
              </label>
              <textarea
                id="correction-reason"
                value={reason}
                onChange={(e) => {
                  setReason(e.target.value);
                  setValidationError('');
                }}
                disabled={submitting}
                rows={3}
                placeholder="Provide specific justification (e.g. re-evaluated after moderation review, candidate attendance error)"
                aria-required="true"
                aria-invalid={Boolean(validationError)}
                aria-describedby={validationError ? 'correction-validation-error' : undefined}
                style={{ width: '100%', padding: '8px 10px', borderRadius: '6px', border: '1px solid var(--color-input-border)', background: 'var(--color-input-bg)', color: 'var(--color-text-primary)' }}
                required
              />
              <span style={{ fontSize: '0.82em', color: 'var(--color-text-muted)' }}>
                Mandatory auditable reason for placement records.
              </span>
            </div>

            {/* Invalidation Cascade Warning (T34) */}
            {isRejectingPreviouslyQualified && (
              <div
                style={{
                  background: 'var(--color-warning-light)',
                  border: '1px solid var(--color-warning-border)',
                  borderRadius: '6px',
                  padding: '10px 14px',
                  marginBottom: '16px',
                  color: 'var(--color-warning-text)',
                  fontSize: '0.88em',
                }}
              >
                <strong><AlertTriangle size={15} style={{ display: "inline", marginRight: "6px", verticalAlign: "-2px" }} /> Selection Invalidation Policy:</strong>
                <p style={{ margin: '4px 0 0' }}>
                  Rejecting a previously qualified candidate will recalculate overall application status and flag any recorded downstream round progressions for TPO review. Existing downstream records will <strong>not</strong> be deleted.
                </p>
              </div>
            )}

            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '10px', marginTop: '20px' }}>
              <button
                type="button"
                className="btn-secondary"
                onClick={onClose}
                disabled={submitting}
              >
                Cancel
              </button>
              <button
                type="submit"
                className="btn-primary"
                disabled={submitting}
                style={{ background: 'var(--color-primary)', color: 'var(--color-on-primary, #fff)' }}
              >
                {submitting ? 'Applying Correction…' : 'Confirm & Apply Correction'}
              </button>
            </div>
          </form>

          {/* Historical Version Chain (T33) */}
          <div style={{ marginTop: '24px', borderTop: '1px solid var(--color-border)', paddingTop: '16px' }}>
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: showHistory ? '12px' : 0 }}>
              <h4 style={{ margin: 0, fontSize: '0.95em', color: 'var(--color-text-primary)' }}>
                Version History & Audit Log
              </h4>
              <button
                type="button"
                className="btn-history-toggle"
                onClick={() => setShowHistory((prev) => !prev)}
                aria-expanded={showHistory}
                aria-controls="result-correction-audit-log"
              >
                <History size={13} aria-hidden="true" />
                <span>{showHistory ? 'Hide History' : `View History (${corrections ? corrections.length : 0})`}</span>
              </button>
            </div>

            <div id="result-correction-audit-log" style={{ display: showHistory ? 'block' : 'none', marginTop: '10px' }} hidden={!showHistory}>
              {loadingCorrections ? (
                <p style={{ fontSize: '0.85em', color: 'var(--color-text-muted)' }}>Loading history…</p>
              ) : corrections && corrections.length > 0 ? (
                <div style={{ display: 'flex', flexDirection: 'column', gap: '8px' }}>
                  {corrections.map((c) => (
                    <div
                      key={c.correctionId}
                      style={{
                        background: 'var(--color-surface-muted)',
                        borderRadius: '6px',
                        padding: '8px 12px',
                        fontSize: '0.85em',
                      }}
                    >
                      <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '2px' }}>
                        <strong>Version {c.versionNumber}: {c.oldStatus} → {c.newStatus}</strong>
                        <span style={{ color: 'var(--color-text-muted)' }}>
                          {c.createdAt ? new Date(c.createdAt).toLocaleString() : ''}
                        </span>
                      </div>
                      <div style={{ color: 'var(--color-text-secondary)' }}>
                        <em>"{c.reason}"</em> — by {c.requestedByEmail}
                      </div>
                    </div>
                  ))}
                </div>
              ) : (
                <p style={{ fontSize: '0.85em', color: 'var(--color-text-muted)', margin: 0 }}>
                  Initial published result (Version 1). No previous corrections recorded.
                </p>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
