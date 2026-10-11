import { useEffect, useState } from 'react';
import {
  fetchStudentResumes,
  fetchStudentResumeDownloadUrl,
  selectActiveStudentResume,
  uploadStudentResume,
} from '../api/authApi';
import './StudentResumesPage.css';

const MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024;

function formatFileSize(sizeBytes) {
  if (sizeBytes < 1024 * 1024) {
    return `${Math.ceil(sizeBytes / 1024)} KB`;
  }

  return `${(sizeBytes / (1024 * 1024)).toFixed(1)} MB`;
}

function formatDate(value) {
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(new Date(value));
}

export default function StudentResumesPage() {
  const [pageData, setPageData] = useState(null);
  const [selectedFile, setSelectedFile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [processingId, setProcessingId] = useState(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  async function loadResumes(page = 0) {
    setLoading(true);
    setError('');

    try {
      const data = await fetchStudentResumes({ page, size: 20 });
      setPageData(data);
    } catch (loadError) {
      setError(loadError.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadResumes();
  }, []);

  function handleFileChange(event) {
    const file = event.target.files?.[0] ?? null;
    setSelectedFile(file);
    setError('');
    setNotice('');
  }

  async function handleUpload(event) {
    event.preventDefault();
    const form = event.currentTarget;

    if (!selectedFile) {
      setError('Choose a PDF resume first.');
      return;
    }

    if (selectedFile.size > MAX_FILE_SIZE_BYTES) {
      setError('Resume must be 5 MB or smaller.');
      return;
    }

    if (
      selectedFile.type !== 'application/pdf'
      || !selectedFile.name.toLowerCase().endsWith('.pdf')
    ) {
      setError('Choose a PDF file.');
      return;
    }

    setUploading(true);
    setError('');
    setNotice('');

    try {
      const uploadedResume = await uploadStudentResume(selectedFile);
      setSelectedFile(null);
      form.reset();
      setNotice(
        `Resume version ${uploadedResume.versionNumber} uploaded and selected as active.`,
      );
      await loadResumes(pageData?.number ?? 0);
    } catch (uploadError) {
      setError(uploadError.message);
    } finally {
      setUploading(false);
    }
  }

  async function handleSelectActive(resumeVersionId) {
    setProcessingId(resumeVersionId);
    setError('');
    setNotice('');

    try {
      await selectActiveStudentResume(resumeVersionId);
      setNotice('Active resume updated.');
      await loadResumes(pageData?.number ?? 0);
    } catch (selectionError) {
      setError(selectionError.message);
    } finally {
      setProcessingId(null);
    }
  }

  async function handleDownload(resumeVersionId) {
    const downloadTab = window.open('about:blank', '_blank');

    if (!downloadTab) {
      setError('Allow pop-ups to open the secure resume download.');
      return;
    }

    downloadTab.opener = null;
    setProcessingId(resumeVersionId);
    setError('');
    setNotice('');

    try {
      const result =
        await fetchStudentResumeDownloadUrl(resumeVersionId);
      downloadTab.location.href = result.downloadUrl;
    } catch (downloadError) {
      downloadTab.close();
      setError(downloadError.message);
    } finally {
      setProcessingId(null);
    }
  }

  return (
    <main className="student-resumes">
      <header className="student-resumes__header">
        <div>
          <p className="student-resumes__eyebrow">PLACEMENT DOCUMENTS</p>
          <h1>My resumes</h1>
          <p>
            Upload a PDF and choose which version should be used for future
            applications.
          </p>
        </div>
      </header>

      <section className="student-resumes__card">
        <h2>Upload a new version</h2>
        <p>
          PDF only. Maximum file size: 5 MB. Previous versions are retained.
        </p>

        <form onSubmit={handleUpload}>
          <label htmlFor="resume-file">Resume PDF</label>
          <input
            id="resume-file"
            name="file"
            type="file"
            accept="application/pdf,.pdf"
            onChange={handleFileChange}
          />

          {selectedFile && (
            <p className="student-resumes__selected-file">
              Selected: {selectedFile.name} ({formatFileSize(selectedFile.size)})
            </p>
          )}

          <button type="submit" disabled={uploading || !selectedFile}>
            {uploading ? 'Uploading…' : 'Upload resume'}
          </button>
        </form>
      </section>

      {error && (
        <p
          className="student-resumes__message student-resumes__message--error"
          role="alert"
        >
          {error}
        </p>
      )}

      {notice && (
        <p
          className="student-resumes__message student-resumes__message--success"
          role="status"
        >
          {notice}
        </p>
      )}

      <section className="student-resumes__card">
        <div className="student-resumes__list-heading">
          <div>
            <h2>Resume versions</h2>
            <p>Your newest upload appears first.</p>
          </div>
        </div>

        {loading && <p aria-live="polite">Loading resume versions…</p>}

        {!loading && pageData?.content?.length === 0 && (
          <p>No resumes uploaded yet.</p>
        )}

        {!loading && pageData?.content?.length > 0 && (
          <ul className="student-resumes__list">
            {pageData.content.map((resume) => (
              <li key={resume.id} className="student-resumes__item">
                <div className="student-resumes__details">
                  <strong>
                    Version {resume.versionNumber}
                    {resume.active && (
                      <span className="student-resumes__badge">Active</span>
                    )}
                  </strong>
                  <span>{resume.originalFileName}</span>
                  <small>
                    {formatFileSize(resume.sizeBytes)} · Uploaded{' '}
                    {formatDate(resume.uploadedAt)}
                  </small>
                </div>

                <div className="student-resumes__actions">
                  {!resume.active && (
                    <button
                      type="button"
                      disabled={processingId === resume.id}
                      onClick={() => handleSelectActive(resume.id)}
                    >
                      {processingId === resume.id
                        ? 'Updating…'
                        : 'Make active'}
                    </button>
                  )}

                  <button
                    type="button"
                    className="student-resumes__secondary-button"
                    disabled={processingId === resume.id}
                    onClick={() => handleDownload(resume.id)}
                  >
                    {processingId === resume.id
                      ? 'Preparing…'
                      : 'Download'}
                  </button>
                </div>
              </li>
            ))}
          </ul>
        )}

        {!loading && pageData && pageData.totalPages > 1 && (
          <div className="student-resumes__pagination">
            <button
              type="button"
              disabled={pageData.first}
              onClick={() => loadResumes(pageData.number - 1)}
            >
              Previous
            </button>
            <span>
              Page {pageData.number + 1} of {pageData.totalPages}
            </span>
            <button
              type="button"
              disabled={pageData.last}
              onClick={() => loadResumes(pageData.number + 1)}
            >
              Next
            </button>
          </div>
        )}
      </section>
    </main>
  );
}
