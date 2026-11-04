const API_BASE = import.meta.env.VITE_API_BASE_URL?.replace(/\/$/, '');

if (!API_BASE) {
  throw new Error('VITE_API_BASE_URL is not configured');
}


/**
 * Safe read fetch with bounded retry for backend cold starts (T41).
 * Strictly bounds retries (default 2), uses exponential backoff,
 * and ONLY retries GET requests on transient network or 502/503/504 errors.
 * Never retries writes (POST, PUT, DELETE, PATCH).
 */
export async function safeFetchRead(url, options = {}, { maxRetries = 2, delayMs = 300, onRetry } = {}) {
  const method = (options.method || 'GET').toUpperCase();
  if (method !== 'GET') {
    return fetch(url, options);
  }

  let attempt = 0;
  while (true) {
    try {
      const response = await fetch(url, options);
      if (!response.ok && [502, 503, 504].includes(response.status) && attempt < maxRetries) {
        attempt++;
        if (onRetry) onRetry({ attempt, maxRetries, status: response.status });
        await new Promise((resolve) => setTimeout(resolve, delayMs * Math.pow(2, attempt - 1)));
        continue;
      }
      return response;
    } catch (networkError) {
      if (attempt < maxRetries) {
        attempt++;
        if (onRetry) onRetry({ attempt, maxRetries, error: networkError.message });
        await new Promise((resolve) => setTimeout(resolve, delayMs * Math.pow(2, attempt - 1)));
        continue;
      }
      throw new Error('Unable to connect to the server. Please check your internet connection and try again.');
    }
  }
}

export async function readResponse(response, fallbackMessage) {
  const data = await response.json().catch(() => ({}));

  if (!response.ok) {
    const status = response.status;
    const genericPhrases = new Set([
      'bad request',
      'conflict',
      'forbidden',
      'unauthorized',
      'internal server error',
      'not found',
      'method not allowed',
      'payload too large',
      'unsupported media type',
      'unprocessable entity',
      'access denied',
      'access is denied',
      'request failed',
      'error',
      'server error',
      'failed',
    ]);

    let candidate = null;
    if (data.message && typeof data.message === 'string') {
      const trimmed = data.message.trim();
      if (!genericPhrases.has(trimmed.toLowerCase())) {
        candidate = trimmed;
      }
    }
    if (!candidate && data.error && typeof data.error === 'string') {
      const trimmed = data.error.trim();
      if (!genericPhrases.has(trimmed.toLowerCase())) {
        candidate = trimmed;
      }
    }

    // Sanitize any raw technical leaks (SQL exceptions, stack traces, class names, hibernate, syntax errors)
    if (
      candidate &&
      (candidate.includes('Exception') ||
        candidate.includes('SQL') ||
        candidate.includes('Hibernate') ||
        candidate.includes('org.springframework') ||
        candidate.includes('SyntaxError') ||
        candidate.includes('NullPointer') ||
        candidate.includes('at com.placementdesk') ||
        candidate.includes('nested exception is'))
    ) {
      candidate = null;
    }

    let finalMessage = candidate;

    if (!finalMessage) {
      switch (status) {
        case 400:
          finalMessage = fallbackMessage || 'Please check your information and try again.';
          break;
        case 401:
          finalMessage = 'Your session has expired. Please log in again.';
          break;
        case 403:
          finalMessage = "You don't have permission to perform this action.";
          break;
        case 404:
          finalMessage = fallbackMessage || 'The requested information could not be found.';
          break;
        case 409:
          finalMessage = fallbackMessage || 'A conflict occurred with the current state of this item.';
          break;
        case 413:
          finalMessage = 'Your resume exceeds the maximum allowed file size.';
          break;
        case 415:
          finalMessage = 'This file format is not supported. Please upload a PDF file.';
          break;
        case 422:
          finalMessage = fallbackMessage || 'The request could not be processed. Please check your data and try again.';
          break;
        case 500:
        case 502:
        case 503:
        case 504:
          finalMessage = fallbackMessage || 'Something went wrong on our side. Please try again later.';
          break;
        default:
          finalMessage = fallbackMessage || 'An unexpected error occurred. Please try again.';
      }
    }

    const err = new Error(finalMessage);
    err.status = status;
    err.data = data;
    throw err;
  }

  return data;
}

export async function registerStudent(formData) {
  const response = await fetch(`${API_BASE}/api/auth/register`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(formData),
  });

  return readResponse(response, 'Registration failed');
}

export async function loginUser(credentials) {
  const response = await fetch(`${API_BASE}/api/auth/login`, {
    method: 'POST',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(credentials),
  });

  return readResponse(response, 'Login failed');
}

export async function logoutUser() {
  await fetch(`${API_BASE}/api/auth/logout`, {
    method: 'POST',
    credentials: 'include',
  });
}

export async function fetchCurrentUser() {
  const response = await fetch(`${API_BASE}/api/auth/me`, {
    credentials: 'include',
  });

  if (!response.ok) {
    return null;
  }

  return response.json();
}

export async function fetchStudentAccounts({
  state = 'all',
  page = 0,
  size = 20,
} = {}) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  });

  if (state !== 'all') {
    params.set('state', state);
  }

  const response = await fetch(
    `${API_BASE}/api/admin/students?${params.toString()}`,
    {
      credentials: 'include',
    },
  );

  return readResponse(response, 'Unable to load student accounts');
}

export async function fetchTpoStudentDetails(
  studentId,
  { resumePage = 0, resumeSize = 20 } = {},
) {
  const params = new URLSearchParams({
    resumePage: String(resumePage),
    resumeSize: String(resumeSize),
  });

  const response = await fetch(
    `${API_BASE}/api/admin/students/${studentId}/profile?${params.toString()}`,
    { credentials: 'include' },
  );

  return readResponse(response, 'Unable to load student details');
}

export async function approveStudent(studentId, reason) {
  return changeStudentState(
    studentId,
    'approve',
    reason,
    'Unable to approve student',
  );
}

export async function deactivateStudent(studentId, reason) {
  return changeStudentState(
    studentId,
    'deactivate',
    reason,
    'Unable to deactivate student',
  );
}

export async function reactivateStudent(studentId, reason) {
  return changeStudentState(
    studentId,
    'reactivate',
    reason,
    'Unable to reactivate student',
  );
}

async function changeStudentState(
  studentId,
  action,
  reason,
  fallbackMessage,
) {
  const response = await fetch(
    `${API_BASE}/api/admin/students/${studentId}/${action}`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ reason }),
    },
  );

  return readResponse(response, fallbackMessage);
}

export async function requestPasswordReset(email) {
  const response = await fetch(
    `${API_BASE}/api/auth/password-reset/request`,
    {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email }),
    },
  );

  return readResponse(response, 'Failed to request password reset');
}

export async function confirmPasswordReset(resetData) {
  const response = await fetch(
    `${API_BASE}/api/auth/password-reset/confirm`,
    {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(resetData),
    },
  );

  return readResponse(response, 'Password reset failed');
}

export async function fetchStudentProfile() {
  const response = await fetch(`${API_BASE}/api/student/profile`, {
    credentials: 'include',
  });

  return readResponse(response, 'Unable to load your profile');
}

export async function saveStudentProfileDraft(profile) {
  const response = await fetch(`${API_BASE}/api/student/profile/draft`, {
    method: 'PUT',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(profile),
  });

  return readResponse(response, 'Unable to save your profile');
}

export async function submitStudentProfile() {
  const response = await fetch(`${API_BASE}/api/student/profile/submit`, {
    method: 'POST',
    credentials: 'include',
  });

  return readResponse(response, 'Unable to submit your profile');
}

export async function fetchMyAcademicRecord() {
  const response = await fetch(`${API_BASE}/api/student/academics`, {
    credentials: 'include',
  });

  if (response.status === 404) {
    return null;
  }

  return readResponse(response, 'Unable to load academic record');
}

export async function submitAcademicRecord(formData) {
  const response = await fetch(`${API_BASE}/api/student/academics`, {
    method: 'POST',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(formData),
  });

  return readResponse(response, 'Unable to submit academic record');
}

export async function fetchPendingAcademicRecords({
  page = 0,
  size = 20,
} = {}) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  });

  const response = await fetch(
    `${API_BASE}/api/admin/academics/pending?${params.toString()}`,
    { credentials: 'include' },
  );

  return readResponse(response, 'Unable to load academic review queue');
}

export async function approveAcademicRecord(
  recordId,
  expectedSubmissionVersion,
) {
  const response = await fetch(
    `${API_BASE}/api/admin/academics/${recordId}/approve`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ expectedSubmissionVersion }),
    },
  );

  return readResponse(response, 'Unable to approve academic record');
}

export async function rejectAcademicRecord(
  recordId,
  expectedSubmissionVersion,
  reason,
) {
  const response = await fetch(
    `${API_BASE}/api/admin/academics/${recordId}/reject`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ expectedSubmissionVersion, reason }),
    },
  );

  return readResponse(response, 'Unable to reject academic record');
}

export async function requestAcademicCorrection(correctionData) {
  const response = await fetch(
    `${API_BASE}/api/student/academics/corrections`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(correctionData),
    },
  );

  return readResponse(response, 'Unable to submit academic correction');
}

export async function fetchMyAcademicCorrectionHistory({
  page = 0,
  size = 20,
} = {}) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  });

  const response = await fetch(
    `${API_BASE}/api/student/academics/corrections/history?${params.toString()}`,
    { credentials: 'include' },
  );

  return readResponse(response, 'Unable to load correction history');
}

export async function fetchPendingAcademicCorrections({
  page = 0,
  size = 20,
} = {}) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  });

  const response = await fetch(
    `${API_BASE}/api/admin/academics/corrections/pending?${params.toString()}`,
    { credentials: 'include' },
  );

  return readResponse(response, 'Unable to load academic correction queue');
}

export async function approveAcademicCorrection(
  correctionRequestId,
  expectedLockVersion,
) {
  const response = await fetch(
    `${API_BASE}/api/admin/academics/corrections/${correctionRequestId}/approve`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ expectedLockVersion }),
    },
  );

  return readResponse(response, 'Unable to approve academic correction');
}

export async function rejectAcademicCorrection(
  correctionRequestId,
  expectedLockVersion,
  decisionReason,
) {
  const response = await fetch(
    `${API_BASE}/api/admin/academics/corrections/${correctionRequestId}/reject`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ expectedLockVersion, decisionReason }),
    },
  );

  return readResponse(response, 'Unable to reject academic correction');
}

export async function fetchStudentResumes({
  page = 0,
  size = 20,
} = {}) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  });

  const response = await fetch(
    `${API_BASE}/api/student/resumes?${params.toString()}`,
    { credentials: 'include' },
  );

  return readResponse(response, 'Unable to load your resumes');
}

export async function uploadStudentResume(file) {
  const formData = new FormData();
  formData.append('file', file);

  const response = await fetch(`${API_BASE}/api/student/resumes`, {
    method: 'POST',
    credentials: 'include',
    body: formData,
  });

  return readResponse(response, "We couldn't upload your resume right now. Please try again.");
}

export async function selectActiveStudentResume(resumeVersionId) {
  const response = await fetch(
    `${API_BASE}/api/student/resumes/${resumeVersionId}/active`,
    {
      method: 'PUT',
      credentials: 'include',
    },
  );

  return readResponse(response, 'Unable to select the active resume');
}

export async function fetchStudentResumeDownloadUrl(resumeVersionId) {
  const response = await fetch(
    `${API_BASE}/api/student/resumes/${resumeVersionId}/download`,
    { credentials: 'include' },
  );

  return readResponse(response, 'Unable to create a resume download link');
}

export async function downloadStudentResume(resumeVersionId, suggestedFileName) {
  const result = await fetchStudentResumeDownloadUrl(resumeVersionId);
  const downloadUrl = result?.downloadUrl;
  if (!downloadUrl) {
    throw new Error('Unable to create a resume download link');
  }

  const fileName = suggestedFileName || 'resume.pdf';

  if (typeof window === 'undefined' || typeof document === 'undefined') {
    return { downloadUrl, fileName };
  }

  // 1. Primary method: Fetch as blob to guarantee same-origin download with exact filename
  try {
    const fileResponse = await fetch(downloadUrl);
    if (fileResponse.ok) {
      const blob = await fileResponse.blob();
      const objectUrl = window.URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = objectUrl;
      a.download = fileName;
      document.body.appendChild(a);
      a.click();
      a.remove();
      setTimeout(() => { try { window?.URL?.revokeObjectURL(objectUrl); } catch {} }, 1000);
      return { downloadUrl, fileName };
    }
  } catch {
    // Cross-origin fetch blocked or failed; fall through to direct anchor trigger
  }

  // 2. Fallback method: Direct anchor trigger with download query parameter
  let targetUrl = downloadUrl;
  if (fileName && !targetUrl.includes('download=')) {
    const separator = targetUrl.includes('?') ? '&' : '?';
    targetUrl = `${targetUrl}${separator}download=${encodeURIComponent(fileName)}`;
  }
  const a = document.createElement('a');
  a.href = targetUrl;
  a.download = fileName;
  a.rel = 'noopener noreferrer';
  document.body.appendChild(a);
  a.click();
  a.remove();
  return { downloadUrl, fileName };
}

export async function fetchTpoCompanies({
  page = 0,
  size = 100,
} = {}) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  });

  const response = await fetch(
    `${API_BASE}/api/tpo/companies?${params.toString()}`,
    { credentials: 'include' },
  );

  return readResponse(response, 'Unable to load companies');
}

export async function createTpoCompany(company) {
  const response = await fetch(`${API_BASE}/api/tpo/companies`, {
    method: 'POST',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(company),
  });

  return readResponse(response, 'Unable to create company');
}

export async function updateTpoCompany(companyId, company) {
  const response = await fetch(
    `${API_BASE}/api/tpo/companies/${companyId}`,
    {
      method: 'PUT',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(company),
    },
  );

  return readResponse(response, 'Unable to update company');
}

export async function fetchTpoDriveDrafts({
  companyId,
  search = '',
  page = 0,
  size = 20,
} = {}) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  });

  if (companyId != null) {
    params.set('companyId', String(companyId));
  }

  if (search.trim()) {
    params.set('search', search.trim());
  }

  const response = await fetch(
    `${API_BASE}/api/tpo/drive-drafts?${params.toString()}`,
    { credentials: 'include' },
  );

  return readResponse(response, 'Unable to load drive drafts');
}

export async function fetchTpoDriveDraft(draftId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drive-drafts/${draftId}`,
    { credentials: 'include' },
  );

  return readResponse(response, 'Unable to load drive draft');
}

export async function createTpoDriveDraft(draft) {
  const response = await fetch(`${API_BASE}/api/tpo/drive-drafts`, {
    method: 'POST',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(draft),
  });

  return readResponse(response, 'Unable to save drive draft');
}

export async function updateTpoDriveDraft(draftId, draft) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drive-drafts/${draftId}`,
    {
      method: 'PUT',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(draft),
    },
  );

  return readResponse(response, 'Unable to update drive draft');
}


export async function fetchTpoLifecycleDrives({
  status,
  search = '',
  page = 0,
  size = 20,
} = {}) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  });

  if (status) {
    params.set('status', status);
  }

  if (search.trim()) {
    params.set('search', search.trim());
  }

  const response = await fetch(
    `${API_BASE}/api/tpo/drives?${params.toString()}`,
    { credentials: 'include' },
  );

  return readResponse(response, 'Unable to load lifecycle drives');
}

export async function fetchTpoDriveLifecycleHistory(driveId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/history`,
    { credentials: 'include' },
  );

  return readResponse(response, 'Unable to load drive lifecycle history');
}

export async function publishTpoDrive(driveId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/publish`,
    {
      method: 'POST',
      credentials: 'include',
    },
  );

  return readResponse(response, 'Unable to publish drive');
}

export async function closeTpoDrive(driveId, reason) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/close`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ reason }),
    },
  );

  return readResponse(response, 'Unable to close drive');
}

export async function cancelTpoDrive(driveId, reason) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/cancel`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ reason }),
    },
  );

  return readResponse(response, 'Unable to cancel drive');
}

export async function startTpoDrive(driveId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/start`,
    {
      method: 'POST',
      credentials: 'include',
    },
  );

  return readResponse(response, 'Unable to start drive');
}

export async function completeTpoDrive(driveId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/complete`,
    {
      method: 'POST',
      credentials: 'include',
    },
  );

  return readResponse(response, 'Unable to complete drive');
}

export async function extendTpoDriveDeadline(driveId, newDeadline, reason) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/extend-deadline`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ newDeadline, reason }),
    },
  );

  return readResponse(response, 'Unable to extend drive deadline');
}


export async function fetchStudentAvailableDrives({
  search = '',
  branch = '',
  batch = '',
  status = '',
  page = 0,
  size = 10,
} = {}) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  });

  if (search.trim()) {
    params.set('search', search.trim());
  }

  if (branch.trim()) {
    params.set('branch', branch.trim());
  }

  if (batch.trim()) {
    params.set('batch', batch.trim());
  }

  if (status.trim()) {
    params.set('status', status.trim());
  }

  const response = await fetch(
    `${API_BASE}/api/student/drives?${params.toString()}`,
    { credentials: 'include' },
  );

  return readResponse(response, 'Unable to load available drives');
}

export async function fetchDriveEligibility(driveId) {
  const response = await fetch(
    `${API_BASE}/api/student/drives/${driveId}/eligibility`,
    { credentials: 'include' },
  );

  return readResponse(response, 'Unable to check drive eligibility');
}

export async function applyToStudentDrive(driveId) {
  const response = await fetch(
    `${API_BASE}/api/student/drives/${driveId}/applications`,
    {
      method: 'POST',
      credentials: 'include',
    },
  );

  return readResponse(response, 'Unable to submit drive application');
}

export async function fetchStudentApplications() {
  const response = await fetch(`${API_BASE}/api/student/applications`, {
    credentials: 'include',
  });

  return readResponse(response, 'Unable to load applications');
}

export async function fetchApplicationTimeline(applicationId) {
  const response = await fetch(
    `${API_BASE}/api/student/applications/${applicationId}/timeline`,
    { credentials: 'include' },
  );

  return readResponse(response, 'Unable to load application timeline');
}

export async function withdrawApplication(applicationId, reason) {
  const response = await fetch(
    `${API_BASE}/api/student/applications/${applicationId}/withdraw`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ reason: reason || null }),
    },
  );

  return readResponse(response, 'Unable to withdraw application');
}

export async function fetchTpoApplicationTimeline(applicationId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/applications/${applicationId}/timeline`,
    { credentials: 'include' },
  );

  return readResponse(response, 'Unable to load audit timeline');
}

export async function fetchDriveApplicants({
  driveId,
  branch = '',
  status = '',
  search = '',
  eligibilityReason = '',
  page = 0,
  size = 20,
}) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  });

  if (branch.trim()) params.set('branch', branch.trim());
  if (status.trim()) params.set('status', status.trim());
  if (search.trim()) params.set('search', search.trim());
  if (eligibilityReason && eligibilityReason.trim()) {
    params.set('eligibilityReason', eligibilityReason.trim());
  }

  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/applicants?${params.toString()}`,
    { credentials: 'include' },
  );

  return readResponse(response, 'Unable to load applicants');
}

export async function downloadDriveApplicantsCsv({
  driveId,
  branch = '',
  status = '',
  search = '',
  eligibilityReason = '',
}) {
  const params = new URLSearchParams();
  if (branch.trim()) params.set('branch', branch.trim());
  if (status.trim()) params.set('status', status.trim());
  if (search.trim()) params.set('search', search.trim());
  if (eligibilityReason && eligibilityReason.trim()) {
    params.set('eligibilityReason', eligibilityReason.trim());
  }

  const query = params.toString() ? `?${params.toString()}` : '';
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/applicants/export${query}`,
    { credentials: 'include' },
  );

  if (!response.ok) {
    throw new Error('Failed to export applicants CSV');
  }

  const blob = await response.blob();
  const url = window.URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = `applicants-drive-${driveId}.csv`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  window.URL.revokeObjectURL(url);
}

export async function fetchMyNotifications({ page = 0, size = 20 } = {}) {
  const response = await fetch(
    `${API_BASE}/api/notifications?page=${page}&size=${size}`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Failed to fetch notifications');
}

export async function fetchUnreadNotificationCount() {
  const response = await fetch(
    `${API_BASE}/api/notifications/unread-count`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Failed to fetch unread notification count');
}

export async function markNotificationAsRead(id) {
  const response = await fetch(
    `${API_BASE}/api/notifications/${id}/read`,
    {
      method: 'POST',
      credentials: 'include',
    },
  );
  if (!response.ok) {
    throw new Error('Failed to mark notification as read');
  }
}

export async function markNotificationAsAcknowledged(id) {
  const response = await fetch(
    `${API_BASE}/api/notifications/${id}/acknowledge`,
    {
      method: 'POST',
      credentials: 'include',
    },
  );
  if (!response.ok) {
    throw new Error('Failed to acknowledge notification');
  }
}

export async function fetchMyAnnouncements({ page = 0, size = 20 } = {}) {
  const response = await fetch(
    `${API_BASE}/api/notifications/announcements?page=${page}&size=${size}`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Failed to fetch announcements');
}

export async function createAnnouncement(payload) {
  const response = await fetch(
    `${API_BASE}/api/tpo/announcements`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    },
  );
  return readResponse(response, 'Failed to create announcement');
}

export async function fetchTpoAnnouncements({ page = 0, size = 20 } = {}) {
  const response = await fetch(
    `${API_BASE}/api/tpo/announcements?page=${page}&size=${size}`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Failed to fetch announcements');
}

export async function fetchFailedJobs({ jobType = '', page = 0, size = 20 } = {}) {
  const params = new URLSearchParams();
  if (jobType) params.set('jobType', jobType);
  params.set('page', page);
  params.set('size', size);

  const response = await fetch(
    `${API_BASE}/api/tpo/jobs/failed?${params.toString()}`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Failed to fetch failed jobs');
}

export async function fetchDriveRounds(driveId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/rounds`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Unable to load drive rounds');
}

export async function createDriveRound(driveId, payload) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/rounds`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    },
  );
  return readResponse(response, 'Unable to create round');
}

export async function updateDriveRound(driveId, roundId, payload) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/rounds/${roundId}`,
    {
      method: 'PUT',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    },
  );
  return readResponse(response, 'Unable to update round');
}

export async function deleteDriveRound(driveId, roundId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/rounds/${roundId}`,
    {
      method: 'DELETE',
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to delete round');
}

export async function fetchRoundParticipants(driveId, roundId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/rounds/${roundId}/participants`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Unable to load round participants');
}

export async function recordRoundResults(driveId, roundId, results) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/rounds/${roundId}/results`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(results),
    },
  );
  return readResponse(response, 'Unable to save round results');
}

export async function publishRoundResults(driveId, roundId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/rounds/${roundId}/publish`,
    {
      method: 'POST',
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to publish round results');
}

export async function fetchRoundPreview(driveId, roundId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/rounds/${roundId}/preview`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Unable to load round preview');
}

export async function uploadRoundResultsCsv(driveId, roundId, file) {
  const formData = new FormData();
  formData.append('file', file);

  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/rounds/${roundId}/results/csv/upload`,
    {
      method: 'POST',
      credentials: 'include',
      body: formData,
    },
  );
  return readResponse(response, 'Unable to upload and stage CSV results');
}

export function getRoundResultsCsvTemplateUrl(driveId, roundId) {
  return `${API_BASE}/api/tpo/drives/${driveId}/rounds/${roundId}/results/csv/template`;
}

export async function fetchStagingBatch(driveId, roundId, batchId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/rounds/${roundId}/results/csv/batches/${batchId}`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Unable to load staging batch details');
}

export async function fetchStagingBatches(driveId, roundId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/rounds/${roundId}/results/csv/batches`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Unable to load staging batches');
}

export function getStagingBatchErrorsCsvUrl(driveId, roundId, batchId) {
  return `${API_BASE}/api/tpo/drives/${driveId}/rounds/${roundId}/results/csv/batches/${batchId}/errors/csv`;
}

export async function publishStagedResultsBatch(driveId, roundId, batchId, batchVersion, roundVersion) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/rounds/${roundId}/results/csv/batches/${batchId}/publish`,
    {
      method: 'POST',
      credentials: 'include',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        batchVersion: batchVersion ?? 0,
        roundVersion: roundVersion ?? null,
      }),
    },
  );
  return readResponse(response, 'Unable to publish staged CSV results');
}

// Day 17 (T33): Result Corrections and Version History
export async function correctRoundResult(driveId, roundId, resultId, payload) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/rounds/${roundId}/results/${resultId}/correct`,
    {
      method: 'POST',
      credentials: 'include',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify(payload),
    },
  );
  return readResponse(response, 'Unable to submit result correction');
}

export async function fetchResultCorrections(driveId, roundId, resultId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/rounds/${roundId}/results/${resultId}/corrections`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Unable to load result correction history');
}

// Day 17 (T34): Result Reliability, Reconciliation and Review Queue
export async function fetchReviewQueue(driveId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/review-queue`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Unable to load review work queue');
}

export async function resolveReviewItem(driveId, itemId, payload) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/review-queue/${itemId}/resolve`,
    {
      method: 'POST',
      credentials: 'include',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify(payload),
    },
  );
  return readResponse(response, 'Unable to resolve review work item');
}

export async function triggerReconciliation(driveId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/drives/${driveId}/review-queue/reconcile`,
    {
      method: 'POST',
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to run reconciliation scan');
}

// Day 18 (T35): Scheduling Resource Model (Rooms, Panels, Members, Availability)
export async function fetchRooms({ activeOnly = false } = {}) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/rooms?activeOnly=${activeOnly}`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Unable to load rooms');
}

export async function createRoom(payload) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/rooms`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    },
  );
  return readResponse(response, 'Unable to create room');
}

export async function updateRoom(roomId, payload) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/rooms/${roomId}`,
    {
      method: 'PUT',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    },
  );
  return readResponse(response, 'Unable to update room');
}

export async function toggleRoomStatus(roomId, active) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/rooms/${roomId}/status`,
    {
      method: 'PATCH',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ active }),
    },
  );
  return readResponse(response, 'Unable to update room status');
}

export async function fetchPanels({ driveId, roundId, activeOnly = false } = {}) {
  const params = new URLSearchParams();
  if (driveId) params.set('driveId', driveId);
  if (roundId) params.set('roundId', roundId);
  if (activeOnly) params.set('activeOnly', 'true');

  const query = params.toString() ? `?${params.toString()}` : '';
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/panels${query}`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Unable to load interview panels');
}

export async function fetchPanel(panelId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/panels/${panelId}`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Unable to load panel details');
}

export async function createPanel(payload) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/panels`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    },
  );
  return readResponse(response, 'Unable to create interview panel');
}

export async function updatePanel(panelId, payload) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/panels/${panelId}`,
    {
      method: 'PUT',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    },
  );
  return readResponse(response, 'Unable to update interview panel');
}

export async function togglePanelStatus(panelId, active) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/panels/${panelId}/status`,
    {
      method: 'PATCH',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ active }),
    },
  );
  return readResponse(response, 'Unable to update panel status');
}

export async function addPanelMember(panelId, payload) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/panels/${panelId}/members`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    },
  );
  return readResponse(response, 'Unable to assign interviewer to panel');
}

export async function fetchPanelMembers(panelId, { activeOnly = false } = {}) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/panels/${panelId}/members?activeOnly=${activeOnly}`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Unable to load panel interviewers');
}

export async function updatePanelMember(memberId, payload) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/members/${memberId}`,
    {
      method: 'PUT',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    },
  );
  return readResponse(response, 'Unable to update panel member');
}

export async function togglePanelMemberStatus(memberId, active) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/members/${memberId}/status`,
    {
      method: 'PATCH',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ active }),
    },
  );
  return readResponse(response, 'Unable to update panel member status');
}

export async function addAvailabilitySlot(memberId, payload) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/members/${memberId}/availability`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    },
  );
  return readResponse(response, 'Unable to save availability slot');
}

export async function fetchMemberAvailabilitySlots(memberId, { activeOnly = false, startDate, endDate } = {}) {
  const params = new URLSearchParams();
  if (activeOnly) params.set('activeOnly', 'true');
  if (startDate) params.set('startDate', startDate);
  if (endDate) params.set('endDate', endDate);

  const query = params.toString() ? `?${params.toString()}` : '';
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/members/${memberId}/availability${query}`,
    { credentials: 'include' },
  );
  return readResponse(response, 'Unable to load member availability slots');
}

export async function updateAvailabilitySlot(slotId, payload) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/availability/${slotId}`,
    {
      method: 'PUT',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    },
  );
  return readResponse(response, 'Unable to update availability slot');
}

export async function toggleAvailabilitySlotStatus(slotId, active) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/availability/${slotId}/status`,
    {
      method: 'PATCH',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ active }),
    },
  );
  return readResponse(response, 'Unable to update availability slot status');
}

export async function createAllocation(payload) {
  const response = await fetch(`${API_BASE}/api/tpo/scheduling/allocations`, {
    method: 'POST',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });
  return readResponse(response, 'Unable to create interview allocation');
}

export async function checkAllocationConflict(payload) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/allocations/check-conflict`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    },
  );
  return readResponse(response, 'Unable to check allocation conflicts');
}

export async function fetchRoundAllocations(roundId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/rounds/${roundId}/allocations`,
    {
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to load round allocations');
}

export async function fetchDriveAllocations(driveId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/drives/${driveId}/allocations`,
    {
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to load drive allocations');
}

export async function fetchAllocation(allocationId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/allocations/${allocationId}`,
    {
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to load allocation details');
}

export async function updateAllocation(allocationId, payload) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/allocations/${allocationId}`,
    {
      method: 'PUT',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    },
  );
  return readResponse(response, 'Unable to update allocation');
}

export async function cancelAllocation(allocationId, reason) {
  const query = reason ? `?reason=${encodeURIComponent(reason)}` : '';
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/allocations/${allocationId}/cancel${query}`,
    {
      method: 'POST',
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to cancel allocation');
}

export async function fetchScheduleQueue(roundId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/rounds/${roundId}/queue`,
    {
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to load scheduling queue');
}

export async function generateScheduleProposal(roundId, payload) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/rounds/${roundId}/proposals/generate`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    },
  );
  return readResponse(response, 'Unable to generate schedule proposal');
}

export async function fetchRoundProposals(roundId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/rounds/${roundId}/proposals`,
    {
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to load round proposals');
}

export async function acceptProposal(allocationId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/proposals/${allocationId}/accept`,
    {
      method: 'POST',
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to accept proposal');
}

export async function rejectProposal(allocationId, reason) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/proposals/${allocationId}/reject`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ reason }),
    },
  );
  return readResponse(response, 'Unable to reject proposal');
}

export async function acceptAllProposals(roundId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/rounds/${roundId}/proposals/accept-all`,
    {
      method: 'POST',
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to accept all proposals');
}

export async function clearProposals(roundId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/rounds/${roundId}/proposals`,
    {
      method: 'DELETE',
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to clear proposals');
}

export async function fetchStudentPublishedSchedules() {
  const response = await fetch(
    `${API_BASE}/api/student/schedules`,
    {
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to load interview schedules');
}

// =========================================================================
// DAY 20: PUBLICATION, RESCHEDULING & HISTORY (T39 + T40)
// =========================================================================

export async function publishRoundSchedule(roundId, notes = '') {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/rounds/${roundId}/publish`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ notes }),
    },
  );
  return readResponse(response, 'Unable to publish schedule');
}

export async function rescheduleAllocation(id, { newStartTime, newEndTime, newRoomId, newPanelMemberId, reason, notes }) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/allocations/${id}/reschedule`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ newStartTime, newEndTime, newRoomId, newPanelMemberId, reason, notes }),
    },
  );
  return readResponse(response, 'Unable to reschedule interview');
}

export async function cancelAllocationWithReason(id, reason) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/allocations/${id}/cancel`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ reason }),
    },
  );
  return readResponse(response, 'Unable to cancel interview allocation');
}

export async function fetchAllocationHistory(id) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/allocations/${id}/history`,
    {
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to load allocation history');
}

export async function fetchPublishedScheduleVersions(roundId) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/rounds/${roundId}/versions`,
    {
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to load published schedule versions');
}

export async function acknowledgeStudentSchedule(allocationId) {
  const response = await fetch(
    `${API_BASE}/api/student/schedules/${allocationId}/acknowledge`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
    },
  );
  return readResponse(response, 'Unable to acknowledge interview schedule');
}

export async function fetchStudentScheduleHistory(allocationId) {
  const response = await fetch(
    `${API_BASE}/api/student/schedules/${allocationId}/history`,
    {
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to load schedule history');
}

// =========================================================================
// DAY 21: STUDENT CALENDAR (.ICS) & PLACEMENT-DAY BOARD (T41 + T42)
// =========================================================================

export function getScheduleIcsUrl(allocationId) {
  return `${API_BASE}/api/student/schedules/${allocationId}/calendar.ics`;
}

export function getAllSchedulesIcsUrl() {
  return `${API_BASE}/api/student/schedules/calendar.ics`;
}

export async function downloadScheduleIcs(allocationId) {
  const response = await safeFetchRead(getScheduleIcsUrl(allocationId), {
    credentials: 'include',
  });
  if (!response.ok) {
    const data = await response.json().catch(() => ({}));
    throw new Error(data.message || data.error || 'Failed to download calendar event');
  }
  const blob = await response.blob();
  const url = window.URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = `interview-${allocationId}.ics`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  window.URL.revokeObjectURL(url);
}

export async function downloadAllSchedulesIcs() {
  const response = await safeFetchRead(getAllSchedulesIcsUrl(), {
    credentials: 'include',
  });
  if (!response.ok) {
    const data = await response.json().catch(() => ({}));
    throw new Error(data.message || data.error || 'Failed to download calendar events');
  }
  const blob = await response.blob();
  const url = window.URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = 'placement-interviews.ics';
  document.body.appendChild(a);
  a.click();
  a.remove();
  window.URL.revokeObjectURL(url);
}

export async function fetchPlacementBoard(roundId, { panelId, roomId } = {}) {
  const params = new URLSearchParams();
  if (panelId) params.set('panelId', String(panelId));
  if (roomId) params.set('roomId', String(roomId));

  const qs = params.toString() ? `?${params.toString()}` : '';
  const response = await fetch(
    `${API_BASE}/api/tpo/placement-day/rounds/${roundId}/board${qs}`,
    {
      credentials: 'include',
    },
  );
  return readResponse(response, 'Unable to load placement-day board');
}

export async function transitionInterviewSession(sessionId, action, notes = '') {
  const response = await fetch(
    `${API_BASE}/api/tpo/placement-day/sessions/${sessionId}/transition`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action, notes }),
    },
  );
  return readResponse(response, 'Failed to update interview session state');
}

export async function checkInSession(sessionId, notes = '') {
  const response = await fetch(
    `${API_BASE}/api/tpo/placement-day/sessions/${sessionId}/check-in`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action: 'CHECK_IN', notes }),
    },
  );
  return readResponse(response, 'Unable to check in student');
}

export async function waitSession(sessionId, notes = '') {
  const response = await fetch(
    `${API_BASE}/api/tpo/placement-day/sessions/${sessionId}/wait`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action: 'WAIT', notes }),
    },
  );
  return readResponse(response, 'Unable to call student to waiting area');
}

export async function startSession(sessionId, notes = '') {
  const response = await fetch(
    `${API_BASE}/api/tpo/placement-day/sessions/${sessionId}/start`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action: 'START', notes }),
    },
  );
  return readResponse(response, 'Unable to start interview');
}

export async function completeSession(sessionId, notes = '') {
  const response = await fetch(
    `${API_BASE}/api/tpo/placement-day/sessions/${sessionId}/complete`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action: 'COMPLETE', notes }),
    },
  );
  return readResponse(response, 'Unable to complete interview');
}

export async function markSessionAbsent(sessionId, notes = '') {
  const response = await fetch(
    `${API_BASE}/api/tpo/placement-day/sessions/${sessionId}/mark-absent`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action: 'MARK_ABSENT', notes }),
    },
  );
  return readResponse(response, 'Unable to mark student absent');
}

export async function reCheckInSession(sessionId, notes = '') {
  const response = await fetch(
    `${API_BASE}/api/tpo/placement-day/sessions/${sessionId}/re-check-in`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action: 'RE_CHECK_IN', notes }),
    },
  );
  return readResponse(response, 'Unable to re-check in student');
}

// =========================================================================
// DAY 22: SCHEDULING RELIABILITY, RECONCILIATION & LIVE UPDATES (T43 + T44)
// =========================================================================

export function getBoardEventsUrl(roundId) {
  return `${API_BASE}/api/tpo/placement-day/rounds/${roundId}/events`;
}

export function getStudentEventsUrl() {
  return `${API_BASE}/api/student/schedules/events`;
}

export async function fetchReconciliationIssues(status = 'ALL', page = 0, size = 20) {
  const params = new URLSearchParams({
    status,
    page: String(page),
    size: String(size),
  });

  return safeFetchRead(
    `${API_BASE}/api/tpo/scheduling/reconciliation/issues?${params.toString()}`,
    { credentials: 'include' }
  );
}

export async function triggerReconciliationScan(staleThresholdMinutes = 90) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/reconciliation/run?staleThresholdMinutes=${staleThresholdMinutes}`,
    {
      method: 'POST',
      credentials: 'include',
    }
  );
  return readResponse(response, 'Unable to run reconciliation scan');
}

export async function resolveReconciliationIssue(issueId, action, notes) {
  const response = await fetch(
    `${API_BASE}/api/tpo/scheduling/reconciliation/issues/${issueId}/resolve`,
    {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action, notes }),
    }
  );
  return readResponse(response, 'Unable to resolve reconciliation issue');
}

// =========================================================================
// DAY 23: PLACEMENT OFFERS, REVISIONS & STUDENT RESPONSES (T45 + T46)
// =========================================================================

export async function fetchSelectedCandidates(driveId) {
  return safeFetchRead(
    `${API_BASE}/api/tpo/offers/drives/${driveId}/selected-candidates`,
    { credentials: 'include' }
  );
}

export async function issuePlacementOffer(offerData) {
  const payload = {
    driveId: offerData.driveId,
    studentId: offerData.studentId,
    roleDesignation: offerData.roleDesignation || offerData.jobRole,
    compensationText: offerData.compensationText,
    ctcAmount: offerData.ctcAmount,
    baseSalary: offerData.baseSalary,
    bonusAmount: offerData.bonusAmount || offerData.joiningBonus,
    joiningLocation: offerData.joiningLocation || offerData.location,
    tentativeJoiningDate: offerData.tentativeJoiningDate || offerData.joiningDate,
    offerLetterText: offerData.offerLetterText,
    offerCategory: offerData.offerCategory || 'REGULAR',
    expiresAt: offerData.expiresAt,
    notes: offerData.notes,
  };
  const response = await fetch(`${API_BASE}/api/tpo/offers`, {
    method: 'POST',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });
  return readResponse(response, 'Unable to issue placement offer');
}

export async function revisePlacementOffer(offerId, revisionData) {
  const payload = {
    roleDesignation: revisionData.roleDesignation || revisionData.jobRole,
    compensationText: revisionData.compensationText,
    ctcAmount: revisionData.ctcAmount,
    baseSalary: revisionData.baseSalary,
    bonusAmount: revisionData.bonusAmount || revisionData.joiningBonus,
    joiningLocation: revisionData.joiningLocation || revisionData.location,
    tentativeJoiningDate: revisionData.tentativeJoiningDate || revisionData.joiningDate,
    offerLetterText: revisionData.offerLetterText,
    offerCategory: revisionData.offerCategory || 'REGULAR',
    expiresAt: revisionData.expiresAt,
    revisionReason: revisionData.revisionReason,
  };
  const response = await fetch(`${API_BASE}/api/tpo/offers/${offerId}/revise`, {
    method: 'PUT',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });
  return readResponse(response, 'Unable to revise placement offer');
}

export async function fetchTpoOffers(driveId = null, status = 'ALL', page = 0, size = 20) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  });
  if (driveId && driveId > 0) params.set('driveId', String(driveId));
  if (status && status !== 'ALL') params.set('status', status);

  return safeFetchRead(
    `${API_BASE}/api/tpo/offers?${params.toString()}`,
    { credentials: 'include' }
  );
}

export async function fetchTpoOfferDetails(offerId) {
  return safeFetchRead(
    `${API_BASE}/api/tpo/offers/${offerId}`,
    { credentials: 'include' }
  );
}

export async function fetchOfferHistory(offerId) {
  return safeFetchRead(
    `${API_BASE}/api/tpo/offers/${offerId}/history`,
    { credentials: 'include' }
  );
}

export async function fetchStudentOffers() {
  return safeFetchRead(
    `${API_BASE}/api/student/offers`,
    { credentials: 'include' }
  );
}

export async function fetchStudentOfferDetails(offerId) {
  return safeFetchRead(
    `${API_BASE}/api/student/offers/${offerId}`,
    { credentials: 'include' }
  );
}

export async function fetchStudentOfferHistory(offerId) {
  return safeFetchRead(
    `${API_BASE}/api/student/offers/${offerId}/history`,
    { credentials: 'include' }
  );
}

export async function respondToOffer(offerId, actionOrData, offerVersion, notes = '') {
  let body;
  if (typeof actionOrData === 'object' && actionOrData !== null) {
    body = {
      action: actionOrData.action,
      offerVersion: actionOrData.offerVersion,
      notes: actionOrData.notes || actionOrData.responseNotes || null,
    };
  } else {
    body = {
      action: actionOrData,
      offerVersion,
      notes: notes || null,
    };
  }
  const response = await fetch(`${API_BASE}/api/student/offers/${offerId}/respond`, {
    method: 'POST',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  return readResponse(response, 'Unable to submit offer response');
}


export async function withdrawPlacementOffer(offerId, { withdrawalReason, confirmAcceptedWithdrawal = false } = {}) {
  const response = await fetch(`${API_BASE}/api/tpo/offers/${offerId}/withdraw`, {
    method: 'POST',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ withdrawalReason, confirmAcceptedWithdrawal }),
  });
  return readResponse(response, 'Unable to withdraw placement offer');
}

export async function fetchDriveCompletionReadiness(driveId) {
  return safeFetchRead(
    `${API_BASE}/api/tpo/drives/${driveId}/completion-readiness`,
    { credentials: 'include' }
  );
}

export async function completePlacementDrive(driveId, { notes = '', force = false } = {}) {
  const response = await fetch(`${API_BASE}/api/tpo/drives/${driveId}/complete`, {
    method: 'POST',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ notes, force }),
  });
  return readResponse(response, 'Unable to complete drive');
}

// DAY 25: ACTIONABLE DASHBOARDS (T49)
export async function fetchStudentDashboardSummary() {
  return safeFetchRead(`${API_BASE}/api/student/dashboard/summary`, {
    credentials: 'include',
  });
}

export async function fetchTpoDashboardSummary() {
  return safeFetchRead(`${API_BASE}/api/tpo/dashboard/summary`, {
    credentials: 'include',
  });
}

export async function fetchCsrfToken() {
  try {
    const res = await fetch(`${API_BASE}/api/auth/csrf`, { credentials: 'include' });
    if (res.ok) {
      return await res.json();
    }
  } catch {
    // ignore
  }
  return null;
}
