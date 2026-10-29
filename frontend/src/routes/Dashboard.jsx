import { useEffect, useState, useCallback } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowRight,
  CheckCircle2,
  AlertCircle,
  Clock,
  BriefcaseBusiness,
  Calendar,
  Award,
  GraduationCap,
  UserRound,
  RefreshCw,
  LogOut,
  AlertTriangle,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { fetchStudentDashboardSummary } from '../api/authApi';
import './Dashboard.css';

export default function Dashboard({ initialSummary = null }) {
  const { user, logout } = useAuth();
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
      const data = await fetchStudentDashboardSummary();
      setSummary(data);
    } catch (err) {
      setError(err.message || 'Unable to load student placement dashboard.');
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

  const profile = summary?.profile;
  const academics = summary?.academics;
  const drives = summary?.activeDrives;
  const schedule = summary?.upcomingSchedule;
  const offers = summary?.offers;

  return (
    <div className="student-dashboard" data-testid="student-dashboard">
      <header className="student-dashboard__header">
        <div>
          <p className="student-dashboard__eyebrow">STUDENT PLACEMENT PORTAL</p>
          <h1>Candidate Dashboard</h1>
          <p className="student-dashboard__subtitle">
            Welcome back, {user?.email}. Track your placement readiness, active drives, upcoming interviews, and job offers.
          </p>
        </div>
        <div className="student-dashboard__header-actions">
          <button
            type="button"
            className="student-dashboard__refresh-btn"
            onClick={() => loadSummary(true)}
            disabled={loading || refreshing}
            aria-label="Refresh dashboard data"
          >
            <RefreshCw className={refreshing ? 'spinning' : ''} size={16} />
            <span>{refreshing ? 'Refreshing...' : 'Refresh'}</span>
          </button>
          <button
            type="button"
            className="student-dashboard__logout-btn"
            onClick={logout}
            aria-label="Log out of account"
          >
            <LogOut size={16} />
            <span>Log out</span>
          </button>
        </div>
      </header>

      {error && (
        <section className="student-dashboard__error-banner" role="alert">
          <AlertTriangle size={20} className="student-dashboard__error-icon" />
          <div className="student-dashboard__error-content">
            <strong>Unable to load dashboard</strong>
            <p>{error}</p>
          </div>
          <button
            type="button"
            className="student-dashboard__retry-btn"
            onClick={() => loadSummary(false)}
          >
            Retry
          </button>
        </section>
      )}

      {loading && !summary && (
        <div className="student-dashboard__skeleton-grid" aria-label="Loading candidate dashboard">
          {[1, 2, 3, 4, 5].map((idx) => (
            <div key={idx} className="student-dashboard__card student-dashboard__card--skeleton">
              <div className="skeleton-line skeleton-title" />
              <div className="skeleton-line skeleton-count" />
              <div className="skeleton-line skeleton-desc" />
              <div className="skeleton-line skeleton-btn" />
            </div>
          ))}
        </div>
      )}

      {!loading && summary && (
        <>
          {/* Priority Action Banner */}
          {offers?.pendingCount > 0 ? (
            <section className="student-dashboard__alert-banner student-dashboard__alert-banner--offer" role="alert">
              <div className="student-dashboard__alert-content">
                <Award size={24} className="student-dashboard__alert-icon" />
                <div>
                  <strong>Action Required: Placement Offer Awaiting Your Decision</strong>
                  <p>
                    You have {offers.pendingCount} formal placement offer{offers.pendingCount > 1 ? 's' : ''} pending your response.
                    {offers.hasExpiringSoon && ' An offer expires within the next 24 hours!'}
                  </p>
                </div>
              </div>
              <Link to="/offers" className="student-dashboard__alert-btn">
                <span>Respond to Offers</span>
                <ArrowRight size={16} />
              </Link>
            </section>
          ) : !profile?.isComplete ? (
            <section className="student-dashboard__alert-banner student-dashboard__alert-banner--warning">
              <div className="student-dashboard__alert-content">
                <AlertCircle size={24} className="student-dashboard__alert-icon" />
                <div>
                  <strong>Profile Incomplete — Placement Registration Incomplete</strong>
                  <p>{profile?.nextAction}. Complete all required profile items to be eligible for campus drives.</p>
                </div>
              </div>
              <Link to="/profile" className="student-dashboard__alert-btn">
                <span>Complete Profile</span>
                <ArrowRight size={16} />
              </Link>
            </section>
          ) : academics?.status !== 'VERIFIED' ? (
            <section className="student-dashboard__alert-banner student-dashboard__alert-banner--info">
              <div className="student-dashboard__alert-content">
                <GraduationCap size={24} className="student-dashboard__alert-icon" />
                <div>
                  <strong>Academic Verification Status: {academics?.statusLabel}</strong>
                  <p>
                    {academics?.hasPendingCorrection
                      ? 'Your academic correction request is being reviewed by the placement office.'
                      : 'Ensure verified marks are on file so recruiters can confirm your interview qualification.'}
                  </p>
                </div>
              </div>
              <Link to={academics?.targetUrl || '/academics'} className="student-dashboard__alert-btn">
                <span>View Academics</span>
                <ArrowRight size={16} />
              </Link>
            </section>
          ) : (
            <section className="student-dashboard__alert-banner student-dashboard__alert-banner--success">
              <div className="student-dashboard__alert-content">
                <CheckCircle2 size={24} className="student-dashboard__alert-icon text-success" />
                <div>
                  <strong>Placement Ready: Profile and Academics Verified</strong>
                  <p>You meet all enrollment prerequisites and are eligible to apply for scheduled campus recruitment drives.</p>
                </div>
              </div>
              <Link to="/drives" className="student-dashboard__alert-btn">
                <span>Browse Drives</span>
                <ArrowRight size={16} />
              </Link>
            </section>
          )}

          {/* Actionable Cards Grid */}
          <main className="student-dashboard__grid">
            {/* 1. Profile Completeness Card */}
            <article className={`student-dashboard__card ${!profile?.isComplete ? 'student-dashboard__card--attention' : ''}`}>
              <div className="student-dashboard__card-top">
                <div className="student-dashboard__icon-badge">
                  <UserRound size={20} />
                </div>
                <span className={`student-dashboard__badge ${profile?.isComplete ? 'student-dashboard__badge--success' : 'student-dashboard__badge--warning'}`}>
                  {profile?.isComplete ? '100% Complete' : `${profile?.completenessPercentage || 0}% Complete`}
                </span>
              </div>
              <h2 className="student-dashboard__card-title">Profile Completeness</h2>
              <div className="student-dashboard__progress-container">
                <div className="student-dashboard__progress-bar">
                  <div
                    className="student-dashboard__progress-fill"
                    style={{ width: `${profile?.completenessPercentage || 0}%` }}
                  />
                </div>
              </div>
              <p className="student-dashboard__card-description">
                {profile?.isComplete
                  ? 'All mandatory profile sections, skills, and contact details are finalized.'
                  : profile?.nextAction || 'Complete required sections.'}
              </p>
              {profile?.missingRequiredSections && profile.missingRequiredSections.length > 0 && (
                <div className="student-dashboard__missing-tags">
                  {profile.missingRequiredSections.map((sec) => (
                    <span key={sec} className="student-dashboard__missing-tag">{sec}</span>
                  ))}
                </div>
              )}
              <div className="student-dashboard__card-footer">
                <Link to={profile?.targetUrl || '/profile'} className="student-dashboard__action-link">
                  <span>{profile?.isComplete ? 'Review Profile' : 'Complete Profile'}</span>
                  <ArrowRight size={16} />
                </Link>
              </div>
            </article>

            {/* 2. Academic Verification Card */}
            <article className="student-dashboard__card">
              <div className="student-dashboard__card-top">
                <div className="student-dashboard__icon-badge">
                  <GraduationCap size={20} />
                </div>
                <span className={`student-dashboard__badge ${
                  academics?.status === 'VERIFIED'
                    ? 'student-dashboard__badge--success'
                    : academics?.status === 'REJECTED'
                    ? 'student-dashboard__badge--danger'
                    : 'student-dashboard__badge--warning'
                }`}>
                  {academics?.statusLabel || 'Not Submitted'}
                </span>
              </div>
              <h2 className="student-dashboard__card-title">Academic Record</h2>
              <div className="student-dashboard__card-metric">
                <span className="student-dashboard__metric-text">{academics?.statusLabel}</span>
              </div>
              <p className="student-dashboard__card-description">
                {academics?.status === 'VERIFIED'
                  ? 'Your 10th, 12th/Diploma, and undergraduate CGPA have been officially audited and locked.'
                  : academics?.hasPendingCorrection
                  ? 'A correction request has been submitted and is currently pending TPO review.'
                  : 'Submit and verify your official marks to prevent disqualification during company eligibility checks.'}
              </p>
              <div className="student-dashboard__card-footer">
                <Link to={academics?.targetUrl || '/academics'} className="student-dashboard__action-link">
                  <span>Open Academic Record</span>
                  <ArrowRight size={16} />
                </Link>
              </div>
            </article>

            {/* 3. Eligible Placement Drives Card */}
            <article className="student-dashboard__card">
              <div className="student-dashboard__card-top">
                <div className="student-dashboard__icon-badge">
                  <BriefcaseBusiness size={20} />
                </div>
                {drives?.urgentDeadlineCount > 0 ? (
                  <span className="student-dashboard__badge student-dashboard__badge--warning">
                    {drives.urgentDeadlineCount} Closing Soon
                  </span>
                ) : (
                  <span className="student-dashboard__badge student-dashboard__badge--neutral">
                    {drives?.eligibleCount || 0} Open
                  </span>
                )}
              </div>
              <h2 className="student-dashboard__card-title">Eligible Campus Drives</h2>
              <div className="student-dashboard__card-metric">
                <span className="student-dashboard__metric-number">{drives?.eligibleCount || 0}</span>
                <span className="student-dashboard__metric-unit">active drives open</span>
              </div>
              <p className="student-dashboard__card-description">
                {drives?.eligibleCount === 0
                  ? 'No recruitment drives are currently accepting applications. Check back soon.'
                  : drives?.urgentDeadlineCount > 0
                  ? `${drives.urgentDeadlineCount} drive deadline${drives.urgentDeadlineCount > 1 ? 's' : ''} closing in the next 48 hours. Submit your application.`
                  : 'Browse verified company recruitment drives and submit job applications.'}
              </p>
              <div className="student-dashboard__card-footer">
                <Link to={drives?.targetUrl || '/drives'} className="student-dashboard__action-link">
                  <span>Browse Campus Drives</span>
                  <ArrowRight size={16} />
                </Link>
              </div>
            </article>

            {/* 4. Upcoming Interview Schedule Card */}
            <article className="student-dashboard__card">
              <div className="student-dashboard__card-top">
                <div className="student-dashboard__icon-badge">
                  <Calendar size={20} />
                </div>
                <span className="student-dashboard__badge student-dashboard__badge--neutral">
                  {schedule?.count || 0} Scheduled
                </span>
              </div>
              <h2 className="student-dashboard__card-title">Upcoming Interviews</h2>
              {schedule?.nextInterview ? (
                <div className="student-dashboard__next-interview">
                  <div className="student-dashboard__next-company">{schedule.nextInterview.companyName}</div>
                  <div className="student-dashboard__next-round">{schedule.nextInterview.roundName}</div>
                  <div className="student-dashboard__next-details">
                    <span>
                      <Clock size={14} />
                      {new Date(schedule.nextInterview.startTime).toLocaleDateString([], { month: 'short', day: 'numeric' })}{' '}
                      at {new Date(schedule.nextInterview.startTime).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                    </span>
                    <span>Venue: {schedule.nextInterview.roomName}</span>
                  </div>
                </div>
              ) : (
                <div className="student-dashboard__card-metric">
                  <span className="student-dashboard__metric-number">0</span>
                  <span className="student-dashboard__metric-unit">upcoming interviews</span>
                </div>
              )}
              <p className="student-dashboard__card-description">
                {schedule?.count === 0
                  ? 'No interview slots are currently scheduled. Schedules will appear once round shortlists are published.'
                  : 'View venue directions, panel details, and export calendar feeds for your interviews.'}
              </p>
              <div className="student-dashboard__card-footer">
                <Link to={schedule?.targetUrl || '/schedules'} className="student-dashboard__action-link">
                  <span>View My Schedules</span>
                  <ArrowRight size={16} />
                </Link>
              </div>
            </article>

            {/* 5. Placement Offers Card */}
            <article className={`student-dashboard__card ${offers?.pendingCount > 0 ? 'student-dashboard__card--offer' : ''}`}>
              <div className="student-dashboard__card-top">
                <div className="student-dashboard__icon-badge">
                  <Award size={20} />
                </div>
                {offers?.pendingCount > 0 ? (
                  <span className="student-dashboard__badge student-dashboard__badge--warning">
                    {offers.pendingCount} Action Needed
                  </span>
                ) : offers?.acceptedCount > 0 ? (
                  <span className="student-dashboard__badge student-dashboard__badge--success">Offer Accepted</span>
                ) : (
                  <span className="student-dashboard__badge student-dashboard__badge--neutral">No Active Offers</span>
                )}
              </div>
              <h2 className="student-dashboard__card-title">Placement Offers</h2>
              <div className="student-dashboard__card-metric">
                <span className="student-dashboard__metric-number">{offers?.pendingCount || 0}</span>
                <span className="student-dashboard__metric-unit">pending candidate decision</span>
              </div>
              <div className="student-dashboard__card-breakdown">
                <span>{offers?.acceptedCount || 0} accepted</span>
                {offers?.hasExpiringSoon && <span className="text-warning">• Expiring Soon!</span>}
              </div>
              <p className="student-dashboard__card-description">
                {offers?.pendingCount > 0
                  ? 'Review job terms, CTC compensation breakdown, and accept, defer, or reject your offer.'
                  : offers?.acceptedCount > 0
                  ? 'Congratulations! You have accepted a placement offer. Review your offer letter terms anytime.'
                  : 'Formal placement offers issued by recruiters will appear here for your review and response.'}
              </p>
              <div className="student-dashboard__card-footer">
                <Link to={offers?.targetUrl || '/offers'} className="student-dashboard__action-link">
                  <span>Review Placement Offers</span>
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
