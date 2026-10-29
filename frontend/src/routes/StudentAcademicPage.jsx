import { useEffect, useState } from 'react';
import {
  fetchMyAcademicRecord,
  submitAcademicRecord,
} from '../api/authApi';
import './StudentAcademicPage.css';

const EMPTY_FORM = {
  tenthPercentage: '',
  twelfthPercentage: '',
  diplomaPercentage: '',
  cgpa: '',
  backlogCount: '0',
  gapYears: '0',
};

function toForm(record) {
  if (!record) return EMPTY_FORM;

  return {
    tenthPercentage: String(record.tenthPercentage ?? ''),
    twelfthPercentage: String(record.twelfthPercentage ?? ''),
    diplomaPercentage: String(record.diplomaPercentage ?? ''),
    cgpa: String(record.cgpa ?? ''),
    backlogCount: String(record.backlogCount ?? 0),
    gapYears: String(record.gapYears ?? 0),
  };
}

function toPayload(form) {
  return {
    tenthPercentage: Number(form.tenthPercentage),
    twelfthPercentage: Number(form.twelfthPercentage),
    diplomaPercentage: form.diplomaPercentage.trim()
      ? Number(form.diplomaPercentage)
      : null,
    cgpa: Number(form.cgpa),
    backlogCount: Number(form.backlogCount),
    gapYears: Number(form.gapYears),
  };
}

export default function StudentAcademicPage() {
  const [record, setRecord] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  useEffect(() => {
    let active = true;

    fetchMyAcademicRecord()
      .then((data) => {
        if (!active) return;

        setRecord(data);
        setForm(toForm(data));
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

    try {
      const updatedRecord = await submitAcademicRecord(toPayload(form));
      setRecord(updatedRecord);
      setForm(toForm(updatedRecord));
      setNotice('Academic record submitted for TPO verification.');
    } catch (submitError) {
      setError(submitError.message);
    } finally {
      setSaving(false);
    }
  }

  if (loading) {
    return <p role="status">Loading academic record…</p>;
  }

  if (error && !record) {
    return (
      <section role="alert">
        <h1>Academic record could not be loaded</h1>
        <p>{error}</p>
      </section>
    );
  }

  const isPending = record?.status === 'PENDING_VERIFICATION';

  return (
    <section className="student-academics">
      <header className="student-academics__header">
        <div>
          <p className="student-academics__eyebrow">
            ACADEMIC VERIFICATION
          </p>
          <h1>Academic record</h1>
          <p>
            Submit your academic details for review by the Training and
            Placement Office.
          </p>
        </div>

        {record && (
          <span
            className={`student-academics__status student-academics__status--${record.status.toLowerCase()}`}
          >
            {record.status.replaceAll('_', ' ')}
          </span>
        )}
      </header>

      {record?.status === 'REJECTED' && record.rejectionReason && (
        <section
          className="student-academics__rejection"
          aria-labelledby="rejection-heading"
        >
          <h2 id="rejection-heading">Changes requested by TPO</h2>
          <p>{record.rejectionReason}</p>
        </section>
      )}

      {record?.status === 'VERIFIED' && (
        <p className="student-academics__notice" role="status">
          Your current academic record is verified. Submitting updated details
          will require TPO verification again.
        </p>
      )}

      {isPending && (
        <p className="student-academics__notice" role="status">
          Your academic record is awaiting TPO verification. You can edit it
          after the review is complete.
        </p>
      )}

      {error && (
        <p className="student-academics__error" role="alert" id="academic-form-error">
          {error}
        </p>
      )}

      {notice && (
        <p className="student-academics__notice" role="status">
          {notice}
        </p>
      )}

      <form className="student-academics__form" onSubmit={handleSubmit} noValidate>
        <div className="student-academics__field">
          <label htmlFor="academic-tenth">10th percentage</label>
          <input
            id="academic-tenth"
            name="tenthPercentage"
            type="number"
            min="0"
            max="100"
            step="0.01"
            required
            value={form.tenthPercentage}
            onChange={handleChange}
            aria-invalid={Boolean(error)}
            aria-describedby={error ? 'academic-form-error' : undefined}
            disabled={saving || isPending}
          />
        </div>

        <div className="student-academics__field">
          <label htmlFor="academic-twelfth">12th percentage</label>
          <input
            id="academic-twelfth"
            name="twelfthPercentage"
            type="number"
            min="0"
            max="100"
            step="0.01"
            required
            value={form.twelfthPercentage}
            onChange={handleChange}
            aria-invalid={Boolean(error)}
            aria-describedby={error ? 'academic-form-error' : undefined}
            disabled={saving || isPending}
          />
        </div>

        <div className="student-academics__field">
          <label htmlFor="academic-diploma">Diploma percentage (if applicable)</label>
          <input
            id="academic-diploma"
            name="diplomaPercentage"
            type="number"
            min="0"
            max="100"
            step="0.01"
            value={form.diplomaPercentage}
            onChange={handleChange}
            aria-invalid={Boolean(error)}
            aria-describedby={error ? 'academic-form-error' : undefined}
            disabled={saving || isPending}
          />
        </div>

        <div className="student-academics__field">
          <label htmlFor="academic-cgpa">Current CGPA</label>
          <input
            id="academic-cgpa"
            name="cgpa"
            type="number"
            min="0"
            max="10"
            step="0.01"
            required
            value={form.cgpa}
            onChange={handleChange}
            aria-invalid={Boolean(error)}
            aria-describedby={error ? 'academic-form-error' : undefined}
            disabled={saving || isPending}
          />
        </div>

        <div className="student-academics__field">
          <label htmlFor="academic-backlogs">Backlog count</label>
          <input
            id="academic-backlogs"
            name="backlogCount"
            type="number"
            min="0"
            step="1"
            required
            value={form.backlogCount}
            onChange={handleChange}
            aria-invalid={Boolean(error)}
            aria-describedby={error ? 'academic-form-error' : undefined}
            disabled={saving || isPending}
          />
        </div>

        <div className="student-academics__field">
          <label htmlFor="academic-gap">Gap years</label>
          <input
            id="academic-gap"
            name="gapYears"
            type="number"
            min="0"
            step="1"
            required
            value={form.gapYears}
            onChange={handleChange}
            aria-invalid={Boolean(error)}
            aria-describedby={error ? 'academic-form-error' : undefined}
            disabled={saving || isPending}
          />
        </div>

        {!isPending && (
          <button type="submit" disabled={saving}>
            {saving ? 'Submitting…' : record ? 'Resubmit for verification' : 'Submit for verification'}
          </button>
        )}
      </form>
    </section>
  );
}
