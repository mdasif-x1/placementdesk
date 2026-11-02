// Shared mock authApi for Node test runner
// Provides resilient mock implementations for API functions invoked during SSR and component lifecycle tests.

export const fetchRooms = async () => [
  { id: 1, name: 'Room 101', building: 'Academic Block', capacity: 2, isActive: true },
  { id: 2, name: 'Room 102', building: 'Academic Block', capacity: 2, isActive: true }
];
export const createRoom = async () => ({ id: 1, name: 'Room 101', building: 'Academic Block', capacity: 2, isActive: true });
export const updateRoom = async () => ({ id: 1, name: 'Room 101', building: 'Academic Block', capacity: 2, isActive: true });
export const toggleRoomStatus = async () => ({ id: 1, isActive: false });

export const fetchPanels = async () => [
  {
    id: 1,
    name: 'Panel Alpha',
    isActive: true,
    members: [{ id: 1, name: 'Dr. Smith', email: 'smith@univ.edu', isActive: true }]
  }
];
export const createPanel = async () => ({ id: 1, name: 'Panel Alpha', isActive: true, members: [] });
export const updatePanel = async () => ({ id: 1, name: 'Panel Alpha', isActive: true, members: [] });
export const togglePanelStatus = async () => ({ id: 1, isActive: false });

export const addPanelMember = async () => ({ id: 1, name: 'Dr. Smith', email: 'smith@univ.edu', isActive: true });
export const updatePanelMember = async () => ({ id: 1, name: 'Dr. Smith', email: 'smith@univ.edu', isActive: true });
export const togglePanelMemberStatus = async () => ({ id: 1, isActive: false });

export const addAvailabilitySlot = async () => ({ id: 1, startTime: '2026-11-10T09:00', endTime: '2026-11-10T17:00', isActive: true });
export const fetchMemberAvailabilitySlots = async () => [];
export const toggleAvailabilitySlotStatus = async () => ({ id: 1, isActive: false });

export const fetchTpoDriveDrafts = async () => [
  { id: 1, title: 'Google Campus Drive', companyName: 'Google', status: 'IN_PROGRESS' }
];
export const fetchDriveRounds = async () => [
  { id: 1, roundSequence: 1, name: 'Technical Interview', roundType: 'INTERVIEW' }
];
export const fetchRoundParticipants = async () => [];
export const fetchRoundAllocations = async () => [];
export const fetchDriveAllocations = async () => [];

export const createAllocation = async () => ({ id: 1, status: 'SCHEDULED', isPublished: false, scheduleVersion: 1 });
export const checkAllocationConflict = async () => ({ hasConflict: false, details: [] });
export const updateAllocation = async () => ({ id: 1, status: 'SCHEDULED' });
export const cancelAllocation = async () => ({ id: 1, status: 'CANCELLED' });

export const fetchScheduleQueue = async () => [
  { studentId: 101, fullName: 'Student One', rollNumber: 'CS-001', branch: 'CSE', email: 's1@test.edu', isAllocated: false, allocationStatus: 'UNSCHEDULED' }
];
export const generateScheduleProposal = async () => ({
  proposedCount: 1,
  unallocatedCount: 0,
  proposedAllocations: [],
  unallocatedStudents: []
});
export const fetchRoundProposals = async () => [];
export const acceptProposal = async () => ({ id: 1, proposalStatus: 'ACCEPTED', status: 'SCHEDULED' });
export const rejectProposal = async () => ({ id: 1, proposalStatus: 'REJECTED', status: 'CANCELLED' });
export const acceptAllProposals = async () => ({ acceptedCount: 1 });
export const clearProposals = async () => ({ clearedCount: 1 });
export const fetchStudentPublishedSchedules = async () => [];

export const publishRoundSchedule = async () => ({ roundId: 1, scheduleVersion: 1, publishedAllocationsCount: 1 });
export const rescheduleAllocation = async () => ({ id: 1, scheduleVersion: 2, status: 'SCHEDULED', isPublished: true, rescheduledAt: '2026-11-10T10:00:00' });
export const cancelAllocationWithReason = async () => ({ id: 1, status: 'CANCELLED', cancellationReason: 'Cancelled by TPO' });
export const fetchAllocationHistory = async () => [];
export const fetchPublishedScheduleVersions = async () => [];
export const acknowledgeStudentSchedule = async () => ({ allocationId: 1, scheduleVersion: 1, isAcknowledged: true, acknowledgedAt: '2026-11-10T10:00:00' });
export const fetchStudentScheduleHistory = async () => [];

// T41 Calendar (.ics) & safeFetchRead mocks
export const safeFetchRead = async (url, options = {}) => fetch(url, options);
export const getScheduleIcsUrl = (id) => `/api/student/schedules/${id}/calendar.ics`;
export const getAllSchedulesIcsUrl = () => `/api/student/schedules/calendar.ics`;
export const downloadScheduleIcs = async () => {};
export const downloadAllSchedulesIcs = async () => {};

// T42 Placement-Day Board mocks
export const fetchPlacementBoard = async () => ({
  roundId: 1,
  totalCount: 2,
  scheduledCount: 1,
  checkedInCount: 1,
  waitingCount: 0,
  inProgressCount: 0,
  completedCount: 0,
  absentCount: 0,
  sessions: [
    {
      id: 1,
      allocationId: 10,
      studentId: 101,
      studentName: 'Alice Smith',
      studentEmail: 'alice@univ.edu',
      studentRollNumber: 'CS01',
      studentBranch: 'CSE',
      state: 'SCHEDULED',
      startTime: '2026-11-10T10:00:00',
      endTime: '2026-11-10T11:00:00',
      roomName: 'Hall A',
      panelName: 'Tech Panel'
    },
    {
      id: 2,
      allocationId: 11,
      studentId: 102,
      studentName: 'Bob Jones',
      studentEmail: 'bob@univ.edu',
      studentRollNumber: 'CS02',
      studentBranch: 'IT',
      state: 'CHECKED_IN',
      startTime: '2026-11-10T11:00:00',
      endTime: '2026-11-10T12:00:00',
      roomName: 'Hall B',
      panelName: 'HR Panel',
      checkedInAt: '2026-11-10T10:50:00'
    }
  ]
});
export const transitionInterviewSession = async (id, action) => ({ id, state: action });
export const checkInSession = async (id) => ({ id, state: 'CHECKED_IN' });
export const waitSession = async (id) => ({ id, state: 'WAITING' });
export const startSession = async (id) => ({ id, state: 'IN_PROGRESS' });
export const completeSession = async (id) => ({ id, state: 'COMPLETED' });
export const markSessionAbsent = async (id) => ({ id, state: 'ABSENT' });
export const reCheckInSession = async (id) => ({ id, state: 'CHECKED_IN' });

// T43/T44: Live updates and Failed Work Queue mocks
export const getBoardEventsUrl = (roundId) => `/api/tpo/placement-day/rounds/${roundId}/events`;
export const getStudentEventsUrl = () => `/api/student/schedules/events`;
export const fetchReconciliationIssues = async () => ({
  content: [
    {
      id: 1,
      issueType: 'STALE_IN_PROGRESS_SESSION',
      sessionId: 10,
      allocationId: 100,
      severity: 'CRITICAL',
      status: 'OPEN',
      details: 'Interview session #10 has been IN_PROGRESS for 110 minutes without completion.',
      detectedAt: '2026-11-10T11:00:00'
    }
  ],
  totalElements: 1,
  totalPages: 1
});
export const triggerReconciliationScan = async () => ({
  openCount: 1,
  resolvedCount: 0,
  newlyDetectedCount: 1,
  lastRunAt: '2026-11-10T12:00:00'
});
export const resolveReconciliationIssue = async (id, action) => ({
  id,
  status: action === 'DISMISS' ? 'DISMISSED' : 'RESOLVED',
  resolutionAction: action,
  resolvedBy: 'tpo@kit.ac.in',
  resolvedAt: '2026-11-10T12:05:00'
});

// Day 23: Placement Offers mocks (T45 + T46)
export const fetchSelectedCandidates = async (_driveId) => [
  {
    studentId: 101,
    fullName: 'Jane Doe',
    studentName: 'Jane Doe',
    rollNumber: 'CS2026-042',
    email: 'jane.doe@college.edu',
    finalRoundId: 2,
    finalRoundName: 'Final Technical & HR',
    finalRoundSequence: 2,
    qualificationStatus: 'QUALIFIED',
    score: '95',
    hasActiveOffer: false,
    existingOfferId: null,
    existingOfferStatus: null,
    existingOfferVersion: null,
    offerStatus: 'NOT_OFFERED',
    currentVersion: null,
  }
];

export const issuePlacementOffer = async (offerData) => ({
  id: 1,
  driveId: offerData.driveId,
  companyName: 'Acme Corp',
  driveTitle: 'Campus Drive 2026',
  studentId: offerData.studentId,
  studentName: 'Jane Doe',
  studentEmail: 'jane.doe@college.edu',
  studentRollNumber: 'CS2026-042',
  roleDesignation: offerData.roleDesignation,
  compensationText: offerData.compensationText,
  ctcAmount: offerData.ctcAmount || 1200000,
  baseSalary: offerData.baseSalary || 1000000,
  bonusAmount: offerData.bonusAmount || 200000,
  joiningLocation: offerData.joiningLocation || 'Bengaluru',
  tentativeJoiningDate: offerData.tentativeJoiningDate || '2027-06-01',
  offerLetterText: offerData.offerLetterText || 'Offer Letter Content',
  offerCategory: offerData.offerCategory || 'REGULAR',
  expiresAt: offerData.expiresAt,
  status: 'ISSUED',
  version: 1,
  responseAt: null,
  responseNotes: null,
  issuedBy: 'tpo@college.edu',
  createdAt: '2026-11-01T10:00:00',
  updatedAt: '2026-11-01T10:00:00',
  isExpired: false,
});

export const revisePlacementOffer = async (offerId, revisionData) => ({
  id: offerId,
  driveId: 1,
  companyName: 'Acme Corp',
  driveTitle: 'Campus Drive 2026',
  studentId: 101,
  studentName: 'Jane Doe',
  studentEmail: 'jane.doe@college.edu',
  studentRollNumber: 'CS2026-042',
  roleDesignation: revisionData.roleDesignation,
  compensationText: revisionData.compensationText,
  expiresAt: revisionData.expiresAt,
  status: 'ISSUED',
  version: 2,
  responseAt: null,
  responseNotes: null,
  issuedBy: 'tpo@college.edu',
  isExpired: false,
});

export const fetchTpoOffers = async () => ({
  content: [
    {
      id: 1,
      driveId: 1,
      companyName: 'Acme Corp',
      driveTitle: 'Campus Drive 2026',
      studentId: 101,
      studentName: 'Jane Doe',
      studentEmail: 'jane.doe@college.edu',
      studentRollNumber: 'CS2026-042',
      roleDesignation: 'Software Engineer',
      compensationText: '12 LPA',
      ctcAmount: 1200000,
      status: 'ISSUED',
      version: 1,
      expiresAt: '2026-11-15T18:00:00',
      isExpired: false,
    }
  ],
  totalElements: 1,
  totalPages: 1
});

export const fetchTpoOfferDetails = async (id) => ({
  id,
  driveId: 1,
  companyName: 'Acme Corp',
  roleDesignation: 'Software Engineer',
  compensationText: '12 LPA',
  status: 'ISSUED',
  version: 1,
});

export const fetchOfferHistory = async (id) => [
  {
    id: 10,
    offerId: id,
    version: 1,
    roleDesignation: 'Software Engineer',
    compensationText: '12 LPA',
    status: 'ISSUED',
    action: 'ISSUED',
    actor: 'tpo@college.edu',
    actorRole: 'TPO',
    notes: 'Initial issue',
    createdAt: '2026-11-01T10:00:00',
  }
];

export const fetchStudentOffers = async () => [
  {
    id: 1,
    driveId: 1,
    companyName: 'Acme Corp',
    driveTitle: 'Campus Drive 2026',
    roleDesignation: 'Software Engineer',
    compensationText: '12 LPA (Fixed: 10 LPA, Bonus: 2 LPA)',
    ctcAmount: 1200000,
    baseSalary: 1000000,
    bonusAmount: 200000,
    joiningLocation: 'Bengaluru',
    tentativeJoiningDate: '2027-06-01',
    offerLetterText: 'Dear Jane,\n\nWe are pleased to offer you the position of Software Engineer...',
    offerCategory: 'REGULAR',
    expiresAt: '2026-11-15T18:00:00',
    status: 'ISSUED',
    version: 1,
    responseAt: null,
    responseNotes: null,
    issuedBy: 'tpo@college.edu',
    createdAt: '2026-11-01T10:00:00',
    isExpired: false,
  }
];

export const fetchStudentOfferDetails = async (_id) => fetchStudentOffers().then((list) => list[0]);

export const fetchStudentOfferHistory = async (id) => fetchOfferHistory(id);

export const respondToOffer = async (offerId, action, offerVersion, notes) => ({
  id: offerId,
  status: action === 'ACCEPT' ? 'ACCEPTED' : action === 'REJECT' ? 'REJECTED' : 'DEFERRED',
  version: offerVersion,
  responseAt: '2026-11-05T12:00:00',
  responseNotes: notes,
});

// Default stubs for remaining user & auth endpoints
export const registerStudent = async () => ({});
export const loginUser = async () => ({});
export const logoutUser = async () => ({});
export const fetchCurrentUser = async () => ({ id: 1, email: 'tpo@college.edu', role: 'ROLE_TPO' });

export const withdrawPlacementOffer = async (offerId, data = {}) => ({
  id: offerId,
  status: 'WITHDRAWN',
  withdrawnAt: '2026-11-05T14:00:00',
  withdrawalReason: data.withdrawalReason || 'Withdrawal test',
});

export const fetchDriveCompletionReadiness = async (driveId) => ({
  driveId,
  driveTitle: 'Campus Drive 2026',
  companyName: 'Acme Corp',
  driveStatus: 'PUBLISHED',
  canComplete: true,
  blockingIssuesCount: 0,
  warningIssuesCount: 0,
  items: [
    { category: 'ROUNDS', name: 'Evaluation Rounds Configuration', status: 'PASSED', message: 'All rounds configured and published', details: 'All rounds completed' },
    { category: 'RESULTS', name: 'Pending Evaluation Results', status: 'PASSED', message: 'No pending evaluation results', details: 'All students evaluated' },
    { category: 'SCHEDULES', name: 'Active Interview Sessions', status: 'PASSED', message: 'All sessions concluded', details: 'No active sessions' },
    { category: 'OFFERS', name: 'Pending Active Offers', status: 'PASSED', message: 'All offers resolved', details: 'No pending offers' },
  ],
  summary: {
    totalApplications: 10,
    totalRounds: 2,
    qualifiedCandidates: 3,
    totalOffersIssued: 3,
    acceptedOffers: 2,
    rejectedOffers: 0,
    deferredOffers: 0,
    withdrawnOffers: 1,
    expiredOffers: 0,
  },
});

export const completePlacementDrive = async (driveId, data = {}) => ({
  id: driveId,
  status: 'COMPLETED',
  notes: data.notes || '',
});

export const cancelTpoDrive = async () => ({});
export const closeTpoDrive = async () => ({});
export const completeTpoDrive = async () => ({});
export const createTpoDriveDraft = async () => ({ id: 1 });
export const extendTpoDriveDeadline = async () => ({});
export const fetchTpoCompanies = async () => ({ content: [{ id: 1, name: 'Acme Corp' }] });
export const fetchTpoDriveDraft = async (id) => ({ id, title: 'Draft Drive', status: 'DRAFT' });
export const fetchTpoDriveLifecycleHistory = async () => [];
export const fetchTpoLifecycleDrives = async () => ({
  content: [
    {
      id: 1,
      title: 'Google Campus Drive',
      companyName: 'Google',
      status: 'PUBLISHED',
      criteriaVersion: 1,
      applicationDeadline: '2026-11-20T18:00:00',
    },
  ],
});
export const publishTpoDrive = async () => ({});
export const startTpoDrive = async () => ({});
export const updateTpoDriveDraft = async () => ({ id: 1 });

// Day 25: Actionable Dashboards mocks (T49)
export const fetchStudentDashboardSummary = async () => ({
  profile: {
    profileState: 'SUBMITTED',
    completenessPercentage: 100,
    isComplete: true,
    missingRequiredSections: [],
    nextAction: 'Profile ready for campus placements',
    targetUrl: '/profile',
  },
  academics: {
    status: 'VERIFIED',
    statusLabel: 'Verified by Placement Office',
    hasPendingCorrection: false,
    targetUrl: '/academics',
  },
  activeDrives: {
    eligibleCount: 3,
    urgentDeadlineCount: 1,
    targetUrl: '/drives',
  },
  upcomingSchedule: {
    count: 1,
    nextInterview: {
      allocationId: 10,
      companyName: 'Acme Corp',
      roundName: 'Technical Interview',
      startTime: '2026-11-01T10:00:00',
      endTime: '2026-11-01T11:00:00',
      roomName: 'Room 101',
      panelName: 'Panel Alpha',
      targetUrl: '/schedules',
    },
    targetUrl: '/schedules',
  },
  offers: {
    pendingCount: 1,
    acceptedCount: 0,
    hasExpiringSoon: false,
    nextExpiry: '2026-11-10T18:00:00',
    targetUrl: '/offers',
  },
});

export const fetchTpoDashboardSummary = async () => ({
  accountApprovals: {
    pendingCount: 12,
    actionLabel: 'Review 12 pending student accounts',
    targetUrl: '/admin/students?state=pending',
  },
  academicReviews: {
    pendingVerificationCount: 8,
    pendingCorrectionCount: 2,
    totalPendingCount: 10,
    actionLabel: 'Review 10 pending academic submissions',
    targetUrl: '/admin/academics?status=SUBMITTED',
  },
  drives: {
    activePublishedCount: 4,
    draftsCount: 2,
    completedCount: 1,
    actionLabel: '2 draft drives awaiting publication',
    targetUrl: '/tpo/drive-drafts',
  },
  reliability: {
    openIssuesCount: 3,
    hasActionRequired: true,
    actionLabel: 'Resolve 3 operational scheduling issues',
    targetUrl: '/tpo/failed-work?status=OPEN',
  },
  offers: {
    pendingDecisionCount: 5,
    acceptedCount: 15,
    withdrawnCount: 1,
    actionLabel: '5 active offers awaiting candidate decision',
    targetUrl: '/tpo/offers?status=ISSUED',
  },
  operations: {
    activeSessionsCount: 6,
    completedSessionsCount: 20,
    actionLabel: '6 interview sessions active today',
    targetUrl: '/tpo/placement-day',
  },
});

export const requestPasswordReset = async () => ({ message: 'If the account exists, a reset email will be sent.' });
export const confirmPasswordReset = async () => ({ message: 'Password reset successfully' });
export const fetchMyAcademicRecord = async () => ({
  tenthPercentage: 85.5,
  twelfthPercentage: 88.0,
  diplomaPercentage: null,
  cgpa: 8.5,
  activeBacklogs: 0,
  historyOfBacklogs: 0,
  verificationStatus: 'VERIFIED',
});
export const submitAcademicRecord = async (formData) => ({ ...formData, verificationStatus: 'PENDING' });
export const fetchStudentProfile = async () => ({
  fullName: 'Student One',
  rollNumber: 'CS-001',
  branch: 'CSE',
  batch: '2026',
  state: 'VERIFIED',
  completenessPercentage: 100,
});
export const fetchStudentApplications = async () => [];
export const fetchStudentAvailableDrives = async () => ({ content: [], totalElements: 0 });
export const fetchMyAnnouncements = async () => ({ content: [], totalElements: 0 });

