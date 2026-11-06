import { useCallback, useEffect, useState } from 'react';
import { History } from 'lucide-react';
import {
  createAnnouncement,
  fetchTpoAnnouncements,
  fetchTpoLifecycleDrives,
} from '../api/authApi';
import './TpoAnnouncementsPage.css';

const EMPTY_FORM = {
  title: '',
  message: '',
  targetAudience: 'ALL',
  targetBranch: '',
  targetBatch: '',
  targetDriveId: '',
  sendCompanionEmail: false,
};

const COMMON_BRANCHES = [
  'Computer Science and Engineering',
  'Information Technology',
  'Electronics and Communication Engineering',
  'Electrical and Electronics Engineering',
  'Mechanical Engineering',
  'Civil Engineering',
];

export default function TpoAnnouncementsPage() {
  const [announcements, setAnnouncements] = useState([]);
  const [page, setPage] = useState(0);
  const [showHistory, setShowHistory] = useState(false);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [form, setForm] = useState(EMPTY_FORM);
  const [drives, setDrives] = useState([]);
  const [loading, setLoading] = useState(true);
  const [publishing, setPublishing] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadAnnouncements = useCallback(async (pageToLoad = 0) => {
    try {
      const response = await fetchTpoAnnouncements({ page: pageToLoad, size: 20 });
      setAnnouncements(response.content ?? []);
      setTotalPages(response.totalPages ?? 0);
      setTotalElements(response.totalElements ?? 0);
      setPage(pageToLoad);
      setError('');
    } catch (loadError) {
      setError(loadError.message || 'Unable to load announcements');
    } finally {
      setLoading(false);
    }
  }, []);

  const loadDrives = useCallback(async () => {
    try {
      const response = await fetchTpoLifecycleDrives({ page: 0, size: 50 });
      setDrives(response.content ?? []);
    } catch {
      // Non-blocking fallback; user can still manually enter Drive ID
    }
  }, []);

  useEffect(() => {
    loadAnnouncements(0);
    loadDrives();
  }, [loadAnnouncements, loadDrives]);

  function handleChange(event) {
    const { name, value, type, checked } = event.target;
    setForm((current) => ({
      ...current,
      [name]: type === 'checkbox' ? checked : value,
    }));
    setError('');
    setNotice('');
  }

  function handleReset() {
    setForm(EMPTY_FORM);
    setError('');
    setNotice('');
  }

  async function handleSubmit(event) {
    event.preventDefault();

    const title = form.title.trim();
    const message = form.message.trim();
    const audience = form.targetAudience;

    if (!title) {
      setError('Title is required');
      return;
    }
    if (title.length > 200) {
      setError('Title cannot exceed 200 characters');
      return;
    }
    if (!message) {
      setError('Message is required');
      return;
    }
    if (!audience) {
      setError('Target audience is required');
      return;
    }

    if (audience === 'BRANCH' && !form.targetBranch.trim()) {
      setError('Target branch is required when audience is set to Branch');
      return;
    }
    if (audience === 'BATCH' && !form.targetBatch.trim()) {
      setError('Target batch year is required when audience is set to Batch');
      return;
    }
    if (audience === 'DRIVE' && !form.targetDriveId) {
      setError('Target drive selection is required when audience is set to Drive');
      return;
    }

    const payload = {
      title,
      message,
      targetAudience: audience,
      targetBranch: audience === 'BRANCH' ? form.targetBranch.trim() : null,
      targetBatch: audience === 'BATCH' ? form.targetBatch.trim() : null,
      targetDriveId: audience === 'DRIVE' ? Number(form.targetDriveId) : null,
      sendCompanionEmail: Boolean(form.sendCompanionEmail),
    };

    setPublishing(true);
    setError('');
    setNotice('');

    try {
      await createAnnouncement(payload);
      setNotice('Announcement published successfully and delivered to target students.');
      setForm(EMPTY_FORM);
      await loadAnnouncements(0);
    } catch (saveError) {
      setError(saveError.message || 'Unable to publish announcement');
    } finally {
      setPublishing(false);
    }
  }

  function formatAudienceBadge(item) {
    const aud = item.targetAudience || 'ALL';
    if (aud === 'BRANCH') {
      return `Branch: ${item.targetBranch || 'Unspecified'}`;
    }
    if (aud === 'BATCH') {
      return `Batch: ${item.targetBatch || 'Unspecified'}`;
    }
    if (aud === 'DRIVE') {
      return `Drive: #${item.targetDriveId ?? ''}`;
    }
    return 'All Students';
  }

  return (
    <main className="tpo-announcements-page">
      <header className="tpo-announcements-page__header">
        <div>
          <span className="tpo-announcements-page__eyebrow">Campus Communication</span>
          <h1>Announcements</h1>
          <p>Broadcast targeted announcements and in-app notifications to eligible students.</p>
        </div>

        <button
          type="button"
          className="tpo-announcements-page__refresh"
          onClick={() => loadAnnouncements(page)}
          disabled={loading}
        >
          {loading ? 'Refreshing...' : 'Refresh'}
        </button>
      </header>

      <section className="tpo-announcements-page__form-card">
        <h2>Create an announcement</h2>

        <form onSubmit={handleSubmit} className="tpo-announcements-form">
          {error && <p className="tpo-announcements-page__error" role="alert">{error}</p>}
          {notice && <p className="tpo-announcements-page__notice" role="status">{notice}</p>}

          <label className="tpo-announcements-form__full">
            Title
            <input
              type="text"
              name="title"
              value={form.title}
              onChange={handleChange}
              placeholder="e.g. Infosys Campus Drive Shortlist Published"
              maxLength={200}
              required
            />
          </label>

          <label>
            Target audience
            <select
              name="targetAudience"
              value={form.targetAudience}
              onChange={handleChange}
            >
              <option value="ALL">All Students</option>
              <option value="BRANCH">Specific Branch</option>
              <option value="BATCH">Graduating Batch</option>
              <option value="DRIVE">Drive Applicants</option>
            </select>
          </label>

          {form.targetAudience === 'BRANCH' && (
            <label>
              Target branch
              <input
                type="text"
                name="targetBranch"
                list="branch-suggestions"
                value={form.targetBranch}
                onChange={handleChange}
                placeholder="e.g. Computer Science and Engineering"
                required
              />
              <datalist id="branch-suggestions">
                {COMMON_BRANCHES.map((branch) => (
                  <option key={branch} value={branch} />
                ))}
              </datalist>
            </label>
          )}

          {form.targetAudience === 'BATCH' && (
            <label>
              Target batch year
              <input
                type="text"
                name="targetBatch"
                value={form.targetBatch}
                onChange={handleChange}
                placeholder="e.g. 2025"
                required
              />
            </label>
          )}

          {form.targetAudience === 'DRIVE' && (
            <label>
              Target placement drive
              {drives.length > 0 ? (
                <select
                  name="targetDriveId"
                  value={form.targetDriveId}
                  onChange={handleChange}
                  required
                >
                  <option value="">-- Select Drive --</option>
                  {drives.map((d) => (
                    <option key={d.id} value={d.id}>
                      #{d.id} - {d.companyName || 'Company'} ({d.roleTitle || 'Role'})
                    </option>
                  ))}
                </select>
              ) : (
                <input
                  type="number"
                  name="targetDriveId"
                  value={form.targetDriveId}
                  onChange={handleChange}
                  placeholder="Enter Drive ID number"
                  min="1"
                  required
                />
              )}
            </label>
          )}

          <label className="tpo-announcements-form__full">
            Announcement message
            <textarea
              name="message"
              value={form.message}
              onChange={handleChange}
              rows={4}
              placeholder="Enter announcement text, deadlines, or instructions..."
              required
            />
          </label>

          <div className="tpo-announcements-form__checkbox-row">
            <label className="tpo-announcements-form__checkbox-label">
              <input
                type="checkbox"
                name="sendCompanionEmail"
                checked={form.sendCompanionEmail}
                onChange={handleChange}
              />
              <span>Enqueue companion email notification via durable background queue</span>
            </label>
          </div>

          <div className="tpo-announcements-form__actions">
            <button
              type="submit"
              className="tpo-announcements-form__submit"
              disabled={publishing}
            >
              {publishing ? 'Publishing...' : 'Publish announcement'}
            </button>
            <button
              type="button"
              className="tpo-announcements-form__reset"
              onClick={handleReset}
              disabled={publishing}
            >
              Reset
            </button>
          </div>
        </form>
      </section>

      <section className="tpo-announcements-page__list-card">
        <div className="tpo-announcements-page__list-header" style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: '12px' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
            <h2 style={{ margin: 0 }}>Announcement history</h2>
            <span className="tpo-announcements-page__count-badge">
              {totalElements} total
            </span>
          </div>
          <button
            type="button"
            className="btn-history-toggle"
            onClick={() => setShowHistory((prev) => !prev)}
            aria-expanded={showHistory}
            aria-controls="tpo-announcements-history-list"
          >
            <History size={14} aria-hidden="true" />
            <span>{showHistory ? 'Hide History' : `View History (${totalElements})`}</span>
          </button>
        </div>

        <div id="tpo-announcements-history-list" style={{ display: showHistory ? 'block' : 'none', marginTop: '16px' }} hidden={!showHistory}>

        {loading ? (
          <p className="tpo-announcements-page__empty">Loading announcements...</p>
        ) : announcements.length === 0 ? (
          <p className="tpo-announcements-page__empty">
            No announcements published yet. Use the form above to broadcast your first announcement.
          </p>
        ) : (
          <div className="tpo-announcements-list">
            {announcements.map((item) => (
              <article key={item.id} className="tpo-announcement-card">
                <div className="tpo-announcement-card__top">
                  <span className="tpo-announcement-card__badge">
                    {formatAudienceBadge(item)}
                  </span>
                  <time className="tpo-announcement-card__time">
                    {item.createdAt ? new Date(item.createdAt).toLocaleString() : ''}
                  </time>
                </div>

                <h3 className="tpo-announcement-card__title">{item.title}</h3>
                <p className="tpo-announcement-card__message">{item.message}</p>

                <div className="tpo-announcement-card__footer">
                  <span>Posted by: <strong>{item.createdByName || 'TPO'}</strong></span>
                  <span className="tpo-announcement-card__id">ID #{item.id}</span>
                </div>
              </article>
            ))}
          </div>
        )}

        {totalPages > 1 && (
          <div className="tpo-announcements-page__pagination">
            <button
              type="button"
              onClick={() => loadAnnouncements(page - 1)}
              disabled={page === 0 || loading}
            >
              Previous
            </button>
            <span>
              Page {page + 1} of {totalPages}
            </span>
            <button
              type="button"
              onClick={() => loadAnnouncements(page + 1)}
              disabled={page >= totalPages - 1 || loading}
            >
              Next
            </button>
          </div>
        )}
        </div>
      </section>
    </main>
  );
}
