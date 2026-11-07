import { useCallback, useEffect, useRef, useState } from 'react';
import { History, X } from 'lucide-react';
import useModalFocus from '../hooks/useModalFocus';
import {
  approveStudent,
  deactivateStudent,
  fetchStudentAccounts,
  fetchTpoStudentDetails,
  reactivateStudent,
} from '../api/authApi';
import './TpoStudentAdminPage.css';

const FILTERS = [
  { label: 'All', value: 'all' },
  { label: 'Pending', value: 'pending' },
  { label: 'Approved', value: 'active' },
  { label: 'Deactivated', value: 'deactivated' },
];

const ACTION_LABELS = {
  approve: 'Approve student',
  deactivate: 'Deactivate student',
  reactivate: 'Reactivate student',
};

function stateLabel(accountState) {
  if (accountState === 'PENDING_APPROVAL') return 'Pending approval';
  if (accountState === 'APPROVED') return 'Approved';
  if (accountState === 'DEACTIVATED') return 'Deactivated';
  return accountState;
}

function stateClass(accountState) {
  return accountState.toLowerCase().replace('_', '-');
}

export default function TpoStudentAdminPage() {
  const [selectedFilter, setSelectedFilter] = useState('all');
  const [students, setStudents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [selectedAction, setSelectedAction] = useState(null);
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const [studentDetails, setStudentDetails] = useState(null);
  const [detailsLoading, setDetailsLoading] = useState(false);
  const [showResumeHistory, setShowResumeHistory] = useState(false);
  const [detailsError, setDetailsError] = useState('');

  const detailsModalRef = useRef(null);
  const actionModalRef = useRef(null);

  useModalFocus({
    isOpen: Boolean(studentDetails),
    onClose: closeStudentDetails,
    modalRef: detailsModalRef,
  });

  useModalFocus({
    isOpen: Boolean(selectedAction),
    onClose: closeActionModal,
    modalRef: actionModalRef,
  });

  const loadStudents = useCallback(async () => {
    setLoading(true);
    setError('');

    try {
      const response = await fetchStudentAccounts({
        state: selectedFilter,
        page: 0,
        size: 20,
      });

      setStudents(response.content ?? []);
    } catch (err) {
      setError(err.message || 'Unable to load student accounts');
    } finally {
      setLoading(false);
    }
  }, [selectedFilter]);

  useEffect(() => {
    loadStudents();
  }, [loadStudents]);

  async function loadStudentDetails(studentId, resumePage = 0) {
    setDetailsLoading(true);
    setDetailsError('');

    try {
      const details = await fetchTpoStudentDetails(studentId, {
        resumePage,
        resumeSize: 20,
      });

      setStudentDetails(details);
    } catch (err) {
      setDetailsError(err.message || 'Unable to load student details');
    } finally {
      setDetailsLoading(false);
    }
  }

  function openStudentDetails(student) {
    setDetailsError('');
    setStudentDetails({
      account: student,
      profile: null,
      academicRecord: null,
      resumes: null,
    });

    loadStudentDetails(student.id);
  }

  function closeStudentDetails() {
    setStudentDetails(null);
    setDetailsError('');
  }

  function openActionModal(student, action) {
    setSelectedAction({ student, action });
    setReason('');
    setError('');
  }

  function closeActionModal() {
    if (submitting) return;

    setSelectedAction(null);
    setReason('');
  }

  async function handleActionSubmit(event) {
    event.preventDefault();

    const trimmedReason = reason.trim();

    if (!trimmedReason) {
      setError('Reason is required');
      return;
    }

    setSubmitting(true);
    setError('');

    try {
      const { student, action } = selectedAction;

      if (action === 'approve') {
        await approveStudent(student.id, trimmedReason);
      }

      if (action === 'deactivate') {
        await deactivateStudent(student.id, trimmedReason);
      }

      if (action === 'reactivate') {
        await reactivateStudent(student.id, trimmedReason);
      }

      closeActionModal();
      await loadStudents();
    } catch (err) {
      setError(err.message || 'Account action failed');
    } finally {
      setSubmitting(false);
    }
  }

  function renderProjectLink(url, label) {
    if (!url) return null;

    return (
      <a href={url} target="_blank" rel="noreferrer">
        {label}
      </a>
    );
  }

  return (
    <section className="student-admin">
      <header className="student-admin__header">
        <div>
          <h1>Student Accounts</h1>
          <p className="student-admin__description">
            Review student registrations and manage account status.
          </p>
        </div>

        <button
          type="button"
          className="student-admin__refresh"
          onClick={loadStudents}
          disabled={loading}
        >
          {loading ? 'Refreshing...' : 'Refresh'}
        </button>
      </header>

      <div
        className="student-admin__filters"
        aria-label="Student account filters"
      >
        {FILTERS.map((filter) => (
          <button
            key={filter.value}
            type="button"
            className={
              selectedFilter === filter.value
                ? 'student-admin__filter student-admin__filter--active'
                : 'student-admin__filter'
            }
            onClick={() => setSelectedFilter(filter.value)}
          >
            {filter.label}
          </button>
        ))}
      </div>

      {error && (
        <div className="student-admin__error" role="alert">
          {error}
        </div>
      )}

      <div className="student-admin__table-wrapper">
        {loading ? (
          <p className="student-admin__message" role="status">
            Loading student accounts...
          </p>
        ) : students.length === 0 ? (
          <p className="student-admin__message">
            No student accounts found for this filter.
          </p>
        ) : (
          <table className="student-admin__table" aria-label="Student registrations table">
            <thead>
              <tr>
                <th scope="col">Student</th>
                <th scope="col">Roll number</th>
                <th scope="col">Branch</th>
                <th scope="col">Batch</th>
                <th scope="col">State</th>
                <th scope="col">Action</th>
              </tr>
            </thead>

            <tbody>
              {students.map((student) => (
                <tr key={student.id}>
                  <td data-label="Student">
                    <strong>{student.fullName}</strong>
                    <span>{student.email}</span>
                  </td>

                  <td data-label="Roll number">{student.rollNumber}</td>
                  <td data-label="Branch">{student.branch}</td>
                  <td data-label="Batch">{student.batch}</td>

                  <td data-label="State">
                    <span
                      className={`student-admin__badge student-admin__badge--${stateClass(
                        student.accountState,
                      )}`}
                    >
                      {stateLabel(student.accountState)}
                    </span>
                  </td>

                  <td data-label="Action">
                    <div className="student-admin__row-actions">
                      {student.accountState === 'PENDING_APPROVAL' && (
                        <button
                          type="button"
                          className="student-admin__action student-admin__action--approve"
                          onClick={() => openActionModal(student, 'approve')}
                        >
                          Approve
                        </button>
                      )}

                      {student.accountState === 'APPROVED' && (
                        <button
                          type="button"
                          className="student-admin__action student-admin__action--danger"
                          onClick={() =>
                            openActionModal(student, 'deactivate')
                          }
                        >
                          Deactivate
                        </button>
                      )}

                      {student.accountState === 'DEACTIVATED' && (
                        <button
                          type="button"
                          className="student-admin__action student-admin__action--reactivate"
                          onClick={() =>
                            openActionModal(student, 'reactivate')
                          }
                        >
                          Reactivate
                        </button>
                      )}

                      <button
                        type="button"
                        className="student-admin__action student-admin__action--details"
                        onClick={() => openStudentDetails(student)}
                      >
                        View details
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      {studentDetails && (
        <div
          className="student-admin__modal-backdrop"
          role="presentation"
          onClick={(e) => {
            if (e.target === e.currentTarget) closeStudentDetails();
          }}
        >
          <div
            ref={detailsModalRef}
            className="student-admin__details-dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="student-details-title"
          >
            <div className="student-admin__details-header">
              <div>
                <p className="student-admin__eyebrow">Student record</p>
                <h2 id="student-details-title">
                  {studentDetails.account.fullName}
                </h2>
                <p>{studentDetails.account.email}</p>
              </div>

              <button
                type="button"
                className="student-admin__refresh"
                onClick={closeStudentDetails}
                aria-label="Close details dialog"
              >
                Close
              </button>
            </div>

            <div className="student-admin__details-body">
              {detailsLoading && (
                <p className="student-admin__message" role="status">
                  Loading student details...
                </p>
              )}

              {detailsError && (
                <div className="student-admin__error" role="alert">
                  {detailsError}
                </div>
              )}

              {!detailsLoading && studentDetails.profile && (
                <>
                  <div className="student-admin__detail-grid">
                    <section className="student-admin__detail-card">
                      <h3>Profile</h3>
                      <p>
                        <strong>Roll number:</strong>{' '}
                        {studentDetails.profile.rollNumber || 'Not provided'}
                      </p>
                      <p>
                        <strong>Branch:</strong>{' '}
                        {studentDetails.profile.branch || 'Not provided'}
                      </p>
                      <p>
                        <strong>Batch:</strong>{' '}
                        {studentDetails.profile.batch || 'Not provided'}
                      </p>
                      <p>
                        <strong>Phone:</strong>{' '}
                        {studentDetails.profile.phoneNumber || 'Not provided'}
                      </p>
                      <p>
                        <strong>Completeness:</strong>{' '}
                        {studentDetails.profile.completenessPercentage}%
                      </p>
                      <p>
                        <strong>Skills:</strong>{' '}
                        {studentDetails.profile.skills?.join(', ') || 'None listed'}
                      </p>
                      <p>
                        <strong>Profile state:</strong>{' '}
                        {studentDetails.profile.state}
                      </p>
                    </section>

                    <section className="student-admin__detail-card">
                      <h3>Academics</h3>
                      {studentDetails.academicRecord ? (
                        <>
                          <p>
                            <strong>10th:</strong>{' '}
                            {studentDetails.academicRecord.tenthPercentage}%
                          </p>
                          <p>
                            <strong>12th:</strong>{' '}
                            {studentDetails.academicRecord.twelfthPercentage}%
                          </p>
                          {studentDetails.academicRecord.diplomaPercentage !=
                            null && (
                            <p>
                              <strong>Diploma:</strong>{' '}
                              {studentDetails.academicRecord.diplomaPercentage}%
                            </p>
                          )}
                          <p>
                            <strong>CGPA:</strong>{' '}
                            {studentDetails.academicRecord.cgpa}
                          </p>
                          <p>
                            <strong>Backlogs:</strong>{' '}
                            {studentDetails.academicRecord.backlogCount}
                          </p>
                          <p>
                            <strong>Gap years:</strong>{' '}
                            {studentDetails.academicRecord.gapYears}
                          </p>
                          <p>
                            <strong>Verification:</strong>{' '}
                            {studentDetails.academicRecord.status}
                          </p>
                        </>
                      ) : (
                        <p>No academic record submitted.</p>
                      )}
                    </section>
                  </div>

                  <section className="student-admin__detail-section">
                    <h3>Projects</h3>
                    {studentDetails.profile.projects?.length ? (
                      studentDetails.profile.projects.map((project) => (
                        <article key={project.id}>
                          <h4>{project.projectName}</h4>
                          <p>{project.description}</p>
                          <p>
                            <strong>Technologies:</strong> {project.technologies}
                          </p>
                          <div className="student-admin__detail-links">
                            {renderProjectLink(
                              project.repositoryUrl,
                              'Repository',
                            )}
                            {renderProjectLink(project.liveUrl, 'Live demo')}
                          </div>
                        </article>
                      ))
                    ) : (
                      <p>No projects added.</p>
                    )}
                  </section>

                  <section className="student-admin__detail-section">
                    <h3>Internships</h3>
                    {studentDetails.profile.internships?.length ? (
                      studentDetails.profile.internships.map((internship) => (
                        <article key={internship.id}>
                          <h4>
                            {internship.role} · {internship.organizationName}
                          </h4>
                          <p>
                            {internship.startDate} –{' '}
                            {internship.endDate || 'Present'}
                          </p>
                          {internship.description && (
                            <p>{internship.description}</p>
                          )}
                        </article>
                      ))
                    ) : (
                      <p>No internships added.</p>
                    )}
                  </section>

                  <section className="student-admin__detail-section">
                    <h3>Certifications</h3>
                    {studentDetails.profile.certifications?.length ? (
                      studentDetails.profile.certifications.map(
                        (certification) => (
                          <article key={certification.id}>
                            <h4>{certification.certificationName}</h4>
                            <p>{certification.issuingOrganization}</p>
                            {certification.issueDate && (
                              <p>Issued: {certification.issueDate}</p>
                            )}
                            {renderProjectLink(
                              certification.credentialUrl,
                              'View credential',
                            )}
                          </article>
                        ),
                      )
                    ) : (
                      <p>No certifications added.</p>
                    )}
                  </section>

                  <section className="student-admin__detail-section">
                    <h3>Resume versions</h3>
                    {studentDetails.resumes?.content?.length ? (
                      <>
                        {(() => {
                          const activeResume = studentDetails.resumes.content.find((r) => r.active);
                          const previousResumes = studentDetails.resumes.content.filter((r) => !r.active);
                          return (
                            <>
                              {activeResume ? (
                                <div className="student-admin__resume-active-card">
                                  <div className="student-admin__resume-active-title">
                                    <span className="student-admin__resume-badge">Active</span>
                                    <strong>v{activeResume.versionNumber}</strong>
                                    <span className="student-admin__resume-sep">·</span>
                                    <span className="student-admin__resume-filename">{activeResume.originalFileName}</span>
                                  </div>
                                  <div className="student-admin__resume-meta">
                                    Uploaded {activeResume.uploadedAt}
                                  </div>
                                </div>
                              ) : (
                                <p className="student-admin__resume-empty">No active resume selected.</p>
                              )}

                              {previousResumes.length > 0 && (
                                <div className="student-admin__resume-history-section">
                                  <div className="student-admin__resume-history-header">
                                    <span className="student-admin__resume-history-title">
                                      Previous versions ({previousResumes.length})
                                    </span>
                                    <button
                                      type="button"
                                      className="btn-history-toggle-sm"
                                      onClick={() => setShowResumeHistory((prev) => !prev)}
                                      aria-expanded={showResumeHistory}
                                    >
                                      <History size={12} aria-hidden="true" />
                                      <span>{showResumeHistory ? 'Hide History' : `View History (${previousResumes.length})`}</span>
                                    </button>
                                  </div>

                                  {showResumeHistory && (
                                    <ul className="student-admin__resume-list">
                                      {previousResumes.map((resume) => (
                                        <li key={resume.id} className="student-admin__resume-item">
                                          <span className="student-admin__resume-ver">v{resume.versionNumber}</span>
                                          <span className="student-admin__resume-sep">·</span>
                                          <span className="student-admin__resume-filename">{resume.originalFileName}</span>
                                          <span className="student-admin__resume-sep">·</span>
                                          <span className="student-admin__resume-date">Uploaded {resume.uploadedAt}</span>
                                        </li>
                                      ))}
                                    </ul>
                                  )}
                                </div>
                              )}
                            </>
                          );
                        })()}

                        {studentDetails.resumes.totalPages > 1 && (
                          <div className="student-admin__pagination">
                            <button
                              type="button"
                              className="student-admin__refresh"
                              disabled={
                                studentDetails.resumes.first || detailsLoading
                              }
                              onClick={() =>
                                loadStudentDetails(
                                  studentDetails.account.id,
                                  studentDetails.resumes.number - 1,
                                )
                              }
                            >
                              Previous
                            </button>

                            <span>
                              Page {studentDetails.resumes.number + 1} of{' '}
                              {studentDetails.resumes.totalPages}
                            </span>

                            <button
                              type="button"
                              className="student-admin__refresh"
                              disabled={
                                studentDetails.resumes.last || detailsLoading
                              }
                              onClick={() =>
                                loadStudentDetails(
                                  studentDetails.account.id,
                                  studentDetails.resumes.number + 1,
                                )
                              }
                            >
                              Next
                            </button>
                          </div>
                        )}
                      </>
                    ) : (
                      <p>No resumes uploaded.</p>
                    )}
                  </section>
                </>
              )}
            </div>
          </div>
        </div>
      )}

      {selectedAction && (
        <div
          className="student-admin__modal-backdrop"
          role="presentation"
          onClick={(e) => {
            if (e.target === e.currentTarget) closeActionModal();
          }}
        >
          <div
            ref={actionModalRef}
            className="student-admin__modal"
            role="dialog"
            aria-modal="true"
            aria-labelledby="student-action-title"
          >
            <h2 id="student-action-title">
              {ACTION_LABELS[selectedAction.action]}
            </h2>

            <p>
              Account: <strong>{selectedAction.student.email}</strong>
            </p>

            <form onSubmit={handleActionSubmit}>
              <label htmlFor="account-action-reason">Reason</label>

              <textarea
                id="account-action-reason"
                value={reason}
                onChange={(event) => setReason(event.target.value)}
                maxLength={500}
                rows={4}
                placeholder="Enter the reason for this account decision"
                required
              />

              <div className="student-admin__modal-actions">
                <button
                  type="button"
                  className="student-admin__cancel"
                  onClick={closeActionModal}
                  disabled={submitting}
                >
                  Cancel
                </button>

                <button
                  type="submit"
                  className="student-admin__confirm"
                  disabled={submitting}
                >
                  {submitting ? 'Saving...' : 'Confirm'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </section>
  );
}
