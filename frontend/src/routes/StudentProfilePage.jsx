import { useEffect, useState } from 'react';
import {
  fetchStudentProfile,
  saveStudentProfileDraft,
  submitStudentProfile,
} from '../api/authApi';
import { useUnsavedChanges } from '../context/UnsavedChangesContext';
import './StudentProfilePage.css';

const EMPTY_FORM = {
  fullName: '',
  rollNumber: '',
  branch: '',
  batch: '',
  phoneNumber: '',
  skills: '',
  githubUrl: '',
  linkedinUrl: '',
  portfolioUrl: '',
};

function toForm(profile) {
  return {
    fullName: profile.fullName ?? '',
    rollNumber: profile.rollNumber ?? '',
    branch: profile.branch ?? '',
    batch: profile.batch ?? '',
    phoneNumber: profile.phoneNumber ?? '',
    skills: profile.skills?.join(', ') ?? '',
    githubUrl: profile.githubUrl ?? '',
    linkedinUrl: profile.linkedinUrl ?? '',
    portfolioUrl: profile.portfolioUrl ?? '',
  };
}

function toPayload(form) {
  return {
    fullName: form.fullName,
    phoneNumber: form.phoneNumber,
    branch: form.branch,
    batch: form.batch,
    skills: [
      ...new Set(
        form.skills
          .split(',')
          .map((skill) => skill.trim())
          .filter(Boolean),
      ),
    ],
    githubUrl: form.githubUrl,
    linkedinUrl: form.linkedinUrl,
    portfolioUrl: form.portfolioUrl,
  };
}

export default function StudentProfilePage() {
  const [form, setForm] = useState(EMPTY_FORM);
  const [savedForm, setSavedForm] = useState(EMPTY_FORM);
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const { setHasUnsavedChanges } = useUnsavedChanges();
  const isDirty = JSON.stringify(form) !== JSON.stringify(savedForm);

  useEffect(() => {
    let active = true;

    fetchStudentProfile()
      .then((data) => {
        if (!active) return;

        const loadedForm = toForm(data);
        setProfile(data);
        setForm(loadedForm);
        setSavedForm(loadedForm);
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

  useEffect(() => {
    setHasUnsavedChanges(isDirty);
  }, [isDirty, setHasUnsavedChanges]);

  useEffect(
    () => () => setHasUnsavedChanges(false),
    [setHasUnsavedChanges],
  );

  useEffect(() => {
    if (!isDirty) return undefined;

    function warnBeforeLeaving(event) {
      event.preventDefault();
      event.returnValue = '';
    }

    window.addEventListener('beforeunload', warnBeforeLeaving);

    return () => {
      window.removeEventListener('beforeunload', warnBeforeLeaving);
    };
  }, [isDirty]);

  function handleChange(event) {
    const { name, value } = event.target;

    setForm((current) => ({
      ...current,
      [name]: value,
    }));

    setError('');
    setNotice('');
  }

  async function saveProfile(saveAction) {
    setSaving(true);
    setError('');
    setNotice('');

    try {
      const updatedProfile = await saveAction(toPayload(form));
      const updatedForm = toForm(updatedProfile);

      setProfile(updatedProfile);
      setForm(updatedForm);
      setSavedForm(updatedForm);

      setNotice(
        updatedProfile.state === 'SUBMITTED'
          ? 'Profile submitted successfully.'
          : 'Draft saved successfully.',
      );
    } catch (saveError) {
      setError(saveError.message);
    } finally {
      setSaving(false);
    }
  }

  function handleSaveDraft(event) {
    event.preventDefault();
    return saveProfile(saveStudentProfileDraft);
  }

  function handleSubmit() {
    const confirmed = window.confirm(
      'Submit your profile? You can update it later.',
    );

    if (!confirmed) return;

    return saveProfile(submitStudentProfile);
  }

  if (loading) {
    return <p aria-live="polite">Loading your profile…</p>;
  }

  if (!profile) {
    return (
      <section role="alert">
        <h1>Profile could not be loaded</h1>
        <p>{error || 'Try opening this page again.'}</p>
      </section>
    );
  }

  return (
    <main className="profile-page">
      <header className="profile-page__header">
        <div>
          <p>PLACEMENT PROFILE</p>
          <h1>Student profile</h1>
          <p>
            Save a draft while you work. Submit once the required details are
            complete.
          </p>
        </div>

        <div className="profile-page__completion">
          <strong>{profile.completenessPercentage}%</strong>
          <span>complete</span>
        </div>
      </header>

      <form className="profile-form" onSubmit={handleSaveDraft} noValidate>
        <section className="profile-form__section">
          <h2>Personal details</h2>

          <label>
            Full name
            <input
              name="fullName"
              value={form.fullName}
              onChange={handleChange}
              maxLength="255"
              autoComplete="name"
            />
          </label>

          <label>
            Roll number
            <input value={form.rollNumber} readOnly />
            <small>Roll number is set during registration.</small>
          </label>

          <label>
            Branch
            <input
              name="branch"
              value={form.branch}
              onChange={handleChange}
              maxLength="100"
            />
          </label>

          <label>
            Batch / graduating year
            <input
              name="batch"
              value={form.batch}
              onChange={handleChange}
              maxLength="20"
            />
          </label>

          <label>
            Phone number
            <input
              name="phoneNumber"
              type="tel"
              autoComplete="tel"
              placeholder="+919876543210"
              value={form.phoneNumber}
              onChange={handleChange}
            />
            <small>
              Include country code. Spaces, brackets and dashes are normalized.
            </small>
          </label>

          <label>
            Skills
            <input
              name="skills"
              value={form.skills}
              onChange={handleChange}
              placeholder="Java, Spring Boot, SQL"
            />
            <small>Separate skills with commas.</small>
          </label>
        </section>

        <section className="profile-form__section">
          <h2>Professional links</h2>

          <label>
            GitHub URL
            <input
              name="githubUrl"
              type="url"
              placeholder="https://github.com/username"
              value={form.githubUrl}
              onChange={handleChange}
              maxLength="500"
            />
          </label>

          <label>
            LinkedIn URL
            <input
              name="linkedinUrl"
              type="url"
              placeholder="https://linkedin.com/in/username"
              value={form.linkedinUrl}
              onChange={handleChange}
              maxLength="500"
            />
          </label>

          <label>
            Portfolio URL
            <input
              name="portfolioUrl"
              type="url"
              placeholder="https://your-portfolio.example"
              value={form.portfolioUrl}
              onChange={handleChange}
              maxLength="500"
            />
          </label>
        </section>

        {error && (
          <p className="profile-form__error" role="alert">
            {error}
          </p>
        )}

        {notice && (
          <p className="profile-form__notice" role="status">
            {notice}
          </p>
        )}

        <div className="profile-form__actions">
          <button type="submit" disabled={saving}>
            {saving ? 'Saving…' : 'Save draft'}
          </button>

          <button type="button" onClick={handleSubmit} disabled={saving}>
            {saving ? 'Submitting…' : 'Submit profile'}
          </button>
        </div>
      </form>

      <section className="profile-checklist">
        <h2>Profile checklist</h2>

        <ul>
          {profile.completenessChecklist?.map((item) => (
            <li key={item.key}>
              <span aria-hidden="true">{item.complete ? '✓' : '○'}</span>
              <span>{item.label}</span>
              {item.required && <small>Required</small>}
            </li>
          ))}
        </ul>
      </section>
    </main>
  );
}
