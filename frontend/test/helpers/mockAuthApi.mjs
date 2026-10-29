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

// Default stubs for remaining user & auth endpoints
export const registerStudent = async () => ({});
export const loginUser = async () => ({});
export const logoutUser = async () => ({});
export const fetchCurrentUser = async () => ({ id: 1, email: 'tpo@college.edu', role: 'ROLE_TPO' });
