import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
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

export default function StudentDrivesPage() {
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [eligibility, setEligibility] = useState({});
  const [checkingDrive, setCheckingDrive] = useState(null);
  const [applyingDrive, setApplyingDrive] = useState(null);
  const [applicationResults, setApplicationResults] = useState({});
  const [applicationErrors, setApplicationErrors] = useState({});
  const loadDrives = useCallback(async () => {
    setLoading(true);
    setError('');

    try {
      const data = await fetchStudentAvailableDrives({
        search,
        page,
        size: 10,
      });
      setResult(data);
    } catch (loadError) {
      setError(loadError.message);
    } finally {
      setLoading(false);
    }
  }, [search, page]);

  useEffect(() => {
    loadDrives();
  }, [loadDrives]);

  function handleSearch(event) {
    event.preventDefault();
    setPage(0);
    setSearch(searchInput.trim());
    setEligibility({});
  }

  async function checkEligibility(driveId) {
    setCheckingDrive(driveId);

    try {
      const data = await fetchDriveEligibility(driveId);
      setEligibility((current) => ({
        ...current,
        [driveId]: { data, error: '' },
      }));
    } catch (checkError) {
      setEligibility((current) => ({
        ...current,
        [driveId]: { data: null, error: checkError.message },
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
        [driveId]: applyError.message,
      }));
    } finally {
      setApplyingDrive(null);
    }
  }

  const drives = result?.content ?? [];
  const totalPages = result?.totalPages ?? 0;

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
          <RefreshCw size={16} />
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
        <button type="submit">Search</button>
      </form>

      {loading && (
        <p className="student-drives__notice" aria-live="polite">
          Loading available drives…
        </p>
      )}

      {!loading && error && (
        <section className="student-drives__notice student-drives__notice--error">
          <h2>Drives could not be loaded</h2>
          <p>{error}</p>
          <button type="button" onClick={loadDrives}>
            Try again
          </button>
        </section>
      )}

      {!loading && !error && drives.length === 0 && (
        <section className="student-drives__empty">
          <h2>No matching drives</h2>
          <p>
            {search
              ? 'Try another company name, job title or role.'
              : 'There are no published drives available right now. Check again later.'}
          </p>
        </section>
      )}

      {!loading && !error && drives.length > 0 && (
        <>
          <p className="student-drives__count">
            {result.totalElements} drive
            {result.totalElements === 1 ? '' : 's'} found
          </p>

          <section className="student-drives__list">
            {drives.map((drive) => {
              const check = eligibility[drive.driveId];
              const eligibilityData = check?.data;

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

                    <span className="student-drives__status">
                      {drive.status === 'IN_PROGRESS'
                        ? 'In progress'
                        : 'Published'}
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
                      <dd>
                        {drive.minimumCgpa ?? 'Not specified'}
                      </dd>
                    </div>
                    <div>
                      <dt>Maximum backlogs</dt>
                      <dd>
                        {drive.maximumBacklogs ?? 'Not specified'}
                      </dd>
                    </div>
                    <div>
                      <dt>Eligible batch</dt>
                      <dd>{drive.eligibleBatch || 'All batches specified by TPO'}</dd>
                    </div>
                    <div>
                      <dt>Application deadline</dt>
                      <dd>{formatDeadline(drive.applicationDeadline)}</dd>
                    </div>
                  </dl>

                  {drive.eligibleBranches && (
                    <p className="student-drives__branches">
                      <strong>Eligible branches:</strong>{' '}
                      {drive.eligibleBranches}
                    </p>
                  )}

                  <div className="student-drives__actions">
                    <button
                      type="button"
                      onClick={() => checkEligibility(drive.driveId)}
                      disabled={
                        checkingDrive === drive.driveId ||
                        applyingDrive === drive.driveId
                      }
                    >
                      {checkingDrive === drive.driveId
                        ? 'Checking…'
                        : 'Check my eligibility'}
                    </button>

                    {eligibilityData?.eligible && !applicationResults[drive.driveId] && (
                      <button
                        type="button"
                        onClick={() => applyForDrive(drive.driveId)}
                        disabled={applyingDrive === drive.driveId}
                      >
                        {applyingDrive === drive.driveId
                          ? 'Submitting…'
                          : 'Apply now'}
                      </button>
                    )}

                    {applicationResults[drive.driveId] && (
                      <p role="status">
                        Application submitted successfully.
                        {' '}Application ID: {applicationResults[drive.driveId].applicationId}
                      </p>
                    )}

                    {applicationErrors[drive.driveId] && (
                      <p role="alert">
                        {applicationErrors[drive.driveId]}
                      </p>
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
                      >
                        Retry check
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
                                    <ArrowRight size={15} />
                                  </Link>
                                )}
                              </li>
                            );
                          })}
                        </ul>
                      )}
                    </section>
                  )}
                </article>
              );
            })}
          </section>

          <nav className="student-drives__pagination" aria-label="Drive pages">
            <button
              type="button"
              disabled={page === 0 || loading}
              onClick={() => setPage((current) => current - 1)}
            >
              Previous
            </button>

            <span>
              Page {page + 1} of {Math.max(totalPages, 1)}
            </span>

            <button
              type="button"
              disabled={page + 1 >= totalPages || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              Next
            </button>
          </nav>
        </>
      )}
    </main>
  );
}
