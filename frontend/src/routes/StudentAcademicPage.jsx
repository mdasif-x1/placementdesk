import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  GraduationCap,
  CheckCircle2,
  AlertTriangle,
  Clock,
  ArrowRight,
  ShieldCheck,
  Send,
} from 'lucide-react';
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
    return (
      <main className="student-academics student-academics--loading">
        <p role="status">
          <Clock size={20} className="spin" aria-hidden="true" />
          <span>Loading academic record…</span>
        </p>
      </main>
    );
  }

  if (error && !record) {
    return (
      <main className="student-academics">
        <section role="alert" className="student-academics__error-card">
          <AlertTriangle size={32} className="text-danger" aria-hidden="true" />
          <h1>Academic record could not be loaded</h1>
          <p>{error}</p>
        </section>
      </main>
    );
  }

  const isPending = record?.status === 'PENDING_VERIFICATION';
  const isVerified = record?.status === 'VERIFIED';
  const isRejected = record?.status === 'REJECTED';

  return (
    <main className="student-academics">
      {/* 1. Executive Header */}
      <header className="student-academics__header">
        <div>
          <span className="student-academics__eyebrow">Academic Records</span>
          <h1>Academic Record</h1>
          <p>
            Verified marks, enrollment details, and qualification records.
          </p>
        </div>

        {record && (
          <span
            className={`student-academics__status student-academics__status--${record.status.toLowerCase()}`}
          >
            {isVerified && <CheckCircle2 size={13} aria-hidden="true" />}
            {isPending && <Clock size={13} aria-hidden="true" />}
            {isRejected && <AlertTriangle size={13} aria-hidden="true" />}
            <span>{record.status.replaceAll('_', ' ')}</span>
          </span>
        )}
      </header>

      {/* 2. Status Banners */}
      {isRejected && record.rejectionReason && (
        <section
          className="student-academics__rejection"
          aria-labelledby="rejection-heading"
        >
          <div className="student-academics__rejection-icon">
            <AlertTriangle size={18} aria-hidden="true" />
          </div>
          <div>
            <h2 id="rejection-heading">Changes requested by TPO</h2>
            <p>{record.rejectionReason}</p>
          </div>
        </section>
      )}

      {isVerified && (
        <div className="student-academics__verified-banner" role="status">
          <div className="student-academics__verified-info">
            <ShieldCheck size={20} className="text-success" aria-hidden="true" />
            <div>
              <strong>Academic Record Verified</strong>
              <p>
                Your academic scores have been verified by the TPO. Need to make an authorized change? Submit a correction request with proof.
              </p>
            </div>
          </div>
          <Link to="/academic-corrections" className="student-academics__correction-link">
            <span>Request Correction</span>
            <ArrowRight size={14} aria-hidden="true" />
          </Link>
        </div>
      )}

      {isPending && (
        <div className="student-academics__pending-banner" role="status">
          <Clock size={18} className="text-warning" aria-hidden="true" />
          <p>
            Your academic record is awaiting TPO verification. You can edit it
            after the review is complete.
          </p>
        </div>
      )}

      {error && (
        <div className="student-academics__error" role="alert" id="academic-form-error">
          <AlertTriangle size={16} aria-hidden="true" />
          <span>{error}</span>
        </div>
      )}

      {notice && (
        <div className="student-academics__notice" role="status">
          <CheckCircle2 size={16} aria-hidden="true" />
          <span>{notice}</span>
        </div>
      )}

      {/* 3. Form Card */}
      <section className="student-academics__card" aria-label="Academic details form">
        <div className="student-academics__card-header">
          <GraduationCap size={20} className="student-academics__card-icon" aria-hidden="true" />
          <div>
            <h2>Score & Eligibility Audit Details</h2>
            <p>Ensure percentages and CGPA match your official mark sheets.</p>
          </div>
        </div>

        <form className="student-academics__form" onSubmit={handleSubmit} noValidate>
          <div className="student-academics__form-grid">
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
                placeholder="e.g. 85.50"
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
                placeholder="e.g. 82.00"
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
                placeholder="Leave blank if not applicable"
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
                placeholder="e.g. 8.24"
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
                placeholder="0"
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
                placeholder="0"
              />
            </div>
          </div>

          {!isPending && (
            <div className="student-academics__actions">
              <button
                type="submit"
                className="student-academics__submit-btn"
                disabled={saving}
              >
                <Send size={15} aria-hidden="true" />
                <span>
                  {saving ? 'Submitting…' : record ? 'Resubmit for verification' : 'Submit for verification'}
                </span>
              </button>
            </div>
          )}
        </form>
      </section>
    </main>
  );
}
