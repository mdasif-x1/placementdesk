import { Link } from 'react-router-dom';
import { useEffect, useState } from 'react';
import {
  FileText,
  Check,
  Circle,
  Hash,
  BookOpen,
  Calendar,
  Plus,
  Trash2,
  CheckCircle2,
  ExternalLink,
  Code2,
  Link2,
  Globe,
  Briefcase,
  Award,
  Layers,
  Save,
  Send,
  AlertCircle,
} from 'lucide-react';
import {
  fetchStudentProfile,
  saveStudentProfileDraft,
  submitStudentProfile,
} from '../api/authApi';
import { useUnsavedChanges } from '../context/UnsavedChangesContext';
import ConfirmDialog from '../components/ConfirmDialog/ConfirmDialog';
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

function getInitials(name) {
  if (!name) return 'ST';
  const parts = name.trim().split(/\s+/);
  if (parts.length === 1) return parts[0].substring(0, 2).toUpperCase();
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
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
  helpText,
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
    <div className="profile-form__field">
      <label htmlFor={inputId} className="profile-form__label">
        {label}
      </label>
      {multiline ? (
        <textarea id={inputId} className="profile-form__textarea" {...commonProps} rows="3" />
      ) : (
        <input id={inputId} className="profile-form__input" {...commonProps} type={type} />
      )}
      {helpText && <small className="profile-form__help">{helpText}</small>}
    </div>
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
  const [confirmSubmitOpen, setConfirmSubmitOpen] = useState(false);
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
          ? 'Profile submitted successfully for placement verification.'
          : 'Draft saved successfully.',
      );
    } catch (saveError) {
      setError(saveError.message);
    } finally {
      setSaving(false);
    }
  }

  function handleSaveDraft(event) {
    if (event) event.preventDefault();
    return saveProfile(saveStudentProfileDraft);
  }

  function handleSubmit() {
    setConfirmSubmitOpen(true);
  }

  function handleConfirmSubmit() {
    setConfirmSubmitOpen(false);
    return saveProfile(async (payload) => {
      await saveStudentProfileDraft(payload);
      return submitStudentProfile();
    });
  }

  if (loading) {
    return (
      <div className="profile-page-loading" aria-live="polite">
        <div className="profile-loading-spinner" aria-hidden="true" />
        <p>Loading candidate placement profile…</p>
      </div>
    );
  }

  if (!profile) {
    return (
      <main className="profile-page">
        <section className="profile-error-card" role="alert">
          <AlertCircle size={28} className="profile-error-icon" aria-hidden="true" />
          <h1>Profile could not be loaded</h1>
          <p>{error || 'An unexpected error occurred while loading your profile. Please try refreshing.'}</p>
        </section>
      </main>
    );
  }

  const completionPct = profile.completenessPercentage || 0;
  const checklist = profile.completenessChecklist || [];
  const requiredRemaining = checklist.filter((i) => !i.complete && i.required).length;

  return (
    <main className="profile-page">
      {/* 1. Profile Hero Identity Header */}
      <header className="profile-identity-card">
        <div className="profile-identity-card__primary">
          <div className="profile-avatar" aria-hidden="true">
            {getInitials(form.fullName || profile.fullName)}
          </div>
          <div className="profile-identity-details">
            <div className="profile-identity-name-row">
              <h1 className="profile-identity-name">
                {form.fullName || profile.fullName || 'Student Candidate'}
              </h1>
              <span
                className={`profile-status-pill profile-status-pill--${
                  profile.state === 'SUBMITTED' ? 'submitted' : 'draft'
                }`}
              >
                <span className="profile-status-dot" aria-hidden="true" />
                {profile.state === 'SUBMITTED' ? 'Submitted for Verification' : 'Draft in Progress'}
              </span>
            </div>
            <div className="profile-identity-badges">
              {form.rollNumber && (
                <span className="profile-meta-badge" title="Enrollment Roll Number">
                  <Hash size={12} aria-hidden="true" />
                  <span>{form.rollNumber}</span>
                </span>
              )}
              {form.branch && (
                <span className="profile-meta-badge" title="Department / Branch">
                  <BookOpen size={12} aria-hidden="true" />
                  <span>{form.branch}</span>
                </span>
              )}
              {form.batch && (
                <span className="profile-meta-badge" title="Graduating Batch">
                  <Calendar size={12} aria-hidden="true" />
                  <span>Batch: {form.batch}</span>
                </span>
              )}
            </div>
          </div>
        </div>

        <div className="profile-completion-meter">
          <div className="profile-completion-meter__header">
            <span className="completion-label">Profile Completeness</span>
            <strong className="completion-percent">{completionPct}%</strong>
          </div>
          <div
            className="completion-bar-track"
            role="progressbar"
            aria-valuenow={completionPct}
            aria-valuemin="0"
            aria-valuemax="100"
            aria-label="Profile completion progress"
          >
            <div className="completion-bar-fill" style={{ width: `${completionPct}%` }} />
          </div>
          <span className="completion-caption">
            {completionPct === 100
              ? 'All profile requirements completed'
              : requiredRemaining > 0
              ? `${requiredRemaining} required item${requiredRemaining === 1 ? '' : 's'} remaining`
              : 'All required items filled (optional items remain)'}
          </span>
        </div>
      </header>

      {/* 2. Main Two-Column Content Grid */}
      <div className="profile-content-grid">
        {/* Left Column: Comprehensive Form */}
        <div className="profile-main-column">
          <form className="profile-form" onSubmit={handleSaveDraft} noValidate>
            {/* Section: Personal & Academic Details */}
            <section className="profile-form__section">
              <div className="profile-section-header">
                <h2>Personal & Academic Details</h2>
                <p className="profile-section-sub">
                  Core identity information used by campus recruiters and verification officers.
                </p>
              </div>

              <div className="profile-field-grid">
                <div className="profile-form__field">
                  <label htmlFor="profile-fullName" className="profile-form__label">
                    Full name
                  </label>
                  <input
                    id="profile-fullName"
                    className="profile-form__input"
                    name="fullName"
                    value={form.fullName}
                    onChange={handleChange}
                    maxLength="255"
                    autoComplete="name"
                    placeholder="Full name as registered"
                  />
                </div>

                <div className="profile-form__field">
                  <label htmlFor="profile-phone" className="profile-form__label">
                    Phone number
                  </label>
                  <input
                    id="profile-phone"
                    className="profile-form__input"
                    name="phoneNumber"
                    type="tel"
                    autoComplete="tel"
                    placeholder="+91 98765 43210"
                    value={form.phoneNumber}
                    onChange={handleChange}
                  />
                  <small className="profile-form__help">
                    Include country code. Formatting is automatically normalized.
                  </small>
                </div>

                <div className="profile-form__field">
                  <label htmlFor="profile-rollNumber" className="profile-form__label">
                    Roll number (Enrollment ID)
                  </label>
                  <input
                    id="profile-rollNumber"
                    className="profile-form__input profile-form__input--readonly"
                    value={form.rollNumber}
                    readOnly
                  />
                  <small className="profile-form__help">
                    Set during registration. Contact TPO to request corrections.
                  </small>
                </div>

                <div className="profile-form__field">
                  <label htmlFor="profile-branch" className="profile-form__label">
                    Branch / Department
                  </label>
                  <input
                    id="profile-branch"
                    className="profile-form__input"
                    name="branch"
                    value={form.branch}
                    onChange={handleChange}
                    maxLength="100"
                    placeholder="e.g. Computer Science and Engineering"
                  />
                </div>

                <div className="profile-form__field">
                  <label htmlFor="profile-batch" className="profile-form__label">
                    Batch / Graduating year
                  </label>
                  <input
                    id="profile-batch"
                    className="profile-form__input"
                    name="batch"
                    value={form.batch}
                    onChange={handleChange}
                    maxLength="20"
                    placeholder="e.g. 2025"
                  />
                </div>
              </div>
            </section>

            {/* Section: Professional Links */}
            <section className="profile-form__section">
              <div className="profile-section-header">
                <h2>Professional & Online Presence</h2>
                <p className="profile-section-sub">
                  Verified developer profiles and public portfolio repositories.
                </p>
              </div>

              <div className="profile-field-grid">
                <div className="profile-form__field">
                  <label htmlFor="profile-github" className="profile-form__label">
                    <Code2 size={13} aria-hidden="true" />
                    <span>GitHub URL</span>
                  </label>
                  <input
                    id="profile-github"
                    className="profile-form__input"
                    name="githubUrl"
                    type="url"
                    placeholder="https://github.com/username"
                    value={form.githubUrl}
                    onChange={handleChange}
                    maxLength="500"
                  />
                </div>

                <div className="profile-form__field">
                  <label htmlFor="profile-linkedin" className="profile-form__label">
                    <Link2 size={13} aria-hidden="true" />
                    <span>LinkedIn URL</span>
                  </label>
                  <input
                    id="profile-linkedin"
                    className="profile-form__input"
                    name="linkedinUrl"
                    type="url"
                    placeholder="https://linkedin.com/in/username"
                    value={form.linkedinUrl}
                    onChange={handleChange}
                    maxLength="500"
                  />
                </div>

                <div className="profile-form__field profile-form__field--full">
                  <label htmlFor="profile-portfolio" className="profile-form__label">
                    <Globe size={13} aria-hidden="true" />
                    <span>Portfolio or Personal Website</span>
                  </label>
                  <input
                    id="profile-portfolio"
                    className="profile-form__input"
                    name="portfolioUrl"
                    type="url"
                    placeholder="https://yourportfolio.example"
                    value={form.portfolioUrl}
                    onChange={handleChange}
                    maxLength="500"
                  />
                </div>
              </div>
            </section>

            {/* Section 3: Projects & Technical Skills */}
            <section className="profile-form__section">
              <div className="profile-section-header">
                <h2>Projects & Technical Skills</h2>
                <p className="profile-section-sub">
                  Highlight your core technical proficiencies, engineering projects, internships, and verified credentials.
                </p>
              </div>

              {/* Technical Skills Input Field */}
              <div className="profile-subsection profile-subsection--skills">
                <div className="profile-form__field profile-form__field--full">
                  <label htmlFor="profile-skills" className="profile-form__label">
                    Technical & Professional Skills
                  </label>
                  <input
                    id="profile-skills"
                    className="profile-form__input"
                    name="skills"
                    value={form.skills}
                    onChange={handleChange}
                    placeholder="Java, Spring Boot, React, SQL, TypeScript"
                  />
                  <small className="profile-form__help">
                    Enter key programming languages, tools, and frameworks separated by commas.
                  </small>
                </div>
              </div>

              {/* Subsection: Projects */}
              <div className="profile-subsection">
                <div className="profile-subsection__header">
                  <div>
                    <h3 className="profile-subsection__title">Projects & Technical Work</h3>
                    <p className="profile-section-sub">
                      Showcase systems, web applications, and capstone engineering projects.
                    </p>
                  </div>
                  <button
                    type="button"
                    className="btn-add-entry"
                    onClick={() => addEntry('projects', NEW_PROJECT)}
                    disabled={form.projects.length >= 20}
                  >
                    <Plus size={13} aria-hidden="true" />
                    <span>Add Project</span>
                  </button>
                </div>

              {form.projects.length === 0 ? (
                <div className="profile-empty-entries">
                  <Layers size={24} aria-hidden="true" />
                  <p>No projects added yet. Click &quot;Add Project&quot; to showcase your work.</p>
                </div>
              ) : (
                <div className="profile-entries-stack">
                  {form.projects.map((project, index) => (
                    <fieldset className="profile-entry-card" key={`project-${index}`}>
                      <legend className="profile-entry-legend">
                        <span className="profile-entry-badge">Project #{index + 1}</span>
                        {project.projectName && (
                          <span className="profile-entry-name">{project.projectName}</span>
                        )}
                      </legend>

                      <div className="profile-entry-card__body">
                        <EntryField
                          label="Project name"
                          name="projectName"
                          value={project.projectName}
                          onChange={(event) => handleEntryChange('projects', index, event)}
                          maxLength="150"
                          placeholder="e.g. Distributed Task Scheduler"
                        />

                        <EntryField
                          label="Description"
                          name="description"
                          value={project.description}
                          onChange={(event) => handleEntryChange('projects', index, event)}
                          maxLength="1000"
                          multiline
                          placeholder="Explain the problem solved, architecture choices, and impact..."
                        />

                        <EntryField
                          label="Technologies used"
                          name="technologies"
                          value={project.technologies}
                          onChange={(event) => handleEntryChange('projects', index, event)}
                          placeholder="e.g. React, Spring Boot, PostgreSQL, Docker"
                          maxLength="500"
                        />

                        <div className="profile-field-grid">
                          <EntryField
                            label="Repository URL"
                            name="repositoryUrl"
                            type="url"
                            value={project.repositoryUrl}
                            onChange={(event) => handleEntryChange('projects', index, event)}
                            placeholder="https://github.com/user/project"
                            maxLength="500"
                          />

                          <EntryField
                            label="Live / Demo URL"
                            name="liveUrl"
                            type="url"
                            value={project.liveUrl}
                            onChange={(event) => handleEntryChange('projects', index, event)}
                            placeholder="https://demo.example"
                            maxLength="500"
                          />
                        </div>
                      </div>

                      <div className="profile-entry-card__footer">
                        <button
                          type="button"
                          className="btn-remove-entry"
                          onClick={() => removeEntry('projects', index)}
                          aria-label={`Remove project ${index + 1}`}
                        >
                          <Trash2 size={13} aria-hidden="true" />
                          <span>Remove Project</span>
                        </button>
                      </div>
                    </fieldset>
                  ))}
                </div>
              )}
            </div>

            {/* Subsection: Internships */}
            <div className="profile-subsection">
              <div className="profile-subsection__header">
                <div>
                  <h3 className="profile-subsection__title">Internships & Work Experience</h3>
                  <p className="profile-section-sub">
                    Industry internships, co-ops, and professional apprenticeships.
                  </p>
                </div>
                <button
                  type="button"
                  className="btn-add-entry"
                  onClick={() => addEntry('internships', NEW_INTERNSHIP)}
                  disabled={form.internships.length >= 20}
                >
                  <Plus size={13} aria-hidden="true" />
                  <span>Add Internship</span>
                </button>
              </div>

              {form.internships.length === 0 ? (
                <div className="profile-empty-entries">
                  <Briefcase size={24} aria-hidden="true" />
                  <p>No internships added yet. Click &quot;Add Internship&quot; to list relevant work experience.</p>
                </div>
              ) : (
                <div className="profile-entries-stack">
                  {form.internships.map((internship, index) => (
                    <fieldset className="profile-entry-card" key={`internship-${index}`}>
                      <legend className="profile-entry-legend">
                        <span className="profile-entry-badge">Internship #{index + 1}</span>
                        {internship.organizationName && (
                          <span className="profile-entry-name">{internship.organizationName}</span>
                        )}
                      </legend>

                      <div className="profile-entry-card__body">
                        <div className="profile-field-grid">
                          <EntryField
                            label="Organization / Company"
                            name="organizationName"
                            value={internship.organizationName}
                            onChange={(event) => handleEntryChange('internships', index, event)}
                            maxLength="200"
                            placeholder="e.g. Acme Systems Inc."
                          />

                          <EntryField
                            label="Role / Title"
                            name="role"
                            value={internship.role}
                            onChange={(event) => handleEntryChange('internships', index, event)}
                            maxLength="150"
                            placeholder="e.g. Software Engineering Intern"
                          />

                          <EntryField
                            label="Start date"
                            name="startDate"
                            type="date"
                            value={internship.startDate}
                            onChange={(event) => handleEntryChange('internships', index, event)}
                          />

                          <EntryField
                            label="End date (leave blank if ongoing)"
                            name="endDate"
                            type="date"
                            value={internship.endDate}
                            onChange={(event) => handleEntryChange('internships', index, event)}
                          />
                        </div>

                        <EntryField
                          label="Key Contributions & Description"
                          name="description"
                          value={internship.description}
                          onChange={(event) => handleEntryChange('internships', index, event)}
                          maxLength="1000"
                          multiline
                          placeholder="Summarize projects delivered, tools leveraged, and team responsibilities..."
                        />
                      </div>

                      <div className="profile-entry-card__footer">
                        <button
                          type="button"
                          className="btn-remove-entry"
                          onClick={() => removeEntry('internships', index)}
                          aria-label={`Remove internship ${index + 1}`}
                        >
                          <Trash2 size={13} aria-hidden="true" />
                          <span>Remove Internship</span>
                        </button>
                      </div>
                    </fieldset>
                  ))}
                </div>
              )}
            </div>

            {/* Subsection: Certifications */}
            <div className="profile-subsection">
              <div className="profile-subsection__header">
                <div>
                  <h3 className="profile-subsection__title">Certifications & Credentials</h3>
                  <p className="profile-section-sub">
                    Industry certifications, standardized exam accreditations, and verified credentials.
                  </p>
                </div>
                <button
                  type="button"
                  className="btn-add-entry"
                  onClick={() => addEntry('certifications', NEW_CERTIFICATION)}
                  disabled={form.certifications.length >= 20}
                >
                  <Plus size={13} aria-hidden="true" />
                  <span>Add Certification</span>
                </button>
              </div>

              {form.certifications.length === 0 ? (
                <div className="profile-empty-entries">
                  <Award size={24} aria-hidden="true" />
                  <p>No certifications recorded yet. Click &quot;Add Certification&quot; to attach credentials.</p>
                </div>
              ) : (
                <div className="profile-entries-stack">
                  {form.certifications.map((certification, index) => (
                    <fieldset className="profile-entry-card" key={`certification-${index}`}>
                      <legend className="profile-entry-legend">
                        <span className="profile-entry-badge">Certification #{index + 1}</span>
                        {certification.certificationName && (
                          <span className="profile-entry-name">{certification.certificationName}</span>
                        )}
                      </legend>

                      <div className="profile-entry-card__body">
                        <div className="profile-field-grid">
                          <EntryField
                            label="Certification name"
                            name="certificationName"
                            value={certification.certificationName}
                            onChange={(event) => handleEntryChange('certifications', index, event)}
                            maxLength="200"
                            placeholder="e.g. AWS Certified Solutions Architect"
                          />

                          <EntryField
                            label="Issuing organization"
                            name="issuingOrganization"
                            value={certification.issuingOrganization}
                            onChange={(event) => handleEntryChange('certifications', index, event)}
                            maxLength="200"
                            placeholder="e.g. Amazon Web Services"
                          />

                          <EntryField
                            label="Issue date"
                            name="issueDate"
                            type="date"
                            value={certification.issueDate}
                            onChange={(event) => handleEntryChange('certifications', index, event)}
                          />

                          <EntryField
                            label="Credential URL"
                            name="credentialUrl"
                            type="url"
                            value={certification.credentialUrl}
                            onChange={(event) => handleEntryChange('certifications', index, event)}
                            placeholder="https://credly.com/your-badge"
                            maxLength="500"
                          />
                        </div>
                      </div>

                      <div className="profile-entry-card__footer">
                        <button
                          type="button"
                          className="btn-remove-entry"
                          onClick={() => removeEntry('certifications', index)}
                          aria-label={`Remove certification ${index + 1}`}
                        >
                          <Trash2 size={13} aria-hidden="true" />
                          <span>Remove Certification</span>
                        </button>
                      </div>
                    </fieldset>
                  ))}
                </div>
              )}
            </div>
          </section>

          {/* Section 4: Placement Documents & Resumes */}
          <section className="profile-form__section profile-form__section--documents">
              <div className="profile-section-header">
                <h2>Placement Documents & Resumes</h2>
                <p className="profile-section-sub">
                  Upload and verify official resumes and portfolio attachments for campus placement drives.
                </p>
              </div>

              <div className="profile-documents-callout">
                <div className="profile-documents-callout__icon" aria-hidden="true">
                  <FileText size={20} />
                </div>
                <div className="profile-documents-callout__info">
                  <div className="profile-documents-callout__title">Master Placement Resumes</div>
                  <div className="profile-documents-callout__desc">
                    Resumes are tracked centrally in your dedicated Resume Manager to maintain version history across active company applications.
                  </div>
                </div>
                <Link to="/resumes" className="btn-manage-resumes">
                  <span>Manage Resumes →</span>
                </Link>
              </div>
            </section>
          </form>
        </div>

        {/* Right Column: Sticky Sidebar Checklist & Actions */}
        <aside className="profile-sidebar-column">
          <div className="profile-sidebar-sticky">
            {/* Actions Card */}
            <div className="profile-action-card">
              <h3 className="profile-action-card__title">Profile Actions</h3>
              <p className="profile-action-card__sub">
                Save drafts while updating or submit for formal placement officer review.
              </p>

              {error && (
                <div className="profile-feedback-box profile-feedback-box--error" role="alert">
                  <AlertCircle size={15} aria-hidden="true" />
                  <span>{error}</span>
                </div>
              )}

              {notice && (
                <div className="profile-feedback-box profile-feedback-box--success" role="status">
                  <CheckCircle2 size={15} aria-hidden="true" />
                  <span>{notice}</span>
                </div>
              )}

              {isDirty && !error && !notice && (
                <div className="profile-feedback-box profile-feedback-box--dirty">
                  <AlertCircle size={14} aria-hidden="true" />
                  <span>Unsaved changes in profile</span>
                </div>
              )}

              <div className="profile-action-buttons profile-form__actions">
                <button
                  type="submit"
                  className="btn-profile-draft"
                  onClick={handleSaveDraft}
                  disabled={saving}
                >
                  <Save size={14} aria-hidden="true" />
                  <span>{saving ? 'Saving Draft…' : 'Save Draft'}</span>
                </button>

                <button
                  type="button"
                  className="btn-profile-submit"
                  onClick={handleSubmit}
                  disabled={saving}
                >
                  <Send size={14} aria-hidden="true" />
                  <span>{saving ? 'Submitting…' : 'Submit Profile'}</span>
                </button>
              </div>
            </div>

            {/* Checklist Card */}
            <section className="profile-checklist-card">
              <div className="profile-checklist-card__header">
                <h3>Profile Checklist</h3>
                <span className="profile-checklist-count">
                  {checklist.filter((i) => i.complete).length}/{checklist.length} Completed
                </span>
              </div>

              <ul className="profile-checklist-list">
                {checklist.map((item) => (
                  <li
                    key={item.key}
                    className={`profile-checklist-item ${
                      item.complete ? 'is-complete' : 'is-pending'
                    }`}
                  >
                    <span className="checklist-icon-wrap" aria-hidden="true">
                      {item.complete ? (
                        <Check size={13} className="checklist-icon-check" />
                      ) : (
                        <Circle size={8} className="checklist-icon-circle" />
                      )}
                    </span>
                    <span className="checklist-label">{item.label}</span>
                    {item.required && <span className="checklist-required-tag">Required</span>}
                  </li>
                ))}
              </ul>
            </section>
          </div>
        </aside>
      </div>

      <ConfirmDialog
        isOpen={confirmSubmitOpen}
        title="Submit Profile"
        message="Submit your profile for placement verification? You can still update details later if needed."
        confirmLabel="Submit Profile"
        cancelLabel="Continue Editing"
        onConfirm={handleConfirmSubmit}
        onCancel={() => setConfirmSubmitOpen(false)}
      />
    </main>
  );
}
