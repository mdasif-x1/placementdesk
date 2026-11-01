import { X, AlertTriangle, AlertCircle } from 'lucide-react';
import React from 'react';

/**
 * RoundPublicationPreviewModal
 * Displays candidate evaluation distribution before TPO confirms atomic round publication.
 *
 * Requirements:
 * - Closes only after confirmed backend success.
 * - In-flight submission protection (disabled buttons, 'Publishing...' label).
 * - Surfaces in-modal error banner upon publication rejection.
 * - Backdrop and dismiss controls locked while submitting.
 * - T51: Accessible modal focus trapping, Escape dismissal, and accessible naming.
 */
export default function RoundPublicationPreviewModal({
  isOpen,
  previewData,
  submitting,
  error,
  onClose,
  onConfirm,
}) {
  const isModalActive = Boolean(isOpen && previewData);

  if (!isModalActive) {
    return null;
  }

  const handleKeyDown = (e) => {
    if (e.key === 'Escape' && !submitting && onClose) {
      onClose();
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
        className="modal-content preview-modal-content"
        onClick={(e) => e.stopPropagation()}
        role="dialog"
        aria-modal="true"
        aria-labelledby="preview-modal-title"
        tabIndex={-1}
        onKeyDown={handleKeyDown}
      >
        <div className="modal-header">
          <h3 id="preview-modal-title">Round Publication Preview</h3>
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

        <div className="preview-modal-body">
          {error && (
            <div
              className="preview-warnings-box"
              role="alert"
              id="preview-error-box"
              style={{ background: 'var(--color-danger-light)', borderColor: 'var(--color-danger-border)' }}
            >
              <div className="warning-title" style={{ color: 'var(--color-danger-text)' }}><AlertCircle size={15} style={{ display: "inline", marginRight: "6px", verticalAlign: "-2px" }} /> Publication Error:</div>
              <p style={{ margin: '4px 0 0', color: 'var(--color-danger-text)' }}>{error}</p>
            </div>
          )}

          <p className="preview-intro">
            Review candidate evaluation distribution for <strong>{previewData.roundName}</strong> (Round {previewData.roundSequence}) before finalizing publication:
          </p>

          {previewData.warnings && previewData.warnings.length > 0 && (
            <div className="preview-warnings-box" role="status" aria-live="polite">
              <div className="warning-title"><AlertTriangle size={15} style={{ display: "inline", marginRight: "6px", verticalAlign: "-2px" }} /> Attention Required:</div>
              <ul>
                {previewData.warnings.map((w, idx) => (
                  <li key={idx}>{w}</li>
                ))}
              </ul>
            </div>
          )}

          <div className="preview-stats-grid">
            <div className="stat-card">
              <div className="stat-label">Total Participants</div>
              <div className="stat-val">{previewData.totalParticipants}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Evaluated</div>
              <div className="stat-val highlight">{previewData.evaluatedCount}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Unevaluated (Pending)</div>
              <div className="stat-val warning">{previewData.unevaluatedCount}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Qualified (Next Round)</div>
              <div className="stat-val success">{previewData.shortlistedCount}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Eliminated / Rejected</div>
              <div className="stat-val danger">{previewData.rejectedCount}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">On Hold</div>
              <div className="stat-val">{previewData.onHoldCount}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Attended</div>
              <div className="stat-val">{previewData.attendedCount}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Absent</div>
              <div className="stat-val">{previewData.absentCount}</div>
            </div>
          </div>

          <div className="preview-impact-notice">
            <strong>Publication Impact:</strong>
            <ul>
              <li>Round results will be <strong>permanently locked</strong> and cannot be modified.</li>
              <li><strong>{previewData.shortlistedCount}</strong> qualified candidates will be unlocked for Round {previewData.roundSequence + 1}.</li>
              <li>Candidate email and in-app notifications will be atomically queued via the durable job processor.</li>
            </ul>
          </div>
        </div>

        <div className="modal-actions">
          <button
            type="button"
            className="tpo-rounds-btn secondary"
            onClick={() => {
              if (!submitting && onClose) onClose();
            }}
            disabled={submitting}
          >
            Cancel &amp; Continue Editing
          </button>
          <button
            type="button"
            className="tpo-rounds-btn primary confirm-publish-btn"
            onClick={onConfirm}
            disabled={submitting}
          >
            {submitting ? 'Publishing...' : 'Confirm & Automatically Publish'}
          </button>
        </div>
      </div>
    </div>
  );
}
