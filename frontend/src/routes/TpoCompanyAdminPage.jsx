import { useCallback, useEffect, useState } from 'react';
import {
  createTpoCompany,
  fetchTpoCompanies,
  updateTpoCompany,
} from '../api/authApi';
import './TpoCompanyAdminPage.css';

const EMPTY_FORM = {
  name: '',
  website: '',
  sector: '',
  location: '',
};

function toForm(company) {
  return {
    name: company.name ?? '',
    website: company.website ?? '',
    sector: company.sector ?? '',
    location: company.location ?? '',
  };
}

export default function TpoCompanyAdminPage() {
  const [companies, setCompanies] = useState([]);
  const [form, setForm] = useState(EMPTY_FORM);
  const [editingCompanyId, setEditingCompanyId] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadCompanies = useCallback(async () => {
    setLoading(true);
    setError('');

    try {
      const response = await fetchTpoCompanies({ page: 0, size: 100 });
      setCompanies(response.content ?? []);
    } catch (loadError) {
      setError(loadError.message || 'Unable to load companies');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadCompanies();
  }, [loadCompanies]);

  function handleChange(event) {
    const { name, value } = event.target;

    setForm((current) => ({
      ...current,
      [name]: value,
    }));

    setError('');
    setNotice('');
  }

  function resetForm() {
    setForm(EMPTY_FORM);
    setEditingCompanyId(null);
    setError('');
    setNotice('');
  }

  function startEditing(company) {
    setForm(toForm(company));
    setEditingCompanyId(company.id);
    setError('');
    setNotice('');
  }

  async function handleSubmit(event) {
    event.preventDefault();

    const companyData = {
      name: form.name.trim(),
      website: form.website.trim(),
      sector: form.sector.trim(),
      location: form.location.trim(),
    };

    if (!companyData.name) {
      setError('Company name is required');
      return;
    }

    setSaving(true);
    setError('');
    setNotice('');

    try {
      if (editingCompanyId == null) {
        await createTpoCompany(companyData);
        setNotice('Company created successfully.');
      } else {
        await updateTpoCompany(editingCompanyId, companyData);
        setNotice('Company updated successfully.');
      }

      resetForm();
      await loadCompanies();
    } catch (saveError) {
      setError(saveError.message || 'Unable to save company');
    } finally {
      setSaving(false);
    }
  }

  return (
    <main className="tpo-company-page">
      <header className="tpo-company-page__header">
        <div>
          <span className="tpo-company-page__eyebrow">Employer Relations</span>
          <h1>Companies</h1>
          <p>Manage recruiting organizations and company profiles.</p>
        </div>

        <button
          type="button"
          className="tpo-company-page__refresh"
          onClick={loadCompanies}
          disabled={loading}
        >
          {loading ? 'Refreshing...' : 'Refresh'}
        </button>
      </header>

      <section className="tpo-company-page__form-card">
        <h2>{editingCompanyId == null ? 'Add a company' : 'Edit company'}</h2>

        <form onSubmit={handleSubmit} className="tpo-company-form">
          <label>
            Company name
            <input
              name="name"
              value={form.name}
              onChange={handleChange}
              maxLength={200}
              required
            />
          </label>

          <label>
            Website
            <input
              name="website"
              type="url"
              value={form.website}
              onChange={handleChange}
              placeholder="https://company.example"
              maxLength={500}
            />
          </label>

          <label>
            Sector
            <input
              name="sector"
              value={form.sector}
              onChange={handleChange}
              maxLength={120}
              placeholder="Information Technology"
            />
          </label>

          <label>
            Location
            <input
              name="location"
              value={form.location}
              onChange={handleChange}
              maxLength={200}
              placeholder="Kanpur, Uttar Pradesh"
            />
          </label>

          {error && (
            <p className="tpo-company-page__error" role="alert">
              {error}
            </p>
          )}

          {notice && (
            <p className="tpo-company-page__notice" role="status">
              {notice}
            </p>
          )}

          <div className="tpo-company-form__actions">
            <button type="submit" disabled={saving}>
              {saving
                ? 'Saving...'
                : editingCompanyId == null
                  ? 'Add company'
                  : 'Save changes'}
            </button>

            {editingCompanyId != null && (
              <button
                type="button"
                className="tpo-company-form__cancel"
                onClick={resetForm}
                disabled={saving}
              >
                Cancel edit
              </button>
            )}
          </div>
        </form>
      </section>

      <section className="tpo-company-page__list-card">
        <h2>Company list</h2>

        {loading ? (
          <p aria-live="polite">Loading companies...</p>
        ) : companies.length === 0 ? (
          <p>No companies have been added yet.</p>
        ) : (
          <div className="tpo-company-page__table-wrapper">
            <table className="tpo-company-page__table">
              <thead>
                <tr>
                  <th>Company</th>
                  <th>Sector</th>
                  <th>Location</th>
                  <th>Website</th>
                  <th>Action</th>
                </tr>
              </thead>

              <tbody>
                {companies.map((company) => (
                  <tr key={company.id}>
                    <td data-label="Company">
                      <strong>{company.name}</strong>
                    </td>
                    <td data-label="Sector">{company.sector || '—'}</td>
                    <td data-label="Location">{company.location || '—'}</td>
                    <td data-label="Website">
                      {company.website ? (
                        <a
                          href={company.website}
                          target="_blank"
                          rel="noreferrer"
                        >
                          Visit website
                        </a>
                      ) : (
                        '—'
                      )}
                    </td>
                    <td data-label="Action">
                      <button
                        type="button"
                        className="tpo-company-page__edit"
                        onClick={() => startEditing(company)}
                      >
                        Edit
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </main>
  );
}
