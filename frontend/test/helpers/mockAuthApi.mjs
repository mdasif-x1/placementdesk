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

// Default stubs for remaining user & auth endpoints
export const registerStudent = async () => ({});
export const loginUser = async () => ({});
export const logoutUser = async () => ({});
export const fetchCurrentUser = async () => ({ id: 1, email: 'tpo@college.edu', role: 'ROLE_TPO' });
