const API_BASE = import.meta.env.VITE_API_BASE_URL?.replace(/\/$/, '');

if (!API_BASE) {
  throw new Error('VITE_API_BASE_URL is not configured');
}

async function readResponse(response, fallbackMessage) {
  const data = await response.json().catch(() => ({}));

  if (!response.ok) {
    throw new Error(data.error || data.message || fallbackMessage);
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

export async function submitStudentProfile(profile) {
  const response = await fetch(`${API_BASE}/api/student/profile/submit`, {
    method: 'POST',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(profile),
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

  return readResponse(response, 'Unable to upload your resume');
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
