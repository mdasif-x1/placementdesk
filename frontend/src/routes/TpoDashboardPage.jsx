import { useEffect, useState, useCallback } from 'react';
import { Link } from 'react-router-dom';
import {
  Users,
  GraduationCap,
  BriefcaseBusiness,
  ShieldAlert,
  Award,
  ClipboardList,
  RefreshCw,
  ArrowRight,
  AlertTriangle,
} from 'lucide-react';
import { fetchTpoDashboardSummary } from '../api/authApi';
import './TpoDashboardPage.css';

export default function TpoDashboardPage({ initialSummary = null, currentUser = null }) {
  const tpoName = currentUser?.fullName || (currentUser?.email ? currentUser.email.split('@')[0] : 'Administrator');
  const [summary, setSummary] = useState(initialSummary);
  const [loading, setLoading] = useState(!initialSummary);
  const [error, setError] = useState('');
  const [refreshing, setRefreshing] = useState(false);

  const loadSummary = useCallback(async (isRefresh = false) => {
    if (isRefresh) {
      setRefreshing(true);
    } else if (!summary) {
      setLoading(true);
    }
    setError('');

    try {
      const data = await fetchTpoDashboardSummary();
      setSummary(data);
    } catch (err) {
      setError(err.message || 'Unable to load placement administration dashboard. Please try again.');
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, [summary]);

  useEffect(() => {
    if (!initialSummary) {
      loadSummary();
    }
  }, [loadSummary, initialSummary]);

  const totalPendingActionItems = summary
    ? (summary.accountApprovals?.pendingCount || 0) +
      (summary.academicReviews?.totalPendingCount || 0) +
      (summary.reliability?.openIssuesCount || 0) +
      (summary.offers?.pendingDecisionCount || 0)
    : 0;

  return (
    <div className="tpo-dashboard" data-testid="tpo-dashboard">
      <header className="tpo-dashboard__header">
        <div>
          <h1>Operations & Risk Queues</h1>
          <p className="tpo-dashboard__subtitle">
            Welcome back, {tpoName}.
          </p>
        </div>
        <div className="tpo-dashboard__header-actions">
          <button
            type="button"
            className="tpo-dashboard__refresh-btn"
            onClick={() => loadSummary(true)}
            disabled={loading || refreshing}
            aria-label="Refresh dashboard data"
          >
            <RefreshCw className={refreshing ? 'spinning' : ''} size={16} />
            <span>{refreshing ? 'Updating...' : 'Refresh'}</span>
          </button>
        </div>
      </header>

      {error && (
        <section className="tpo-dashboard__error-banner" role="alert">
          <AlertTriangle size={20} className="tpo-dashboard__error-icon" />
          <div className="tpo-dashboard__error-content">
            <strong>Unable to refresh operations dashboard</strong>
            <p>{error}</p>
          </div>
          <button
            type="button"
            className="tpo-dashboard__retry-btn"
            onClick={() => loadSummary(false)}
          >
            Retry
          </button>
        </section>
      )}

      {loading && !summary && (
        <div className="tpo-dashboard__grid tpo-dashboard__skeleton-grid" aria-label="Loading dashboard metrics">
          {[1, 2, 3, 4, 5, 6].map((idx) => (
            <div key={idx} className="tpo-dashboard__card tpo-dashboard__card--skeleton">
              <div className="skeleton-line skeleton-title tpo-dashboard__skeleton-line tpo-dashboard__skeleton-line--title" />
              <div className="skeleton-line skeleton-count tpo-dashboard__skeleton-line tpo-dashboard__skeleton-line--metric" />
              <div className="skeleton-line skeleton-desc tpo-dashboard__skeleton-line" />
              <div className="skeleton-line skeleton-btn tpo-dashboard__skeleton-line tpo-dashboard__skeleton-line--btn" />
            </div>
          ))}
        </div>
      )}

      {!loading && summary && (
        <>
          <section className="tpo-dashboard__overview-banner">
            <div className="tpo-dashboard__overview-metric">
              <span className="tpo-dashboard__overview-label">Active Campus Drives</span>
              <strong className="tpo-dashboard__overview-value">{summary.drives?.activePublishedCount || 0}</strong>
            </div>
            <div className="tpo-dashboard__overview-divider" />
            <div className="tpo-dashboard__overview-metric">
              <span className="tpo-dashboard__overview-label">Pending Operational Items</span>
              <strong className={`tpo-dashboard__overview-value ${totalPendingActionItems > 0 ? 'text-warning' : 'text-success'}`}>
                {totalPendingActionItems}
              </strong>
            </div>
            <div className="tpo-dashboard__overview-divider" />
            <div className="tpo-dashboard__overview-metric">
              <span className="tpo-dashboard__overview-label">Confirmed Placements</span>
              <strong className="tpo-dashboard__overview-value text-success">{summary.offers?.acceptedCount || 0}</strong>
            </div>
            <div className="tpo-dashboard__overview-divider" />
            <div className="tpo-dashboard__overview-metric">
              <span className="tpo-dashboard__overview-label">Active Board Sessions</span>
              <strong className="tpo-dashboard__overview-value">{summary.operations?.activeSessionsCount || 0}</strong>
            </div>
          </section>

          <main className="tpo-dashboard__grid">
            {/* 1. Student Account Approvals */}
            <article className={`tpo-dashboard__card ${summary.accountApprovals?.pendingCount > 0 ? 'tpo-dashboard__card--attention' : ''}`}>
              <div className="tpo-dashboard__card-top">
                <div className="tpo-dashboard__icon-badge">
                  <Users size={20} />
                </div>
                {summary.accountApprovals?.pendingCount > 0 ? (
                  <span className="tpo-dashboard__badge tpo-dashboard__badge--warning">Action Needed</span>
                ) : (
                  <span className="tpo-dashboard__badge tpo-dashboard__badge--success">Queue Clear</span>
                )}
              </div>
              <h2 className="tpo-dashboard__card-title">Student Account Approvals</h2>
              <div className="tpo-dashboard__card-metric">
                <span className="tpo-dashboard__metric-number">{summary.accountApprovals?.pendingCount || 0}</span>
                <span className="tpo-dashboard__metric-unit">registrations pending</span>
              </div>
              <p className="tpo-dashboard__card-description">{summary.accountApprovals?.actionLabel}</p>
              <div className="tpo-dashboard__card-footer">
                <Link
                  to={summary.accountApprovals?.targetUrl || '/admin/students?state=pending'}
                  className="tpo-dashboard__action-link"
                >
                  <span>Open Approvals Queue</span>
                  <ArrowRight size={16} />
                </Link>
              </div>
            </article>

            {/* 2. Academic Verification Queue */}
            <article className={`tpo-dashboard__card ${summary.academicReviews?.totalPendingCount > 0 ? 'tpo-dashboard__card--attention' : ''}`}>
              <div className="tpo-dashboard__card-top">
                <div className="tpo-dashboard__icon-badge">
                  <GraduationCap size={20} />
                </div>
                {summary.academicReviews?.totalPendingCount > 0 ? (
                  <span className="tpo-dashboard__badge tpo-dashboard__badge--warning">Review Required</span>
                ) : (
                  <span className="tpo-dashboard__badge tpo-dashboard__badge--success">All Verified</span>
                )}
              </div>
              <h2 className="tpo-dashboard__card-title">Academic Record Verifications</h2>
              <div className="tpo-dashboard__card-metric">
                <span className="tpo-dashboard__metric-number">{summary.academicReviews?.totalPendingCount || 0}</span>
                <span className="tpo-dashboard__metric-unit">submissions pending</span>
              </div>
              <div className="tpo-dashboard__card-breakdown">
                <span>{summary.academicReviews?.pendingVerificationCount || 0} new verifications</span>
                <span>•</span>
                <span>{summary.academicReviews?.pendingCorrectionCount || 0} correction requests</span>
              </div>
              <p className="tpo-dashboard__card-description">{summary.academicReviews?.actionLabel}</p>
              <div className="tpo-dashboard__card-footer">
                <Link
                  to={summary.academicReviews?.targetUrl || '/admin/academics?status=SUBMITTED'}
                  className="tpo-dashboard__action-link"
                >
                  <span>Review Academic Queue</span>
                  <ArrowRight size={16} />
                </Link>
              </div>
            </article>

            {/* 3. Campus Drives & Drafts */}
            <article className="tpo-dashboard__card">
              <div className="tpo-dashboard__card-top">
                <div className="tpo-dashboard__icon-badge">
                  <BriefcaseBusiness size={20} />
                </div>
                <span className={`tpo-dashboard__badge ${(summary.drives?.activePublishedCount || 0) > 0 ? 'tpo-dashboard__badge--success' : 'tpo-dashboard__badge--neutral'}`}>
                  {summary.drives?.activePublishedCount || 0} Active
                </span>
              </div>
              <h2 className="tpo-dashboard__card-title">Campus Drives & Rounds</h2>
              <div className="tpo-dashboard__card-metric">
                <span className="tpo-dashboard__metric-number">{summary.drives?.activePublishedCount || 0}</span>
                <span className="tpo-dashboard__metric-unit">published drives</span>
              </div>
              <div className="tpo-dashboard__card-breakdown">
                <span>{summary.drives?.draftsCount || 0} drafts</span>
                <span>•</span>
                <span>{summary.drives?.completedCount || 0} completed</span>
              </div>
              <p className="tpo-dashboard__card-description">{summary.drives?.actionLabel}</p>
              <div className="tpo-dashboard__card-footer">
                <Link
                  to={summary.drives?.targetUrl || '/tpo/drive-drafts'}
                  className="tpo-dashboard__action-link"
                >
                  <span>Manage Drive Pipeline</span>
                  <ArrowRight size={16} />
                </Link>
              </div>
            </article>

            {/* 4. Scheduling Reliability Queue (Failed-Work) */}
            <article className={`tpo-dashboard__card ${summary.reliability?.openIssuesCount > 0 ? 'tpo-dashboard__card--danger' : ''}`}>
              <div className="tpo-dashboard__card-top">
                <div className="tpo-dashboard__icon-badge">
                  <ShieldAlert size={20} />
                </div>
                {summary.reliability?.openIssuesCount > 0 ? (
                  <span className="tpo-dashboard__badge tpo-dashboard__badge--danger">Risk Detected</span>
                ) : (
                  <span className="tpo-dashboard__badge tpo-dashboard__badge--success">100% Reliable</span>
                )}
              </div>
              <h2 className="tpo-dashboard__card-title">Operational Reliability Queue</h2>
              <div className="tpo-dashboard__card-metric">
                <span className="tpo-dashboard__metric-number">{summary.reliability?.openIssuesCount || 0}</span>
                <span className="tpo-dashboard__metric-unit">scheduling discrepancies</span>
              </div>
              <p className="tpo-dashboard__card-description">{summary.reliability?.actionLabel}</p>
              <div className="tpo-dashboard__card-footer">
                <Link
                  to={summary.reliability?.targetUrl || '/tpo/failed-work?status=OPEN'}
                  className="tpo-dashboard__action-link"
                >
                  <span>Audit Reliability Queue</span>
                  <ArrowRight size={16} />
                </Link>
              </div>
            </article>

            {/* 5. Placement Offers & Decisions */}
            <article className="tpo-dashboard__card">
              <div className="tpo-dashboard__card-top">
                <div className="tpo-dashboard__icon-badge">
                  <Award size={20} />
                </div>
                <span className="tpo-dashboard__badge tpo-dashboard__badge--success">
                  {summary.offers?.acceptedCount || 0} Placed
                </span>
              </div>
              <h2 className="tpo-dashboard__card-title">Placement Offers & Decisions</h2>
              <div className="tpo-dashboard__card-metric">
                <span className="tpo-dashboard__metric-number">{summary.offers?.pendingDecisionCount || 0}</span>
                <span className="tpo-dashboard__metric-unit">awaiting student decision</span>
              </div>
              <div className="tpo-dashboard__card-breakdown">
                <span>{summary.offers?.acceptedCount || 0} accepted</span>
                <span>•</span>
                <span>{summary.offers?.withdrawnCount || 0} withdrawn</span>
              </div>
              <p className="tpo-dashboard__card-description">{summary.offers?.actionLabel}</p>
              <div className="tpo-dashboard__card-footer">
                <Link
                  to={summary.offers?.targetUrl || '/tpo/offers?status=ISSUED'}
                  className="tpo-dashboard__action-link"
                >
                  <span>Review Placement Offers</span>
                  <ArrowRight size={16} />
                </Link>
              </div>
            </article>

            {/* 6. Placement-Day Operations Board */}
            <article className="tpo-dashboard__card">
              <div className="tpo-dashboard__card-top">
                <div className="tpo-dashboard__icon-badge">
                  <ClipboardList size={20} />
                </div>
                <span className={`tpo-dashboard__badge ${(summary.operations?.activeSessionsCount || 0) > 0 ? 'tpo-dashboard__badge--success' : 'tpo-dashboard__badge--neutral'}`}>
                  {summary.operations?.activeSessionsCount || 0} In Progress
                </span>
              </div>
              <h2 className="tpo-dashboard__card-title">Placement-Day Operations</h2>
              <div className="tpo-dashboard__card-metric">
                <span className="tpo-dashboard__metric-number">{summary.operations?.activeSessionsCount || 0}</span>
                <span className="tpo-dashboard__metric-unit">interview sessions active</span>
              </div>
              <div className="tpo-dashboard__card-breakdown">
                <span>{summary.operations?.completedSessionsCount || 0} sessions completed</span>
              </div>
              <p className="tpo-dashboard__card-description">{summary.operations?.actionLabel}</p>
              <div className="tpo-dashboard__card-footer">
                <Link
                  to={summary.operations?.targetUrl || '/tpo/placement-day'}
                  className="tpo-dashboard__action-link"
                >
                  <span>Open Operations Board</span>
                  <ArrowRight size={16} />
                </Link>
              </div>
            </article>
          </main>
        </>
      )}
    </div>
  );
}
