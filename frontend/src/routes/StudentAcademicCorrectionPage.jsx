import { useEffect, useState } from 'react';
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
    <dl className="academic-correction__values">
      {VALUE_LABELS.map(([key, label]) => (
        <div key={key}>
          <dt>{label}</dt>
          <dd>{formatValue(values?.[key])}</dd>
        </div>
      ))}
    </dl>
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
    return <p aria-live="polite">Loading academic correction details…</p>;
  }

  return (
    <main className="academic-correction">
      <header className="academic-correction__header">
        <p className="academic-correction__eyebrow">ACADEMIC RECORD</p>
        <h1>Request an academic correction</h1>
        <p>
          Your verified academic values stay active until the TPO approves a
          correction request.
        </p>
      </header>

      {error && (
        <p className="academic-correction__message academic-correction__message--error" role="alert">
          {error}
        </p>
      )}

      {notice && (
        <p className="academic-correction__message academic-correction__message--success" role="status">
          {notice}
        </p>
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
          <section className="academic-correction__card">
            <h2>Current verified values</h2>
            <AcademicValues values={record} />
          </section>

          <section className="academic-correction__card">
            <h2>Proposed corrected values</h2>

            {hasPendingRequest && (
              <p className="academic-correction__message" role="status">
                A correction request is already waiting for TPO review.
              </p>
            )}

            <form onSubmit={handleSubmit}>
              <div className="academic-correction__form-grid">
                <label>
                  Proposed 10th percentage
                  <input
                    name="proposedTenthPercentage"
                    type="number"
                    min="0"
                    max="100"
                    step="0.01"
                    required
                    value={form.proposedTenthPercentage}
                    onChange={handleChange}
                    disabled={!canRequestCorrection || saving}
                  />
                </label>

                <label>
                  Proposed 12th percentage
                  <input
                    name="proposedTwelfthPercentage"
                    type="number"
                    min="0"
                    max="100"
                    step="0.01"
                    required
                    value={form.proposedTwelfthPercentage}
                    onChange={handleChange}
                    disabled={!canRequestCorrection || saving}
                  />
                </label>

                <label>
                  Proposed diploma percentage
                  <input
                    name="proposedDiplomaPercentage"
                    type="number"
                    min="0"
                    max="100"
                    step="0.01"
                    value={form.proposedDiplomaPercentage}
                    onChange={handleChange}
                    disabled={!canRequestCorrection || saving}
                  />
                  <small>Leave blank if diploma does not apply.</small>
                </label>

                <label>
                  Proposed CGPA
                  <input
                    name="proposedCgpa"
                    type="number"
                    min="0"
                    max="10"
                    step="0.01"
                    required
                    value={form.proposedCgpa}
                    onChange={handleChange}
                    disabled={!canRequestCorrection || saving}
                  />
                </label>

                <label>
                  Proposed backlog count
                  <input
                    name="proposedBacklogCount"
                    type="number"
                    min="0"
                    step="1"
                    required
                    value={form.proposedBacklogCount}
                    onChange={handleChange}
                    disabled={!canRequestCorrection || saving}
                  />
                </label>

                <label>
                  Proposed gap years
                  <input
                    name="proposedGapYears"
                    type="number"
                    min="0"
                    step="1"
                    required
                    value={form.proposedGapYears}
                    onChange={handleChange}
                    disabled={!canRequestCorrection || saving}
                  />
                </label>
              </div>

              <label className="academic-correction__reason">
                Reason for correction
                <textarea
                  name="correctionReason"
                  rows="4"
                  maxLength="1000"
                  required
                  value={form.correctionReason}
                  onChange={handleChange}
                  disabled={!canRequestCorrection || saving}
                />
              </label>

              <div className="academic-correction__comparison">
                <div>
                  <h3>Current values</h3>
                  <AcademicValues values={record} />
                </div>
                <div>
                  <h3>Proposed values</h3>
                  <AcademicValues values={toProposedValues(form)} />
                </div>
              </div>

              <button
                className="academic-correction__submit"
                type="submit"
                disabled={!canRequestCorrection || saving}
              >
                {saving ? 'Sending request…' : 'Submit correction request'}
              </button>
            </form>
          </section>
        </>
      )}

      <section className="academic-correction__card">
        <h2>Correction history</h2>

        {history.length === 0 ? (
          <p>No correction requests yet.</p>
        ) : (
          <ol className="academic-correction__timeline">
            {history.map((item) => (
              <li key={item.id}>
                <div className="academic-correction__timeline-heading">
                  <strong>
                    Correction request · version {item.baseSubmissionVersion}
                  </strong>
                  <span className={`academic-correction__status academic-correction__status--${item.status.toLowerCase()}`}>
                    {item.status.replaceAll('_', ' ')}
                  </span>
                </div>

                <p>{item.correctionReason}</p>

                <div className="academic-correction__comparison">
                  <div>
                    <h3>Verified values at request time</h3>
                    <AcademicValues values={item.verifiedValues} />
                  </div>
                  <div>
                    <h3>Proposed values</h3>
                    <AcademicValues values={item.proposedValues} />
                  </div>
                </div>

                {item.decisionReason && (
                  <p>
                    <strong>TPO decision:</strong> {item.decisionReason}
                  </p>
                )}

                {item.reviewerName && (
                  <p>
                    <strong>Reviewed by:</strong> {item.reviewerName}
                  </p>
                )}
              </li>
            ))}
          </ol>
        )}
      </section>
    </main>
  );
}
