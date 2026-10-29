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
  projects: [],
  internships: [],
  certifications: [],
};

const NEW_PROJECT = {
  projectName: '',
  description: '',
  technologies: '',
  repositoryUrl: '',
  liveUrl: '',
};

const NEW_INTERNSHIP = {
  organizationName: '',
  role: '',
  startDate: '',
  endDate: '',
  description: '',
};

const NEW_CERTIFICATION = {
  certificationName: '',
  issuingOrganization: '',
  issueDate: '',
  credentialUrl: '',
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
    projects: (profile.projects ?? []).map((project) => ({
      projectName: project.projectName ?? '',
      description: project.description ?? '',
      technologies: project.technologies ?? '',
      repositoryUrl: project.repositoryUrl ?? '',
      liveUrl: project.liveUrl ?? '',
    })),
    internships: (profile.internships ?? []).map((internship) => ({
      organizationName: internship.organizationName ?? '',
      role: internship.role ?? '',
      startDate: internship.startDate ?? '',
      endDate: internship.endDate ?? '',
      description: internship.description ?? '',
    })),
    certifications: (profile.certifications ?? []).map((certification) => ({
      certificationName: certification.certificationName ?? '',
      issuingOrganization: certification.issuingOrganization ?? '',
      issueDate: certification.issueDate ?? '',
      credentialUrl: certification.credentialUrl ?? '',
    })),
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
    projects: form.projects,
    internships: form.internships.map((internship) => ({
      ...internship,
      endDate: internship.endDate || null,
      description: internship.description || null,
    })),
    certifications: form.certifications.map((certification) => ({
      ...certification,
      issueDate: certification.issueDate || null,
      credentialUrl: certification.credentialUrl || null,
    })),
  };
}

function EntryField({
  label,
  name,
  value,
  onChange,
  type = 'text',
  maxLength,
  placeholder,
  multiline = false,
}) {
  const commonProps = {
    name,
    value,
    onChange,
    maxLength,
    placeholder,
  };

  const inputId = `profile-field-${name}`;
  return (
    <label htmlFor={inputId}>
      {label}
      {multiline ? (
        <textarea id={inputId} {...commonProps} rows="3" />
      ) : (
        <input id={inputId} {...commonProps} type={type} />
      )}
    </label>
  );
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

  function handleEntryChange(section, index, event) {
    const { name, value } = event.target;

    setForm((current) => ({
      ...current,
      [section]: current[section].map((entry, entryIndex) =>
        entryIndex === index ? { ...entry, [name]: value } : entry,
      ),
    }));

    setError('');
    setNotice('');
  }

  function addEntry(section, emptyEntry) {
    setForm((current) => ({
      ...current,
      [section]: [...current[section], { ...emptyEntry }],
    }));

    setError('');
    setNotice('');
  }

  function removeEntry(section, index) {
    setForm((current) => ({
      ...current,
      [section]: current[section].filter(
        (_, entryIndex) => entryIndex !== index,
      ),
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

    return saveProfile(async (payload) => {
      await saveStudentProfileDraft(payload);
      return submitStudentProfile();
    });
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

          <label htmlFor="profile-fullName">
            Full name
            <input
              id="profile-fullName"
              name="fullName"
              value={form.fullName}
              onChange={handleChange}
              maxLength="255"
              autoComplete="name"
            />
          </label>

          <label htmlFor="profile-rollNumber">
            Roll number
            <input id="profile-rollNumber" value={form.rollNumber} readOnly />
            <small>Roll number is set during registration.</small>
          </label>

          <label htmlFor="profile-branch">
            Branch
            <input
              id="profile-branch"
              name="branch"
              value={form.branch}
              onChange={handleChange}
              maxLength="100"
            />
          </label>

          <label htmlFor="profile-batch">
            Batch / graduating year
            <input
              id="profile-batch"
              name="batch"
              value={form.batch}
              onChange={handleChange}
              maxLength="20"
            />
          </label>

          <label htmlFor="profile-phone">
            Phone number
            <input
              id="profile-phone"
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

          <label htmlFor="profile-skills">
            Skills
            <input
              id="profile-skills"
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

          <label htmlFor="profile-github">
            GitHub URL
            <input
              id="profile-github"
              name="githubUrl"
              type="url"
              placeholder="https://github.com/username"
              value={form.githubUrl}
              onChange={handleChange}
              maxLength="500"
            />
          </label>

          <label htmlFor="profile-linkedin">
            LinkedIn URL
            <input
              id="profile-linkedin"
              name="linkedinUrl"
              type="url"
              placeholder="https://linkedin.com/in/username"
              value={form.linkedinUrl}
              onChange={handleChange}
              maxLength="500"
            />
          </label>

          <label htmlFor="profile-portfolio">
            Portfolio URL
            <input
              id="profile-portfolio"
              name="portfolioUrl"
              type="url"
              placeholder="https://your-portfolio.example"
              value={form.portfolioUrl}
              onChange={handleChange}
              maxLength="500"
            />
          </label>
        </section>

        <section className="profile-form__section">
          <div className="profile-form__section-heading">
            <h2>Projects</h2>
            <button
              type="button"
              onClick={() => addEntry('projects', NEW_PROJECT)}
              disabled={form.projects.length >= 20}
            >
              Add project
            </button>
          </div>

          {form.projects.map((project, index) => (
            <fieldset className="profile-form__entry" key={`project-${index}`}>
              <legend>Project {index + 1}</legend>

              <EntryField
                label="Project name"
                name="projectName"
                value={project.projectName}
                onChange={(event) =>
                  handleEntryChange('projects', index, event)
                }
                maxLength="150"
              />

              <EntryField
                label="Description"
                name="description"
                value={project.description}
                onChange={(event) =>
                  handleEntryChange('projects', index, event)
                }
                maxLength="1000"
                multiline
              />

              <EntryField
                label="Technologies"
                name="technologies"
                value={project.technologies}
                onChange={(event) =>
                  handleEntryChange('projects', index, event)
                }
                placeholder="Java, Spring Boot, MySQL"
                maxLength="500"
              />

              <EntryField
                label="Repository URL"
                name="repositoryUrl"
                type="url"
                value={project.repositoryUrl}
                onChange={(event) =>
                  handleEntryChange('projects', index, event)
                }
                placeholder="https://github.com/username/project"
                maxLength="500"
              />

              <EntryField
                label="Live / demo URL"
                name="liveUrl"
                type="url"
                value={project.liveUrl}
                onChange={(event) =>
                  handleEntryChange('projects', index, event)
                }
                placeholder="https://your-project.example"
                maxLength="500"
              />

              <button
                type="button"
                onClick={() => removeEntry('projects', index)}
              >
                Remove project
              </button>
            </fieldset>
          ))}
        </section>

        <section className="profile-form__section">
          <div className="profile-form__section-heading">
            <h2>Internships</h2>
            <button
              type="button"
              onClick={() => addEntry('internships', NEW_INTERNSHIP)}
              disabled={form.internships.length >= 20}
            >
              Add internship
            </button>
          </div>

          {form.internships.map((internship, index) => (
            <fieldset
              className="profile-form__entry"
              key={`internship-${index}`}
            >
              <legend>Internship {index + 1}</legend>

              <EntryField
                label="Organization"
                name="organizationName"
                value={internship.organizationName}
                onChange={(event) =>
                  handleEntryChange('internships', index, event)
                }
                maxLength="200"
              />

              <EntryField
                label="Role"
                name="role"
                value={internship.role}
                onChange={(event) =>
                  handleEntryChange('internships', index, event)
                }
                maxLength="150"
              />

              <EntryField
                label="Start date"
                name="startDate"
                type="date"
                value={internship.startDate}
                onChange={(event) =>
                  handleEntryChange('internships', index, event)
                }
              />

              <EntryField
                label="End date (leave blank if ongoing)"
                name="endDate"
                type="date"
                value={internship.endDate}
                onChange={(event) =>
                  handleEntryChange('internships', index, event)
                }
              />

              <EntryField
                label="Description"
                name="description"
                value={internship.description}
                onChange={(event) =>
                  handleEntryChange('internships', index, event)
                }
                maxLength="1000"
                multiline
              />

              <button
                type="button"
                onClick={() => removeEntry('internships', index)}
              >
                Remove internship
              </button>
            </fieldset>
          ))}
        </section>

        <section className="profile-form__section">
          <div className="profile-form__section-heading">
            <h2>Certifications</h2>
            <button
              type="button"
              onClick={() => addEntry('certifications', NEW_CERTIFICATION)}
              disabled={form.certifications.length >= 20}
            >
              Add certification
            </button>
          </div>

          {form.certifications.map((certification, index) => (
            <fieldset
              className="profile-form__entry"
              key={`certification-${index}`}
            >
              <legend>Certification {index + 1}</legend>

              <EntryField
                label="Certification name"
                name="certificationName"
                value={certification.certificationName}
                onChange={(event) =>
                  handleEntryChange('certifications', index, event)
                }
                maxLength="200"
              />

              <EntryField
                label="Issuing organization"
                name="issuingOrganization"
                value={certification.issuingOrganization}
                onChange={(event) =>
                  handleEntryChange('certifications', index, event)
                }
                maxLength="200"
              />

              <EntryField
                label="Issue date"
                name="issueDate"
                type="date"
                value={certification.issueDate}
                onChange={(event) =>
                  handleEntryChange('certifications', index, event)
                }
              />

              <EntryField
                label="Credential URL"
                name="credentialUrl"
                type="url"
                value={certification.credentialUrl}
                onChange={(event) =>
                  handleEntryChange('certifications', index, event)
                }
                placeholder="https://certificate.example"
                maxLength="500"
              />

              <button
                type="button"
                onClick={() => removeEntry('certifications', index)}
              >
                Remove certification
              </button>
            </fieldset>
          ))}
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
