
import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { ArrowRight, Search, RefreshCw } from 'lucide-react';
import {
  fetchStudentAvailableDrives,
  fetchDriveEligibility,
  applyToStudentDrive,
} from '../api/authApi';
import './StudentDrivesPage.css';

const REASON_DETAILS = {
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
    message: 'Your verified CGPA does not meet this drive’s minimum.',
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

  return Number.isSafeInteger(parsedPage) && parsedPage >= 0
    ? parsedPage
    : 0;
}

export default function StudentDrivesPage() {
  const [searchParams, setSearchParams] = useSearchParams();

  const search = searchParams.get('search') ?? '';
  const branch = searchParams.get('branch') ?? '';
  const batch = searchParams.get('batch') ?? '';
  const status = searchParams.get('status') ?? '';
  const page = getPageNumber(searchParams.get('page'));

  // Keep the input draft separate from the applied URL search filter.
  const [searchInput, setSearchInput] = useState(search);
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [eligibility, setEligibility] = useState({});
  const [checkingDrive, setCheckingDrive] = useState(null);
  const [applyingDrive, setApplyingDrive] = useState(null);
  const [applicationResults, setApplicationResults] = useState({});
  const [applicationErrors, setApplicationErrors] = useState({});

  // Synchronize the input when navigation changes the URL search value.
  // This avoids a state update effect on every render.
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

  function updateFilters(updates) {
    const nextParams = new URLSearchParams(searchParams);

    Object.entries(updates).forEach(([key, value]) => {
      if (value == null || value === '') {
        nextParams.delete(key);
      } else {
        nextParams.set(key, String(value));
      }
    });

    if (Object.keys(updates).some((key) => key !== 'page')) {
      nextParams.delete('page');
    }

    setSearchParams(nextParams);
    setEligibility({});
  }

  function handleSearch(event) {
    event.preventDefault();
    updateFilters({ search: searchInput.trim() });
  }

  function handleFilterChange(key, value) {
    updateFilters({ [key]: value });
  }

  function clearFilters() {
    setSearchInput('');
    setSearchParams({});
    setEligibility({});
  }

  async function checkEligibility(driveId) {
    setCheckingDrive(driveId);

    setEligibility((current) => ({
      ...current,
      [driveId]: { data: null, error: '' },
    }));

    try {
      const data = await fetchDriveEligibility(driveId);

      setEligibility((current) => ({
        ...current,
        [driveId]: { data, error: '' },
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
      <header className="student-drives__header">
        <div>
          <p className="student-drives__eyebrow">PLACEMENT OPPORTUNITIES</p>
          <h1>Available drives</h1>
          <p>
            Explore placement opportunities and check your eligibility
            against each drive’s published criteria.
          </p>
        </div>

        <button
          type="button"
          className="student-drives__secondary-button"
          onClick={loadDrives}
          disabled={loading}
        >
          <RefreshCw size={16} aria-hidden="true" />
          Refresh
        </button>
      </header>

      <form className="student-drives__search" onSubmit={handleSearch}>
        <Search size={19} aria-hidden="true" />

        <input
          value={searchInput}
          onChange={(event) => setSearchInput(event.target.value)}
          placeholder="Search company, job title or role"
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
            <option value="2027">2027</option>
            <option value="2028">2028</option>
            <option value="2029">2029</option>
            <option value="2030">2030</option>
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

        <button
          type="button"
          className="student-drives__secondary-button"
          onClick={clearFilters}
          disabled={!hasActiveFilters && page === 0}
        >
          Clear filters
        </button>
      </div>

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

      {!loading && !error && drives.length === 0 && (
        <section className="student-drives__empty">
          <h2>
            {hasActiveFilters
              ? 'No matching drives'
              : 'No placement drives available'}
          </h2>
          <p>
            {hasActiveFilters
              ? 'Try changing your search or filters to find other placement opportunities.'
              : 'There are no placement drives to display right now. Check again later.'}
          </p>
          {hasActiveFilters && (
            <button type="button" onClick={clearFilters}>
              Clear filters
            </button>
          )}
        </section>
      )}

      {!loading && !error && drives.length > 0 && (
        <>
          <p className="student-drives__count" aria-live="polite">
            {totalElements} drive{totalElements === 1 ? '' : 's'} found
          </p>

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
                        {drive.companyName}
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
                    <p className="student-drives__branches">
                      <strong>Eligible branches:</strong>{' '}
                      {drive.eligibleBranches
                        .split(/\r?\n/)
                        .filter(Boolean)
                        .join(', ')}
                    </p>
                  )}

                  <div className="student-drives__actions">
                    <button
                      type="button"
                      onClick={() => checkEligibility(drive.driveId)}
                      disabled={isChecking || isApplying}
                    >
                      {isChecking ? 'Checking…' : 'Check my eligibility'}
                    </button>

                    {driveIsOpen &&
                      eligibilityData?.eligible &&
                      !applicationResult && (
                        <button
                          type="button"
                          onClick={() => applyForDrive(drive.driveId)}
                          disabled={isApplying || isChecking}
                        >
                          {isApplying ? 'Submitting…' : 'Apply now'}
                        </button>
                      )}

                    {applicationResult && (
                      <div className="student-drives__receipt" role="status">
                        <p className="student-drives__receipt-title">
                          Application submitted successfully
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
                        <div style={{ marginTop: '12px' }}>
                          <Link
                            to="/applications"
                            style={{
                              display: 'inline-flex',
                              alignItems: 'center',
                              gap: '6px',
                              fontSize: '0.85rem',
                              fontWeight: '600',
                              color: '#253b62',
                              textDecoration: 'underline',
                            }}
                          >
                            Track in My Applications
                            <ArrowRight size={14} aria-hidden="true" />
                          </Link>
                        </div>
                      </div>
                    )}

                    {applicationErrors[drive.driveId] && (
                      <p role="alert">{applicationErrors[drive.driveId]}</p>
                    )}
                  </div>

                  {check?.error && (
                    <div
                      className="student-drives__eligibility student-drives__eligibility--error"
                      role="alert"
                    >
                      <p>{check.error}</p>
                      <button
                        type="button"
                        onClick={() => checkEligibility(drive.driveId)}
                        disabled={isChecking}
                      >
                        {isChecking ? 'Checking…' : 'Retry check'}
                      </button>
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
                      <h3>
                        {eligibilityData.eligible
                          ? 'You meet the current eligibility checks'
                          : 'Eligibility requirements need attention'}
                      </h3>

                      <p>
                        Criteria version:{' '}
                        {eligibilityData.criteriaVersion ?? 'Unavailable'}
                      </p>

                      {eligibilityData.reasonCodes?.length > 0 && (
                        <ul>
                          {eligibilityData.reasonCodes.map((code) => {
                            const detail = REASON_DETAILS[code];

                            return (
                              <li key={code}>
                                <span>
                                  {detail?.message ??
                                    code.replaceAll('_', ' ').toLowerCase()}
                                </span>

                                {detail?.link && (
                                  <Link to={detail.link}>
                                    {detail.action}
                                    <ArrowRight size={15} aria-hidden="true" />
                                  </Link>
                                )}
                              </li>
                            );
                          })}
                        </ul>
                      )}

                      {eligibilityData.eligible && !driveIsOpen && (
                        <p>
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

          <nav
            className="student-drives__pagination"
            aria-label="Drive pages"
          >
            <button
              type="button"
              disabled={page === 0 || loading}
              onClick={() => updateFilters({ page: page - 1 })}
            >
              Previous
            </button>

            <span>
              Page {page + 1} of {Math.max(totalPages, 1)}
            </span>

            <button
              type="button"
              disabled={page + 1 >= totalPages || loading}
              onClick={() => updateFilters({ page: page + 1 })}
            >
              Next
            </button>
          </nav>
        </>
      )}
    </main>
  );
}
