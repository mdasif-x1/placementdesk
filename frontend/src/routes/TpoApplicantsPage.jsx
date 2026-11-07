import { useState, useEffect, useCallback } from 'react';
import { useParams, Link } from 'react-router-dom';
import {
  ArrowLeft,
  Download,
  Search,
  RefreshCw,
  Clock,
  AlertTriangle,
  History,
  X,
  Users,
  CheckCircle2,
  XCircle,
} from 'lucide-react';
import {
  fetchDriveApplicants,
  downloadDriveApplicantsCsv,
  fetchTpoApplicationTimeline,
} from '../api/authApi';
import './TpoApplicantsPage.css';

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
      return 'tpo-app-badge--submitted';
    case 'UNDER_REVIEW':
    case 'IN_PROCESS':
    case 'SHORTLISTED':
      return 'tpo-app-badge--progress';
    case 'SELECTED':
      return 'tpo-app-badge--selected';
    case 'REJECTED':
      return 'tpo-app-badge--rejected';
    case 'WITHDRAWN':
      return 'tpo-app-badge--withdrawn';
    default:
      return 'tpo-app-badge--neutral';
  }
}

export default function TpoApplicantsPage() {
  const { driveId } = useParams();

  const [applicants, setApplicants] = useState([]);
  const [totalElements, setTotalElements] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [driveInfo, setDriveInfo] = useState(null);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [exporting, setExporting] = useState(false);
  const [exportError, setExportError] = useState(null);

  // Filters & pagination
  const [search, setSearch] = useState('');
  const [searchInput, setSearchInput] = useState('');
  const [branch, setBranch] = useState('');
  const [status, setStatus] = useState('');
  const [eligibilityReason, setEligibilityReason] = useState('');
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(20);

  // Timeline modal
  const [timelineAppId, setTimelineAppId] = useState(null);
  const [timelineData, setTimelineData] = useState(null);
  const [timelineLoading, setTimelineLoading] = useState(false);
  const [timelineError, setTimelineError] = useState(null);

  const loadApplicants = useCallback(async (targetPage = page) => {
    if (!driveId) return;
    setLoading(true);
    setError(null);
    try {
      const data = await fetchDriveApplicants({
        driveId,
        branch,
        status,
        search,
        eligibilityReason,
        page: targetPage,
        size,
      });
      setApplicants(data.content || []);
      setTotalElements(data.totalElements || 0);
      setTotalPages(data.totalPages || 0);
      setPage(data.number || 0);

      if (data.content && data.content.length > 0) {
        const first = data.content[0];
        setDriveInfo({
          driveTitle: first.driveTitle,
          companyName: first.companyName,
        });
      }
    } catch (err) {
      setError(err.message || 'Unable to load applicants');
    } finally {
      setLoading(false);
    }
  }, [driveId, branch, status, search, eligibilityReason, page, size]);

  useEffect(() => {
    let ignore = false;
    fetchDriveApplicants({
      driveId,
      branch,
      status,
      search,
      eligibilityReason,
      page,
      size,
    })
      .then((data) => {
        if (!ignore) {
          setApplicants(data.content || []);
          setTotalElements(data.totalElements || 0);
          setTotalPages(data.totalPages || 0);
          setPage(data.number || 0);
          if (data.content && data.content.length > 0) {
            const first = data.content[0];
            setDriveInfo({
              driveTitle: first.driveTitle,
              companyName: first.companyName,
            });
          }
          setLoading(false);
        }
      })
      .catch((err) => {
        if (!ignore) {
          setError(err.message || 'Unable to load applicants');
          setLoading(false);
        }
      });
    return () => {
      ignore = true;
    };
  }, [driveId, branch, status, search, eligibilityReason, page, size]);

  function handleSearchSubmit(e) {
    e.preventDefault();
    setSearch(searchInput);
    setPage(0);
  }

  function handleFilterReset() {
    setSearch('');
    setSearchInput('');
    setBranch('');
    setStatus('');
    setEligibilityReason('');
    setPage(0);
  }

  async function handleExportCsv() {
    if (exporting) return;
    setExporting(true);
    setExportError(null);
    try {
      await downloadDriveApplicantsCsv({
        driveId,
        branch,
        status,
        search,
        eligibilityReason,
      });
    } catch (err) {
      setExportError(err.message || 'Failed to export CSV');
    } finally {
      setExporting(false);
    }
  }

  async function openTimeline(appId) {
    setTimelineAppId(appId);
    setTimelineLoading(true);
    setTimelineError(null);
    try {
      const data = await fetchTpoApplicationTimeline(appId);
      setTimelineData(data);
    } catch (err) {
      setTimelineError(err.message || 'Unable to load audit timeline');
    } finally {
      setTimelineLoading(false);
    }
  }

  function closeTimeline() {
    setTimelineAppId(null);
    setTimelineData(null);
    setTimelineError(null);
  }

  return (
    <main className="tpo-applicants">
      <header className="tpo-applicants__header">
        <div>
          <Link
            to="/tpo/drive-drafts"
            state={{ returnDriveId: driveId }}
            className="tpo-applicants__back-link"
          >
            <ArrowLeft size={16} aria-hidden="true" />
            Back to Drive Management
          </Link>
          <div className="tpo-applicants__title-row">
            <div>
              <h1>
                Applicants{' '}
                {driveInfo?.companyName
                  ? `— ${driveInfo.companyName} (${driveInfo.driveTitle})`
                  : `— Drive #${driveId}`}
              </h1>
            </div>
            <span className="tpo-applicants__count-badge">
              <Users size={14} aria-hidden="true" />
              {totalElements} applicant{totalElements === 1 ? '' : 's'}
            </span>
          </div>
          <p>
            Review student applications, verify academic metrics, and export sanitized candidate records.
          </p>
        </div>

        <div className="tpo-applicants__header-actions">
          <button
            type="button"
            className="tpo-applicants__secondary-btn"
            onClick={() => loadApplicants(page)}
            disabled={loading}
            aria-label="Refresh applicants"
          >
            <RefreshCw size={15} className={loading ? 'spin' : ''} aria-hidden="true" />
            Refresh
          </button>

          <button
            type="button"
            className="tpo-applicants__export-btn"
            onClick={handleExportCsv}
            disabled={exporting || totalElements === 0}
            title="Download safe CSV with spreadsheet formula injection protection"
          >
            <Download size={15} aria-hidden="true" />
            {exporting ? 'Exporting…' : 'Export Safe CSV'}
          </button>
        </div>
      </header>

      {exportError && (
        <div className="tpo-applicants__alert tpo-applicants__alert--error" role="alert">
          <AlertTriangle size={16} aria-hidden="true" />
          <span>{exportError}</span>
        </div>
      )}

      {error && (
        <div className="tpo-applicants__alert tpo-applicants__alert--error" role="alert">
          <AlertTriangle size={16} aria-hidden="true" />
          <span>{error}</span>
          <button type="button" onClick={() => loadApplicants(page)}>
            Retry
          </button>
        </div>
      )}

      {/* Filter and Search Bar */}
      <section className="tpo-applicants__toolbar" aria-label="Filters">
        <form className="tpo-applicants__search-form" onSubmit={handleSearchSubmit}>
          <Search size={16} aria-hidden="true" />
          <input
            type="search"
            value={searchInput}
            onChange={(e) => setSearchInput(e.target.value)}
            placeholder="Search student name, roll number, or email"
            aria-label="Search applicants"
          />
          <button type="submit" disabled={loading}>
            Search
          </button>
        </form>

        <div className="tpo-applicants__filters">
          <label>
            <span>Branch</span>
            <select
              value={branch}
              onChange={(e) => {
                setBranch(e.target.value);
                setPage(0);
              }}
              aria-label="Filter by branch"
            >
              <option value="">All branches</option>
              <option value="CSE">CSE</option>
              <option value="IT">IT</option>
              <option value="ECE">ECE</option>
              <option value="EE">EE</option>
              <option value="ME">ME</option>
              <option value="CE">CE</option>
            </select>
          </label>

          <label>
            <span>Status</span>
            <select
              value={status}
              onChange={(e) => {
                setStatus(e.target.value);
                setPage(0);
              }}
              aria-label="Filter by status"
            >
              <option value="">All statuses</option>
              <option value="SUBMITTED">Submitted</option>
              <option value="UNDER_REVIEW">Under review</option>
              <option value="IN_PROCESS">In process</option>
              <option value="SHORTLISTED">Shortlisted</option>
              <option value="SELECTED">Selected</option>
              <option value="REJECTED">Rejected</option>
              <option value="WITHDRAWN">Withdrawn</option>
            </select>
          </label>

          <label>
            <span>Eligibility</span>
            <select
              value={eligibilityReason}
              onChange={(e) => {
                setEligibilityReason(e.target.value);
                setPage(0);
              }}
              aria-label="Filter by eligibility compliance"
            >
              <option value="">All eligibility states</option>
              <option value="ELIGIBLE">Fully eligible (all rules pass)</option>
              <option value="ACCOUNT_PENDING_APPROVAL">Account pending approval</option>
              <option value="PROFILE_INCOMPLETE">Profile incomplete</option>
              <option value="ACADEMICS_UNVERIFIED">Academics unverified</option>
              <option value="CGPA_LOW">CGPA below requirement</option>
              <option value="BACKLOG_LIMIT">Active backlogs exceed limit</option>
              <option value="BRANCH_NOT_ALLOWED">Branch not allowed</option>
              <option value="BATCH_NOT_ALLOWED">Batch not allowed</option>
            </select>
          </label>

          <label>
            <span>Page size</span>
            <select
              value={size}
              onChange={(e) => {
                setSize(Number(e.target.value));
                setPage(0);
              }}
              aria-label="Items per page"
            >
              <option value="10">10</option>
              <option value="20">20</option>
              <option value="50">50</option>
            </select>
          </label>

          {(search || branch || status || eligibilityReason) && (
            <button
              type="button"
              className="tpo-applicants__reset-btn"
              onClick={handleFilterReset}
            >
              Clear filters
            </button>
          )}
        </div>
      </section>

      {/* Content Area */}
      {loading && !error && (
        <div className="tpo-applicants__loading" role="status">
          <Clock size={24} className="spin" aria-hidden="true" />
          <p>Loading applicants…</p>
        </div>
      )}

      {!loading && !error && applicants.length === 0 && (
        <div className="tpo-applicants__empty">
          <Users size={48} aria-hidden="true" />
          <h2>No applicants found</h2>
          <p>
            {search || branch || status
              ? 'No applicants match the selected search and filter criteria.'
              : 'No students have applied to this placement drive yet.'}
          </p>
          {(search || branch || status) && (
            <button type="button" onClick={handleFilterReset} className="tpo-applicants__secondary-btn">
              Reset filters
            </button>
          )}
        </div>
      )}

      {!loading && !error && applicants.length > 0 && (
        <>
          {/* Dense Desktop Table */}
          <div className="tpo-applicants__table-container">
            <table className="tpo-applicants__table">
              <thead>
                <tr>
                  <th>Roll No</th>
                  <th>Student Name</th>
                  <th>Branch &amp; Batch</th>
                  <th>CGPA / Backlogs</th>
                  <th>Status</th>
                  <th>Applied On</th>
                  <th>Snapshots</th>
                  <th>Audit</th>
                </tr>
              </thead>
              <tbody>
                {applicants.map((app) => (
                  <tr key={app.applicationId}>
                    <td className="tpo-applicants__mono">{app.rollNumber || '—'}</td>
                    <td>
                      <div className="tpo-applicants__student-info">
                        <strong>{app.studentName || 'Student'}</strong>
                        <span className="tpo-applicants__email">{app.email}</span>
                      </div>
                    </td>
                    <td>
                      {app.branch || '—'} ({app.batch || '—'})
                    </td>
                    <td>
                      <div className="tpo-applicants__metrics">
                        <span>CGPA: <strong>{app.cgpa != null ? app.cgpa : '—'}</strong></span>
                        <span className={app.backlogCount > 0 ? 'text-warning' : ''}>
                          Backlogs: {app.backlogCount != null ? app.backlogCount : 0}
                        </span>
                      </div>
                    </td>
                    <td>
                      <span className={`tpo-applicants__badge ${getStatusBadgeClass(app.applicationStatus)}`}>
                        {STATUS_LABELS[app.applicationStatus] || app.applicationStatus}
                      </span>
                      {app.applicationStatus === 'WITHDRAWN' && app.withdrawalReason && (
                        <p className="tpo-applicants__withdraw-note" title={app.withdrawalReason}>
                          Reason: {app.withdrawalReason}
                        </p>
                      )}
                    </td>
                    <td>{formatDateTime(app.appliedAt)}</td>
                    <td>
                      <div className="tpo-applicants__snapshot-pills">
                        <span title="Criteria Snapshot">Cv{app.criteriaVersion}</span>
                        <span title="Academic Snapshot">Av{app.academicVersion}</span>
                        {app.resumeVersionId && (
                          <span title="Resume Snapshot">R#{app.resumeVersionId}</span>
                        )}
                      </div>
                    </td>
                    <td>
                      <button
                        type="button"
                        className="tpo-applicants__timeline-btn"
                        onClick={() => openTimeline(app.applicationId)}
                        title="View History"
                        aria-label="View History"
                      >
                        <History size={14} aria-hidden="true" />
                        View History
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {/* Mobile/Tablet Card Mode */}
          <div className="tpo-applicants__cards">
            {applicants.map((app) => (
              <article key={app.applicationId} className="tpo-applicants__card">
                <div className="tpo-applicants__card-top">
                  <div>
                    <span className="tpo-applicants__card-roll">{app.rollNumber || '—'}</span>
                    <h3 className="tpo-applicants__card-name">{app.studentName || 'Student'}</h3>
                    <p className="tpo-applicants__card-email">{app.email}</p>
                  </div>
                  <span className={`tpo-applicants__badge ${getStatusBadgeClass(app.applicationStatus)}`}>
                    {STATUS_LABELS[app.applicationStatus] || app.applicationStatus}
                  </span>
                </div>

                <div className="tpo-applicants__card-details">
                  <div>
                    <span className="label">Branch/Batch:</span>
                    <span>{app.branch || '—'} ({app.batch || '—'})</span>
                  </div>
                  <div>
                    <span className="label">CGPA / Backlogs:</span>
                    <span>{app.cgpa != null ? app.cgpa : '—'} / {app.backlogCount ?? 0}</span>
                  </div>
                  <div>
                    <span className="label">Applied:</span>
                    <span>{formatDateTime(app.appliedAt)}</span>
                  </div>
                  {app.applicationStatus === 'WITHDRAWN' && (
                    <div>
                      <span className="label">Withdrawn:</span>
                      <span>{formatDateTime(app.withdrawnAt)} ({app.withdrawalReason || 'No reason'})</span>
                    </div>
                  )}
                </div>

                <div className="tpo-applicants__card-bottom">
                  <div className="tpo-applicants__snapshot-pills">
                    <span>Cv{app.criteriaVersion}</span>
                    <span>Av{app.academicVersion}</span>
                    {app.resumeVersionId && <span>R#{app.resumeVersionId}</span>}
                  </div>
                  <button
                    type="button"
                    className="tpo-applicants__timeline-btn"
                    onClick={() => openTimeline(app.applicationId)}
                    title="View History"
                    aria-label="View History"
                  >
                    <History size={14} aria-hidden="true" />
                    View History
                  </button>
                </div>
              </article>
            ))}
          </div>

          {/* Pagination */}
          <nav className="tpo-applicants__pagination" aria-label="Applicants pagination">
            <button
              type="button"
              disabled={page === 0 || loading}
              onClick={() => {
                const prev = page - 1;
                setPage(prev);
                loadApplicants(prev);
              }}
            >
              Previous
            </button>

            <span className="tpo-applicants__pagination-info">
              Page <strong>{page + 1}</strong> of <strong>{Math.max(totalPages, 1)}</strong> &middot; <span>{totalElements} total</span>
            </span>

            <button
              type="button"
              disabled={page + 1 >= totalPages || loading}
              onClick={() => {
                const next = page + 1;
                setPage(next);
                loadApplicants(next);
              }}
            >
              Next
            </button>
          </nav>
        </>
      )}

      {/* Audit Timeline Modal */}
      {timelineAppId && (
        <div className="tpo-applicants__modal-backdrop" onClick={closeTimeline}>
          <div
            className="tpo-applicants__modal"
            onClick={(e) => e.stopPropagation()}
            role="dialog"
            aria-modal="true"
            aria-labelledby="tpo-timeline-modal-title"
          >
            <div className="tpo-applicants__modal-header">
              <h2 id="tpo-timeline-modal-title">Application Audit Timeline</h2>
              <button
                type="button"
                className="tpo-applicants__modal-close"
                onClick={closeTimeline}
                aria-label="Close timeline"
              >
                <X size={18} aria-hidden="true" />
              </button>
            </div>

            <div className="tpo-applicants__modal-body">
              {timelineLoading && (
                <div className="tpo-applicants__loading" role="status">
                  <Clock size={20} className="spin" aria-hidden="true" />
                  <p>Fetching timeline audit events…</p>
                </div>
              )}

              {timelineError && (
                <div className="tpo-applicants__alert tpo-applicants__alert--error" role="alert">
                  <AlertTriangle size={16} aria-hidden="true" />
                  <span>{timelineError}</span>
                </div>
              )}

              {timelineData && (
                <div>
                  <div className="tpo-applicants__timeline-meta">
                    <p>
                      <strong>{timelineData.companyName || 'Company'}</strong> — {timelineData.driveTitle}
                    </p>
                    <p>
                      Application ID: #{timelineData.applicationId} | Current status:{' '}
                      <span className={`tpo-applicants__badge ${getStatusBadgeClass(timelineData.currentStatus)}`}>
                        {STATUS_LABELS[timelineData.currentStatus] || timelineData.currentStatus}
                      </span>
                    </p>
                  </div>

                  <ol className="tpo-applicants__timeline-list">
                    {timelineData.events && timelineData.events.length > 0 ? (
                      timelineData.events.map((ev, index) => (
                        <li key={ev.auditId || index} className="tpo-applicants__timeline-item">
                          <div className="tpo-applicants__timeline-marker">
                            {ev.eventType === 'WITHDRAWN' ? (
                              <XCircle size={16} className="text-danger" />
                            ) : ev.eventType === 'APPLIED' ? (
                              <CheckCircle2 size={16} className="text-success" />
                            ) : (
                              <History size={16} className="text-primary" />
                            )}
                          </div>
                          <div className="tpo-applicants__timeline-content">
                            <div className="tpo-applicants__timeline-heading">
                              <span className="tpo-applicants__timeline-event">{ev.eventType}</span>
                              <span className="tpo-applicants__timeline-time">
                                {formatDateTime(ev.timestamp)}
                              </span>
                            </div>

                            {ev.fromStatus && ev.toStatus && (
                              <p className="tpo-applicants__timeline-transition">
                                {STATUS_LABELS[ev.fromStatus] || ev.fromStatus} &rarr;{' '}
                                <strong>{STATUS_LABELS[ev.toStatus] || ev.toStatus}</strong>
                              </p>
                            )}

                            {ev.reason && (
                              <p className="tpo-applicants__timeline-reason">
                                Reason / Note: {ev.reason}
                              </p>
                            )}

                            <span className="tpo-applicants__timeline-actor">
                              Actor: {ev.actorRole} ({ev.actorEmail})
                            </span>
                          </div>
                        </li>
                      ))
                    ) : (
                      <p>No audit events recorded.</p>
                    )}
                  </ol>
                </div>
              )}
            </div>

            <div className="tpo-applicants__modal-footer">
              <button type="button" onClick={closeTimeline}>
                Close
              </button>
            </div>
          </div>
        </div>
      )}
    </main>
  );
}
