import { useCallback, useEffect, useRef, useState } from 'react';
import {
  createTpoDriveDraft,
  fetchTpoCompanies,
  fetchTpoDriveDraft,
  fetchTpoDriveDrafts,
  updateTpoDriveDraft,
} from '../api/authApi';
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

  return new Date(value).toLocaleString();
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
          setError(loadError.message || 'Unable to load drive drafts');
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
        setError(loadError.message || 'Unable to filter drive drafts');
      });
    }, 300);

    return () => window.clearTimeout(timeoutId);
  }, [loadDrafts]);

  const saveDraft = useCallback(
    async (automatic = false) => {
      if (!form.companyId) {
        if (!automatic) setError('Choose a company before saving the draft.');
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

        if (automatic) {
          setNotice('Draft autosaved.');
        } else {
          setNotice('Draft saved successfully.');
        }

        await loadDrafts();
      } catch (saveError) {
        setError(saveError.message || 'Unable to save drive draft');
      } finally {
        setSaving(false);
      }
    },
    [draftId, form, loadDrafts],
  );

  useEffect(() => {
    if (!form.companyId) return undefined;

    const snapshot = JSON.stringify(form);
    if (snapshot === lastSavedSnapshot.current) return undefined;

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
    setForm(EMPTY_FORM);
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
      setError(loadError.message || 'Unable to open drive draft');
    }
  }

  const selectedCompany = companies.find(
    (company) => String(company.id) === form.companyId,
  );

  return (
    <main className="tpo-drive-page">
      <header className="tpo-drive-page__header">
        <div>
          <p className="tpo-drive-page__eyebrow">TPO administration</p>
          <h1>Placement drive drafts</h1>
          <p>Create, save and preview placement drive drafts.</p>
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
            <h2>{draftId == null ? 'Create a drive draft' : 'Edit drive draft'}</h2>
            <p>{saving ? 'Saving draft...' : 'Changes autosave after a short pause.'}</p>
          </div>

          {draftId != null && (
            <span className="tpo-drive-page__draft-id">Draft #{draftId}</span>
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
              <strong>Company:</strong> {selectedCompany?.name || 'Not selected'}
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
              <strong>Eligible batch:</strong> {form.eligibleBatch || 'Not set'}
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
                  <p className="tpo-drive-page__eyebrow">{draft.companyName}</p>
                  <h3>{draft.title || 'Untitled draft'}</h3>
                  <p>
                    {draft.role || 'Role not set'}
                    {draft.location ? ` · ${draft.location}` : ''}
                  </p>
                  <small>Updated {formatDate(draft.updatedAt)}</small>
                </div>

                <button
                  type="button"
                  className="tpo-drive-page__secondary"
                  onClick={() => editDraft(draft.id)}
                >
                  Open draft
                </button>
              </article>
            ))}
          </div>
        )}
      </section>
    </main>
  );
}
