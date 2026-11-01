import { X, CheckCircle2 } from 'lucide-react';
import React, { useState, useRef } from 'react';
import useModalFocus from '../hooks/useModalFocus.js';

/**
 * TpoReviewQueueModal
 * T34: TPO Work Queue for candidates requiring review due to earlier round corrections
 * or impossible state combinations detected during reconciliation.
 * T51: Accessible focus trapping, Escape dismissal, and form label/error associations.
 */
export default function TpoReviewQueueModal({
  isOpen,
  driveTitle,
  items = [],
  loading = false,
  error = '',
  onClose,
  onResolveItem,
  onTriggerReconciliation,
  reconciling = false,
}) {
  const [selectedItem, setSelectedItem] = useState(null);
  const [resolutionAction, setResolutionAction] = useState('RESOLVED');
  const [resolutionNotes, setResolutionNotes] = useState('');
  const [resolving, setResolving] = useState(false);
  const [resolveError, setResolveError] = useState('');
  const modalRef = useRef(null);
  const resolveModalRef = useRef(null);

  useModalFocus({
    isOpen: Boolean(isOpen && !selectedItem),
    onClose,
    modalRef,
  });

  useModalFocus({
    isOpen: Boolean(selectedItem),
    onClose: () => setSelectedItem(null),
    modalRef: resolveModalRef,
  });

  if (!isOpen) {
    return null;
  }

  const handleOpenResolve = (item) => {
    setSelectedItem(item);
    setResolutionAction('RESOLVED');
    setResolutionNotes('');
    setResolveError('');
  };

  const handleCloseResolve = () => {
    setSelectedItem(null);
    setResolveError('');
  };

  const handleSubmitResolution = async (e) => {
    e.preventDefault();
    if (!resolutionNotes.trim()) {
      setResolveError('Resolution notes are mandatory.');
      return;
    }

    try {
      setResolving(true);
      setResolveError('');
      if (onResolveItem) {
        await onResolveItem(selectedItem.id, {
          resolution: resolutionAction,
          notes: resolutionNotes.trim(),
        });
      }
      setSelectedItem(null);
    } catch (err) {
      setResolveError(err.message || 'Failed to resolve item');
    } finally {
      setResolving(false);
    }
  };

  const pendingItems = items.filter((it) => it.status === 'REQUIRES_REVIEW');

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div
        ref={modalRef}
        className="modal-content"
        style={{ maxWidth: '820px', width: '100%', maxHeight: '85vh', display: 'flex', flexDirection: 'column' }}
        onClick={(e) => e.stopPropagation()}
        role="dialog"
        aria-modal="true"
        aria-labelledby="review-queue-title"
      >
        <div className="modal-header">
          <div>
            <h3 id="review-queue-title" style={{ margin: 0, color: 'var(--color-text-primary)' }}>Selection Reliability Review Queue</h3>
            <span style={{ fontSize: '0.85em', color: 'var(--color-text-muted)' }}>
              {driveTitle} • {pendingItems.length} item(s) requiring attention
            </span>
          </div>
          <button type="button" className="close-btn" onClick={onClose} aria-label="Close dialog">
            <X size={18} />
          </button>
        </div>

        <div className="modal-body" style={{ padding: '16px 20px', overflowY: 'auto', flex: 1 }}>
          {error && (
            <div
              className="alert alert-error"
              role="alert"
              id="review-queue-server-error"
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

          {/* Trigger Reconciliation Bar */}
          <div
            style={{
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'center',
              background: 'var(--color-surface-muted)',
              border: '1px solid var(--color-border)',
              borderRadius: '6px',
              padding: '12px 16px',
              marginBottom: '16px',
            }}
          >
            <div>
              <div style={{ fontWeight: 600, fontSize: '0.95em', color: 'var(--color-text-primary)' }}>
                Automated Reconciliation Scan
              </div>
              <div style={{ fontSize: '0.85em', color: 'var(--color-text-muted)' }}>
                Detect candidates with invalid round progressions or stale selection states.
              </div>
            </div>
            <button
              type="button"
              className="btn-secondary"
              onClick={onTriggerReconciliation}
              disabled={reconciling}
              style={{ fontSize: '0.85em', padding: '6px 12px' }}
            >
              {reconciling ? 'Scanning…' : 'Run Reconciliation Scan'}
            </button>
          </div>

          {/* Items List */}
          {loading ? (
            <div style={{ textAlign: 'center', padding: '30px', color: 'var(--color-text-muted)' }}>
              Loading review items…
            </div>
          ) : items.length === 0 ? (
            <div
              style={{
                textAlign: 'center',
                padding: '40px 20px',
                color: 'var(--color-text-muted)',
                background: 'var(--color-surface-muted)',
                borderRadius: '6px',
                border: '1px dashed var(--color-border-strong)',
              }}
            >
              <div style={{ marginBottom: "8px" }}><CheckCircle2 size={36} style={{ color: "var(--color-success)" }} /></div>
              <div style={{ fontWeight: 600, color: 'var(--color-success-text)', marginBottom: '4px' }}>
                All clear! No review issues detected.
              </div>
              <div style={{ fontSize: '0.85em' }}>
                No state discrepancies or invalid progressions detected for this drive.
              </div>
            </div>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '10px' }}>
              {items.map((it) => {
                const isPending = it.status === 'REQUIRES_REVIEW';
                return (
                  <div
                    key={it.id}
                    style={{
                      border: `1px solid ${isPending ? 'var(--color-warning-border)' : 'var(--color-border)'}`,
                      background: isPending ? 'var(--color-warning-light)' : 'var(--color-surface)',
                      borderRadius: '6px',
                      padding: '12px 16px',
                    }}
                  >
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
                      <div>
                        <div style={{ fontWeight: 600, color: 'var(--color-text-primary)' }}>
                          {it.studentName}{' '}
                          <span style={{ fontWeight: 400, color: 'var(--color-text-muted)', fontSize: '0.9em' }}>
                            ({it.studentEmail})
                          </span>
                        </div>
                        <div style={{ fontSize: '0.85em', color: 'var(--color-text-secondary)', marginTop: '2px' }}>
                          Roll: {it.studentRollNumber || '—'} • Round {it.roundSequence}: {it.roundName}
                          {it.issueType && (
                            <span style={{ marginLeft: '8px', padding: '1px 6px', background: 'var(--color-danger-light)', color: 'var(--color-danger-text)', border: '1px solid var(--color-danger-border)', borderRadius: '4px', fontSize: '0.85em', fontWeight: 600 }}>
                              {it.issueType}
                            </span>
                          )}
                        </div>
                      </div>

                      {isPending ? (
                        <button
                          type="button"
                          className="btn-primary"
                          onClick={() => handleOpenResolve(it)}
                          style={{ fontSize: '0.82em', padding: '4px 10px' }}
                        >
                          Resolve Issue
                        </button>
                      ) : (
                        <span
                          style={{
                            fontSize: '0.78em',
                            fontWeight: 600,
                            padding: '2px 8px',
                            borderRadius: '999px',
                            background: it.status === 'RESOLVED' ? 'var(--color-success-light)' : 'var(--color-surface-muted)',
                            color: it.status === 'RESOLVED' ? 'var(--color-success-text)' : 'var(--color-text-secondary)',
                          }}
                        >
                          {it.status}
                        </span>
                      )}
                    </div>

                    <div style={{ marginTop: '8px', fontSize: '0.88em', color: 'var(--color-text-primary)' }}>
                      <strong>Reason:</strong> {it.reason}
                    </div>

                    {it.status !== 'REQUIRES_REVIEW' && (
                      <div
                        style={{
                          marginTop: '8px',
                          padding: '6px 10px',
                          background: 'var(--color-surface-muted)',
                          borderRadius: '4px',
                          fontSize: '0.82em',
                          color: 'var(--color-text-secondary)',
                        }}
                      >
                        <strong>Resolved:</strong> {it.resolutionNotes} (by {it.resolvedByEmail || 'TPO'} on{' '}
                        {it.resolvedAt ? new Date(it.resolvedAt).toLocaleString() : ''})
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          )}

          {/* Resolve Inline Dialog */}
          {selectedItem && (
            <div
              style={{
                position: 'fixed',
                top: 0,
                left: 0,
                right: 0,
                bottom: 0,
                background: 'rgba(0,0,0,0.4)',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                zIndex: 1050,
              }}
              onClick={handleCloseResolve}
            >
              <div
                ref={resolveModalRef}
                style={{
                  background: 'var(--color-surface)',
                  borderRadius: '8px',
                  padding: '20px',
                  maxWidth: '480px',
                  width: '90%',
                  boxShadow: 'var(--shadow-modal)',
                  border: '1px solid var(--color-border)',
                }}
                onClick={(e) => e.stopPropagation()}
                role="dialog"
                aria-modal="true"
                aria-labelledby="resolve-dialog-title"
              >
                <h4 id="resolve-dialog-title" style={{ margin: '0 0 12px', color: 'var(--color-text-primary)' }}>
                  Resolve Review Item #{selectedItem.id}
                </h4>

                {resolveError && (
                  <div
                    role="alert"
                    id="resolve-error"
                    style={{ color: 'var(--color-danger-text)', fontSize: '0.85em', marginBottom: '10px' }}
                  >
                    {resolveError}
                  </div>
                )}

                <form onSubmit={handleSubmitResolution} noValidate>
                  <div style={{ marginBottom: '12px' }}>
                    <label
                      htmlFor="resolve-action-select"
                      style={{ display: 'block', fontSize: '0.88em', fontWeight: 600, marginBottom: '4px', color: 'var(--color-text-secondary)' }}
                    >
                      Resolution Action
                    </label>
                    <select
                      id="resolve-action-select"
                      value={resolutionAction}
                      onChange={(e) => setResolutionAction(e.target.value)}
                      style={{ width: '100%', padding: '6px 10px', borderRadius: '4px', border: '1px solid var(--color-input-border)', background: 'var(--color-input-bg)', color: 'var(--color-text-primary)' }}
                    >
                      <option value="RESOLVED">Acknowledge &amp; Confirm Elimination</option>
                      <option value="DISMISSED">Dismiss Discrepancy (Exception Approved)</option>
                    </select>
                  </div>

                  <div style={{ marginBottom: '14px' }}>
                    <label
                      htmlFor="resolve-notes-textarea"
                      style={{ display: 'block', fontSize: '0.88em', fontWeight: 600, marginBottom: '4px', color: 'var(--color-text-secondary)' }}
                    >
                      Resolution Notes <span style={{ color: 'var(--color-danger)' }}>*</span>
                    </label>
                    <textarea
                      id="resolve-notes-textarea"
                      value={resolutionNotes}
                      onChange={(e) => setResolutionNotes(e.target.value)}
                      rows={3}
                      placeholder="Explain action taken for placement audit records"
                      aria-required="true"
                      aria-invalid={Boolean(resolveError)}
                      aria-describedby={resolveError ? 'resolve-error' : undefined}
                      style={{ width: '100%', padding: '6px 10px', borderRadius: '4px', border: '1px solid var(--color-input-border)', background: 'var(--color-input-bg)', color: 'var(--color-text-primary)' }}
                      required
                    />
                  </div>

                  <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '8px' }}>
                    <button
                      type="button"
                      className="btn-secondary"
                      onClick={handleCloseResolve}
                      disabled={resolving}
                    >
                      Cancel
                    </button>
                    <button
                      type="submit"
                      className="btn-primary"
                      disabled={resolving}
                    >
                      {resolving ? 'Submitting…' : 'Submit Resolution'}
                    </button>
                  </div>
                </form>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
