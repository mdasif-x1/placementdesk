import { useEffect, useState } from 'react';
import {
  FileText,
  UploadCloud,
  CheckCircle2,
  AlertTriangle,
  Download,
  Clock,
  CircleDot,
  ChevronLeft,
  ChevronRight,
} from 'lucide-react';
import {
  fetchStudentResumes,
  fetchStudentResumeDownloadUrl,
  downloadStudentResume,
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
      setError('Please upload a PDF file.');
      return;
    }

    if (selectedFile.size > MAX_FILE_SIZE_BYTES) {
      setError('Your resume exceeds the maximum allowed file size.');
      return;
    }

    if (
      selectedFile.type !== 'application/pdf'
      || !selectedFile.name.toLowerCase().endsWith('.pdf')
    ) {
      setError('Please upload a PDF file.');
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

  async function handleDownload(resumeVersionId, suggestedFileName) {
    if (processingId === resumeVersionId) return;

    setProcessingId(resumeVersionId);
    setError('');
    setNotice('');

    try {
      const fileName =
        suggestedFileName ||
        pageData?.content?.find((r) => r.id === resumeVersionId)?.originalFileName ||
        'resume.pdf';

      await downloadStudentResume(resumeVersionId, fileName);
    } catch (downloadError) {
      setError(downloadError.message || 'Unable to download resume.');
    } finally {
      setProcessingId(null);
    }
  }

  return (
    <main className="student-resumes">
      {/* 1. Executive Header */}
      <header className="student-resumes__header">
        <div>
          <span className="student-resumes__eyebrow">Document Portfolio</span>
          <h1>My Resumes</h1>
          <p>
            Upload and manage resume documents for drive applications.
          </p>
        </div>
      </header>

      {/* 2. Global Feedback Alerts */}
      {error && (
        <div
          className="student-resumes__message student-resumes__message--error"
          role="alert"
        >
          <AlertTriangle size={16} aria-hidden="true" />
          <span>{error}</span>
        </div>
      )}

      {notice && (
        <div
          className="student-resumes__message student-resumes__message--success"
          role="status"
        >
          <CheckCircle2 size={16} aria-hidden="true" />
          <span>{notice}</span>
        </div>
      )}

      {/* 3. Two-Column Workspace */}
      <div className="student-resumes__layout">
        {/* Left Column: Upload New Version */}
        <section className="student-resumes__card student-resumes__upload-card" aria-label="Upload resume">
          <div className="student-resumes__card-header">
            <UploadCloud size={20} className="student-resumes__card-icon" aria-hidden="true" />
            <div>
              <h2>Upload a new version</h2>
              <p>
                PDF only. Maximum file size: 5 MB. Previous versions are retained.
              </p>
            </div>
          </div>

          <form onSubmit={handleUpload} className="student-resumes__form">
            <div className="student-resumes__dropzone">
              <label htmlFor="resume-file" className="student-resumes__file-label">
                <FileText size={24} className="student-resumes__dropzone-icon" aria-hidden="true" />
                <span>Select or drop a PDF file here</span>
                <span className="student-resumes__dropzone-sub">Single file up to 5 MB (.pdf)</span>
              </label>
              <input
                id="resume-file"
                name="file"
                type="file"
                accept="application/pdf,.pdf"
                onChange={handleFileChange}
                className="student-resumes__file-input"
              />
            </div>

            {selectedFile && (
              <div className="student-resumes__selected-file">
                <FileText size={16} aria-hidden="true" />
                <span className="student-resumes__selected-name">{selectedFile.name}</span>
                <span className="student-resumes__selected-size">({formatFileSize(selectedFile.size)})</span>
              </div>
            )}

            <button
              type="submit"
              className="student-resumes__primary-btn"
              disabled={uploading || !selectedFile}
            >
              <UploadCloud size={16} aria-hidden="true" />
              <span>{uploading ? 'Uploading…' : 'Upload resume'}</span>
            </button>
          </form>
        </section>

        {/* Right Column: Versions History */}
        <section className="student-resumes__card student-resumes__list-card" aria-label="Resume versions list">
          <div className="student-resumes__list-heading">
            <div>
              <h2>Resume versions</h2>
              <p>Your newest upload appears first.</p>
            </div>
          </div>

          {loading && (
            <div className="student-resumes__loading" aria-live="polite">
              <Clock size={20} className="spin" aria-hidden="true" />
              <p>Loading resume versions…</p>
            </div>
          )}

          {!loading && pageData?.content?.length === 0 && (
            <div className="student-resumes__empty">
              <FileText size={36} aria-hidden="true" />
              <p>No resumes uploaded yet.</p>
            </div>
          )}

          {!loading && pageData?.content?.length > 0 && (
            <ul className="student-resumes__list">
              {pageData.content.map((resume) => (
                <li key={resume.id} className={`student-resumes__item ${resume.active ? 'student-resumes__item--active' : ''}`}>
                  <div className="student-resumes__details">
                    <div className="student-resumes__title-row">
                      <strong>Version {resume.versionNumber}</strong>
                      {resume.active && (
                        <span className="student-resumes__badge">
                          <CheckCircle2 size={12} aria-hidden="true" /> Active
                        </span>
                      )}
                    </div>
                    <span className="student-resumes__filename">{resume.originalFileName}</span>
                    <small className="student-resumes__meta">
                      {formatFileSize(resume.sizeBytes)} · Uploaded{' '}
                      {formatDate(resume.uploadedAt)}
                    </small>
                  </div>

                  <div className="student-resumes__actions">
                    {!resume.active && (
                      <button
                        type="button"
                        className="student-resumes__action-btn student-resumes__action-btn--make-active"
                        disabled={processingId === resume.id}
                        onClick={() => handleSelectActive(resume.id)}
                      >
                        <CircleDot size={14} aria-hidden="true" />
                        <span>
                          {processingId === resume.id
                            ? 'Updating…'
                            : 'Make active'}
                        </span>
                      </button>
                    )}

                    <button
                      type="button"
                      className="student-resumes__secondary-button"
                      disabled={processingId === resume.id}
                      onClick={() => handleDownload(resume.id, resume.originalFileName)}
                    >
                      <Download size={14} aria-hidden="true" />
                      <span>
                        {processingId === resume.id
                          ? 'Preparing…'
                          : 'Download'}
                      </span>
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
                className="student-resumes__page-btn"
                disabled={pageData.first}
                onClick={() => loadResumes(pageData.number - 1)}
              >
                <ChevronLeft size={14} aria-hidden="true" />
                <span>Previous</span>
              </button>
              <span className="student-resumes__page-info">
                Page {pageData.number + 1} of {pageData.totalPages}
              </span>
              <button
                type="button"
                className="student-resumes__page-btn"
                disabled={pageData.last}
                onClick={() => loadResumes(pageData.number + 1)}
              >
                <span>Next</span>
                <ChevronRight size={14} aria-hidden="true" />
              </button>
            </div>
          )}
        </section>
      </div>
    </main>
  );
}
