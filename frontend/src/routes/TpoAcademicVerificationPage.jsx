import { useEffect, useState } from 'react';
import {
  approveAcademicRecord,
  fetchPendingAcademicRecords,
  rejectAcademicRecord,
} from '../api/authApi';
import ConfirmDialog from '../components/ConfirmDialog/ConfirmDialog';
import './TpoAcademicVerificationPage.css';

const PAGE_SIZE = 10;

export default function TpoAcademicVerificationPage() {
  const [records, setRecords] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [processingRecordId, setProcessingRecordId] = useState(null);
  const [pendingApproveRecord, setPendingApproveRecord] = useState(null);
  const [rejectionRecord, setRejectionRecord] = useState(null);
  const [rejectionReason, setRejectionReason] = useState('');
  const [rejectionError, setRejectionError] = useState('');

  async function loadQueue(targetPage = page) {
    setLoading(true);
    setError('');

    try {
      const response = await fetchPendingAcademicRecords({
        page: targetPage,
        size: PAGE_SIZE,
      });

      setRecords(response.content ?? []);
      setPage(response.number ?? targetPage);
      setTotalPages(response.totalPages ?? 0);
    } catch (loadError) {
      setError(loadError.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadQueue(0);
  }, []);

  function handleApprove(record) {
    setPendingApproveRecord(record);
  }

  async function executeApprove(record) {
    if (!record) return;
    setPendingApproveRecord(null);
    setProcessingRecordId(record.recordId);
    setError('');
    setNotice('');

    try {
      await approveAcademicRecord(
        record.recordId,
        record.submissionVersion,
      );
      setNotice(`Academic record for ${record.studentName} was approved.`);
      await loadQueue(page);
    } catch (actionError) {
      setError(actionError.message);
    } finally {
      setProcessingRecordId(null);
    }
  }

  function openRejectionDialog(record) {
    setRejectionRecord(record);
    setRejectionReason('');
    setRejectionError('');
  }

  function closeRejectionDialog() {
    if (processingRecordId !== null) return;

    setRejectionRecord(null);
    setRejectionReason('');
    setRejectionError('');
  }

  async function handleReject(event) {
    event.preventDefault();

    const reason = rejectionReason.trim();

    if (!reason) {
      setRejectionError('Enter a reason for rejecting this record.');
      return;
    }

    setProcessingRecordId(rejectionRecord.recordId);
    setRejectionError('');
    setError('');
    setNotice('');

    try {
      await rejectAcademicRecord(
        rejectionRecord.recordId,
        rejectionRecord.submissionVersion,
        reason,
      );

      setNotice(
        `Academic record for ${rejectionRecord.studentName} was rejected.`,
      );
      setRejectionRecord(null);
      setRejectionReason('');
      await loadQueue(page);
    } catch (actionError) {
      setRejectionError(actionError.message);
    } finally {
      setProcessingRecordId(null);
    }
  }

  return (
    <section className="academic-review">
      <header className="academic-review__header">
        <div>
          <span className="academic-review__eyebrow">Academic Verification</span>
          <h1>Review Student Records</h1>
          <p>Check submitted academic details and approve or reject them.</p>
        </div>

        <button
          type="button"
          className="academic-review__refresh"
          onClick={() => loadQueue(page)}
          disabled={loading}
        >
          {loading ? 'Loading…' : 'Refresh queue'}
        </button>
      </header>

      {error && (
        <p className="academic-review__message academic-review__message--error"
           role="alert">
          {error}
        </p>
      )}

      {notice && (
        <p className="academic-review__message academic-review__message--success"
           role="status">
          {notice}
        </p>
      )}

      {loading ? (
        <p className="academic-review__empty" role="status">
          Loading pending academic records…
        </p>
      ) : records.length === 0 ? (
        <div className="academic-review__empty">
          <h2>No pending records</h2>
          <p>New student submissions will appear here.</p>
        </div>
      ) : (
        <div className="academic-review__list">
          {records.map((record) => (
            <article
              className="academic-review__card"
              key={record.recordId}
            >
              <header className="academic-review__student">
                <div>
                  <h2>{record.studentName}</h2>
                  <p>
                    {record.rollNumber} · {record.branch} · {record.batch}
                  </p>
                  <p>{record.studentEmail}</p>
                </div>

                <span className="academic-review__version">
                  Submission v{record.submissionVersion}
                </span>
              </header>

              <dl className="academic-review__details">
                <div>
                  <dt>10th</dt>
                  <dd>{record.tenthPercentage}%</dd>
                </div>
                <div>
                  <dt>12th</dt>
                  <dd>{record.twelfthPercentage}%</dd>
                </div>
                <div>
                  <dt>Diploma</dt>
                  <dd>
                    {record.diplomaPercentage == null
                      ? 'Not applicable'
                      : `${record.diplomaPercentage}%`}
                  </dd>
                </div>
                <div>
                  <dt>CGPA</dt>
                  <dd>{record.cgpa}</dd>
                </div>
                <div>
                  <dt>Backlogs</dt>
                  <dd>{record.backlogCount}</dd>
                </div>
                <div>
                  <dt>Gap years</dt>
                  <dd>{record.gapYears}</dd>
                </div>
              </dl>

              <footer className="academic-review__footer">
                <p>
                  Submitted{' '}
                  {record.submittedAt
                    ? new Date(record.submittedAt).toLocaleString()
                    : '—'}
                </p>

                <div className="academic-review__actions">
                  <button
                    type="button"
                    className="academic-review__button academic-review__button--reject"
                    onClick={() => openRejectionDialog(record)}
                    disabled={processingRecordId !== null}
                  >
                    Reject
                  </button>

                  <button
                    type="button"
                    className="academic-review__button academic-review__button--approve"
                    onClick={() => handleApprove(record)}
                    disabled={processingRecordId !== null}
                  >
                    {processingRecordId === record.recordId
                      ? 'Processing…'
                      : 'Approve'}
                  </button>
                </div>
              </footer>
            </article>
          ))}
        </div>
      )}

      {!loading && totalPages > 1 && (
        <nav className="academic-review__pagination" aria-label="Queue pages">
          <button
            type="button"
            onClick={() => loadQueue(page - 1)}
            disabled={page <= 0}
          >
            Previous
          </button>
          <span>
            Page {page + 1} of {totalPages}
          </span>
          <button
            type="button"
            onClick={() => loadQueue(page + 1)}
            disabled={page + 1 >= totalPages}
          >
            Next
          </button>
        </nav>
      )}

      {rejectionRecord && (
        <div className="academic-review__overlay">
          <section
            className="academic-review__dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="academic-rejection-title"
          >
            <h2 id="academic-rejection-title">Reject academic record</h2>
            <p>
              Add a clear reason for {rejectionRecord.studentName}. The student
              will be able to see it.
            </p>

            <form onSubmit={handleReject}>
              <label htmlFor="academic-rejection-reason">
                Rejection reason
              </label>
              <textarea
                id="academic-rejection-reason"
                value={rejectionReason}
                onChange={(event) => {
                  setRejectionReason(event.target.value);
                  setRejectionError('');
                }}
                maxLength={1000}
                rows={4}
                required
              />

              <div className="academic-review__dialog-footer">
                <button
                  type="button"
                  onClick={closeRejectionDialog}
                  disabled={processingRecordId !== null}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="academic-review__button--reject"
                  disabled={processingRecordId !== null}
                >
                  {processingRecordId === rejectionRecord.recordId
                    ? 'Submitting…'
                    : 'Confirm rejection'}
                </button>
              </div>

              {rejectionError && (
                <p className="academic-review__message academic-review__message--error"
                   role="alert">
                  {rejectionError}
                </p>
              )}
            </form>
          </section>
        </div>
      )}

      <ConfirmDialog
        isOpen={Boolean(pendingApproveRecord)}
        title="Approve Academic Record"
        message={pendingApproveRecord ? `Approve the academic record for ${pendingApproveRecord.studentName} (Roll: ${pendingApproveRecord.rollNumber || 'N/A'})? This will verify the student's eligibility for campus placement drives.` : ''}
        confirmLabel="Approve Record"
        cancelLabel="Cancel"
        onConfirm={() => executeApprove(pendingApproveRecord)}
        onCancel={() => setPendingApproveRecord(null)}
      />
    </section>
  );
}
