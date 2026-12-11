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
  Bell,
  Building2,
  MapPin,
  FileText,
  ShieldCheck,
  Sparkles,
  X,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import {
  fetchStudentDashboardSummary,
  fetchStudentProfile,
  fetchStudentApplications,
  fetchMyAnnouncements,
  fetchStudentAvailableDrives,
} from '../api/authApi';
import './Dashboard.css';

export default function Dashboard({ initialSummary = null }) {
  const { user, logout } = useAuth();
  const [summary, setSummary] = useState(initialSummary);
  const [profileDetails, setProfileDetails] = useState(null);
  const [applications, setApplications] = useState([]);
  const [announcements, setAnnouncements] = useState([]);
  const [featuredDrive, setFeaturedDrive] = useState(null);
  const [loading, setLoading] = useState(!initialSummary);
  const [error, setError] = useState('');
  const [refreshing, setRefreshing] = useState(false);
  const [showHowItWorksBanner, setShowHowItWorksBanner] = useState(() => {
    try {
      if (typeof window !== 'undefined' && window.localStorage) {
        return !window.localStorage.getItem('placementdesk_dismiss_about_banner');
      }
    } catch {
      // Safe fallback
    }
    return true;
  });

  function handleDismissHowItWorks() {
    try {
      if (typeof window !== 'undefined' && window.localStorage) {
        window.localStorage.setItem('placementdesk_dismiss_about_banner', 'true');
      }
    } catch {
      // Safe fallback
    }
    setShowHowItWorksBanner(false);
  }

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

      // Supplemental real data queries in parallel (graceful fallback)
      Promise.allSettled([
        fetchStudentProfile(),
        fetchStudentApplications(),
        fetchMyAnnouncements({ page: 0, size: 3 }),
        fetchStudentAvailableDrives({ page: 0, size: 1 }),
      ]).then(([profileRes, appsRes, annRes, drivesRes]) => {
        if (profileRes.status === 'fulfilled' && profileRes.value) {
          setProfileDetails(profileRes.value);
        }
        if (appsRes.status === 'fulfilled' && appsRes.value) {
          const appsData = Array.isArray(appsRes.value)
            ? appsRes.value
            : appsRes.value?.content || [];
          setApplications(appsData);
        }
        if (annRes.status === 'fulfilled' && annRes.value) {
          const annList = Array.isArray(annRes.value)
            ? annRes.value
            : annRes.value?.content || [];
          setAnnouncements(annList);
        }
        if (drivesRes?.status === 'fulfilled' && drivesRes.value) {
          const driveList = Array.isArray(drivesRes.value)
            ? drivesRes.value
            : drivesRes.value?.content || [];
          setFeaturedDrive(driveList[0] || null);
        }
      }).catch(() => {});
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

  // Derive candidate context
  const candidateName = profileDetails?.fullName || user?.fullName || (user?.email ? user.email.split('@')[0] : 'Candidate');
  const candidateRoll = profileDetails?.rollNumber || (user?.rollNumber);
  const candidateBranch = profileDetails?.branch ? profileDetails.branch.toUpperCase() : null;
  const candidateBatch = profileDetails?.batch || (user?.batch);

  return (
    <div className="student-dashboard" data-testid="student-dashboard">
      {/* 1. Header & Identity Section */}
      <header className="student-dashboard__header">
        <div className="student-dashboard__identity-block">
          <h1>Candidate Dashboard</h1>
          <p className="student-dashboard__subtitle">
            Welcome back, {candidateName}.
          </p>

          <div className="student-dashboard__meta-bar">
            {candidateRoll && (
              <span className="student-dashboard__meta-tag">
                Roll: {candidateRoll}
              </span>
            )}
            {candidateBranch && (
              <span className="student-dashboard__meta-tag">
                {candidateBranch}
              </span>
            )}
            {candidateBatch && (
              <span className="student-dashboard__meta-tag">
                Batch {candidateBatch}
              </span>
            )}
            {user?.accountState === 'PENDING_APPROVAL' ? (
              <span className="student-dashboard__status-indicator student-dashboard__status-indicator--pending">
                <Clock size={14} className="text-warning" />
                <span>Pending Approval</span>
              </span>
            ) : user?.accountState === 'DEACTIVATED' ? (
              <span className="student-dashboard__status-indicator student-dashboard__status-indicator--deactivated">
                <AlertTriangle size={14} className="text-danger" />
                <span>Account Deactivated</span>
              </span>
            ) : (
              <span className="student-dashboard__status-indicator">
                <ShieldCheck size={14} className="text-success" />
                <span>Verified Account</span>
              </span>
            )}
          </div>
        </div>

        <div className="student-dashboard__header-actions">
          <button
            type="button"
            className="student-dashboard__refresh-btn"
            onClick={() => loadSummary(true)}
            disabled={loading || refreshing}
            aria-label="Refresh dashboard data"
          >
            <RefreshCw className={refreshing ? 'spinning' : ''} size={15} />
            <span>{refreshing ? 'Refreshing...' : 'Refresh'}</span>
          </button>
          <button
            type="button"
            className="student-dashboard__logout-btn"
            onClick={logout}
            aria-label="Log out of account"
          >
            <LogOut size={15} />
            <span>Log out</span>
          </button>
        </div>
      </header>

      {/* 2. Error Banner */}
      {error && (
        <section className="student-dashboard__error-banner" role="alert">
          <AlertTriangle size={20} className="student-dashboard__error-icon" />
          <div className="student-dashboard__error-content">
            <strong>Unable to load dashboard</strong>
            <p>{error}</p>
          </div>
          <button
            type="button"
            className="student-dashboard__btn--retry"
            onClick={() => loadSummary(false)}
          >
            Retry
          </button>
        </section>
      )}

      {/* 3. Skeleton Loading State */}
      {loading && !summary && (
        <div className="student-dashboard__skeleton-grid" aria-label="Loading candidate dashboard">
          {[1, 2, 3, 4, 5, 6].map((idx) => (
            <div key={idx} className="student-dashboard__card student-dashboard__card--skeleton">
              <div className="student-dashboard__skeleton-line student-dashboard__skeleton-line--title" />
              <div className="student-dashboard__skeleton-line student-dashboard__skeleton-line--short" />
              <div className="student-dashboard__skeleton-line" />
              <div className="student-dashboard__skeleton-line student-dashboard__skeleton-line--btn" />
            </div>
          ))}
        </div>
      )}

      {/* 4. Loaded State Content */}
      {!loading && summary && (
        <>
          {/* Priority Action Alert Banner */}
          {offers?.pendingCount > 0 ? (
            <section className="student-dashboard__alert-banner student-dashboard__alert-banner--offer" role="alert">
              <div className="student-dashboard__alert-content">
                <Award size={22} className="student-dashboard__alert-icon" />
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
                <ArrowRight size={15} />
              </Link>
            </section>
          ) : !profile?.isComplete ? (
            <section className="student-dashboard__alert-banner student-dashboard__alert-banner--profile">
              <div className="student-dashboard__alert-content">
                <AlertCircle size={22} className="student-dashboard__alert-icon" />
                <div>
                  <strong>Profile incomplete</strong>
                  <p>Complete your profile to apply for drives.</p>
                </div>
              </div>
              <Link to="/profile" className="student-dashboard__alert-btn">
                <span>Complete profile</span>
                <ArrowRight size={15} />
              </Link>
            </section>
          ) : academics?.status !== 'VERIFIED' ? (
            <section className="student-dashboard__alert-banner student-dashboard__alert-banner--info">
              <div className="student-dashboard__alert-content">
                <GraduationCap size={22} className="student-dashboard__alert-icon" />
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
                <ArrowRight size={15} />
              </Link>
            </section>
          ) : user?.accountState === 'PENDING_APPROVAL' ? (
            <section className="student-dashboard__alert-banner student-dashboard__alert-banner--warning">
              <div className="student-dashboard__alert-content">
                <Clock size={22} className="student-dashboard__alert-icon" />
                <div>
                  <strong>Account Pending Placement Office Approval</strong>
                  <p>Your profile and academics are saved. The placement cell is reviewing your account before you can apply to campus recruitment drives.</p>
                </div>
              </div>
              <Link to="/profile" className="student-dashboard__alert-btn">
                <span>View Profile</span>
                <ArrowRight size={15} />
              </Link>
            </section>
          ) : (
            <section className="student-dashboard__alert-banner student-dashboard__alert-banner--success">
              <div className="student-dashboard__alert-content">
                <CheckCircle2 size={22} className="student-dashboard__alert-icon text-success" />
                <div>
                  <strong>Placement Ready: Profile and Academics Verified</strong>
                  <p>You meet all enrollment prerequisites and are eligible to apply for scheduled campus recruitment drives.</p>
                </div>
              </div>
              <Link to="/drives" className="student-dashboard__alert-btn">
                <span>Browse Drives</span>
                <ArrowRight size={15} />
              </Link>
            </section>
          )}

          {/* Optional Non-Intrusive Introduction Guide Banner */}
          {showHowItWorksBanner && (
            <section className="student-dashboard__intro-banner" aria-label="Placement guide introduction">
              <div className="student-dashboard__intro-content">
                <Sparkles size={20} className="student-dashboard__intro-icon" />
                <div className="student-dashboard__intro-text">
                  <strong>New to PlacementDesk?</strong>
                  <p>Explore how campus placement drives, academic verification, and offer releases work.</p>
                </div>
              </div>
              <div className="student-dashboard__intro-actions">
                <Link to="/about" className="student-dashboard__intro-btn">
                  <span>How It Works</span>
                  <ArrowRight size={14} />
                </Link>
                <button
                  type="button"
                  className="student-dashboard__intro-dismiss"
                  onClick={handleDismissHowItWorks}
                  aria-label="Dismiss guide banner"
                  title="Dismiss guide banner"
                >
                  <X size={16} />
                </button>
              </div>
            </section>
          )}

          {/* Key Placement Metrics Overview Strip */}
          <div className="student-dashboard__metrics-strip">
            <div className="student-dashboard__metric-cell">
              <span className="student-dashboard__metric-label">Profile Readiness</span>
              <div className="student-dashboard__metric-value-row">
                <span className="student-dashboard__metric-huge">
                  {profile?.completenessPercentage || 0}%
                </span>
                <span className={`student-dashboard__badge ${profile?.isComplete ? 'student-dashboard__badge--success' : 'student-dashboard__badge--warning'}`}>
                  {profile?.isComplete ? 'Complete' : 'Incomplete'}
                </span>
              </div>
              <span className="student-dashboard__metric-hint">
                {profile?.isComplete ? 'All prerequisites met' : profile?.nextAction || 'Action needed'}
              </span>
            </div>

            <div className="student-dashboard__metric-cell">
              <span className="student-dashboard__metric-label">Eligible Drives</span>
              <div className="student-dashboard__metric-value-row">
                <span className="student-dashboard__metric-huge">
                  {drives?.eligibleCount || 0}
                </span>
                <span className="student-dashboard__badge student-dashboard__badge--neutral">
                  Open
                </span>
              </div>
              <span className="student-dashboard__metric-hint">
                {drives?.urgentDeadlineCount > 0 ? `${drives.urgentDeadlineCount} closing soon` : 'Accepting applications'}
              </span>
            </div>

            <div className="student-dashboard__metric-cell">
              <span className="student-dashboard__metric-label">My Applications</span>
              <div className="student-dashboard__metric-value-row">
                <span className="student-dashboard__metric-huge">
                  {applications.length}
                </span>
                <span className={`student-dashboard__badge ${applications.length > 0 ? 'student-dashboard__badge--submitted' : 'student-dashboard__badge--neutral'}`}>
                  {applications.length > 0 ? 'In Process' : 'None'}
                </span>
              </div>
              <span className="student-dashboard__metric-hint">Active recruitment tracks</span>
            </div>

            <div className="student-dashboard__metric-cell">
              <span className="student-dashboard__metric-label">Upcoming Interviews</span>
              <div className="student-dashboard__metric-value-row">
                <span className="student-dashboard__metric-huge">
                  {schedule?.count || 0}
                </span>
                <span className="student-dashboard__badge student-dashboard__badge--neutral">
                  Scheduled
                </span>
              </div>
              <span className="student-dashboard__metric-hint">
                {schedule?.nextInterview ? schedule.nextInterview.companyName : 'No rounds today'}
              </span>
            </div>
          </div>

          {/* Main Two-Column Personal Placement Workspace */}
          <div className="student-dashboard__workspace">
            {/* Primary Content Column */}
            <div className="student-dashboard__primary-col">
              {/* 1. Eligible Campus Drives Card */}
              <article className="student-dashboard__card">
                <div className="student-dashboard__card-top">
                  <div className="student-dashboard__card-heading-lockup">
                    <div className="student-dashboard__icon-badge">
                      <BriefcaseBusiness size={18} />
                    </div>
                    <div>
                      <h2 className="student-dashboard__card-title">Eligible Campus Drives</h2>
                      <p className="student-dashboard__card-subtitle">
                        Recruitment drives matching your academic criteria and department.
                      </p>
                    </div>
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

                <div className="student-dashboard__card-body">
                  {featuredDrive ? (
                    <div className="student-dashboard__drive-spotlight">
                      <div className="student-dashboard__spotlight-header">
                        <span className="student-dashboard__spotlight-company">
                          {featuredDrive.companyName || featuredDrive.title}
                        </span>
                        {featuredDrive.packageLpa && (
                          <span className="student-dashboard__spotlight-pkg">
                            {featuredDrive.packageLpa} LPA
                          </span>
                        )}
                      </div>
                      <p className="student-dashboard__spotlight-desc">
                        {featuredDrive.role
                          ? `${featuredDrive.role}${featuredDrive.location ? ` • ${featuredDrive.location}` : ''}`
                          : (featuredDrive.description || 'Open for candidate registration.')}
                      </p>
                    </div>
                  ) : (
                    <div className="student-dashboard__inline-empty">
                      <Building2 size={24} className="text-muted" />
                      <div>
                        <strong>No eligible campus drives right now</strong>
                        <p>New placement opportunities will appear here when they are published and available to you.</p>
                      </div>
                    </div>
                  )}
                </div>

                <div className="student-dashboard__card-footer">
                  <Link to={drives?.targetUrl || '/drives'} className="student-dashboard__action-link">
                    <span>Browse Campus Drives</span>
                    <ArrowRight size={15} />
                  </Link>
                </div>
              </article>

              {/* 2. My Applications Overview Card */}
              <article className="student-dashboard__card">
                <div className="student-dashboard__card-top">
                  <div className="student-dashboard__card-heading-lockup">
                    <div className="student-dashboard__icon-badge">
                      <FileText size={18} />
                    </div>
                    <div>
                      <h2 className="student-dashboard__card-title">My Applications</h2>
                      <p className="student-dashboard__card-subtitle">
                        Tracking status for drives you have officially applied to.
                      </p>
                    </div>
                  </div>
                  <span className="student-dashboard__badge student-dashboard__badge--submitted">
                    {applications.length} Submitted
                  </span>
                </div>

                <div className="student-dashboard__card-body">
                  {applications.length > 0 ? (
                    <div className="student-dashboard__apps-list">
                      {applications.slice(0, 2).map((app) => (
                        <div key={app.applicationId || app.driveId} className="student-dashboard__app-row">
                          <div className="student-dashboard__app-info">
                            <span className="student-dashboard__app-company">{app.companyName}</span>
                            <span className="student-dashboard__app-role">{app.driveTitle || app.role}</span>
                          </div>
                          <div className="student-dashboard__app-meta">
                            {app.location && (
                              <span className="student-dashboard__app-loc">
                                <MapPin size={12} /> {app.location}
                              </span>
                            )}
                            <span className={`student-dashboard__badge ${
                              app.applicationStatus === 'SELECTED' ? 'student-dashboard__badge--success' :
                              app.applicationStatus === 'REJECTED' ? 'student-dashboard__badge--danger' :
                              (app.applicationStatus === 'IN_PROCESS' || app.applicationStatus === 'IN_PROGRESS' || app.applicationStatus === 'SHORTLISTED' || app.applicationStatus === 'UNDER_REVIEW') ? 'student-dashboard__badge--warning' :
                              'student-dashboard__badge--submitted'
                            }`}>
                              {app.applicationStatus || 'SUBMITTED'}
                            </span>
                          </div>
                        </div>
                      ))}
                    </div>
                  ) : (
                    <div className="student-dashboard__inline-empty">
                      <FileText size={24} className="text-muted" />
                      <div>
                        <strong>No applications submitted yet</strong>
                        <p>Explore eligible campus drives to apply for available recruitment tracks.</p>
                      </div>
                    </div>
                  )}
                </div>

                <div className="student-dashboard__card-footer">
                  <Link to="/applications" className="student-dashboard__action-link">
                    <span>View All Applications</span>
                    <ArrowRight size={15} />
                  </Link>
                </div>
              </article>

              {/* 3. Upcoming Interviews Card */}
              <article className="student-dashboard__card">
                <div className="student-dashboard__card-top">
                  <div className="student-dashboard__card-heading-lockup">
                    <div className="student-dashboard__icon-badge">
                      <Calendar size={18} />
                    </div>
                    <div>
                      <h2 className="student-dashboard__card-title">Upcoming Interviews</h2>
                      <p className="student-dashboard__card-subtitle">
                        Confirmed round times, assigned rooms, and interview panel details.
                      </p>
                    </div>
                  </div>
                  <span className="student-dashboard__badge student-dashboard__badge--neutral">
                    {schedule?.count || 0} Scheduled
                  </span>
                </div>

                <div className="student-dashboard__card-body">
                  {schedule?.nextInterview ? (
                    <div className="student-dashboard__interview-item">
                      <div className="student-dashboard__interview-top">
                        <span className="student-dashboard__interview-company">
                          {schedule.nextInterview.companyName}
                        </span>
                        <span className="student-dashboard__interview-round">
                          {schedule.nextInterview.roundName}
                        </span>
                      </div>
                      <div className="student-dashboard__interview-details">
                        <span className="student-dashboard__interview-timing">
                          <Clock size={14} />
                          {new Date(schedule.nextInterview.startTime).toLocaleDateString([], {
                            month: 'short',
                            day: 'numeric',
                            weekday: 'short',
                          })}{' '}
                          at{' '}
                          {new Date(schedule.nextInterview.startTime).toLocaleTimeString([], {
                            hour: '2-digit',
                            minute: '2-digit',
                          })}
                        </span>
                        <span className="student-dashboard__interview-venue">
                          Room: {schedule.nextInterview.roomName} • Panel: {schedule.nextInterview.panelName}
                        </span>
                      </div>
                    </div>
                  ) : (
                    <div className="student-dashboard__inline-empty">
                      <Calendar size={24} className="text-muted" />
                      <div>
                        <strong>No upcoming interviews scheduled</strong>
                        <p>Interview slots will appear once round shortlists are finalized.</p>
                      </div>
                    </div>
                  )}
                </div>

                <div className="student-dashboard__card-footer">
                  <Link to={schedule?.targetUrl || '/schedules'} className="student-dashboard__action-link">
                    <span>View My Schedules</span>
                    <ArrowRight size={15} />
                  </Link>
                </div>
              </article>

              {/* 4. Placement Offers Card */}
              <article className={`student-dashboard__card ${offers?.pendingCount > 0 ? 'student-dashboard__card--offer' : ''}`}>
                <div className="student-dashboard__card-top">
                  <div className="student-dashboard__card-heading-lockup">
                    <div className="student-dashboard__icon-badge">
                      <Award size={18} />
                    </div>
                    <div>
                      <h2 className="student-dashboard__card-title">Placement Offers</h2>
                      <p className="student-dashboard__card-subtitle">
                        Official employment contracts, packages, and acceptance decisions.
                      </p>
                    </div>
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

                <div className="student-dashboard__card-body">
                  <p className="student-dashboard__card-description">
                    {offers?.pendingCount > 0
                      ? 'Review job terms, CTC compensation breakdown, and accept, defer, or reject your offer.'
                      : offers?.acceptedCount > 0
                      ? 'Congratulations! You have accepted a placement offer. Review your offer letter terms anytime.'
                      : 'Formal placement offers issued by recruiters will appear here for your review and response.'}
                  </p>
                  {offers?.hasExpiringSoon && (
                    <div className="student-dashboard__urgent-alert">
                      <AlertCircle size={14} />
                      <span>An active offer requires candidate decision within 24 hours.</span>
                    </div>
                  )}
                </div>

                <div className="student-dashboard__card-footer">
                  <Link to={offers?.targetUrl || '/offers'} className="student-dashboard__action-link">
                    <span>Review Placement Offers</span>
                    <ArrowRight size={15} />
                  </Link>
                </div>
              </article>
            </div>

            {/* Secondary Supporting Column */}
            <div className="student-dashboard__secondary-col">
              {/* 5. Profile Completeness Card */}
              <article className={`student-dashboard__card ${!profile?.isComplete ? 'student-dashboard__card--attention' : ''}`}>
                <div className="student-dashboard__card-top">
                  <div className="student-dashboard__card-heading-lockup">
                    <div className="student-dashboard__icon-badge">
                      <UserRound size={18} />
                    </div>
                    <div>
                      <h2 className="student-dashboard__card-title">Profile Completeness</h2>
                      <p className="student-dashboard__card-subtitle">
                        Placement portfolio readiness
                      </p>
                    </div>
                  </div>
                  <span className={`student-dashboard__badge ${profile?.isComplete ? 'student-dashboard__badge--success' : 'student-dashboard__badge--warning'}`}>
                    {profile?.isComplete ? '100% Complete' : `${profile?.completenessPercentage || 0}% Complete`}
                  </span>
                </div>

                <div className="student-dashboard__card-body">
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
                </div>

                <div className="student-dashboard__card-footer">
                  <Link to={profile?.targetUrl || '/profile'} className="student-dashboard__action-link">
                    <span>{profile?.isComplete ? 'Review Profile' : 'Complete Profile'}</span>
                    <ArrowRight size={15} />
                  </Link>
                </div>
              </article>

              {/* 6. Academic Verification Record Card */}
              <article className="student-dashboard__card">
                <div className="student-dashboard__card-top">
                  <div className="student-dashboard__card-heading-lockup">
                    <div className="student-dashboard__icon-badge">
                      <GraduationCap size={18} />
                    </div>
                    <div>
                      <h2 className="student-dashboard__card-title">Academic Record</h2>
                      <p className="student-dashboard__card-subtitle">
                        Official marks audit
                      </p>
                    </div>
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

                <div className="student-dashboard__card-body">
                  <p className="student-dashboard__card-description">
                    {academics?.status === 'VERIFIED'
                      ? 'Your 10th, 12th/Diploma, and undergraduate CGPA have been officially audited and locked.'
                      : academics?.hasPendingCorrection
                      ? 'A correction request has been submitted and is currently pending TPO review.'
                      : 'Submit and verify your official marks to prevent disqualification during company eligibility checks.'}
                  </p>
                </div>

                <div className="student-dashboard__card-footer">
                  <Link to={academics?.targetUrl || '/academics'} className="student-dashboard__action-link">
                    <span>Open Academic Record</span>
                    <ArrowRight size={15} />
                  </Link>
                </div>
              </article>

              {/* 7. Campus Announcements Card */}
              <article className="student-dashboard__card">
                <div className="student-dashboard__card-top">
                  <div className="student-dashboard__card-heading-lockup">
                    <div className="student-dashboard__icon-badge">
                      <Bell size={18} />
                    </div>
                    <div>
                      <h2 className="student-dashboard__card-title">Announcements</h2>
                      <p className="student-dashboard__card-subtitle">
                        Official updates from TPO
                      </p>
                    </div>
                  </div>
                  <span className="student-dashboard__badge student-dashboard__badge--neutral">
                    {announcements.length} Recent
                  </span>
                </div>

                <div className="student-dashboard__card-body">
                  {announcements.length > 0 ? (
                    <div className="student-dashboard__announcements-list">
                      {announcements.map((ann) => (
                        <div key={ann.id} className="student-dashboard__announcement-item">
                          <strong className="student-dashboard__announcement-title">{ann.title}</strong>
                          <p className="student-dashboard__announcement-msg">{ann.message}</p>
                          <span className="student-dashboard__announcement-time">
                            {ann.createdAt ? new Date(ann.createdAt).toLocaleDateString([], { month: 'short', day: 'numeric' }) : 'Recent'}
                          </span>
                        </div>
                      ))}
                    </div>
                  ) : (
                    <p className="student-dashboard__card-description">
                      Official notifications regarding drive registrations, round results, and policy changes will be published here.
                    </p>
                  )}
                </div>
              </article>
            </div>
          </div>
        </>
      )}
    </div>
  );
}
