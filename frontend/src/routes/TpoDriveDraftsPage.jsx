import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  cancelTpoDrive,
  closeTpoDrive,
  completePlacementDrive,
  completeTpoDrive,
  createTpoDriveDraft,
  extendTpoDriveDeadline,
  fetchDriveCompletionReadiness,
  fetchTpoCompanies,
  fetchTpoDriveDraft,
  fetchTpoDriveDrafts,
  fetchTpoDriveLifecycleHistory,
  fetchTpoLifecycleDrives,
  publishTpoDrive,
  startTpoDrive,
  updateTpoDriveDraft,
} from '../api/authApi';
import { X, History } from 'lucide-react';
import useModalFocus from '../hooks/useModalFocus';
import './TpoDriveDraftsPage.css';

const EMPTY_FORM = {
  companyId: '',
  title: '',
  role: '',
  location: '',
  packageLpa: '',
  eligibleBatch: '',
  eligibleBranches: '',
  minimumCgpa: '',
  maximumBacklogs: '',
  applicationDeadline: '',
  description: '',
  attachmentUrl: '',
};

const LIFECYCLE_STATUSES = [
  'PUBLISHED',
  'CLOSED',
  'IN_PROGRESS',
  'COMPLETED',
  'CANCELLED',
];

function toForm(draft) {
  return {
    companyId: String(draft.companyId ?? ''),
    title: draft.title ?? '',
    role: draft.role ?? '',
    location: draft.location ?? '',
    packageLpa: draft.packageLpa ?? '',
    eligibleBatch: draft.eligibleBatch ?? '',
    eligibleBranches: draft.eligibleBranches?.join(', ') ?? '',
    minimumCgpa: draft.minimumCgpa ?? '',
    maximumBacklogs: draft.maximumBacklogs ?? '',
    applicationDeadline: draft.applicationDeadline?.slice(0, 16) ?? '',
    description: draft.description ?? '',
    attachmentUrl: draft.attachmentUrl ?? '',
  };
}

function toPayload(form) {
  return {
    companyId: Number(form.companyId),
    title: form.title,
    role: form.role,
    location: form.location,
    packageLpa: form.packageLpa === '' ? null : Number(form.packageLpa),
    eligibleBatch: form.eligibleBatch,
    eligibleBranches: form.eligibleBranches
      .split(',')
      .map((branch) => branch.trim())
      .filter(Boolean),
    minimumCgpa: form.minimumCgpa === '' ? null : Number(form.minimumCgpa),
    maximumBacklogs:
      form.maximumBacklogs === '' ? null : Number(form.maximumBacklogs),
    applicationDeadline: form.applicationDeadline || null,
    description: form.description,
    attachmentUrl: form.attachmentUrl,
  };
}

function formatDate(value) {
  if (!value) return 'Not set';

  const date = new Date(value);

  if (Number.isNaN(date.getTime())) {
    return value;
  }

  return date.toLocaleString();
}

function getLifecycleActions(status) {
  switch (status) {
    case 'PUBLISHED':
      return [
        { label: 'Start drive', action: 'start' },
        { label: 'Complete drive', action: 'complete' },
        { label: 'Close drive', action: 'close' },
        { label: 'Cancel drive', action: 'cancel' },
        { label: 'Extend deadline', action: 'extend-deadline' },
      ];

    case 'IN_PROGRESS':
      return [
        { label: 'Complete drive', action: 'complete' },
        { label: 'Close drive', action: 'close' },
        { label: 'Cancel drive', action: 'cancel' },
        { label: 'Extend deadline', action: 'extend-deadline' },
      ];

    case 'CLOSED':
      return [
        { label: 'Resume drive', action: 'start' },
        { label: 'Complete drive', action: 'complete' },
      ];

    default:
      return [];
  }
}

export default function TpoDriveDraftsPage() {
  const [companies, setCompanies] = useState([]);
  const [drafts, setDrafts] = useState([]);
  const [form, setForm] = useState(EMPTY_FORM);
  const [draftId, setDraftId] = useState(null);
  const [companyFilter, setCompanyFilter] = useState('');
  const [search, setSearch] = useState('');
  const [previewOpen, setPreviewOpen] = useState(false);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [lifecycleDrives, setLifecycleDrives] = useState([]);
  const [lifecycleStatus, setLifecycleStatus] = useState('');
  const [lifecycleSearch, setLifecycleSearch] = useState('');
  const [lifecycleLoading, setLifecycleLoading] = useState(false);
  const [lifecycleBusyId, setLifecycleBusyId] = useState(null);
  const [pendingLifecycleAction, setPendingLifecycleAction] = useState(null);
  const [lifecycleAction, setLifecycleAction] = useState(null);

  const [historyDriveId, setHistoryDriveId] = useState(null);
  const [driveHistory, setDriveHistory] = useState([]);
  const [historyLoading, setHistoryLoading] = useState(false);

  // T48 Drive Completion Readiness Modal State
  const [readinessModalOpen, setReadinessModalOpen] = useState(false);
  const [readinessData, setReadinessData] = useState(null);
  const [readinessLoading, setReadinessLoading] = useState(false);
  const [readinessError, setReadinessError] = useState(null);
  const [completionTargetDrive, setCompletionTargetDrive] = useState(null);
  const [completionNotes, setCompletionNotes] = useState('');
  const [completionSubmitting, setCompletionSubmitting] = useState(false);

  const readinessModalRef = useRef(null);
  const actionModalRef = useRef(null);

  useModalFocus({
    isOpen: readinessModalOpen,
    onClose: () => setReadinessModalOpen(false),
    modalRef: readinessModalRef,
  });

  useModalFocus({
    isOpen: Boolean(pendingLifecycleAction),
    onClose: () => setPendingLifecycleAction(null),
    modalRef: actionModalRef,
  });

  const lastSavedSnapshot = useRef(JSON.stringify(EMPTY_FORM));

  const loadDrafts = useCallback(async () => {
    const response = await fetchTpoDriveDrafts({
      companyId: companyFilter || undefined,
      search,
      page: 0,
      size: 50,
    });

    setDrafts(response.content ?? []);
  }, [companyFilter, search]);

  const loadLifecycleDrives = useCallback(async () => {
    setLifecycleLoading(true);

    try {
      const response = await fetchTpoLifecycleDrives({
        status: lifecycleStatus || undefined,
        search: lifecycleSearch,
        page: 0,
        size: 50,
      });

      setLifecycleDrives(response.content ?? []);
    } catch (loadError) {
      setError(loadError.message || 'Unable to load lifecycle drives.');
    } finally {
      setLifecycleLoading(false);
    }
  }, [lifecycleStatus, lifecycleSearch]);

  const loadDriveHistory = useCallback(async (driveId) => {
    setHistoryDriveId(driveId);
    setHistoryLoading(true);
    setDriveHistory([]);
    setError('');

    try {
      const response = await fetchTpoDriveLifecycleHistory(driveId);
      setDriveHistory(Array.isArray(response) ? response : []);
    } catch (historyError) {
      setError(historyError.message || 'Unable to load drive history.');
    } finally {
      setHistoryLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;

    async function loadPage() {
      setLoading(true);
      setError('');

      try {
        const [companyResponse, draftResponse] = await Promise.all([
          fetchTpoCompanies({ page: 0, size: 100 }),
          fetchTpoDriveDrafts({ page: 0, size: 50 }),
        ]);

        if (!active) return;

        setCompanies(companyResponse.content ?? []);
        setDrafts(draftResponse.content ?? []);
      } catch (loadError) {
        if (active) {
          setError(loadError.message || 'Unable to load drive drafts.');
        }
      } finally {
        if (active) setLoading(false);
      }
    }

    loadPage();

    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    const timeoutId = window.setTimeout(() => {
      loadDrafts().catch((loadError) => {
        setError(loadError.message || 'Unable to filter drive drafts.');
      });
    }, 300);

    return () => window.clearTimeout(timeoutId);
  }, [loadDrafts]);

  useEffect(() => {
    const timeoutId = window.setTimeout(() => {
      loadLifecycleDrives();
    }, 300);

    return () => window.clearTimeout(timeoutId);
  }, [loadLifecycleDrives]);

  const saveDraft = useCallback(
    async (automatic = false) => {
      if (!form.companyId) {
        if (!automatic) {
          setError('Choose a company before saving the draft.');
        }
        return;
      }

      const snapshot = JSON.stringify(form);

      if (automatic && snapshot === lastSavedSnapshot.current) {
        return;
      }

      setSaving(true);
      setError('');

      try {
        const payload = toPayload(form);

        const savedDraft =
          draftId == null
            ? await createTpoDriveDraft(payload)
            : await updateTpoDriveDraft(draftId, payload);

        setDraftId(savedDraft.id);
        lastSavedSnapshot.current = snapshot;

        setNotice(
          automatic ? 'Draft autosaved.' : 'Draft saved successfully.',
        );

        await loadDrafts();
      } catch (saveError) {
        setError(saveError.message || 'Unable to save drive draft.');
      } finally {
        setSaving(false);
      }
    },
    [draftId, form, loadDrafts],
  );

  useEffect(() => {
    if (!form.companyId) return undefined;

    const snapshot = JSON.stringify(form);

    if (snapshot === lastSavedSnapshot.current) {
      return undefined;
    }

    const timeoutId = window.setTimeout(() => {
      saveDraft(true);
    }, 1000);

    return () => window.clearTimeout(timeoutId);
  }, [form, saveDraft]);

  function handleChange(event) {
    const { name, value } = event.target;

    setForm((current) => ({
      ...current,
      [name]: value,
    }));

    setError('');
    setNotice('');
  }

  function startNewDraft() {
    setDraftId(null);
    setForm({ ...EMPTY_FORM });
    lastSavedSnapshot.current = JSON.stringify(EMPTY_FORM);
    setPreviewOpen(false);
    setError('');
    setNotice('');
  }

  async function editDraft(id) {
    setError('');
    setNotice('');

    try {
      const draft = await fetchTpoDriveDraft(id);
      const loadedForm = toForm(draft);

      setDraftId(draft.id);
      setForm(loadedForm);
      lastSavedSnapshot.current = JSON.stringify(loadedForm);
      setPreviewOpen(false);
    } catch (loadError) {
      setError(loadError.message || 'Unable to open drive draft.');
    }
  }

  async function runLifecycleAction(drive, action, details = {}) {
    const { reason = '', newDeadline = '' } = details;

    if (
      ['close', 'cancel', 'extend-deadline'].includes(action) &&
      !reason.trim()
    ) {
      setError('A reason is required for this action.');
      return;
    }

    if (action === 'extend-deadline' && !newDeadline) {
      setError('Choose a new application deadline.');
      return;
    }

    setPendingLifecycleAction({ drive, action, reason, newDeadline });
  }

  async function executeDriveAction({ drive, action, reason, newDeadline }) {
    if (!drive || !action) return;
    setPendingLifecycleAction(null);
    setLifecycleBusyId(drive.id);
    setError('');
    setNotice('');

    try {
      switch (action) {
        case 'publish':
          await publishTpoDrive(drive.id);
          break;

        case 'close':
          await closeTpoDrive(drive.id, reason.trim());
          break;

        case 'cancel':
          await cancelTpoDrive(drive.id, reason.trim());
          break;

        case 'start':
          await startTpoDrive(drive.id);
          break;

        case 'complete':
          await completeTpoDrive(drive.id);
          break;

        case 'extend-deadline':
          await extendTpoDriveDeadline(
            drive.id,
            newDeadline,
            reason.trim(),
          );
          break;

        default:
          throw new Error('Unsupported lifecycle action.');
      }

     setNotice(`Drive ${action.replaceAll('-', ' ')} completed.`);
     setLifecycleAction(null);

     // Published drive draft list se hat jayegi aur lifecycle list mein aayegi.
     await Promise.all([
       loadDrafts(),
       loadLifecycleDrives(),
     ]);

     if (historyDriveId === drive.id) {
       await loadDriveHistory(drive.id);
     }
    } catch (actionError) {
      setError(actionError.message || `Unable to ${action} drive.`);
    } finally {
      setLifecycleBusyId(null);
    }
  }

  const openReadinessModal = async (drive) => {
    setCompletionTargetDrive(drive);
    setCompletionNotes('');
    setReadinessData(null);
    setReadinessError(null);
    setReadinessModalOpen(true);
    setReadinessLoading(true);

    try {
      const data = await fetchDriveCompletionReadiness(drive.id);
      setReadinessData(data);
    } catch (err) {
      setReadinessError(err.message || 'Failed to evaluate drive completion readiness.');
    } finally {
      setReadinessLoading(false);
    }
  };

  const handleCompleteDriveSubmit = async (e) => {
    e.preventDefault();
    if (!completionTargetDrive) return;

    setCompletionSubmitting(true);
    setReadinessError(null);

    try {
      await completePlacementDrive(completionTargetDrive.id, {
        notes: completionNotes.trim(),
      });
      setNotice(`Drive "${completionTargetDrive.title || 'Drive'}" has been successfully completed and locked.`);
      setReadinessModalOpen(false);
      await loadLifecycleDrives();
      if (historyDriveId === completionTargetDrive.id) {
        await loadDriveHistory(completionTargetDrive.id);
      }
    } catch (err) {
      setReadinessError(err.message || 'Failed to complete drive.');
    } finally {
      setCompletionSubmitting(false);
    }
  };

  const selectedCompany = companies.find(
    (company) => String(company.id) === form.companyId,
  );

  return (
    <main className="tpo-drive-page">
      <header className="tpo-drive-page__header">
        <div>
          <h1>Placement drive management</h1>
          <p>Create drafts and manage published placement drives.</p>
        </div>

        <button
          type="button"
          className="tpo-drive-page__secondary"
          onClick={startNewDraft}
        >
          New draft
        </button>
      </header>

      {error && (
        <p className="tpo-drive-page__error" role="alert">
          {error}
        </p>
      )}

      {notice && (
        <p className="tpo-drive-page__notice" role="status">
          {notice}
        </p>
      )}

      <section className="tpo-drive-page__editor">
        <div className="tpo-drive-page__editor-heading">
          <div>
            <h2>
              {draftId == null ? 'Create a drive draft' : 'Edit drive draft'}
            </h2>
            <p>
              {saving
                ? 'Saving draft...'
                : 'Changes autosave after a short pause.'}
            </p>
          </div>

          {draftId != null && (
            <span className="tpo-drive-page__draft-id">
              Draft #{draftId}
            </span>
          )}
        </div>

        <form
          className="tpo-drive-form"
          onSubmit={(event) => {
            event.preventDefault();
            saveDraft(false);
          }}
        >
          <label>
            Company
            <select
              name="companyId"
              value={form.companyId}
              onChange={handleChange}
              required
            >
              <option value="">Choose a company</option>
              {companies.map((company) => (
                <option key={company.id} value={company.id}>
                  {company.name}
                </option>
              ))}
            </select>
          </label>

          <label>
            Drive title
            <input
              name="title"
              value={form.title}
              onChange={handleChange}
              maxLength={200}
              placeholder="Software Engineer Hiring"
            />
          </label>

          <label>
            Role
            <input
              name="role"
              value={form.role}
              onChange={handleChange}
              maxLength={150}
              placeholder="Software Engineer"
            />
          </label>

          <label>
            Location
            <input
              name="location"
              value={form.location}
              onChange={handleChange}
              maxLength={200}
              placeholder="Bengaluru"
            />
          </label>

          <label>
            Package (LPA, informational)
            <input
              name="packageLpa"
              type="number"
              min="0"
              step="0.01"
              value={form.packageLpa}
              onChange={handleChange}
              placeholder="Example: 8.5"
            />
          </label>

          <label>
            Eligible batch
            <input
              name="eligibleBatch"
              value={form.eligibleBatch}
              onChange={handleChange}
              maxLength={20}
              placeholder="2027"
            />
          </label>

          <label>
            Eligible branches
            <input
              name="eligibleBranches"
              value={form.eligibleBranches}
              onChange={handleChange}
              placeholder="CSE, IT, ECE"
            />
            <small>Separate branch names with commas.</small>
          </label>

          <label>
            Minimum CGPA
            <input
              name="minimumCgpa"
              type="number"
              min="0"
              max="10"
              step="0.01"
              value={form.minimumCgpa}
              onChange={handleChange}
            />
          </label>

          <label>
            Maximum backlogs
            <input
              name="maximumBacklogs"
              type="number"
              min="0"
              step="1"
              value={form.maximumBacklogs}
              onChange={handleChange}
            />
          </label>

          <label>
            Application deadline
            <input
              name="applicationDeadline"
              type="datetime-local"
              value={form.applicationDeadline}
              onChange={handleChange}
            />
          </label>

          <label className="tpo-drive-form__full-width">
            Description
            <textarea
              name="description"
              value={form.description}
              onChange={handleChange}
              maxLength={5000}
              rows={6}
              placeholder="Add role details and application instructions."
            />
            <small>Plain text only. HTML tags are not accepted.</small>
          </label>

          <label className="tpo-drive-form__full-width">
            Attachment URL
            <input
              name="attachmentUrl"
              type="url"
              value={form.attachmentUrl}
              onChange={handleChange}
              maxLength={1000}
              placeholder="https://company.example/job-description.pdf"
            />
          </label>

          <div className="tpo-drive-form__actions">
            <button type="submit" disabled={saving || !form.companyId}>
              {saving ? 'Saving...' : 'Save draft'}
            </button>

            <button
              type="button"
              className="tpo-drive-form__secondary"
              onClick={() => setPreviewOpen((open) => !open)}
            >
              {previewOpen ? 'Hide preview' : 'Preview'}
            </button>
          </div>
        </form>

        {previewOpen && (
          <section className="tpo-drive-preview" aria-label="Drive draft preview">
            <p className="tpo-drive-page__eyebrow">Draft preview</p>
            <h2>{form.title || 'Untitled placement drive'}</h2>
            <p>
              <strong>Company:</strong>{' '}
              {selectedCompany?.name || 'Not selected'}
            </p>
            <p>
              <strong>Role:</strong> {form.role || 'Not set'}
            </p>
            <p>
              <strong>Location:</strong> {form.location || 'Not set'}
            </p>
            <p>
              <strong>Package:</strong>{' '}
              {form.packageLpa ? `${form.packageLpa} LPA` : 'Not provided'}
            </p>
            <p>
              <strong>Eligible batch:</strong>{' '}
              {form.eligibleBatch || 'Not set'}
            </p>
            <p>
              <strong>Eligible branches:</strong>{' '}
              {form.eligibleBranches || 'Not set'}
            </p>
            <p>
              <strong>Minimum CGPA:</strong> {form.minimumCgpa || 'Not set'}
            </p>
            <p>
              <strong>Maximum backlogs:</strong>{' '}
              {form.maximumBacklogs || 'Not set'}
            </p>
            <p>
              <strong>Deadline:</strong>{' '}
              {form.applicationDeadline || 'Not set'}
            </p>
            <p className="tpo-drive-preview__description">
              {form.description || 'No description added.'}
            </p>
            {form.attachmentUrl && (
              <p>
                <a href={form.attachmentUrl} target="_blank" rel="noreferrer">
                  View attachment
                </a>
              </p>
            )}
          </section>
        )}
      </section>

      <section className="tpo-drive-page__list">
        <div className="tpo-drive-page__list-heading">
          <div>
            <h2>Saved drafts</h2>
            <p>Drafts are only available in TPO administration.</p>
          </div>
        </div>

        <div className="tpo-drive-filters">
          <label>
            Filter by company
            <select
              value={companyFilter}
              onChange={(event) => setCompanyFilter(event.target.value)}
            >
              <option value="">All companies</option>
              {companies.map((company) => (
                <option key={company.id} value={company.id}>
                  {company.name}
                </option>
              ))}
            </select>
          </label>

          <label>
            Search drafts
            <input
              type="search"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Title, role or company"
            />
          </label>
        </div>

        {loading ? (
          <p aria-live="polite">Loading drive drafts...</p>
        ) : drafts.length === 0 ? (
          <p>No drive drafts found.</p>
        ) : (
          <div className="tpo-drive-draft-list">
            {drafts.map((draft) => (
              <article className="tpo-drive-draft-card" key={draft.id}>
                <div>
                  <p className="tpo-drive-page__eyebrow">
                    {draft.companyName}
                  </p>
                  <h3>{draft.title || 'Untitled draft'}</h3>
                  <p>
                    {draft.role || 'Role not set'}
                    {draft.location ? ` · ${draft.location}` : ''}
                  </p>
                  <small>Updated {formatDate(draft.updatedAt)}</small>
                </div>


                <div className="tpo-drive-draft-card__actions">
                  <button
                    type="button"
                    className="tpo-drive-page__secondary"
                    onClick={() => editDraft(draft.id)}
                  >
                    Edit draft
                  </button>

                  <button
                    type="button"
                    className="tpo-drive-draft-card__publish"
                    disabled={lifecycleBusyId === draft.id || saving}
                    onClick={() => runLifecycleAction(draft, 'publish')}
                  >
                    {lifecycleBusyId === draft.id ? 'Publishing...' : 'Publish drive'}
                  </button>
                </div>
              </article>
            ))}
          </div>
        )}
      </section>

      <section className="tpo-drive-page__list">
        <div className="tpo-drive-page__list-heading">
          <div>
            <h2>Drive lifecycle</h2>
            <p>
              Manage published drives, deadlines and audit history.
            </p>
          </div>
        </div>

        <div className="tpo-drive-filters">
          <label>
            Filter by status
            <select
              value={lifecycleStatus}
              onChange={(event) => setLifecycleStatus(event.target.value)}
            >
              <option value="">All lifecycle statuses</option>
              {LIFECYCLE_STATUSES.map((status) => (
                <option key={status} value={status}>
                  {status.replaceAll('_', ' ')}
                </option>
              ))}
            </select>
          </label>

          <label>
            Search drives
            <input
              type="search"
              value={lifecycleSearch}
              onChange={(event) => setLifecycleSearch(event.target.value)}
              placeholder="Title, role or company"
            />
          </label>
        </div>

        {lifecycleLoading ? (
          <p aria-live="polite">Loading lifecycle drives...</p>
        ) : lifecycleDrives.length === 0 ? (
          <p>No published or lifecycle drives found.</p>
        ) : (
          <div className="tpo-drive-draft-list">
            {lifecycleDrives.map((drive) => {
              const busy = lifecycleBusyId === drive.id;
              const actions = getLifecycleActions(drive.status);
              const activeAction =
                lifecycleAction?.driveId === drive.id
                  ? lifecycleAction
                  : null;

              return (
                <article className="tpo-drive-draft-card" key={drive.id}>
                  <div className="tpo-drive-lifecycle__details">
                    <p className="tpo-drive-page__eyebrow">
                      {drive.companyName || 'Company'}
                    </p>

                    <h3>{drive.title || 'Untitled drive'}</h3>
                    <p>{drive.role || 'Role not specified'}</p>

                    <p>
                      <strong>Status:</strong>{' '}
                      {drive.status?.replaceAll('_', ' ')}
                    </p>

                    <p>
                      <strong>Criteria version:</strong>{' '}
                      {drive.criteriaVersion ?? 'Not available'}
                    </p>

                    <p>
                      <strong>Application deadline:</strong>{' '}
                      {formatDate(drive.applicationDeadline)}
                    </p>

                    <div className="tpo-drive-lifecycle__actions">
                      {actions.map(({ label, action }) => (
                        <button
                          type="button"
                          key={action}
                          disabled={busy}
                          onClick={() => {
                            if (action === 'complete') {
                              setError('');
                              openReadinessModal(drive);
                              return;
                            }

                            if (
                              ['close', 'cancel', 'extend-deadline'].includes(
                                action,
                              )
                            ) {
                              setError('');
                              setLifecycleAction({
                                driveId: drive.id,
                                action,
                                reason: '',
                                newDeadline: '',
                              });
                              return;
                            }

                            runLifecycleAction(drive, action);
                          }}
                        >
                          {label}
                        </button>
                      ))}

                      <button
                        type="button"
                        className="tpo-drive-page__secondary"
                        disabled={busy}
                        onClick={() => {
                          if (historyDriveId === drive.id) {
                            setHistoryDriveId(null);
                          } else {
                            loadDriveHistory(drive.id);
                          }
                        }}
                        aria-expanded={historyDriveId === drive.id}
                        title={historyDriveId === drive.id ? 'Hide History' : 'View History'}
                      >
                        <History size={14} style={{ marginRight: '6px' }} />
                        {historyDriveId === drive.id ? 'Hide History' : 'View History'}
                      </button>

                      <Link
                        to={`/tpo/drives/${drive.id}/applicants`}
                        className="tpo-drive-page__secondary"
                        style={{ textDecoration: 'none', display: 'inline-flex', alignItems: 'center' }}
                      >
                        View applicants
                      </Link>

                      <Link
                        to={`/tpo/drives/${drive.id}/rounds`}
                        className="tpo-drive-page__secondary"
                        style={{ textDecoration: 'none', display: 'inline-flex', alignItems: 'center' }}
                      >
                        Manage rounds
                      </Link>
                    </div>

                    {activeAction && (
                      <form
                        className="tpo-drive-lifecycle__form"
                        onSubmit={(event) => {
                          event.preventDefault();
                          runLifecycleAction(
                            drive,
                            activeAction.action,
                            activeAction,
                          );
                        }}
                      >
                        <h4>
                          {activeAction.action === 'extend-deadline'
                            ? 'Extend application deadline'
                            : activeAction.action === 'close'
                              ? 'Close drive'
                              : 'Cancel drive'}
                        </h4>

                        {activeAction.action === 'extend-deadline' && (
                          <label>
                            New deadline
                            <input
                              type="datetime-local"
                              value={activeAction.newDeadline}
                              onChange={(event) => {
                                const newDeadline = event.target.value;

                                setLifecycleAction((current) =>
                                  current?.driveId === drive.id
                                    ? { ...current, newDeadline }
                                    : current,
                                );
                              }}
                              required
                            />
                          </label>
                        )}

                        <label>
                          Reason
                          <textarea
                            value={activeAction.reason}
                            maxLength={500}
                            rows={3}
                            onChange={(event) => {
                              const reason = event.target.value;

                              setLifecycleAction((current) =>
                                current?.driveId === drive.id
                                  ? { ...current, reason }
                                  : current,
                              );
                            }}
                            placeholder="Explain why this action is required."
                            required
                          />
                        </label>

                        <div className="tpo-drive-lifecycle__actions">
                          <button type="submit" disabled={busy}>
                            {busy ? 'Processing...' : 'Confirm action'}
                          </button>

                          <button
                            type="button"
                            className="tpo-drive-page__secondary"
                            disabled={busy}
                            onClick={() => setLifecycleAction(null)}
                          >
                            Dismiss
                          </button>
                        </div>
                      </form>
                    )}

                    {historyDriveId === drive.id && (
                      <section
                        className="tpo-drive-lifecycle__history"
                        aria-label={`Audit history for ${drive.title || 'drive'}`}
                      >
                        <h4>Audit history</h4>

                        {historyLoading ? (
                          <p>Loading audit history...</p>
                        ) : driveHistory.length === 0 ? (
                          <p>No audit events found.</p>
                        ) : (
                          <ul>
                            {driveHistory.map((event) => (
                              <li key={event.id}>
                                <strong>
                                  {(event.eventType || 'EVENT').replaceAll(
                                    '_',
                                    ' ',
                                  )}
                                </strong>

                                <p>
                                  {event.fromStatus || '—'} →{' '}
                                  {event.toStatus || '—'}
                                </p>

                                <p>
                                  <strong>Actor:</strong>{' '}
                                  {event.actorEmail || 'Unknown'}
                                </p>

                                {event.reason && <p>Reason: {event.reason}</p>}

                                {(event.previousDeadline ||
                                  event.newDeadline) && (
                                  <p>
                                    <strong>Deadline:</strong>{' '}
                                    {formatDate(event.previousDeadline)} →{' '}
                                    {formatDate(event.newDeadline)}
                                  </p>
                                )}

                                <small>{formatDate(event.createdAt)}</small>
                              </li>
                            ))}
                          </ul>
                        )}
                      </section>
                    )}
                  </div>
                </article>
              );
            })}
          </div>
        )}
      </section>

      {/* T48 Drive Completion Readiness Modal */}
      {readinessModalOpen && (
        <div
          className="tpo-drive-modal-backdrop"
          role="presentation"
          onClick={(e) => {
            if (e.target === e.currentTarget) setReadinessModalOpen(false);
          }}
        >
          <div
            ref={readinessModalRef}
            className="tpo-drive-modal-card readiness-modal"
            role="dialog"
            aria-modal="true"
            aria-labelledby="readiness-modal-title"
          >
            <header className="readiness-modal__header">
              <div>
                <h2 id="readiness-modal-title">Drive Completion Readiness</h2>
                <p className="readiness-modal__subtitle">
                  {completionTargetDrive?.companyName} — {completionTargetDrive?.title}
                </p>
              </div>
              <button
                type="button"
                className="tpo-drive-modal-close"
                onClick={() => setReadinessModalOpen(false)}
                aria-label="Close modal"
              >
                <X size={18} />
              </button>
            </header>

            <div className="readiness-modal__body">
              {readinessError && (
                <div className="readiness-banner error" role="alert">
                  <strong>Error:</strong> {readinessError}
                </div>
              )}

              {readinessLoading ? (
                <div className="readiness-loading">
                  <p>Evaluating cross-module completion criteria...</p>
                </div>
              ) : readinessData ? (
                <>
                  {/* Status Banner */}
                  <div className={`readiness-status-banner ${readinessData.canComplete ? 'passed' : 'blocked'}`}>
                    <div>
                      <h3>{readinessData.canComplete ? 'Ready for Drive Completion' : 'Drive Completion Blocked'}</h3>
                      <p>
                        {readinessData.canComplete
                          ? 'All cross-module checks passed. The drive can safely be marked COMPLETED and locked.'
                          : `There are ${readinessData.blockingIssuesCount} blocking issue(s) that must be resolved before this drive can be completed.`}
                      </p>
                    </div>
                  </div>

                  {/* Summary Metric Cards */}
                  {readinessData.summary && (
                    <div className="readiness-metrics-grid">
                      <div className="metric-card">
                        <span className="metric-label">Applications</span>
                        <span className="metric-value">{readinessData.summary.totalApplications}</span>
                      </div>
                      <div className="metric-card">
                        <span className="metric-label">Rounds</span>
                        <span className="metric-value">{readinessData.summary.totalRounds}</span>
                      </div>
                      <div className="metric-card">
                        <span className="metric-label">Qualified</span>
                        <span className="metric-value">{readinessData.summary.qualifiedCandidates}</span>
                      </div>
                      <div className="metric-card">
                        <span className="metric-label">Offers Issued</span>
                        <span className="metric-value">{readinessData.summary.totalOffersIssued}</span>
                        <small className="metric-sub">
                          {readinessData.summary.acceptedOffers} accepted · {readinessData.summary.withdrawnOffers} withdrawn
                        </small>
                      </div>
                    </div>
                  )}

                  {/* Checklist Table */}
                  <div className="readiness-checklist-section">
                    <h4>Reconciliation Checklist</h4>
                    <table className="readiness-checklist-table">
                      <thead>
                        <tr>
                          <th>Category</th>
                          <th>Requirement</th>
                          <th>Status</th>
                          <th>Details</th>
                        </tr>
                      </thead>
                      <tbody>
                        {readinessData.items?.map((item, idx) => (
                          <tr key={idx} className={`checklist-row-${item.status.toLowerCase()}`}>
                            <td>
                              <span className="category-pill">{item.category}</span>
                            </td>
                            <td>
                              <div className="item-name">{item.name}</div>
                              <div className="item-message">{item.message}</div>
                            </td>
                            <td>
                              <span className={`status-pill pill-${item.status.toLowerCase()}`}>
                                {item.status}
                              </span>
                            </td>
                            <td className="item-details">{item.details}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>

                  {/* Form to complete drive */}
                  <form onSubmit={handleCompleteDriveSubmit} className="readiness-complete-form">
                    <label>
                      Completion Notes (Optional)
                      <textarea
                        rows={3}
                        value={completionNotes}
                        onChange={(e) => setCompletionNotes(e.target.value)}
                        placeholder="Add concluding notes, final candidate count verification, or wrap-up remarks..."
                      />
                    </label>

                    <div className="readiness-modal__footer">
                      <button
                        type="button"
                        className="tpo-drive-page__secondary"
                        onClick={() => setReadinessModalOpen(false)}
                        disabled={completionSubmitting}
                      >
                        Cancel
                      </button>
                      <button
                        type="submit"
                        className="btn-complete-confirm"
                        disabled={!readinessData.canComplete || completionSubmitting}
                      >
                        {completionSubmitting ? 'Completing Drive...' : 'Confirm Drive Completion'}
                      </button>
                    </div>
                  </form>
                </>
              ) : null}
            </div>
          </div>
        </div>
      )}
      {pendingLifecycleAction && (
        <div
          className="tpo-drive-modal-backdrop"
          onClick={(e) => {
            if (e.target === e.currentTarget) setPendingLifecycleAction(null);
          }}
          role="presentation"
        >
          <div
            ref={actionModalRef}
            className="tpo-drive-modal-content"
            role="dialog"
            aria-modal="true"
            aria-labelledby="confirm-action-title"
          >
            <header className="tpo-drive-modal-header">
              <h2 id="confirm-action-title" style={{ fontSize: '1.1rem', margin: 0 }}>
                {pendingLifecycleAction.action.charAt(0).toUpperCase() + pendingLifecycleAction.action.slice(1).replaceAll('-', ' ')} Drive
              </h2>
              <button type="button" className="tpo-drive-modal-close" onClick={() => setPendingLifecycleAction(null)} aria-label="Close modal">
                <X size={18} />
              </button>
            </header>
            <div style={{ padding: '20px 24px' }}>
              <p style={{ margin: '0 0 16px', color: 'var(--color-text-secondary)', fontSize: '0.875rem', lineHeight: 1.5 }}>
                Are you sure you want to {pendingLifecycleAction.action.replaceAll('-', ' ')} &ldquo;{pendingLifecycleAction.drive.title || pendingLifecycleAction.drive.companyName}&rdquo;? This operation will transition the drive lifecycle.
              </p>
              <div className="tpo-drive-modal-actions-50-50">
                <button type="button" className="tpo-drive-page__secondary" onClick={() => setPendingLifecycleAction(null)}>
                  Cancel
                </button>
                <button
                  type="button"
                  className={pendingLifecycleAction.action === 'close' || pendingLifecycleAction.action === 'cancel' ? 'btn-complete-confirm' : 'tpo-drive-page__primary'}
                  style={pendingLifecycleAction.action === 'close' || pendingLifecycleAction.action === 'cancel' ? { background: 'var(--color-danger)', borderColor: 'var(--color-danger)' } : {}}
                  onClick={() => executeDriveAction(pendingLifecycleAction)}
                >
                  {pendingLifecycleAction.action.charAt(0).toUpperCase() + pendingLifecycleAction.action.slice(1).replaceAll('-', ' ')}
                </button>
              </div>
            </div>
          </div>
        </div>
      )}
    </main>
  );
}
