import { useEffect, useState } from 'react';
import {
  approveAcademicCorrection,
  fetchPendingAcademicCorrections,
  rejectAcademicCorrection,
} from '../api/authApi';
import ConfirmDialog from '../components/ConfirmDialog/ConfirmDialog';
import './TpoAcademicCorrectionPage.css';

const VALUE_LABELS = [
  ['tenthPercentage', '10th percentage'],
  ['twelfthPercentage', '12th percentage'],
  ['diplomaPercentage', 'Diploma percentage'],
  ['cgpa', 'CGPA'],
  ['backlogCount', 'Backlogs'],
  ['gapYears', 'Gap years'],
];

function formatValue(value) {
  return value === null || value === undefined || value === ''
    ? 'Not provided'
    : String(value);
}

function AcademicValues({ values }) {
  return (
    <dl className="tpo-correction__values">
      {VALUE_LABELS.map(([key, label]) => (
        <div key={key}>
          <dt>{label}</dt>
          <dd>{formatValue(values?.[key])}</dd>
        </div>
      ))}
    </dl>
  );
}

export default function TpoAcademicCorrectionPage() {
  const [queue, setQueue] = useState(null);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [processingId, setProcessingId] = useState(null);
  const [pendingApproveItem, setPendingApproveItem] = useState(null);
  const [rejectionReasons, setRejectionReasons] = useState({});
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  async function loadQueue(pageNumber = 0) {
    setLoading(true);
    setError('');

    try {
      const data = await fetchPendingAcademicCorrections({
        page: pageNumber,
        size: 10,
      });
      setQueue(data);
      setPage(data.number ?? pageNumber);
    } catch (loadError) {
      setError(loadError.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadQueue(0);
  }, []);

  function handleApprove(item) {
    setPendingApproveItem(item);
  }

  async function executeApprove(item) {
    if (!item) return;
    setPendingApproveItem(null);
    setProcessingId(item.id);
    setError('');
    setNotice('');

    try {
      await approveAcademicCorrection(item.id, item.lockVersion);
      setNotice(`Correction approved for ${item.studentName}.`);
      await loadQueue(page);
    } catch (actionError) {
      setError(actionError.message);
    } finally {
      setProcessingId(null);
    }
  }

  async function handleReject(item) {
    const decisionReason = rejectionReasons[item.id]?.trim();

    if (!decisionReason) {
      setError('Enter a rejection reason before rejecting the request.');
      return;
    }

    setProcessingId(item.id);
    setError('');
    setNotice('');

    try {
      await rejectAcademicCorrection(
        item.id,
        item.lockVersion,
        decisionReason,
      );
      setNotice(`Correction rejected for ${item.studentName}.`);
      setRejectionReasons((current) => ({
        ...current,
        [item.id]: '',
      }));
      await loadQueue(page);
    } catch (actionError) {
      setError(actionError.message);
    } finally {
      setProcessingId(null);
    }
  }

  function handleReasonChange(requestId, value) {
    setRejectionReasons((current) => ({
      ...current,
      [requestId]: value,
    }));
    setError('');
  }

  return (
    <main className="tpo-correction">
      <header className="tpo-correction__header">
        <span className="tpo-correction__eyebrow">Academic Administration</span>
        <h1>Academic Correction Requests</h1>
        <p>
          Compare each request with the verified snapshot that was active when
          the student raised it.
        </p>
      </header>

      {error && (
        <p className="tpo-correction__message tpo-correction__message--error" role="alert">
          {error}
        </p>
      )}

      {notice && (
        <p className="tpo-correction__message tpo-correction__message--success" role="status">
          {notice}
        </p>
      )}

      {loading && (
        <p aria-live="polite">Loading correction requests…</p>
      )}

      {!loading && queue?.content?.length === 0 && (
        <section className="tpo-correction__card">
          <h2>No pending correction requests</h2>
          <p>New student requests will appear here.</p>
        </section>
      )}

      {!loading && queue?.content?.length > 0 && (
        <>
          <section className="tpo-correction__list" aria-label="Pending correction requests">
            {queue.content.map((item) => {
              const isProcessing = processingId === item.id;

              return (
                <article className="tpo-correction__card" key={item.id}>
                  <header className="tpo-correction__student">
                    <div>
                      <h2>{item.studentName}</h2>
                      <p>
                        {item.rollNumber} · {item.studentEmail}
                      </p>
                      <p>
                        {item.branch} · Batch {item.batch}
                      </p>
                    </div>
                    <span className="tpo-correction__version">
                      Verified version {item.baseSubmissionVersion}
                    </span>
                  </header>

                  <p className="tpo-correction__reason">
                    <strong>Student’s reason:</strong> {item.correctionReason}
                  </p>

                  <div className="tpo-correction__comparison">
                    <section>
                      <h3>Currently verified</h3>
                      <AcademicValues values={item.verifiedValues} />
                    </section>

                    <section>
                      <h3>Proposed values</h3>
                      <AcademicValues values={item.proposedValues} />
                    </section>
                  </div>

                  <label className="tpo-correction__decision-reason">
                    Rejection reason
                    <textarea
                      rows="3"
                      maxLength="1000"
                      value={rejectionReasons[item.id] ?? ''}
                      onChange={(event) =>
                        handleReasonChange(item.id, event.target.value)
                      }
                      placeholder="Required only when rejecting"
                      disabled={isProcessing}
                    />
                  </label>

                  <div className="tpo-correction__actions">
                    <button
                      type="button"
                      className="tpo-correction__approve"
                      onClick={() => handleApprove(item)}
                      disabled={isProcessing}
                    >
                      {isProcessing ? 'Processing…' : 'Approve correction'}
                    </button>

                    <button
                      type="button"
                      className="tpo-correction__reject"
                      onClick={() => handleReject(item)}
                      disabled={
                        isProcessing
                        || !rejectionReasons[item.id]?.trim()
                      }
                    >
                      Reject correction
                    </button>
                  </div>
                </article>
              );
            })}
          </section>

          <nav className="tpo-correction__pagination" aria-label="Correction queue pages">
            <button
              type="button"
              onClick={() => loadQueue(page - 1)}
              disabled={loading || queue.first}
            >
              Previous
            </button>
            <span>
              Page {page + 1} of {queue.totalPages}
            </span>
            <button
              type="button"
              onClick={() => loadQueue(page + 1)}
              disabled={loading || queue.last}
            >
              Next
            </button>
          </nav>
        </>
      )}
      <ConfirmDialog
        isOpen={Boolean(pendingApproveItem)}
        title="Approve Academic Correction"
        message={pendingApproveItem ? `Approve the requested academic correction for ${pendingApproveItem.studentName}? The student's academic profile will be updated.` : ''}
        confirmLabel="Approve Correction"
        cancelLabel="Cancel"
        onConfirm={() => executeApprove(pendingApproveItem)}
        onCancel={() => setPendingApproveItem(null)}
      />
    </main>
  );
}
