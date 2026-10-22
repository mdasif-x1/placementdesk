import React, { useState } from 'react';

/**
 * TpoReviewQueueModal
 * T34: TPO Work Queue for candidates requiring review due to earlier round corrections
 * or impossible state combinations detected during reconciliation.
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
        className="modal-content"
        style={{ maxWidth: '820px', width: '100%', maxHeight: '85vh', display: 'flex', flexDirection: 'column' }}
        onClick={(e) => e.stopPropagation()}
        role="dialog"
        aria-modal="true"
        aria-labelledby="review-queue-title"
      >
        <div className="modal-header">
          <div>
            <h3 id="review-queue-title" style={{ margin: 0 }}>Selection Reliability Review Queue</h3>
            <span style={{ fontSize: '0.85em', color: '#64748b' }}>
              {driveTitle} • {pendingItems.length} item(s) requiring attention
            </span>
          </div>
          <button type="button" className="close-btn" onClick={onClose} aria-label="Close">
            ✕
          </button>
        </div>

        <div className="modal-body" style={{ padding: '16px 20px', overflowY: 'auto', flex: 1 }}>
          {error && (
            <div
              className="alert alert-error"
              style={{
                background: '#fef2f2',
                border: '1px solid #fca5a5',
                color: '#b91c1c',
                padding: '10px 14px',
                borderRadius: '6px',
                marginBottom: '16px',
              }}
            >
              {error}
            </div>
          )}

          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '16px' }}>
            <p style={{ margin: 0, fontSize: '0.9em', color: '#475569' }}>
              Records flagged when result corrections or cascades introduce discrepancies in downstream rounds.
            </p>
            <button
              type="button"
              className="btn-secondary"
              onClick={onTriggerReconciliation}
              disabled={reconciling}
              style={{ whiteSpace: 'nowrap', padding: '6px 12px', fontSize: '0.85em' }}
            >
              {reconciling ? 'Scanning…' : '🔄 Run Reconciliation Scan'}
            </button>
          </div>

          {loading ? (
            <p style={{ color: '#64748b', textAlign: 'center', padding: '24px 0' }}>Loading review queue…</p>
          ) : items.length === 0 ? (
            <div
              style={{
                background: '#f8fafc',
                border: '1px dashed #cbd5e1',
                borderRadius: '8px',
                padding: '36px 20px',
                textAlign: 'center',
                color: '#64748b',
              }}
            >
              <div style={{ fontSize: '24px', marginBottom: '8px' }}>✓</div>
              <strong>No review issues detected</strong>
              <p style={{ margin: '4px 0 0', fontSize: '0.9em' }}>
                All published outcomes, round progressions, and candidate statuses are consistent.
              </p>
            </div>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}>
              {items.map((it) => {
                const isPending = it.status === 'REQUIRES_REVIEW';
                return (
                  <div
                    key={it.id}
                    style={{
                      border: isPending ? '1px solid #fed7aa' : '1px solid #e2e8f0',
                      background: isPending ? '#fffaf5' : '#f8fafc',
                      borderRadius: '6px',
                      padding: '12px 16px',
                    }}
                  >
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
                      <div>
                        <span
                          style={{
                            display: 'inline-block',
                            background: isPending ? '#ffedd5' : '#e2e8f0',
                            color: isPending ? '#9a3412' : '#475569',
                            fontSize: '0.78em',
                            fontWeight: 700,
                            padding: '2px 8px',
                            borderRadius: '4px',
                            marginBottom: '6px',
                          }}
                        >
                          {it.issueType} • {it.status}
                        </span>
                        <div style={{ fontWeight: 600, fontSize: '0.95em' }}>
                          {it.studentName} ({it.studentRoll || 'Roll: —'})
                        </div>
                        <div style={{ fontSize: '0.85em', color: '#64748b', marginTop: '2px' }}>
                          Candidate ID #{it.studentId} • {it.studentEmail}
                        </div>
                      </div>

                      {isPending && (
                        <button
                          type="button"
                          className="btn-primary"
                          onClick={() => handleOpenResolve(it)}
                          style={{ fontSize: '0.82em', padding: '4px 10px' }}
                        >
                          Resolve Issue
                        </button>
                      )}
                    </div>

                    <div style={{ marginTop: '8px', fontSize: '0.88em', color: '#334155' }}>
                      <strong>Reason:</strong> {it.reason}
                    </div>

                    {it.status !== 'REQUIRES_REVIEW' && (
                      <div
                        style={{
                          marginTop: '8px',
                          padding: '6px 10px',
                          background: '#f1f5f9',
                          borderRadius: '4px',
                          fontSize: '0.82em',
                          color: '#475569',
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
                style={{
                  background: '#fff',
                  borderRadius: '8px',
                  padding: '20px',
                  maxWidth: '480px',
                  width: '90%',
                  boxShadow: '0 20px 25px -5px rgba(0, 0, 0, 0.1)',
                }}
                onClick={(e) => e.stopPropagation()}
              >
                <h4 style={{ margin: '0 0 12px' }}>Resolve Review Item #{selectedItem.id}</h4>

                {resolveError && (
                  <div style={{ color: '#b91c1c', fontSize: '0.85em', marginBottom: '10px' }}>
                    {resolveError}
                  </div>
                )}

                <form onSubmit={handleSubmitResolution}>
                  <div style={{ marginBottom: '12px' }}>
                    <label style={{ display: 'block', fontSize: '0.88em', fontWeight: 600, marginBottom: '4px' }}>
                      Resolution Action
                    </label>
                    <select
                      value={resolutionAction}
                      onChange={(e) => setResolutionAction(e.target.value)}
                      style={{ width: '100%', padding: '6px 10px', borderRadius: '4px', border: '1px solid #cbd5e1' }}
                    >
                      <option value="RESOLVED">Acknowledge & Confirm Elimination</option>
                      <option value="DISMISSED">Dismiss Discrepancy (Exception Approved)</option>
                    </select>
                  </div>

                  <div style={{ marginBottom: '14px' }}>
                    <label style={{ display: 'block', fontSize: '0.88em', fontWeight: 600, marginBottom: '4px' }}>
                      Resolution Notes <span style={{ color: '#dc2626' }}>*</span>
                    </label>
                    <textarea
                      value={resolutionNotes}
                      onChange={(e) => setResolutionNotes(e.target.value)}
                      rows={3}
                      placeholder="Explain action taken for placement audit records"
                      style={{ width: '100%', padding: '6px 10px', borderRadius: '4px', border: '1px solid #cbd5e1' }}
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
