import { useEffect, useState, useCallback } from 'react';
import { Link } from 'react-router-dom';
import {
  RefreshCw,
  Clock,
  AlertTriangle,
  History,
  X,
  CheckCircle2,
  XCircle,
  FileText,
  Building2,
  Calendar,
  ArrowRight,
  Award,
} from 'lucide-react';

import {
  fetchStudentApplications,
  fetchApplicationTimeline,
  withdrawApplication,
} from '../api/authApi';
import './StudentApplicationsPage.css';

const STATUS_LABELS = {
  SUBMITTED: 'Submitted',
  UNDER_REVIEW: 'Under review',
  IN_PROCESS: 'In process',
  SHORTLISTED: 'Shortlisted',
  SELECTED: 'Selected',
  REJECTED: 'Rejected',
  WITHDRAWN: 'Withdrawn',
};

function formatDateTime(value) {
  if (!value) return '—';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return value;
  return d.toLocaleString([], {
    dateStyle: 'medium',
    timeStyle: 'short',
  });
}

function getStatusBadgeClass(status) {
  const s = String(status || '').toUpperCase();
  switch (s) {
    case 'SUBMITTED':
      return 'app-badge--submitted';
    case 'UNDER_REVIEW':
    case 'IN_PROCESS':
    case 'SHORTLISTED':
      return 'app-badge--progress';
    case 'SELECTED':
      return 'app-badge--selected';
    case 'REJECTED':
      return 'app-badge--rejected';
    case 'WITHDRAWN':
      return 'app-badge--withdrawn';
    default:
      return 'app-badge--neutral';
  }
}

function getRoundBadgeClass(displayCopy) {
  switch (displayCopy) {
    case 'Qualified for next round':
      return 'app-badge--selected';
    case 'Not selected':
      return 'app-badge--rejected';
    case 'Result pending':
    default:
      return 'app-badge--progress';
  }
}

export default function StudentApplicationsPage() {

  const [applications, setApplications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  // Timeline modal state
  const [timelineAppId, setTimelineAppId] = useState(null);
  const [timelineData, setTimelineData] = useState(null);
  const [timelineLoading, setTimelineLoading] = useState(false);
  const [timelineError, setTimelineError] = useState(null);

  // Withdrawal modal state
  const [withdrawApp, setWithdrawApp] = useState(null);
  const [withdrawReason, setWithdrawReason] = useState('');
  const [withdrawing, setWithdrawing] = useState(false);
  const [withdrawError, setWithdrawError] = useState(null);

  const loadApplications = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchStudentApplications();
      setApplications(data || []);
    } catch (err) {
      setError(err.message || 'Unable to load applications');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let ignore = false;
    fetchStudentApplications()
      .then((data) => {
        if (!ignore) {
          setApplications(data || []);
          setLoading(false);
        }
      })
      .catch((err) => {
        if (!ignore) {
          setError(err.message || 'Unable to load applications');
          setLoading(false);
        }
      });
    return () => {
      ignore = true;
    };
  }, []);

  async function openTimeline(appId) {
    setTimelineAppId(appId);
    setTimelineLoading(true);
    setTimelineError(null);
    try {
      const data = await fetchApplicationTimeline(appId);
      setTimelineData(data);
    } catch (err) {
      setTimelineError(err.message || 'Unable to load timeline');
    } finally {
      setTimelineLoading(false);
    }
  }

  function closeTimeline() {
    setTimelineAppId(null);
    setTimelineData(null);
    setTimelineError(null);
  }

  function openWithdrawModal(app) {
    setWithdrawApp(app);
    setWithdrawReason('');
    setWithdrawError(null);
  }

  function closeWithdrawModal() {
    if (withdrawing) return;
    setWithdrawApp(null);
    setWithdrawReason('');
    setWithdrawError(null);
  }

  async function handleConfirmWithdraw() {
    if (!withdrawApp || withdrawing) return;
    setWithdrawing(true);
    setWithdrawError(null);
    try {
      await withdrawApplication(withdrawApp.applicationId, withdrawReason);
      closeWithdrawModal();
      await loadApplications();
    } catch (err) {
      setWithdrawError(err.message || 'Failed to withdraw application');
    } finally {
      setWithdrawing(false);
    }
  }

  return (
    <main className="student-apps">
      <header className="student-apps__header">
        <div>
          <p className="student-apps__eyebrow">APPLICATION TRACKING</p>
          <h1>My applications</h1>
          <p>
            Track your submitted placement applications, view decision history timelines,
            or withdraw eligible applications before the deadline.
          </p>
        </div>

        <button
          type="button"
          className="student-apps__refresh-btn"
          onClick={loadApplications}
          disabled={loading}
          aria-label="Refresh application list"
        >
          <RefreshCw size={16} aria-hidden="true" className={loading ? 'spin' : ''} />
          Refresh
        </button>
      </header>

      {error && (
        <div className="student-apps__alert student-apps__alert--error" role="alert">
          <AlertTriangle size={18} aria-hidden="true" />
          <span>{error}</span>
          <button type="button" onClick={loadApplications}>
            Retry
          </button>
        </div>
      )}

      {loading && !error && (
        <div className="student-apps__loading" role="status">
          <Clock size={24} className="spin" aria-hidden="true" />
          <p>Loading your applications…</p>
        </div>
      )}

      {!loading && !error && applications.length === 0 && (
        <div className="student-apps__empty">
          <FileText size={48} aria-hidden="true" />
          <h2>No applications yet</h2>
          <p>
            You haven’t applied to any campus placement drives yet. Check available drives to see
            where you meet eligibility.
          </p>
          <Link to="/drives" className="student-apps__cta-btn">
            Explore available drives
            <ArrowRight size={16} aria-hidden="true" />
          </Link>
        </div>
      )}

      {!loading && !error && applications.length > 0 && (
        <section className="student-apps__grid" aria-label="Applications list">
          {applications.map((app) => (
            <article key={app.applicationId} className="student-apps__card">
              <div className="student-apps__card-header">
                <div>
                  <span className="student-apps__company">
                    <Building2 size={15} aria-hidden="true" />
                    {app.companyName || 'Campus Partner'}
                  </span>
                  <h2 className="student-apps__title">{app.driveTitle}</h2>
                  {app.role && <p className="student-apps__role">{app.role}</p>}
                </div>

                <span
                  className={`student-apps__badge ${getStatusBadgeClass(app.applicationStatus)}`}
                >
                  {STATUS_LABELS[app.applicationStatus] || app.applicationStatus}
                </span>
              </div>

              <div className="student-apps__meta-grid">
                <div>
                  <span className="student-apps__meta-label">Applied on</span>
                  <span className="student-apps__meta-val">
                    <Calendar size={13} aria-hidden="true" />
                    {formatDateTime(app.appliedAt)}
                  </span>
                </div>

                <div>
                  <span className="student-apps__meta-label">Deadline</span>
                  <span className="student-apps__meta-val">
                    <Clock size={13} aria-hidden="true" />
                    {formatDateTime(app.applicationDeadline)}
                  </span>
                </div>

                {app.location && (
                  <div>
                    <span className="student-apps__meta-label">Location</span>
                    <span className="student-apps__meta-val">{app.location}</span>
                  </div>
                )}

                <div>
                  <span className="student-apps__meta-label">Drive status</span>
                  <span className="student-apps__meta-val">{app.driveStatus}</span>
                </div>
              </div>

              {app.applicationStatus === 'WITHDRAWN' && (
                <div className="student-apps__withdrawn-box">
                  <p>
                    <strong>Withdrawn:</strong> {formatDateTime(app.withdrawnAt)}
                  </p>
                  {app.withdrawalReason && (
                    <p className="student-apps__withdrawn-reason">
                      <em>&ldquo;{app.withdrawalReason}&rdquo;</em>
                    </p>
                  )}
                  <p className="student-apps__withdrawn-note">
                    Withdrawn applications cannot be resubmitted.
                  </p>
                </div>
              )}

              <div className="student-apps__snapshots">
                <span title="Drive criteria snapshot version">Criteria v{app.criteriaVersion}</span>
                <span title="Student academic record snapshot version">Academic v{app.academicVersion}</span>
                {app.resumeVersionId && (
                  <span title="Submitted resume snapshot ID">Resume #{app.resumeVersionId}</span>
                )}
              </div>

              <div className="student-apps__card-actions">
                <button
                  type="button"
                  className="student-apps__timeline-btn"
                  onClick={() => openTimeline(app.applicationId)}
                >
                  <History size={15} aria-hidden="true" />
                  View timeline
                </button>

                {app.canWithdraw && (
                  <button
                    type="button"
                    className="student-apps__withdraw-btn"
                    onClick={() => openWithdrawModal(app)}
                  >
                    <XCircle size={15} aria-hidden="true" />
                    Withdraw
                  </button>
                )}
              </div>
            </article>
          ))}
        </section>
      )}

      {/* Timeline Modal */}
      {timelineAppId && (
        <div className="student-apps__modal-backdrop" onClick={closeTimeline}>
          <div
            className="student-apps__modal"
            onClick={(e) => e.stopPropagation()}
            role="dialog"
            aria-modal="true"
            aria-labelledby="timeline-modal-title"
          >
            <div className="student-apps__modal-header">
              <h2 id="timeline-modal-title">Application Timeline</h2>
              <button
                type="button"
                className="student-apps__modal-close"
                onClick={closeTimeline}
                aria-label="Close timeline"
              >
                <X size={18} aria-hidden="true" />
              </button>
            </div>

            <div className="student-apps__modal-body">
              {timelineLoading && (
                <div className="student-apps__loading" role="status">
                  <Clock size={20} className="spin" aria-hidden="true" />
                  <p>Fetching timeline audit events…</p>
                </div>
              )}

              {timelineError && (
                <div className="student-apps__alert student-apps__alert--error" role="alert">
                  <AlertTriangle size={16} aria-hidden="true" />
                  <span>{timelineError}</span>
                </div>
              )}

              {timelineData && (
                <div>
                  <div className="student-apps__timeline-meta">
                    <div className="student-apps__timeline-meta-top">
                      <div>
                        <span className="student-apps__timeline-company">
                          <Building2 size={15} aria-hidden="true" />
                          {timelineData.companyName || 'Campus Partner'}
                        </span>
                        <h3 className="student-apps__timeline-title">{timelineData.driveTitle}</h3>
                        {(timelineData.role || timelineData.location) && (
                          <p className="student-apps__timeline-sub">
                            {timelineData.role} {timelineData.role && timelineData.location ? '• ' : ''}
                            {timelineData.location}
                          </p>
                        )}
                      </div>
                      <span className={`student-apps__badge ${getStatusBadgeClass(timelineData.currentStatus)}`}>
                        {STATUS_LABELS[timelineData.currentStatus] || timelineData.currentStatus}
                      </span>
                    </div>
                  </div>

                  {/* T29: Student Result Timeline - Placement Rounds */}
                  <div className="student-apps__rounds-section">
                    <h3 className="student-apps__section-title">
                      <Award size={18} aria-hidden="true" />
                      Selection Rounds & Outcomes
                    </h3>

                    {timelineData.rounds && timelineData.rounds.length > 0 ? (
                      <div className="student-apps__rounds-list">
                        {timelineData.rounds.map((round) => (
                          <div
                            key={round.roundId || round.roundSequence}
                            className={`student-apps__round-card ${
                              round.displayCopy === 'Not selected'
                                ? 'student-apps__round-card--terminal'
                                : round.displayCopy === 'Qualified for next round'
                                ? 'student-apps__round-card--qualified'
                                : 'student-apps__round-card--pending'
                            }`}
                          >
                            <div className="student-apps__round-header">
                              <div>
                                <div className="student-apps__round-seq">
                                  <span>Round {round.roundSequence}</span>
                                  <span className="student-apps__round-type">{round.roundType}</span>
                                </div>
                                <h4 className="student-apps__round-name">{round.roundName}</h4>
                              </div>

                              <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                                <span className={`student-apps__badge ${getRoundBadgeClass(round.displayCopy)}`}>
                                  {round.displayCopy}
                                </span>
                                {round.isCorrected && (
                                  <span
                                    className="student-apps__badge"
                                    style={{
                                      background: '#fef3c7',
                                      color: '#92400e',
                                      border: '1px solid #fde68a',
                                      fontSize: '0.75rem',
                                      fontWeight: 600,
                                    }}
                                  >
                                    Updated
                                  </span>
                                )}
                              </div>
                            </div>

                            {round.description && (
                              <p className="student-apps__round-desc">{round.description}</p>
                            )}

                            <div className="student-apps__round-details">
                              {round.studentScore && (
                                <div className="student-apps__round-score">
                                  <strong>Score:</strong> {round.studentScore}
                                </div>
                              )}

                              <div className="student-apps__round-status-row">
                                <span className="student-apps__round-pub">
                                  {round.resultsPublished ? (
                                    <>
                                      <CheckCircle2 size={13} className="text-success" />
                                      Published {formatDateTime(round.publishedAt)}
                                    </>
                                  ) : (
                                    <>
                                      <Clock size={13} className="text-warning" />
                                      Evaluation in progress
                                    </>
                                  )}
                                </span>
                              </div>
                            </div>

                            {round.isCorrected && round.correctionSummary && (
                              <div
                                className="student-apps__round-advice"
                                style={{
                                  marginTop: '8px',
                                  borderLeftColor: '#f59e0b',
                                  background: '#fffbeb',
                                  color: '#92400e',
                                }}
                              >
                                <p>
                                  <strong>Notice:</strong> {round.correctionSummary}
                                </p>
                              </div>
                            )}

                            {round.nextStepAdvice && (
                              <div className="student-apps__round-advice">
                                <p>{round.nextStepAdvice}</p>
                              </div>
                            )}
                          </div>
                        ))}
                      </div>
                    ) : (
                      <div className="student-apps__rounds-empty">
                        <Clock size={24} aria-hidden="true" />
                        <p>No evaluation rounds have been scheduled yet for this drive.</p>
                      </div>
                    )}
                  </div>

                  {/* Application History & Audit Events */}
                  <details className="student-apps__audit-collapsible">
                    <summary className="student-apps__audit-summary">
                      <History size={16} aria-hidden="true" />
                      Application Audit Events ({timelineData.events ? timelineData.events.length : 0})
                    </summary>
                    <ol className="student-apps__timeline-list">
                      {timelineData.events && timelineData.events.length > 0 ? (
                        timelineData.events.map((ev, index) => (
                          <li key={ev.auditId || index} className="student-apps__timeline-item">
                            <div className="student-apps__timeline-marker">
                              {ev.eventType === 'WITHDRAWN' ? (
                                <XCircle size={16} className="text-danger" />
                              ) : ev.eventType === 'APPLIED' ? (
                                <CheckCircle2 size={16} className="text-success" />
                              ) : (
                                <History size={16} className="text-primary" />
                              )}
                            </div>
                            <div className="student-apps__timeline-content">
                              <div className="student-apps__timeline-heading">
                                <span className="student-apps__timeline-event">{ev.eventType}</span>
                                <span className="student-apps__timeline-time">
                                  {formatDateTime(ev.timestamp)}
                                </span>
                              </div>

                              {ev.fromStatus && ev.toStatus && (
                                <p className="student-apps__timeline-transition">
                                  {STATUS_LABELS[ev.fromStatus] || ev.fromStatus} &rarr;{' '}
                                  <strong>{STATUS_LABELS[ev.toStatus] || ev.toStatus}</strong>
                                </p>
                              )}

                              {ev.reason && (
                                <p className="student-apps__timeline-reason">
                                  Note: {ev.reason}
                                </p>
                              )}

                              <span className="student-apps__timeline-actor">
                                Recorded by {ev.actorRole}
                              </span>
                            </div>
                          </li>
                        ))
                      ) : (
                        <p className="student-apps__timeline-empty">No audit events recorded.</p>
                      )}
                    </ol>
                  </details>
                </div>
              )}

            </div>

            <div className="student-apps__modal-footer">
              <button type="button" onClick={closeTimeline}>
                Close
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Withdrawal Confirmation Modal */}
      {withdrawApp && (
        <div className="student-apps__modal-backdrop" onClick={closeWithdrawModal}>
          <div
            className="student-apps__modal student-apps__modal--withdraw"
            onClick={(e) => e.stopPropagation()}
            role="dialog"
            aria-modal="true"
            aria-labelledby="withdraw-modal-title"
          >
            <div className="student-apps__modal-header">
              <h2 id="withdraw-modal-title">Withdraw Application</h2>
              <button
                type="button"
                className="student-apps__modal-close"
                onClick={closeWithdrawModal}
                disabled={withdrawing}
                aria-label="Cancel withdrawal"
              >
                <X size={18} aria-hidden="true" />
              </button>
            </div>

            <div className="student-apps__modal-body">
              <div className="student-apps__withdraw-warning" role="alert">
                <AlertTriangle size={20} aria-hidden="true" />
                <div>
                  <strong>Withdrawal is irreversible!</strong>
                  <p>
                    Once withdrawn, you cannot reapply to <strong>{withdrawApp.driveTitle}</strong>.
                    Your application status will be permanently set to Withdrawn.
                  </p>
                </div>
              </div>

              {withdrawError && (
                <div className="student-apps__alert student-apps__alert--error" role="alert">
                  <AlertTriangle size={16} aria-hidden="true" />
                  <span>{withdrawError}</span>
                </div>
              )}

              <div className="student-apps__withdraw-form">
                <label htmlFor="withdraw-reason">
                  <span>Optional reason (max 500 characters):</span>
                  <span className="student-apps__char-count">{withdrawReason.length} / 500</span>
                </label>
                <textarea
                  id="withdraw-reason"
                  rows={3}
                  maxLength={500}
                  value={withdrawReason}
                  onChange={(e) => setWithdrawReason(e.target.value)}
                  placeholder="e.g., Decided to prioritize higher studies or competing offer"
                  disabled={withdrawing}
                />
              </div>
            </div>

            <div className="student-apps__modal-footer">
              <button
                type="button"
                className="student-apps__btn-secondary"
                onClick={closeWithdrawModal}
                disabled={withdrawing}
              >
                Keep application
              </button>

              <button
                type="button"
                className="student-apps__btn-danger"
                onClick={handleConfirmWithdraw}
                disabled={withdrawing}
              >
                {withdrawing ? 'Withdrawing…' : 'Confirm withdrawal'}
              </button>
            </div>
          </div>
        </div>
      )}
    </main>
  );
}
