import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  ArrowRight,
  Search,
  RefreshCw,
  Building2,
  MapPin,
  Calendar,
  BriefcaseBusiness,
  CheckCircle2,
  AlertCircle,
  X,
  FileText,
  Clock,
  ChevronRight,
  ShieldCheck,
  Award,
} from 'lucide-react';
import {
  fetchStudentAvailableDrives,
  fetchDriveEligibility,
  applyToStudentDrive,
} from '../api/authApi';
import ConfirmDialog from '../components/ConfirmDialog/ConfirmDialog';
import './StudentDrivesPage.css';

const REASON_DETAILS = {
  ACCOUNT_PENDING_APPROVAL: {
    message: 'Your student account is pending approval by the Placement Office.',
    link: '/profile',
    action: 'Review profile',
  },
  PROFILE_INCOMPLETE: {
    message: 'Complete and submit your student profile.',
    link: '/profile',
    action: 'Review profile',
  },
  ACADEMICS_UNVERIFIED: {
    message: 'Your academic record needs TPO verification.',
    link: '/academics',
    action: 'View academics',
  },
  CGPA_LOW: {
    message: 'Your verified CGPA does not meet this drive’s minimum requirement.',
  },
  BACKLOG_LIMIT: {
    message: 'Your backlog count does not meet this drive’s limit.',
  },
  BRANCH_NOT_ALLOWED: {
    message: 'Your branch is not included in this drive’s criteria.',
  },
  BATCH_NOT_ALLOWED: {
    message: 'Your graduation batch is not included in this drive’s criteria.',
  },
  DEADLINE_PASSED: {
    message: 'The application deadline has passed.',
  },
  DRIVE_NOT_OPEN: {
    message: 'This drive is not currently open for applications.',
  },
};

const DRIVE_STATUS_LABELS = {
  PUBLISHED: 'Published',
  IN_PROGRESS: 'In progress',
  CLOSED: 'Closed',
  COMPLETED: 'Completed',
  CANCELLED: 'Cancelled',
};

const OPEN_DRIVE_STATUSES = new Set(['PUBLISHED', 'IN_PROGRESS']);

function formatDeadline(value) {
  if (!value) return 'Not specified';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleString([], {
    dateStyle: 'medium',
    timeStyle: 'short',
  });
}

function formatPackage(value) {
  if (value == null) return 'Not disclosed';
  return `₹${Number(value).toLocaleString('en-IN')} LPA`;
}

function normalizeStatus(status) {
  return String(status ?? '').toUpperCase();
}

function getStatusLabel(status) {
  const normalizedStatus = normalizeStatus(status);
  return DRIVE_STATUS_LABELS[normalizedStatus] ?? status ?? 'Unknown';
}

function getStatusClass(status) {
  return normalizeStatus(status).toLowerCase();
}

function getPageNumber(value) {
  const parsedPage = Number.parseInt(value ?? '0', 10);
  return Number.isSafeInteger(parsedPage) && parsedPage >= 0 ? parsedPage : 0;
}

export default function StudentDrivesPage() {
  const [searchParams, setSearchParams] = useSearchParams();

  const search = searchParams.get('search') ?? '';
  const branch = searchParams.get('branch') ?? '';
  const batch = searchParams.get('batch') ?? '';
  const status = searchParams.get('status') ?? '';
  const page = getPageNumber(searchParams.get('page'));

  const [searchInput, setSearchInput] = useState(search);
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [eligibility, setEligibility] = useState({});
  const [checkingDrive, setCheckingDrive] = useState(null);
  const [applyingDrive, setApplyingDrive] = useState(null);
  const [applicationResults, setApplicationResults] = useState({});
  const [applicationErrors, setApplicationErrors] = useState({});

  // Drive details modal state
  const [selectedDriveForDetails, setSelectedDriveForDetails] = useState(null);
  const [confirmApplyDrive, setConfirmApplyDrive] = useState(null);

  const [lastAppliedSearch, setLastAppliedSearch] = useState(search);

  if (lastAppliedSearch !== search) {
    setLastAppliedSearch(search);
    setSearchInput(search);
  }

  const loadDrives = useCallback(async () => {
    setLoading(true);
    setError('');

    try {
      const data = await fetchStudentAvailableDrives({
        search,
        branch,
        batch,
        status,
        page,
        size: 10,
      });

      setResult(data);
    } catch (loadError) {
      setError(
        loadError.message || 'Unable to load drives. Please try again.',
      );
    } finally {
      setLoading(false);
    }
  }, [search, branch, batch, status, page]);

  useEffect(() => {
    loadDrives();
  }, [loadDrives]);

  function updateFilters(nextFilters) {
    const nextParams = new URLSearchParams(searchParams);

    Object.entries(nextFilters).forEach(([key, value]) => {
      if (value === '' || value === null || value === undefined) {
        nextParams.delete(key);
      } else {
        nextParams.set(key, String(value));
      }
    });

    setSearchParams(nextParams);
  }

  function handleSearch(event) {
    event.preventDefault();
    updateFilters({ search: searchInput.trim(), page: 0 });
  }

  function handleFilterChange(key, value) {
    updateFilters({ [key]: value, page: 0 });
  }

  function clearFilters() {
    setSearchInput('');
    setSearchParams(new URLSearchParams());
  }

  async function checkEligibility(driveId) {
    setCheckingDrive(driveId);

    try {
      const data = await fetchDriveEligibility(driveId);

      setEligibility((current) => ({
        ...current,
        [driveId]: { data, error: null },
      }));
    } catch (checkError) {
      setEligibility((current) => ({
        ...current,
        [driveId]: {
          data: null,
          error:
            checkError.message || 'Unable to check eligibility. Please retry.',
        },
      }));
    } finally {
      setCheckingDrive(null);
    }
  }

  async function applyForDrive(driveId) {
    setApplyingDrive(driveId);
    setConfirmApplyDrive(null);

    setApplicationErrors((current) => ({
      ...current,
      [driveId]: '',
    }));

    try {
      const data = await applyToStudentDrive(driveId);

      setApplicationResults((current) => ({
        ...current,
        [driveId]: data,
      }));
    } catch (applyError) {
      setApplicationErrors((current) => ({
        ...current,
        [driveId]:
          applyError.message || 'Unable to submit your application.',
      }));
    } finally {
      setApplyingDrive(null);
    }
  }

  const drives = result?.content ?? [];
  const totalPages = result?.totalPages ?? 0;
  const totalElements = result?.totalElements ?? 0;
  const hasActiveFilters = Boolean(search || branch || batch || status);

  return (
    <main className="student-drives">
      {/* 1. Page Header */}
      <header className="student-drives__header">
        <div>
          <h1>Available Drives</h1>
          <p>
            Active recruitment drives and eligibility criteria.
          </p>
        </div>

        <button
          type="button"
          className="student-drives__secondary-button"
          onClick={loadDrives}
          disabled={loading}
          aria-label="Refresh available drives"
        >
          <RefreshCw size={15} className={loading ? 'spinning' : ''} aria-hidden="true" />
          <span>Refresh</span>
        </button>
      </header>

      {/* 2. Search & Filters Toolbar */}
      <section className="student-drives__toolbar-card" aria-label="Drive filters">
        <form className="student-drives__search" onSubmit={handleSearch}>
          <Search size={16} aria-hidden="true" />
          <input
            value={searchInput}
            onChange={(event) => setSearchInput(event.target.value)}
            placeholder="Search company, job title or role..."
            aria-label="Search available drives"
          />
          <button type="submit" disabled={loading}>
            Search
          </button>
        </form>

        <div className="student-drives__filters">
          <label>
            <span>Branch</span>
            <select
              value={branch}
              onChange={(event) =>
                handleFilterChange('branch', event.target.value)
              }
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
            <span>Graduation batch</span>
            <select
              value={batch}
              onChange={(event) =>
                handleFilterChange('batch', event.target.value)
              }
              aria-label="Filter by graduation batch"
            >
              <option value="">All batches</option>
              <option value="2023">2023</option>
              <option value="2024">2024</option>
              <option value="2025">2025</option>
              <option value="2026">2026</option>
              <option value="2027">2027</option>
              <option value="2028">2028</option>
            </select>
          </label>

          <label>
            <span>Drive status</span>
            <select
              value={status}
              onChange={(event) =>
                handleFilterChange('status', event.target.value)
              }
              aria-label="Filter by drive status"
            >
              <option value="">All statuses</option>
              <option value="PUBLISHED">Published</option>
              <option value="IN_PROGRESS">In progress</option>
              <option value="CLOSED">Closed</option>
              <option value="COMPLETED">Completed</option>
              <option value="CANCELLED">Cancelled</option>
            </select>
          </label>

          {hasActiveFilters && (
            <button
              type="button"
              className="student-drives__clear-btn"
              onClick={clearFilters}
              disabled={loading}
            >
              Clear filters
            </button>
          )}
        </div>
      </section>

      {/* 3. Loading Skeleton */}
      {loading && (
        <section
          className="student-drives__list student-drives__list--loading"
          aria-label="Loading placement drives"
          aria-busy="true"
        >
          {Array.from({ length: 3 }, (_, index) => (
            <article className="student-drives__skeleton" key={index}>
              <div className="student-drives__skeleton-line student-drives__skeleton-line--short" />
              <div className="student-drives__skeleton-line student-drives__skeleton-line--title" />
              <div className="student-drives__skeleton-line" />
              <div className="student-drives__skeleton-grid">
                <div className="student-drives__skeleton-line" />
                <div className="student-drives__skeleton-line" />
                <div className="student-drives__skeleton-line" />
                <div className="student-drives__skeleton-line" />
              </div>
            </article>
          ))}
        </section>
      )}

      {/* 4. Error State */}
      {!loading && error && (
        <section
          className="student-drives__notice student-drives__notice--error"
          role="alert"
        >
          <h2>Drives could not be loaded</h2>
          <p>{error}</p>
          <button type="button" onClick={loadDrives}>
            Try again
          </button>
        </section>
      )}

      {/* 5. Empty State */}
      {!loading && !error && drives.length === 0 && (
        <section className="student-drives__empty">
          <div className="student-drives__empty-icon">
            <BriefcaseBusiness size={32} />
          </div>
          <h2>
            {hasActiveFilters
              ? 'No matching drives'
              : 'No eligible campus drives right now'}
          </h2>
          <p>
            {hasActiveFilters
              ? 'Try changing your search or filters to find other placement opportunities.'
              : 'New placement opportunities will appear here when they are published and available to you.'}
          </p>
          <div className="student-drives__empty-actions" style={{ display: 'flex', gap: '8px', justifyContent: 'center', marginTop: '12px' }}>
            {hasActiveFilters ? (
              <button type="button" className="student-drives__secondary-button" onClick={clearFilters}>
                Clear filters
              </button>
            ) : (
              <>
                <button type="button" className="student-drives__secondary-button" onClick={loadDrives}>
                  <RefreshCw size={14} style={{ marginRight: '6px' }} />
                  Refresh drives
                </button>
                <Link to="/dashboard" className="student-drives__secondary-button" style={{ display: 'inline-flex', alignItems: 'center', textDecoration: 'none' }}>
                  Return to dashboard
                </Link>
              </>
            )}
          </div>
        </section>
      )}

      {/* 6. Drives Listing Grid */}
      {!loading && !error && drives.length > 0 && (
        <>
          <div className="student-drives__count-row">
            <p className="student-drives__count" aria-live="polite">
              {totalElements} drive{totalElements === 1 ? '' : 's'} found
            </p>
          </div>

          <section
            className="student-drives__list"
            aria-label="Placement drives"
          >
            {drives.map((drive) => {
              const check = eligibility[drive.driveId];
              const eligibilityData = check?.data;
              const driveIsOpen = OPEN_DRIVE_STATUSES.has(
                normalizeStatus(drive.status),
              );
              const applicationResult = applicationResults[drive.driveId];
              const isChecking = checkingDrive === drive.driveId;
              const isApplying = applyingDrive === drive.driveId;

              return (
                <article
                  className="student-drives__card"
                  key={drive.driveId}
                >
                  <div className="student-drives__card-header">
                    <div>
                      <p className="student-drives__company">
                        <Building2 size={13} aria-hidden="true" />
                        <span>{drive.companyName}</span>
                      </p>
                      <h2>{drive.title || drive.role || 'Placement drive'}</h2>
                      {drive.role && drive.title && (
                        <p className="student-drives__role">{drive.role}</p>
                      )}
                    </div>

                    <span
                      className={`student-drives__status student-drives__status--${getStatusClass(drive.status)}`}
                    >
                      {getStatusLabel(drive.status)}
                    </span>
                  </div>

                  <dl className="student-drives__details">
                    <div>
                      <dt>Package</dt>
                      <dd>{formatPackage(drive.packageLpa)}</dd>
                    </div>
                    <div>
                      <dt>Location</dt>
                      <dd>{drive.location || 'Not specified'}</dd>
                    </div>
                    <div>
                      <dt>Minimum CGPA</dt>
                      <dd>{drive.minimumCgpa ?? 'Not specified'}</dd>
                    </div>
                    <div>
                      <dt>Maximum backlogs</dt>
                      <dd>{drive.maximumBacklogs ?? 'Not specified'}</dd>
                    </div>
                    <div>
                      <dt>Eligible batch</dt>
                      <dd>
                        {drive.eligibleBatch || 'All batches specified by TPO'}
                      </dd>
                    </div>
                    <div>
                      <dt>Application deadline</dt>
                      <dd>{formatDeadline(drive.applicationDeadline)}</dd>
                    </div>
                  </dl>

                  {drive.eligibleBranches && (
                    <div className="student-drives__branches">
                      <span className="student-drives__branches-label">Eligible branches:</span>
                      <div className="student-drives__branch-pills">
                        {drive.eligibleBranches
                          .split(/\r?\n/)
                          .filter(Boolean)
                          .map((b) => (
                            <span key={b} className="student-drives__branch-pill">{b}</span>
                          ))}
                      </div>
                    </div>
                  )}

                  {/* Actions & Eligibility Row */}
                  <div className="student-drives__actions">
                    <button
                      type="button"
                      className="student-drives__btn--secondary"
                      onClick={() => checkEligibility(drive.driveId)}
                      disabled={isChecking || isApplying}
                    >
                      {isChecking ? 'Checking…' : 'Check my eligibility'}
                    </button>

                    <button
                      type="button"
                      className="student-drives__btn--secondary"
                      onClick={() => setSelectedDriveForDetails(drive)}
                    >
                      <span>View Full Details</span>
                      <ChevronRight size={14} />
                    </button>

                    {driveIsOpen &&
                      eligibilityData?.eligible &&
                      !applicationResult && (
                        <button
                          type="button"
                          className="student-drives__btn--primary"
                          onClick={() => setConfirmApplyDrive(drive)}
                          disabled={isApplying || isChecking}
                        >
                          <CheckCircle2 size={15} />
                          <span>{isApplying ? 'Submitting…' : 'Apply now'}</span>
                        </button>
                      )}

                    {applicationResult && (
                      <div className="student-drives__receipt" role="status">
                        <p className="student-drives__receipt-title">
                          <CheckCircle2 size={16} className="text-success" />
                          <span>Application submitted successfully</span>
                        </p>
                        <dl className="student-drives__receipt-details">
                          <div>
                            <dt>Receipt ID</dt>
                            <dd>APP-{applicationResult.applicationId}</dd>
                          </div>
                          <div>
                            <dt>Status</dt>
                            <dd>{applicationResult.status || 'SUBMITTED'}</dd>
                          </div>
                          <div>
                            <dt>Criteria version</dt>
                            <dd>v{applicationResult.criteriaVersion}</dd>
                          </div>
                          <div>
                            <dt>Academic version</dt>
                            <dd>v{applicationResult.academicVersion}</dd>
                          </div>
                          {applicationResult.resumeVersionId && (
                            <div>
                              <dt>Resume snapshot</dt>
                              <dd>v{applicationResult.resumeVersionId}</dd>
                            </div>
                          )}
                        </dl>
                        <div style={{ marginTop: '10px' }}>
                          <Link
                            to="/applications"
                            className="student-drives__receipt-link"
                          >
                            <span>Track in My Applications</span>
                            <ArrowRight size={14} aria-hidden="true" />
                          </Link>
                        </div>
                      </div>
                    )}

                    {applicationErrors[drive.driveId] && (
                      <p className="student-drives__field-error" role="alert">
                        {applicationErrors[drive.driveId]}
                      </p>
                    )}
                  </div>

                  {check?.error && (
                    <div
                      className="student-drives__eligibility student-drives__eligibility--error"
                      role="alert"
                    >
                      <AlertCircle size={16} />
                      <div>
                        <p>{check.error}</p>
                        <button
                          type="button"
                          onClick={() => checkEligibility(drive.driveId)}
                          disabled={isChecking}
                        >
                          {isChecking ? 'Checking…' : 'Retry check'}
                        </button>
                      </div>
                    </div>
                  )}

                  {eligibilityData && (
                    <section
                      className={`student-drives__eligibility ${
                        eligibilityData.eligible
                          ? 'student-drives__eligibility--eligible'
                          : 'student-drives__eligibility--ineligible'
                      }`}
                      aria-live="polite"
                    >
                      <div className="student-drives__eligibility-header">
                        {eligibilityData.eligible ? (
                          <CheckCircle2 size={16} className="text-success" />
                        ) : (
                          <AlertCircle size={16} className="text-warning" />
                        )}
                        <h3>
                          {eligibilityData.eligible
                            ? 'You meet the current eligibility checks'
                            : 'Eligibility requirements need attention'}
                        </h3>
                        <span className="student-drives__eligibility-version">
                          Criteria v{eligibilityData.criteriaVersion ?? '1'}
                        </span>
                      </div>

                      {eligibilityData.reasonCodes?.length > 0 && (
                        <ul className="student-drives__reason-list">
                          {eligibilityData.reasonCodes.map((code) => {
                            const detail = REASON_DETAILS[code];

                            return (
                              <li key={code}>
                                <span>
                                  {detail?.message ??
                                    code.replaceAll('_', ' ').toLowerCase()}
                                </span>

                                {detail?.link && (
                                  <Link to={detail.link} className="student-drives__reason-link">
                                    <span>{detail.action}</span>
                                    <ArrowRight size={13} aria-hidden="true" />
                                  </Link>
                                )}
                              </li>
                            );
                          })}
                        </ul>
                      )}

                      {eligibilityData.eligible && !driveIsOpen && (
                        <p className="student-drives__eligibility-note">
                          You meet the eligibility criteria, but this drive is
                          not currently open for applications.
                        </p>
                      )}
                    </section>
                  )}
                </article>
              );
            })}
          </section>

          {/* 7. Pagination Controls */}
          <nav
            className="student-drives__pagination"
            aria-label="Drive pages"
          >
            <button
              type="button"
              className="student-drives__pagination-btn"
              disabled={page === 0 || loading}
              onClick={() => updateFilters({ page: page - 1 })}
            >
              Previous
            </button>

            <span className="student-drives__pagination-info">
              Page {page + 1} of {Math.max(totalPages, 1)}
            </span>

            <button
              type="button"
              className="student-drives__pagination-btn"
              disabled={page + 1 >= totalPages || loading}
              onClick={() => updateFilters({ page: page + 1 })}
            >
              Next
            </button>
          </nav>
        </>
      )}

      {/* 8. Full Drive Details Modal (Requirement B) */}
      {selectedDriveForDetails && (
        <div className="student-drives__modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="drive-modal-title">
          <div className="student-drives__modal-container">
            <header className="student-drives__modal-header">
              <div>
                <span className="student-drives__modal-company">
                  <Building2 size={14} />
                  {selectedDriveForDetails.companyName}
                </span>
                <h2 id="drive-modal-title">{selectedDriveForDetails.title || selectedDriveForDetails.role}</h2>
                <span className={`student-drives__status student-drives__status--${getStatusClass(selectedDriveForDetails.status)}`}>
                  {getStatusLabel(selectedDriveForDetails.status)}
                </span>
              </div>
              <button
                type="button"
                className="student-drives__modal-close"
                onClick={() => setSelectedDriveForDetails(null)}
                aria-label="Close details"
              >
                <X size={18} />
              </button>
            </header>

            <div className="student-drives__modal-body">
              <section className="student-drives__modal-section">
                <h3>Position & Compensation</h3>
                <div className="student-drives__modal-grid">
                  <div>
                    <span className="modal-label">Role</span>
                    <span className="modal-value">{selectedDriveForDetails.role || 'Software Engineering'}</span>
                  </div>
                  <div>
                    <span className="modal-label">Package (CTC)</span>
                    <span className="modal-value">{formatPackage(selectedDriveForDetails.packageLpa)}</span>
                  </div>
                  <div>
                    <span className="modal-label">Work Location</span>
                    <span className="modal-value">{selectedDriveForDetails.location || 'Pan-India / Remote'}</span>
                  </div>
                  <div>
                    <span className="modal-label">Application Deadline</span>
                    <span className="modal-value">{formatDeadline(selectedDriveForDetails.applicationDeadline)}</span>
                  </div>
                </div>
              </section>

              <section className="student-drives__modal-section">
                <h3>Eligibility Requirements</h3>
                <div className="student-drives__modal-grid">
                  <div>
                    <span className="modal-label">Eligible Batch</span>
                    <span className="modal-value">{selectedDriveForDetails.eligibleBatch || 'All Batches'}</span>
                  </div>
                  <div>
                    <span className="modal-label">Minimum CGPA</span>
                    <span className="modal-value">{selectedDriveForDetails.minimumCgpa ?? 'No cutoff'}</span>
                  </div>
                  <div>
                    <span className="modal-label">Maximum Backlogs</span>
                    <span className="modal-value">{selectedDriveForDetails.maximumBacklogs ?? '0 Allowed'}</span>
                  </div>
                  <div>
                    <span className="modal-label">Criteria Version</span>
                    <span className="modal-value">v{selectedDriveForDetails.criteriaVersion ?? 1}</span>
                  </div>
                </div>

                {selectedDriveForDetails.eligibleBranches && (
                  <div style={{ marginTop: '12px' }}>
                    <span className="modal-label">Allowed Departments / Branches:</span>
                    <div className="student-drives__branch-pills" style={{ marginTop: '6px' }}>
                      {selectedDriveForDetails.eligibleBranches.split(/\r?\n/).filter(Boolean).map((b) => (
                        <span key={b} className="student-drives__branch-pill">{b}</span>
                      ))}
                    </div>
                  </div>
                )}
              </section>

              <section className="student-drives__modal-section">
                <h3>Recruitment Process & Rounds</h3>
                <p className="student-drives__modal-desc">
                  This recruitment drive incorporates multiple sequential evaluation rounds including online technical assessments, technical system design interviews, and formal HR discussions coordinated by the TPO placement cell.
                </p>
              </section>
            </div>

            <footer className="student-drives__modal-footer">
              <button
                type="button"
                className="student-drives__btn--secondary"
                onClick={() => setSelectedDriveForDetails(null)}
              >
                Close
              </button>

              {OPEN_DRIVE_STATUSES.has(normalizeStatus(selectedDriveForDetails.status)) && (
                <button
                  type="button"
                  className="student-drives__btn--primary"
                  onClick={() => {
                    const d = selectedDriveForDetails;
                    setSelectedDriveForDetails(null);
                    setConfirmApplyDrive(d);
                  }}
                  disabled={applyingDrive === selectedDriveForDetails.driveId}
                >
                  <CheckCircle2 size={15} />
                  <span>Apply for this Drive</span>
                </button>
              )}
            </footer>
          </div>
        </div>
      )}

      {/* 9. Accessible Application Confirmation Dialog */}
      <ConfirmDialog
        isOpen={Boolean(confirmApplyDrive)}
        title="Confirm Drive Application"
        message={`Are you sure you want to submit your placement application to ${confirmApplyDrive?.companyName} for the ${confirmApplyDrive?.title || confirmApplyDrive?.role} role? Your current verified profile and academic snapshot will be officially submitted to campus recruiters.`}
        confirmLabel="Confirm & Apply"
        cancelLabel="Review Again"
        isLoading={applyingDrive === confirmApplyDrive?.driveId}
        onConfirm={() => confirmApplyDrive && applyForDrive(confirmApplyDrive.driveId)}
        onCancel={() => setConfirmApplyDrive(null)}
      />
    </main>
  );
}
