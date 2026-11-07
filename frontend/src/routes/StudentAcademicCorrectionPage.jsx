import { useEffect, useState } from 'react';
import {
  History,
  FileCheck2,
  Clock,
  AlertTriangle,
  CheckCircle2,
  Send,
  FileText,
  UserCheck,
} from 'lucide-react';
import {
  fetchMyAcademicCorrectionHistory,
  fetchMyAcademicRecord,
  requestAcademicCorrection,
} from '../api/authApi';
import './StudentAcademicCorrectionPage.css';

const EMPTY_FORM = {
  proposedTenthPercentage: '',
  proposedTwelfthPercentage: '',
  proposedDiplomaPercentage: '',
  proposedCgpa: '',
  proposedBacklogCount: '',
  proposedGapYears: '',
  correctionReason: '',
};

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

function toProposedValues(form) {
  return {
    tenthPercentage: form.proposedTenthPercentage,
    twelfthPercentage: form.proposedTwelfthPercentage,
    diplomaPercentage: form.proposedDiplomaPercentage,
    cgpa: form.proposedCgpa,
    backlogCount: form.proposedBacklogCount,
    gapYears: form.proposedGapYears,
  };
}

function AcademicValues({ values }) {
  return (
    <div className="academic-correction__values">
      {VALUE_LABELS.map(([key, label]) => (
        <div key={key} className="academic-correction__value-item">
          <span className="academic-correction__value-label">{label}</span>
          <span className="academic-correction__value-data">{formatValue(values?.[key])}</span>
        </div>
      ))}
    </div>
  );
}

function AcademicComparisonView({
  currentValues,
  proposedValues,
  currentTitle = 'Current verified details',
  proposedTitle = 'Proposed corrected details',
}) {
  return (
    <div className="academic-comparison-sheet">
      <div className="academic-comparison-pane academic-comparison-pane--current">
        <h4 className="academic-comparison-pane__title">{currentTitle}</h4>
        <div className="academic-comparison-list">
          {VALUE_LABELS.map(([key, label]) => {
            const currentVal = formatValue(currentValues?.[key]);
            return (
              <div key={key} className="academic-comparison-row">
                <span className="academic-comparison-row__label">{label}</span>
                <span className="academic-comparison-row__value">{currentVal}</span>
              </div>
            );
          })}
        </div>
      </div>

      <div className="academic-comparison-pane academic-comparison-pane--proposed">
        <h4 className="academic-comparison-pane__title">{proposedTitle}</h4>
        <div className="academic-comparison-list">
          {VALUE_LABELS.map(([key, label]) => {
            const proposedVal = formatValue(proposedValues?.[key]);
            const isChanged =
              proposedValues?.[key] !== undefined &&
              String(proposedValues?.[key] ?? '').trim() !== '' &&
              String(proposedValues?.[key]) !== String(currentValues?.[key] ?? '');
            return (
              <div
                key={key}
                className={`academic-comparison-row ${
                  isChanged ? 'academic-comparison-row--changed' : ''
                }`}
              >
                <span className="academic-comparison-row__label">
                  {label}
                  {isChanged && <span className="academic-comparison-row__badge">Modified</span>}
                </span>
                <span className="academic-comparison-row__value">{proposedVal}</span>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}

function toForm(record) {
  return {
    proposedTenthPercentage: String(record.tenthPercentage ?? ''),
    proposedTwelfthPercentage: String(record.twelfthPercentage ?? ''),
    proposedDiplomaPercentage: String(record.diplomaPercentage ?? ''),
    proposedCgpa: String(record.cgpa ?? ''),
    proposedBacklogCount: String(record.backlogCount ?? ''),
    proposedGapYears: String(record.gapYears ?? ''),
    correctionReason: '',
  };
}

export default function StudentAcademicCorrectionPage() {
  const [record, setRecord] = useState(null);
  const [history, setHistory] = useState([]);
  const [showHistory, setShowHistory] = useState(false);
  const [form, setForm] = useState(EMPTY_FORM);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  useEffect(() => {
    let active = true;

    Promise.all([
      fetchMyAcademicRecord(),
      fetchMyAcademicCorrectionHistory(),
    ])
      .then(([academicRecord, historyPage]) => {
        if (!active) return;

        setRecord(academicRecord);
        setHistory(historyPage.content ?? []);

        if (academicRecord) {
          setForm(toForm(academicRecord));
        }
      })
      .catch((loadError) => {
        if (active) setError(loadError.message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, []);

  const hasPendingRequest = history.some(
    (item) => item.status === 'PENDING',
  );
  const canRequestCorrection = record?.status === 'VERIFIED'
    && !hasPendingRequest;

  function handleChange(event) {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: value }));
    setError('');
    setNotice('');
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setSaving(true);
    setError('');
    setNotice('');

    const request = {
      proposedTenthPercentage: Number(form.proposedTenthPercentage),
      proposedTwelfthPercentage: Number(form.proposedTwelfthPercentage),
      proposedDiplomaPercentage: form.proposedDiplomaPercentage === ''
        ? null
        : Number(form.proposedDiplomaPercentage),
      proposedCgpa: Number(form.proposedCgpa),
      proposedBacklogCount: Number(form.proposedBacklogCount),
      proposedGapYears: Number(form.proposedGapYears),
      correctionReason: form.correctionReason.trim(),
    };

    try {
      await requestAcademicCorrection(request);

      const updatedHistory = await fetchMyAcademicCorrectionHistory();
      setHistory(updatedHistory.content ?? []);
      setNotice('Correction request sent to the TPO for review.');
      setForm((current) => ({
        ...current,
        correctionReason: '',
      }));
    } catch (submitError) {
      setError(submitError.message);
    } finally {
      setSaving(false);
    }
  }

  if (loading) {
    return (
      <main className="academic-correction academic-correction--loading">
        <p aria-live="polite">
          <Clock size={20} className="spin" aria-hidden="true" />
          <span>Loading academic correction details…</span>
        </p>
      </main>
    );
  }

  return (
    <main className="academic-correction">
      {/* 1. Executive Header */}
      <header className="academic-correction__header">
        <div>
          <h1>Academic Corrections</h1>
          <p>
            Submit score correction requests for placement office verification.
          </p>
        </div>
      </header>

      {/* 2. Global Feedback Alerts */}
      {error && (
        <div className="academic-correction__message academic-correction__message--error" role="alert">
          <AlertTriangle size={16} aria-hidden="true" />
          <span>{error}</span>
        </div>
      )}

      {notice && (
        <div className="academic-correction__message academic-correction__message--success" role="status">
          <CheckCircle2 size={16} aria-hidden="true" />
          <span>{notice}</span>
        </div>
      )}

      {!record && (
        <section className="academic-correction__card">
          <h2>No academic record found</h2>
          <p>Submit your academic record before requesting a correction.</p>
        </section>
      )}

      {record && record.status !== 'VERIFIED' && (
        <section className="academic-correction__card">
          <h2>Correction request unavailable</h2>
          <p>
            Your academic record must be verified before you can request a
            correction. Current status: {record.status.replaceAll('_', ' ')}.
          </p>
        </section>
      )}

      {record?.status === 'VERIFIED' && (
        <>
          {/* Current Verified Values */}
          <section className="academic-correction__card" aria-label="Current verified values">
            <div className="academic-correction__card-header">
              <FileCheck2 size={20} className="academic-correction__card-icon" aria-hidden="true" />
              <div>
                <h2>Current verified values</h2>
                <p>These values are currently applied to your placement drive eligibility checks.</p>
              </div>
            </div>
            <AcademicValues values={record} />
          </section>

          {/* Proposed Corrected Values Form */}
          <section className="academic-correction__card" aria-label="Proposed correction form">
            <div className="academic-correction__card-header">
              <FileText size={20} className="academic-correction__card-icon" aria-hidden="true" />
              <div>
                <h2>Proposed corrected values</h2>
                <p>Enter the revised figures and provide a clear justification for the TPO review team.</p>
              </div>
            </div>

            {hasPendingRequest && (
              <div className="academic-correction__message academic-correction__message--pending" role="status">
                <Clock size={16} aria-hidden="true" />
                <span>A correction request is already waiting for TPO review. You cannot submit another until it is resolved.</span>
              </div>
            )}

            <form onSubmit={handleSubmit} className="academic-correction__form">
              <div className="academic-correction__form-grid">
                <div className="academic-correction__field">
                  <label htmlFor="proposed-tenth">
                    Proposed 10th percentage <span className="req">*</span>
                  </label>
                  <input
                    id="proposed-tenth"
                    name="proposedTenthPercentage"
                    type="number"
                    min="0"
                    max="100"
                    step="0.01"
                    required
                    value={form.proposedTenthPercentage}
                    onChange={handleChange}
                    disabled={!canRequestCorrection || saving}
                    placeholder="e.g. 85.50"
                  />
                  <small>Standard 10th secondary percentage (0–100).</small>
                </div>

                <div className="academic-correction__field">
                  <label htmlFor="proposed-twelfth">
                    Proposed 12th percentage <span className="req">*</span>
                  </label>
                  <input
                    id="proposed-twelfth"
                    name="proposedTwelfthPercentage"
                    type="number"
                    min="0"
                    max="100"
                    step="0.01"
                    required
                    value={form.proposedTwelfthPercentage}
                    onChange={handleChange}
                    disabled={!canRequestCorrection || saving}
                    placeholder="e.g. 82.00"
                  />
                  <small>Higher secondary examination percentage.</small>
                </div>

                <div className="academic-correction__field">
                  <label htmlFor="proposed-diploma">
                    Proposed diploma percentage <span className="optional-tag">(Optional)</span>
                  </label>
                  <input
                    id="proposed-diploma"
                    name="proposedDiplomaPercentage"
                    type="number"
                    min="0"
                    max="100"
                    step="0.01"
                    value={form.proposedDiplomaPercentage}
                    onChange={handleChange}
                    disabled={!canRequestCorrection || saving}
                    placeholder="Leave blank if diploma does not apply"
                  />
                  <small>Leave blank if diploma does not apply.</small>
                </div>

                <div className="academic-correction__field">
                  <label htmlFor="proposed-cgpa">
                    Proposed CGPA <span className="req">*</span>
                  </label>
                  <input
                    id="proposed-cgpa"
                    name="proposedCgpa"
                    type="number"
                    min="0"
                    max="10"
                    step="0.01"
                    required
                    value={form.proposedCgpa}
                    onChange={handleChange}
                    disabled={!canRequestCorrection || saving}
                    placeholder="e.g. 8.24"
                  />
                  <small>Cumulative Grade Point Average (0.00–10.00).</small>
                </div>

                <div className="academic-correction__field">
                  <label htmlFor="proposed-backlogs">
                    Proposed active backlogs <span className="req">*</span>
                  </label>
                  <input
                    id="proposed-backlogs"
                    name="proposedBacklogCount"
                    type="number"
                    min="0"
                    step="1"
                    required
                    value={form.proposedBacklogCount}
                    onChange={handleChange}
                    disabled={!canRequestCorrection || saving}
                    placeholder="0"
                  />
                  <small>Current standing backlogs (0 if cleared).</small>
                </div>

                <div className="academic-correction__field">
                  <label htmlFor="proposed-gap">
                    Proposed gap years <span className="req">*</span>
                  </label>
                  <input
                    id="proposed-gap"
                    name="proposedGapYears"
                    type="number"
                    min="0"
                    step="1"
                    required
                    value={form.proposedGapYears}
                    onChange={handleChange}
                    disabled={!canRequestCorrection || saving}
                    placeholder="0"
                  />
                  <small>Academic gap years between degrees (0 if continuous).</small>
                </div>
              </div>

              <div className="academic-correction__reason-field">
                <label htmlFor="correction-reason">
                  Reason for correction <span className="req">*</span>
                </label>
                <textarea
                  id="correction-reason"
                  name="correctionReason"
                  rows="4"
                  maxLength="1000"
                  required
                  value={form.correctionReason}
                  onChange={handleChange}
                  disabled={!canRequestCorrection || saving}
                  placeholder="Detail the exact reasons for the proposed corrections, including semester mark sheet numbers or official discrepancy resolution notes..."
                />
              </div>

              {/* Clean side-by-side comparison sheet */}
              <div className="academic-correction__comparison-wrapper">
                <h3 className="academic-correction__comparison-title">Comparison Preview</h3>
                <AcademicComparisonView
                  currentValues={record}
                  proposedValues={toProposedValues(form)}
                  currentTitle="Current verified details"
                  proposedTitle="Proposed corrected details"
                />
              </div>

              <div className="academic-correction__actions">
                <button
                  className="academic-correction__submit"
                  type="submit"
                  disabled={!canRequestCorrection || saving}
                >
                  <Send size={15} aria-hidden="true" />
                  <span>{saving ? 'Sending request…' : 'Submit correction request'}</span>
                </button>
              </div>
            </form>
          </section>
        </>
      )}

      {/* 3. On-Demand History Section */}
      <section className="academic-correction__card" aria-label="Correction history">
        <div className="academic-correction__history-header">
          <div>
            <h2 style={{ margin: 0 }}>Correction history</h2>
            <p style={{ margin: '2px 0 0', fontSize: 'var(--font-size-xs)', color: 'var(--color-text-secondary)' }}>
              Audit trail of all previous correction requests and TPO decisions.
            </p>
          </div>
          <button
            type="button"
            className="btn-history-toggle"
            onClick={() => setShowHistory((prev) => !prev)}
            aria-expanded={showHistory}
            aria-controls="academic-correction-history-list"
          >
            <History size={14} aria-hidden="true" />
            <span>{showHistory ? 'Hide History' : `View History (${history.length})`}</span>
          </button>
        </div>

        <div id="academic-correction-history-list" style={{ display: showHistory ? 'block' : 'none' }} hidden={!showHistory}>
          {history.length === 0 ? (
            <p className="academic-correction__history-empty">No correction requests yet.</p>
          ) : (
            <ol className="academic-correction__timeline">
              {history.map((item) => (
                <li key={item.id} className="academic-correction__timeline-item">
                  <div className="academic-correction__timeline-heading">
                    <strong className="academic-correction__timeline-title">
                      Correction request · version {item.baseSubmissionVersion}
                    </strong>
                    <span className={`academic-correction__status academic-correction__status--${item.status.toLowerCase()}`}>
                      {item.status.replaceAll('_', ' ')}
                    </span>
                  </div>

                  <p className="academic-correction__timeline-reason">
                    <strong>Reason:</strong> {item.correctionReason}
                  </p>

                  <AcademicComparisonView
                    currentValues={item.verifiedValues}
                    proposedValues={item.proposedValues}
                    currentTitle="Verified snapshot at submission"
                    proposedTitle="Proposed revisions"
                  />

                  {item.decisionReason && (
                    <p className="academic-correction__decision">
                      <strong>TPO decision:</strong> {item.decisionReason}
                    </p>
                  )}

                  {item.reviewerName && (
                    <p className="academic-correction__reviewer">
                      <UserCheck size={13} aria-hidden="true" />
                      <span>Reviewed by {item.reviewerName}</span>
                    </p>
                  )}
                </li>
              ))}
            </ol>
          )}
        </div>
      </section>
    </main>
  );
}
