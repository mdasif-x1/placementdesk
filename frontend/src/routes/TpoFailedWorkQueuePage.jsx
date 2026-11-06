import { useState, useEffect, useCallback } from 'react';
import {
  AlertTriangle,
  CheckCircle2,
  RefreshCw,
  Play,
  XCircle,
  RotateCcw,
  CheckCheck,
  X,
  History,
} from 'lucide-react';
import {
  fetchReconciliationIssues,
  triggerReconciliationScan,
  resolveReconciliationIssue,
} from '../api/authApi';
import './TpoFailedWorkQueuePage.css';

function formatDateTime(value) {
  if (!value) return '—';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return value;
  return d.toLocaleString([], { dateStyle: 'short', timeStyle: 'short' });
}

export default function TpoFailedWorkQueuePage() {
  const [issues, setIssues] = useState([]);
  const [loading, setLoading] = useState(false);
  const [scanning, setScanning] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  // Filters & Pagination
  const [statusFilter, setStatusFilter] = useState('OPEN');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);
  const [staleThresholdMinutes, setStaleThresholdMinutes] = useState(90);

  // Scan summary stats
  const [scanSummary, setScanSummary] = useState(null);

  // Modal for resolution confirmation & notes
  const [resolveModal, setResolveModal] = useState({
    show: false,
    issue: null,
    action: '',
    actionTitle: '',
    notes: '',
  });

  const loadIssues = useCallback(async () => {
    try {
      setLoading(true);
      setError('');
      const data = await fetchReconciliationIssues(statusFilter, page, 20);
      setIssues(data.content || []);
      setTotalPages(data.totalPages || 1);
      setTotalElements(data.totalElements || 0);
    } catch (err) {
      setError(err.message || 'Failed to load reconciliation issues');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, page]);

  useEffect(() => {
    loadIssues();
  }, [loadIssues]);

  const handleRunScan = async () => {
    try {
      setScanning(true);
      setError('');
      setSuccess('');
      const summary = await triggerReconciliationScan(staleThresholdMinutes);
      setScanSummary(summary);
      setSuccess(
        `Reconciliation scan completed: ${summary.newlyDetectedCount} new discrepancies detected. Total Open: ${summary.openCount}`
      );
      await loadIssues();
    } catch (err) {
      setError(err.message || 'Failed to execute reconciliation scan');
    } finally {
      setScanning(false);
    }
  };

  const handleOpenResolveModal = (issue, action, actionTitle) => {
    setResolveModal({
      show: true,
      issue,
      action,
      actionTitle,
      notes: '',
    });
  };

  const handleCloseResolveModal = () => {
    setResolveModal({
      show: false,
      issue: null,
      action: '',
      actionTitle: '',
      notes: '',
    });
  };

  const handleConfirmResolve = async () => {
    if (!resolveModal.issue || !resolveModal.action) return;
    if (!resolveModal.notes.trim()) {
      setError('Resolution notes are mandatory for audited recovery');
      return;
    }

    try {
      setLoading(true);
      setError('');
      await resolveReconciliationIssue(
        resolveModal.issue.id,
        resolveModal.action,
        resolveModal.notes.trim()
      );
      setSuccess(`Issue #${resolveModal.issue.id} successfully resolved: ${resolveModal.action}`);
      handleCloseResolveModal();
      await loadIssues();
    } catch (err) {
      setError(err.message || 'Failed to resolve reconciliation issue');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="failed-work-page">
      {/* Header */}
      <header className="failed-work-header">
        <div>
          <span className="failed-work__eyebrow">Operations & Reliability</span>
          <h1>Scheduling Reliability & Failed-Work Review</h1>
          <p>Detect and repair operational discrepancies across interview sessions and schedules</p>
        </div>

        <div className="failed-work-header-actions">
          <div className="scan-threshold-control">
            <label htmlFor="stale-threshold">Stale Threshold:</label>
            <select
              id="stale-threshold"
              value={staleThresholdMinutes}
              onChange={(e) => setStaleThresholdMinutes(Number(e.target.value))}
              className="threshold-select"
            >
              <option value={30}>30 mins</option>
              <option value={60}>60 mins</option>
              <option value={90}>90 mins (Default)</option>
              <option value={120}>120 mins</option>
            </select>
          </div>

          <button
            type="button"
            className="btn-run-scan"
            onClick={handleRunScan}
            disabled={scanning || loading}
            aria-label="Run reconciliation scan"
          >
            <Play size={16} className={scanning ? 'spin' : ''} />
            {scanning ? 'Scanning...' : 'Run Scan'}
          </button>

          <button
            type="button"
            className="btn-refresh-work"
            onClick={loadIssues}
            disabled={loading}
            aria-label="Refresh queue"
          >
            <RefreshCw size={16} className={loading ? 'spin' : ''} />
            Refresh
          </button>
        </div>
      </header>

      {/* Alerts */}
      {error && (
        <div className="failed-work-alert failed-work-alert--error" role="alert">
          <AlertTriangle size={18} />
          <span>{error}</span>
        </div>
      )}

      {success && (
        <div className="failed-work-alert failed-work-alert--success" role="status">
          <CheckCircle2 size={18} />
          <span>{success}</span>
        </div>
      )}

      {/* Filter Tabs */}
      <div className="failed-work-filters-bar">
        <div className="status-tabs" role="tablist">
          {['OPEN', 'RESOLVED', 'DISMISSED', 'ALL'].map((status) => (
            <button
              key={status}
              type="button"
              className={`status-tab ${statusFilter === status ? 'active' : ''}`}
              onClick={() => {
                setStatusFilter(status);
                setPage(0);
              }}
              role="tab"
              aria-selected={statusFilter === status}
            >
              {status}
              {status === 'OPEN' && totalElements > 0 && (
                <span className="tab-badge">{totalElements}</span>
              )}
            </button>
          ))}
        </div>

        <div className="queue-summary-text">
          Showing {issues.length} of {totalElements} items
        </div>
      </div>

      {/* Issues Queue Table / Card List */}
      <div className="failed-work-card">
        {loading && issues.length === 0 ? (
          <div className="failed-work-loading">
            <RefreshCw size={24} className="spin" />
            <p>Scanning scheduling state...</p>
          </div>
        ) : issues.length === 0 ? (
          <div className="failed-work-empty">
            <CheckCheck size={36} className="empty-check-icon" />
            <h3>No {statusFilter.toLowerCase()} reconciliation issues found</h3>
            <p>The scheduling state and interview session progression are currently consistent and healthy.</p>
          </div>
        ) : (
          <div className="issues-table-container">
            <table className="issues-table" aria-label="Operational issues queue">
              <thead>
                <tr>
                  <th scope="col">ID</th>
                  <th scope="col">Type &amp; Severity</th>
                  <th scope="col">Details</th>
                  <th scope="col">Linked Identifiers</th>
                  <th scope="col">Detected At</th>
                  <th scope="col">Status &amp; Audit</th>
                  <th scope="col">Repair Actions</th>
                </tr>
              </thead>
              <tbody>
                {issues.map((issue) => (
                  <tr key={issue.id} className={`issue-row issue-row--${issue.severity.toLowerCase()}`}>
                    <td className="issue-cell-id">#{issue.id}</td>
                    <td>
                      <div className="issue-type-badge-container">
                        <span className={`severity-badge severity-badge--${issue.severity.toLowerCase()}`}>
                          {issue.severity}
                        </span>
                        <span className="issue-type-name">{issue.issueType}</span>
                      </div>
                    </td>
                    <td className="issue-cell-details">
                      <p className="issue-details-text">{issue.details}</p>
                      {issue.correlationId && (
                        <span className="correlation-id-tag">Corr: {issue.correlationId.slice(0, 8)}...</span>
                      )}
                    </td>
                    <td className="issue-cell-ids">
                      {issue.sessionId && <div>Session: #{issue.sessionId}</div>}
                      {issue.allocationId && <div>Alloc: #{issue.allocationId}</div>}
                      {issue.roundId && <div>Round: #{issue.roundId}</div>}
                    </td>
                    <td className="issue-cell-time">{formatDateTime(issue.detectedAt)}</td>
                    <td>
                      <span className={`issue-status-tag issue-status-tag--${issue.status.toLowerCase()}`}>
                        {issue.status}
                      </span>
                      {issue.resolvedBy && (
                        <div style={{ marginTop: '6px' }}>
                          <button
                            type="button"
                            className="btn-history-toggle-sm"
                            onClick={() => setExpandedHistoryId((prev) => (prev === issue.id ? null : issue.id))}
                            aria-expanded={expandedHistoryId === issue.id}
                            aria-label={expandedHistoryId === issue.id ? 'Hide resolution history' : 'View resolution history'}
                            title={expandedHistoryId === issue.id ? 'Hide History' : 'View History'}
                          >
                            <History size={12} aria-hidden="true" />
                            <span>{expandedHistoryId === issue.id ? 'Hide History' : 'View History'}</span>
                          </button>
                          {expandedHistoryId === issue.id && (
                            <div className="resolved-audit-text" style={{ marginTop: '6px' }}>
                              <div>By: {issue.resolvedBy}</div>
                              <div>At: {formatDateTime(issue.resolvedAt)}</div>
                              {issue.resolutionNotes && <div className="resolution-notes-quote">"{issue.resolutionNotes}"</div>}
                            </div>
                          )}
                        </div>
                      )}
                    </td>
                    <td className="issue-cell-actions">
                      {issue.status === 'OPEN' ? (
                        <div className="action-button-group">
                          {issue.issueType === 'STALE_IN_PROGRESS_SESSION' && (
                            <>
                              <button
                                type="button"
                                className="btn-repair btn-repair--complete"
                                onClick={() => handleOpenResolveModal(issue, 'FORCE_COMPLETE_SESSION', 'Force Complete Session')}
                                title="Force mark session as COMPLETED"
                              >
                                <CheckCheck size={13} />
                                Complete
                              </button>
                              <button
                                type="button"
                                className="btn-repair btn-repair--absent"
                                onClick={() => handleOpenResolveModal(issue, 'MARK_SESSION_ABSENT', 'Mark Session Absent')}
                                title="Mark candidate absent"
                              >
                                <XCircle size={13} />
                                Absent
                              </button>
                              <button
                                type="button"
                                className="btn-repair btn-repair--reset"
                                onClick={() => handleOpenResolveModal(issue, 'RESET_SESSION_TO_SCHEDULED', 'Reset Session to SCHEDULED')}
                                title="Reset session back to SCHEDULED"
                              >
                                <RotateCcw size={13} />
                                Reset
                              </button>
                            </>
                          )}

                          {(issue.issueType === 'ORPHAN_SESSION' || issue.issueType === 'INVALID_PARTICIPANT_SCHEDULE') && (
                            <button
                              type="button"
                              className="btn-repair btn-repair--cancel"
                              onClick={() => handleOpenResolveModal(issue, 'CANCEL_ALLOCATION', 'Cancel Allocation')}
                              title="Cancel invalid allocation"
                            >
                              <XCircle size={13} />
                              Cancel Alloc
                            </button>
                          )}

                          <button
                            type="button"
                            className="btn-repair btn-repair--dismiss"
                            onClick={() => handleOpenResolveModal(issue, 'DISMISS', 'Dismiss Issue')}
                            title="Dismiss issue as reviewed"
                          >
                            <X size={13} />
                            Dismiss
                          </button>
                        </div>
                      ) : (
                        <span className="no-actions-text">Resolved ({issue.resolutionAction})</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {/* Pagination controls */}
        {totalPages > 1 && (
          <div className="failed-work-pagination">
            <button
              type="button"
              className="btn-page-nav"
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              disabled={page === 0}
            >
              Previous
            </button>
            <span className="page-indicator">
              Page {page + 1} of {totalPages}
            </span>
            <button
              type="button"
              className="btn-page-nav"
              onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
              disabled={page >= totalPages - 1}
            >
              Next
            </button>
          </div>
        )}
      </div>

      {/* Resolution Confirmation Modal */}
      {resolveModal.show && (
        <div className="modal-backdrop">
          <div className="resolve-modal">
            <div className="resolve-modal-header">
              <h3>{resolveModal.actionTitle}</h3>
              <button
                type="button"
                className="modal-close-btn"
                onClick={handleCloseResolveModal}
                aria-label="Close modal"
              >
                <X size={18} />
              </button>
            </div>

            <div className="resolve-modal-body">
              <div className="resolve-modal-summary">
                <div><strong>Issue ID:</strong> #{resolveModal.issue?.id} ({resolveModal.issue?.issueType})</div>
                <div><strong>Details:</strong> {resolveModal.issue?.details}</div>
              </div>

              <div className="resolve-modal-field">
                <label htmlFor="resolve-notes">
                  Mandatory Audit Notes / Reason <span className="required-star">*</span>
                </label>
                <textarea
                  id="resolve-notes"
                  value={resolveModal.notes}
                  onChange={(e) => setResolveModal((prev) => ({ ...prev, notes: e.target.value }))}
                  placeholder="Provide an explanation for this administrative repair (recorded in audit logs)..."
                  rows={4}
                  className="resolve-textarea"
                />
              </div>

              <p className="academic-invariant-notice">
                <strong>Architectural Invariant:</strong> Administrative repairs never modify academic round results.
              </p>
            </div>

            <div className="resolve-modal-footer">
              <button
                type="button"
                className="btn-modal-cancel"
                onClick={handleCloseResolveModal}
              >
                Cancel
              </button>
              <button
                type="button"
                className="btn-modal-confirm"
                onClick={handleConfirmResolve}
                disabled={!resolveModal.notes.trim() || loading}
              >
                Confirm Repair
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
