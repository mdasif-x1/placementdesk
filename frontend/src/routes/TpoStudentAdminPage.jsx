import { useCallback, useEffect, useState } from 'react';
import {
  approveStudent,
  deactivateStudent,
  fetchStudentAccounts,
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

  return (
    <section className="student-admin">
      <div className="student-admin__header">
        <div>
          <p className="student-admin__eyebrow">TPO administration</p>
          <h1>Student accounts</h1>
          <p className="student-admin__description">
            Review student access and record every account-state decision.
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
      </div>

      <div className="student-admin__filters" aria-label="Student account filters">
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

      {error && <div className="student-admin__error">{error}</div>}

      <div className="student-admin__table-wrapper">
        {loading ? (
          <p className="student-admin__message">Loading student accounts...</p>
        ) : students.length === 0 ? (
          <p className="student-admin__message">
            No student accounts found for this filter.
          </p>
        ) : (
          <table className="student-admin__table">
            <thead>
              <tr>
                <th>Student</th>
                <th>Roll number</th>
                <th>Branch</th>
                <th>Batch</th>
                <th>State</th>
                <th>Action</th>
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
                        onClick={() => openActionModal(student, 'deactivate')}
                      >
                        Deactivate
                      </button>
                    )}

                    {student.accountState === 'DEACTIVATED' && (
                      <button
                        type="button"
                        className="student-admin__action student-admin__action--reactivate"
                        onClick={() => openActionModal(student, 'reactivate')}
                      >
                        Reactivate
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      {selectedAction && (
        <div className="student-admin__modal-backdrop">
          <div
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
              <label htmlFor="account-action-reason">
                Reason
              </label>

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
