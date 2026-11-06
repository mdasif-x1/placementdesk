import { useState, useEffect, useCallback } from 'react';
import { useSearchParams, Link } from 'react-router-dom';
import {
  fetchRooms,
  createRoom,
  updateRoom,
  toggleRoomStatus,
  fetchPanels,
  createPanel,
  updatePanel,
  togglePanelStatus,
  addPanelMember,
  updatePanelMember,
  togglePanelMemberStatus,
  addAvailabilitySlot,
  fetchMemberAvailabilitySlots,
  toggleAvailabilitySlotStatus,
  fetchTpoDriveDrafts,
  fetchDriveRounds,
  fetchRoundParticipants,
  fetchRoundAllocations,
  createAllocation,
  checkAllocationConflict,
  updateAllocation,
  fetchScheduleQueue,
  generateScheduleProposal,
  fetchRoundProposals,
  acceptProposal,
  rejectProposal,
  acceptAllProposals,
  clearProposals,
  publishRoundSchedule,
  rescheduleAllocation,
  cancelAllocationWithReason,
  fetchAllocationHistory,
  fetchPublishedScheduleVersions,
} from '../api/authApi';
import { Clock, History, X, UserPlus, Users, UserX, CalendarClock, Edit2, PowerOff, Power, Briefcase, Layers, CalendarCheck2 } from 'lucide-react';
import './TpoSchedulingPage.css';

export default function TpoSchedulingPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const initialTab = searchParams.get('tab') || 'panels';
  const filterDriveId = searchParams.get('driveId') || '';
  const filterRoundId = searchParams.get('roundId') || '';

  const [activeTab, setActiveTab] = useState(initialTab);
  const [drives, setDrives] = useState([]);

  // Allocation state
  const [allocationDriveId, setAllocationDriveId] = useState(filterDriveId);
  const [allocationRoundId, setAllocationRoundId] = useState(filterRoundId);
  const [roundsForDrive, setRoundsForDrive] = useState([]);
  const [roundParticipants, setRoundParticipants] = useState([]);
  const [allocations, setAllocations] = useState([]);
  const [loadingAllocations, setLoadingAllocations] = useState(false);
  const [showAllocationModal, setShowAllocationModal] = useState(false);
  const [editingAllocation, setEditingAllocation] = useState(null);
  const [conflictCheckResult, setConflictCheckResult] = useState(null);
  const [checkingConflict, setCheckingConflict] = useState(false);
  const [modalConflictError, setModalConflictError] = useState(null);

  const [allocationForm, setAllocationForm] = useState({
    studentId: '',
    panelId: '',
    panelMemberId: '',
    roomId: '',
    startTime: '',
    endTime: '',
    notes: '',
  });

  // Day 19 (T37 & T38): Candidate Scheduling Queue & Deterministic Proposals
  const [scheduleQueue, setScheduleQueue] = useState([]);
  const [loadingQueue, setLoadingQueue] = useState(false);
  const [proposals, setProposals] = useState([]);
  const [proposalResult, setProposalResult] = useState(null);
  const [proposalsConfirm, setProposalsConfirm] = useState({ isOpen: false, type: null, title: '', message: '', confirmLabel: '', isDestructive: false });
  const [showProposalModal, setShowProposalModal] = useState(false);
  const [proposalForm, setProposalForm] = useState({
    slotDurationMinutes: 45,
    breakDurationMinutes: 15,
    windowStart: '',
    windowEnd: '',
    panelIds: [],
    roomIds: [],
  });
  const [rejectModal, setRejectModal] = useState({
    show: false,
    allocationId: null,
    studentName: '',
    reason: '',
  });

  // Day 20 (T39 & T40): Schedule Publication, Rescheduling & History
  const [showPublishModal, setShowPublishModal] = useState(false);
  const [publishNotes, setPublishNotes] = useState('');
  const [publishConflictError, setPublishConflictError] = useState(null);
  const [showVersionsModal, setShowVersionsModal] = useState(false);
  const [publishedVersions, setPublishedVersions] = useState([]);
  const [loadingVersions, setLoadingVersions] = useState(false);

  const [rescheduleModal, setRescheduleModal] = useState({
    show: false,
    allocation: null,
    newStartTime: '',
    newEndTime: '',
    newRoomId: '',
    newPanelMemberId: '',
    reason: '',
    notes: '',
    conflictResult: null,
    checkingConflict: false,
    error: null,
  });

  const [cancelModal, setCancelModal] = useState({
    show: false,
    allocation: null,
    reason: '',
    error: null,
  });

  const [historyModal, setHistoryModal] = useState({
    show: false,
    allocation: null,
    history: [],
    loading: false,
    error: null,
  });

  // Room state
  const [rooms, setRooms] = useState([]);
  const [roomsActiveOnly, setRoomsActiveOnly] = useState(false);
  const [loadingRooms, setLoadingRooms] = useState(false);
  const [showRoomModal, setShowRoomModal] = useState(false);
  const [editingRoom, setEditingRoom] = useState(null);
  const [roomForm, setRoomForm] = useState({
    name: '',
    building: '',
    locationDetail: '',
    capacity: 1,
    notes: '',
  });

  // Panel state
  const [panels, setPanels] = useState([]);
  const [panelsActiveOnly, setPanelsActiveOnly] = useState(false);
  const [loadingPanels, setLoadingPanels] = useState(false);
  const [showPanelModal, setShowPanelModal] = useState(false);
  const [editingPanel, setEditingPanel] = useState(null);
  const [panelForm, setPanelForm] = useState({
    name: '',
    description: '',
    driveId: filterDriveId,
    roundId: filterRoundId,
  });

  // Member modal state
  const [showMemberModal, setShowMemberModal] = useState(false);
  const [selectedPanelForMember, setSelectedPanelForMember] = useState(null);
  const [editingMember, setEditingMember] = useState(null);
  const [memberForm, setMemberForm] = useState({
    name: '',
    email: '',
    phone: '',
    roleTitle: '',
  });

  // Availability state
  const [selectedPanel, setSelectedPanel] = useState(null);
  const [selectedMember, setSelectedMember] = useState(null);
  const [availabilitySlots, setAvailabilitySlots] = useState([]);
  const [loadingSlots, setLoadingSlots] = useState(false);
  const [slotsActiveOnly, setSlotsActiveOnly] = useState(false);
  const [showSlotModal, setShowSlotModal] = useState(false);
  const [slotForm, setSlotForm] = useState({
    startTime: '',
    endTime: '',
    notes: '',
  });

  // Global alerts & operation feedback
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [submitting, setSubmitting] = useState(false);

  // Switch tab and update URL
  const handleTabChange = (tab) => {
    setActiveTab(tab);
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      next.set('tab', tab);
      return next;
    });
    setError('');
    setSuccess('');
  };

  // Load drives for panel association dropdowns
  useEffect(() => {
    fetchTpoDriveDrafts()
      .then((data) => setDrives(Array.isArray(data) ? data : data?.content || []))
      .catch(() => {});
  }, []);

  // ---------------------------------------------------------------------------
  // ROOM LOGIC
  // ---------------------------------------------------------------------------
  const loadRooms = useCallback(async () => {
    try {
      setLoadingRooms(true);
      const data = await fetchRooms({ activeOnly: roomsActiveOnly });
      setRooms(data);
    } catch (err) {
      setError(err.message || 'Failed to load rooms');
    } finally {
      setLoadingRooms(false);
    }
  }, [roomsActiveOnly]);

  useEffect(() => {
    if (activeTab === 'rooms') {
      loadRooms();
    }
  }, [activeTab, loadRooms]);

  const handleOpenRoomModal = (room = null) => {
    if (room) {
      setEditingRoom(room);
      setRoomForm({
        name: room.name,
        building: room.building || '',
        locationDetail: room.locationDetail || '',
        capacity: room.capacity || 1,
        notes: room.notes || '',
      });
    } else {
      setEditingRoom(null);
      setRoomForm({
        name: '',
        building: '',
        locationDetail: '',
        capacity: 1,
        notes: '',
      });
    }
    setShowRoomModal(true);
    setError('');
  };

  const handleSaveRoom = async (e) => {
    e.preventDefault();
    if (!roomForm.name.trim()) {
      setError('Room name is required');
      return;
    }
    if (roomForm.capacity < 1) {
      setError('Capacity must be at least 1');
      return;
    }

    try {
      setSubmitting(true);
      setError('');
      if (editingRoom) {
        await updateRoom(editingRoom.id, {
          name: roomForm.name.trim(),
          building: roomForm.building.trim(),
          locationDetail: roomForm.locationDetail.trim(),
          capacity: parseInt(roomForm.capacity, 10),
          notes: roomForm.notes,
        });
        setSuccess(`Room "${roomForm.name}" updated successfully.`);
      } else {
        await createRoom({
          name: roomForm.name.trim(),
          building: roomForm.building.trim(),
          locationDetail: roomForm.locationDetail.trim(),
          capacity: parseInt(roomForm.capacity, 10),
          notes: roomForm.notes,
        });
        setSuccess(`Room "${roomForm.name}" created successfully.`);
      }
      setShowRoomModal(false);
      loadRooms();
    } catch (err) {
      setError(err.message || 'Failed to save room');
    } finally {
      setSubmitting(false);
    }
  };

  const handleToggleRoom = async (roomId, currentActive) => {
    try {
      setError('');
      await toggleRoomStatus(roomId, !currentActive);
      setSuccess(`Room status updated to ${!currentActive ? 'Active' : 'Inactive'}.`);
      loadRooms();
    } catch (err) {
      setError(err.message || 'Failed to update room status');
    }
  };

  // ---------------------------------------------------------------------------
  // PANEL & MEMBER LOGIC
  // ---------------------------------------------------------------------------
  const loadPanels = useCallback(async () => {
    try {
      setLoadingPanels(true);
      const data = await fetchPanels({
        driveId: filterDriveId ? parseInt(filterDriveId, 10) : undefined,
        roundId: filterRoundId ? parseInt(filterRoundId, 10) : undefined,
        activeOnly: panelsActiveOnly,
      });
      setPanels(data);
    } catch (err) {
      setError(err.message || 'Failed to load panels');
    } finally {
      setLoadingPanels(false);
    }
  }, [filterDriveId, filterRoundId, panelsActiveOnly]);

  useEffect(() => {
    if (activeTab === 'panels') {
      loadPanels();
    }
  }, [activeTab, loadPanels]);

  const handleOpenPanelModal = (panel = null) => {
    if (panel) {
      setEditingPanel(panel);
      setPanelForm({
        name: panel.name,
        description: panel.description || '',
        driveId: panel.driveId ? String(panel.driveId) : '',
        roundId: panel.roundId ? String(panel.roundId) : '',
      });
    } else {
      setEditingPanel(null);
      setPanelForm({
        name: '',
        description: '',
        driveId: filterDriveId,
        roundId: filterRoundId,
      });
    }
    setShowPanelModal(true);
    setError('');
  };

  const handleSavePanel = async (e) => {
    e.preventDefault();
    if (!panelForm.name.trim()) {
      setError('Panel name is required');
      return;
    }

    try {
      setSubmitting(true);
      setError('');
      const payload = {
        name: panelForm.name.trim(),
        description: panelForm.description,
        driveId: panelForm.driveId ? parseInt(panelForm.driveId, 10) : null,
        roundId: panelForm.roundId ? parseInt(panelForm.roundId, 10) : null,
      };

      if (editingPanel) {
        await updatePanel(editingPanel.id, payload);
        setSuccess(`Panel "${panelForm.name}" updated successfully.`);
      } else {
        await createPanel(payload);
        setSuccess(`Panel "${panelForm.name}" created successfully.`);
      }
      setShowPanelModal(false);
      loadPanels();
    } catch (err) {
      setError(err.message || 'Failed to save panel');
    } finally {
      setSubmitting(false);
    }
  };

  const handleTogglePanel = async (panelId, currentActive) => {
    try {
      setError('');
      await togglePanelStatus(panelId, !currentActive);
      setSuccess(`Panel status updated to ${!currentActive ? 'Active' : 'Inactive'}.`);
      loadPanels();
    } catch (err) {
      setError(err.message || 'Failed to update panel status');
    }
  };

  const handleOpenMemberModal = (panel, member = null) => {
    setSelectedPanelForMember(panel);
    if (member) {
      setEditingMember(member);
      setMemberForm({
        name: member.name,
        email: member.email,
        phone: member.phone || '',
        roleTitle: member.roleTitle || '',
      });
    } else {
      setEditingMember(null);
      setMemberForm({
        name: '',
        email: '',
        phone: '',
        roleTitle: '',
      });
    }
    setShowMemberModal(true);
    setError('');
  };

  const handleSaveMember = async (e) => {
    e.preventDefault();
    if (!memberForm.name.trim() || !memberForm.email.trim()) {
      setError('Member name and email are required');
      return;
    }

    try {
      setSubmitting(true);
      setError('');
      const payload = {
        name: memberForm.name.trim(),
        email: memberForm.email.trim(),
        phone: memberForm.phone.trim() || null,
        roleTitle: memberForm.roleTitle.trim() || null,
      };

      if (editingMember) {
        await updatePanelMember(editingMember.id, payload);
        setSuccess(`Interviewer "${memberForm.name}" updated successfully.`);
      } else {
        await addPanelMember(selectedPanelForMember.id, payload);
        setSuccess(`Interviewer "${memberForm.name}" assigned to panel.`);
      }
      setShowMemberModal(false);
      loadPanels();
    } catch (err) {
      setError(err.message || 'Failed to save panel member');
    } finally {
      setSubmitting(false);
    }
  };

  const handleToggleMember = async (memberId, currentActive) => {
    try {
      setError('');
      await togglePanelMemberStatus(memberId, !currentActive);
      setSuccess(`Interviewer status updated to ${!currentActive ? 'Active' : 'Inactive'}.`);
      loadPanels();
    } catch (err) {
      setError(err.message || 'Failed to update member status');
    }
  };

  // Jump to availability tab for a specific member
  const handleManageAvailability = (panel, member) => {
    setSelectedPanel(panel);
    setSelectedMember(member);
    handleTabChange('availability');
  };

  // ---------------------------------------------------------------------------
  // AVAILABILITY LOGIC
  // ---------------------------------------------------------------------------
  const loadSlots = useCallback(async () => {
    if (!selectedMember) return;
    try {
      setLoadingSlots(true);
      const data = await fetchMemberAvailabilitySlots(selectedMember.id, {
        activeOnly: slotsActiveOnly,
      });
      setAvailabilitySlots(data);
    } catch (err) {
      setError(err.message || 'Failed to load availability slots');
    } finally {
      setLoadingSlots(false);
    }
  }, [selectedMember, slotsActiveOnly]);

  useEffect(() => {
    if (activeTab === 'availability' && selectedMember) {
      loadSlots();
    }
  }, [activeTab, selectedMember, loadSlots]);

  const handleSaveSlot = async (e) => {
    e.preventDefault();
    if (!selectedMember) {
      setError('Please select a panel member first');
      return;
    }
    if (!slotForm.startTime || !slotForm.endTime) {
      setError('Both start time and end time are required');
      return;
    }

    if (new Date(slotForm.startTime) >= new Date(slotForm.endTime)) {
      setError('Start time must be strictly before end time');
      return;
    }

    try {
      setSubmitting(true);
      setError('');
      await addAvailabilitySlot(selectedMember.id, {
        startTime: slotForm.startTime,
        endTime: slotForm.endTime,
        notes: slotForm.notes.trim() || null,
      });
      setSuccess('Availability slot added successfully (campus local time).');
      setShowSlotModal(false);
      setSlotForm({ startTime: '', endTime: '', notes: '' });
      loadSlots();
    } catch (err) {
      setError(err.message || 'Failed to save availability slot');
    } finally {
      setSubmitting(false);
    }
  };

  const handleToggleSlot = async (slotId, currentActive) => {
    try {
      setError('');
      await toggleAvailabilitySlotStatus(slotId, !currentActive);
      setSuccess(`Availability slot updated to ${!currentActive ? 'Active' : 'Inactive'}.`);
      loadSlots();
    } catch (err) {
      setError(err.message || 'Failed to update slot status');
    }
  };

  // ---------------------------------------------------------------------------
  // ALLOCATION LOGIC
  // ---------------------------------------------------------------------------
  useEffect(() => {
    if (allocationDriveId) {
      fetchDriveRounds(allocationDriveId)
        .then((rounds) => {
          setRoundsForDrive(rounds || []);
          if (rounds && rounds.length > 0) {
            if (!rounds.some((r) => String(r.id) === String(allocationRoundId))) {
              setAllocationRoundId(String(rounds[0].id));
            }
          } else {
            setAllocationRoundId('');
          }
        })
        .catch(() => setRoundsForDrive([]));
    } else {
      setRoundsForDrive([]);
      setAllocationRoundId('');
    }
  }, [allocationDriveId, allocationRoundId]);

  const loadAllocations = useCallback(async () => {
    if (!allocationRoundId) {
      setAllocations([]);
      return;
    }
    try {
      setLoadingAllocations(true);
      const data = await fetchRoundAllocations(allocationRoundId);
      setAllocations(data || []);
    } catch (err) {
      setError(err.message || 'Failed to load allocations');
    } finally {
      setLoadingAllocations(false);
    }
  }, [allocationRoundId]);

  const loadQueue = useCallback(async () => {
    if (!allocationRoundId) {
      setScheduleQueue([]);
      return;
    }
    try {
      setLoadingQueue(true);
      const data = await fetchScheduleQueue(allocationRoundId);
      setScheduleQueue(data || []);
    } catch {
      setScheduleQueue([]);
    } finally {
      setLoadingQueue(false);
    }
  }, [allocationRoundId]);

  const loadProposals = useCallback(async () => {
    if (!allocationRoundId) {
      setProposals([]);
      return;
    }
    try {
      const data = await fetchRoundProposals(allocationRoundId);
      setProposals(data || []);
    } catch {
      setProposals([]);
    }
  }, [allocationRoundId]);

  useEffect(() => {
    if (activeTab === 'allocations') {
      loadAllocations();
      loadQueue();
      loadProposals();
      if (allocationDriveId && allocationRoundId) {
        fetchRoundParticipants(allocationDriveId, allocationRoundId)
          .then((p) => setRoundParticipants(p || []))
          .catch(() => setRoundParticipants([]));
        fetchRooms({ activeOnly: true }).then(setRooms).catch(() => {});
        fetchPanels({ driveId: allocationDriveId, roundId: allocationRoundId, activeOnly: true })
          .then(setPanels)
          .catch(() => {});
      }
    }
  }, [activeTab, allocationDriveId, allocationRoundId, loadAllocations, loadQueue, loadProposals]);

  const handleOpenAllocationModal = (alloc = null) => {
    setModalConflictError(null);
    setConflictCheckResult(null);
    if (alloc) {
      setEditingAllocation(alloc);
      setAllocationForm({
        studentId: alloc.studentId ? String(alloc.studentId) : '',
        panelId: alloc.panelId ? String(alloc.panelId) : '',
        panelMemberId: alloc.panelMemberId ? String(alloc.panelMemberId) : '',
        roomId: alloc.roomId ? String(alloc.roomId) : '',
        startTime: alloc.startTime ? alloc.startTime.slice(0, 16) : '',
        endTime: alloc.endTime ? alloc.endTime.slice(0, 16) : '',
        notes: alloc.notes || '',
      });
    } else {
      setEditingAllocation(null);
      setAllocationForm({
        studentId: roundParticipants.length > 0 ? String(roundParticipants[0].studentId) : '',
        panelId: panels.length > 0 ? String(panels[0].id) : '',
        panelMemberId: '',
        roomId: rooms.length > 0 ? String(rooms[0].id) : '',
        startTime: '',
        endTime: '',
        notes: '',
      });
    }
    setShowAllocationModal(true);
  };

  const handleRunConflictCheck = async () => {
    if (!allocationForm.roomId || !allocationForm.startTime || !allocationForm.endTime) {
      setModalConflictError('Room, start time, and end time are required to check conflicts.');
      return;
    }
    try {
      setCheckingConflict(true);
      setModalConflictError(null);
      const res = await checkAllocationConflict({
        roomId: Number(allocationForm.roomId),
        studentId: allocationForm.studentId ? Number(allocationForm.studentId) : null,
        panelMemberId: allocationForm.panelMemberId ? Number(allocationForm.panelMemberId) : null,
        startTime: allocationForm.startTime,
        endTime: allocationForm.endTime,
        excludeAllocationId: editingAllocation ? editingAllocation.id : null,
      });
      setConflictCheckResult(res);
    } catch (err) {
      setConflictCheckResult({ hasConflict: true, message: err.message, details: [] });
    } finally {
      setCheckingConflict(false);
    }
  };

  const handleSaveAllocation = async (e) => {
    e.preventDefault();
    if (!allocationForm.studentId || !allocationForm.roomId || !allocationForm.panelId || !allocationForm.startTime || !allocationForm.endTime) {
      setModalConflictError('Student, room, panel, start time, and end time are required.');
      return;
    }
    if (new Date(allocationForm.startTime) >= new Date(allocationForm.endTime)) {
      setModalConflictError('Start time must be strictly before end time.');
      return;
    }

    try {
      setSubmitting(true);
      setModalConflictError(null);
      if (editingAllocation) {
        await updateAllocation(editingAllocation.id, {
          roomId: Number(allocationForm.roomId),
          panelId: Number(allocationForm.panelId),
          panelMemberId: allocationForm.panelMemberId ? Number(allocationForm.panelMemberId) : null,
          startTime: allocationForm.startTime,
          endTime: allocationForm.endTime,
          notes: allocationForm.notes ? allocationForm.notes.trim() : null,
        });
        setSuccess('Interview allocation updated successfully.');
      } else {
        await createAllocation({
          driveId: Number(allocationDriveId),
          roundId: Number(allocationRoundId),
          studentId: Number(allocationForm.studentId),
          panelId: Number(allocationForm.panelId),
          panelMemberId: allocationForm.panelMemberId ? Number(allocationForm.panelMemberId) : null,
          roomId: Number(allocationForm.roomId),
          startTime: allocationForm.startTime,
          endTime: allocationForm.endTime,
          notes: allocationForm.notes ? allocationForm.notes.trim() : null,
        });
        setSuccess('Interview allocation scheduled successfully.');
      }
      setShowAllocationModal(false);
      loadAllocations();
    } catch (err) {
      setModalConflictError(err.message || 'Failed to save allocation due to scheduling conflict');
    } finally {
      setSubmitting(false);
    }
  };

  const handleScheduleFromQueue = (participant) => {
    setModalConflictError(null);
    setConflictCheckResult(null);
    setEditingAllocation(null);
    setAllocationForm({
      studentId: String(participant.studentId),
      panelId: panels.length > 0 ? String(panels[0].id) : '',
      panelMemberId: '',
      roomId: rooms.length > 0 ? String(rooms[0].id) : '',
      startTime: '',
      endTime: '',
      notes: '',
    });
    setShowAllocationModal(true);
  };

  const handleOpenProposalModal = () => {
    const tomorrow = new Date();
    tomorrow.setDate(tomorrow.getDate() + 1);
    const yyyy = tomorrow.getFullYear();
    const mm = String(tomorrow.getMonth() + 1).padStart(2, '0');
    const dd = String(tomorrow.getDate()).padStart(2, '0');
    const startStr = `${yyyy}-${mm}-${dd}T09:00`;
    const endStr = `${yyyy}-${mm}-${dd}T18:00`;

    const activePanelIds = panels.filter((p) => p.isActive).map((p) => p.id);
    const activeRoomIds = rooms.filter((r) => r.isActive).map((r) => r.id);

    setProposalForm({
      slotDurationMinutes: 45,
      breakDurationMinutes: 15,
      windowStart: startStr,
      windowEnd: endStr,
      panelIds: activePanelIds,
      roomIds: activeRoomIds,
    });
    setShowProposalModal(true);
  };

  const handleGenerateProposal = async (e) => {
    e.preventDefault();
    if (!proposalForm.windowStart || !proposalForm.windowEnd) {
      setError('Proposal window start and end times are required.');
      return;
    }
    if (new Date(proposalForm.windowStart) >= new Date(proposalForm.windowEnd)) {
      setError('Proposal window start time must be before end time.');
      return;
    }

    try {
      setSubmitting(true);
      setError('');
      const res = await generateScheduleProposal(allocationRoundId, {
        driveId: Number(allocationDriveId),
        roundId: Number(allocationRoundId),
        slotDurationMinutes: Number(proposalForm.slotDurationMinutes) || 45,
        breakDurationMinutes: Number(proposalForm.breakDurationMinutes) || 15,
        windowStart: proposalForm.windowStart,
        windowEnd: proposalForm.windowEnd,
        panelIds: proposalForm.panelIds.length > 0 ? proposalForm.panelIds.map(Number) : null,
        roomIds: proposalForm.roomIds.length > 0 ? proposalForm.roomIds.map(Number) : null,
      });
      setProposalResult(res);
      setSuccess(`Deterministic proposal generated: ${res.proposedCount} candidate(s) scheduled.${res.unallocatedCount > 0 ? ` ${res.unallocatedCount} unallocated due to capacity.` : ''}`);
      setShowProposalModal(false);
      loadProposals();
      loadAllocations();
      loadQueue();
    } catch (err) {
      setError(err.message || 'Failed to generate deterministic schedule proposal');
    } finally {
      setSubmitting(false);
    }
  };

  const handleAcceptProposal = async (allocId) => {
    try {
      setError('');
      await acceptProposal(allocId);
      setSuccess('Proposed allocation accepted into draft schedule.');
      loadProposals();
      loadAllocations();
      loadQueue();
    } catch (err) {
      setError(err.message || 'Failed to accept proposal');
    }
  };

  const handleOpenRejectModal = (alloc) => {
    setRejectModal({
      show: true,
      allocationId: alloc.id,
      studentName: alloc.studentName || alloc.studentEmail,
      reason: '',
    });
  };

  const handleConfirmRejectProposal = async (e) => {
    e.preventDefault();
    if (!rejectModal.allocationId) return;
    try {
      setError('');
      await rejectProposal(rejectModal.allocationId, rejectModal.reason || 'Rejected by TPO');
      setSuccess('Proposed allocation rejected and removed.');
      setRejectModal({ show: false, allocationId: null, studentName: '', reason: '' });
      loadProposals();
      loadAllocations();
      loadQueue();
    } catch (err) {
      setError(err.message || 'Failed to reject proposal');
    }
  };

  const handleAcceptAllProposals = () => {
    setProposalsConfirm({
      isOpen: true,
      type: 'ACCEPT_ALL',
      title: 'Accept All Proposals',
      message: 'Accept all proposed interview allocations? They will be locked into the draft schedule.',
      confirmLabel: 'Accept All Proposals',
      isDestructive: false,
    });
  };

  const handleClearProposals = () => {
    setProposalsConfirm({
      isOpen: true,
      type: 'CLEAR_ALL',
      title: 'Discard Proposals',
      message: 'Discard all pending schedule proposals? This cannot be undone.',
      confirmLabel: 'Discard All',
      isDestructive: true,
    });
  };

  const executeProposalsConfirm = async () => {
    const type = proposalsConfirm.type;
    setProposalsConfirm({ isOpen: false, type: null, title: '', message: '', confirmLabel: '', isDestructive: false });
    if (type === 'ACCEPT_ALL') {
      try {
        setError('');
        const res = await acceptAllProposals(allocationRoundId);
        setSuccess(`Accepted all ${res.acceptedCount || 'proposed'} allocations.`);
        loadProposals();
        loadAllocations();
        loadQueue();
      } catch (err) {
        setError(err.message || 'Failed to accept proposals');
      }
    } else if (type === 'CLEAR_ALL') {
      try {
        setError('');
        await clearProposals(allocationRoundId);
        setSuccess('Cleared all pending proposals.');
        setProposalResult(null);
        loadProposals();
        loadAllocations();
        loadQueue();
      } catch (err) {
        setError(err.message || 'Failed to clear proposals');
      }
    }
  };

  // =========================================================================
  // DAY 20: PUBLICATION, RESCHEDULING & HISTORY HANDLERS (T39 + T40)
  // =========================================================================

  const handleOpenPublishModal = () => {
    setPublishConflictError(null);
    setPublishNotes('');
    setShowPublishModal(true);
  };

  const handlePublishSchedule = async (e) => {
    e.preventDefault();
    if (!allocationRoundId) return;

    try {
      setSubmitting(true);
      setPublishConflictError(null);
      const res = await publishRoundSchedule(allocationRoundId, publishNotes);
      setSuccess(`Schedule published successfully! Version ${res.scheduleVersion} is now live for candidates with ${res.publishedAllocationsCount} active interview allocation(s).`);
      setShowPublishModal(false);
      setPublishNotes('');
      loadAllocations();
    } catch (err) {
      setPublishConflictError(err.message || 'Failed to publish schedule. Please resolve conflicts before publishing.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleOpenVersionsModal = async () => {
    if (!allocationRoundId) return;
    setShowVersionsModal(true);
    setLoadingVersions(true);
    try {
      const data = await fetchPublishedScheduleVersions(allocationRoundId);
      setPublishedVersions(data || []);
    } catch (err) {
      setError(err.message || 'Failed to load published versions');
    } finally {
      setLoadingVersions(false);
    }
  };

  const handleOpenRescheduleModal = (alloc) => {
    setRescheduleModal({
      show: true,
      allocation: alloc,
      newStartTime: alloc.startTime ? alloc.startTime.slice(0, 16) : '',
      newEndTime: alloc.endTime ? alloc.endTime.slice(0, 16) : '',
      newRoomId: alloc.roomId ? String(alloc.roomId) : '',
      newPanelMemberId: alloc.panelMemberId ? String(alloc.panelMemberId) : '',
      reason: '',
      notes: alloc.notes || '',
      conflictResult: null,
      checkingConflict: false,
      error: null,
    });
  };

  const handleCheckRescheduleConflict = async () => {
    if (!rescheduleModal.newRoomId || !rescheduleModal.newStartTime || !rescheduleModal.newEndTime) {
      setRescheduleModal((prev) => ({ ...prev, error: 'Room, start time, and end time are required to check conflicts.' }));
      return;
    }
    try {
      setRescheduleModal((prev) => ({ ...prev, checkingConflict: true, error: null }));
      const res = await checkAllocationConflict({
        roomId: Number(rescheduleModal.newRoomId),
        studentId: rescheduleModal.allocation.studentId,
        panelMemberId: rescheduleModal.newPanelMemberId ? Number(rescheduleModal.newPanelMemberId) : null,
        startTime: rescheduleModal.newStartTime,
        endTime: rescheduleModal.newEndTime,
        excludeAllocationId: rescheduleModal.allocation.id,
      });
      setRescheduleModal((prev) => ({ ...prev, conflictResult: res, checkingConflict: false }));
    } catch (err) {
      setRescheduleModal((prev) => ({
        ...prev,
        conflictResult: { hasConflict: true, message: err.message, details: [] },
        checkingConflict: false,
      }));
    }
  };

  const handleSaveReschedule = async (e) => {
    e.preventDefault();
    if (!rescheduleModal.reason || !rescheduleModal.reason.trim()) {
      setRescheduleModal((prev) => ({ ...prev, error: 'A mandatory reason is required to reschedule an interview slot.' }));
      return;
    }
    if (!rescheduleModal.newStartTime || !rescheduleModal.newEndTime) {
      setRescheduleModal((prev) => ({ ...prev, error: 'New start time and end time are required.' }));
      return;
    }
    if (new Date(rescheduleModal.newStartTime) >= new Date(rescheduleModal.newEndTime)) {
      setRescheduleModal((prev) => ({ ...prev, error: 'New start time must be strictly before end time.' }));
      return;
    }

    try {
      setSubmitting(true);
      setRescheduleModal((prev) => ({ ...prev, error: null }));
      const updated = await rescheduleAllocation(rescheduleModal.allocation.id, {
        newStartTime: rescheduleModal.newStartTime,
        newEndTime: rescheduleModal.newEndTime,
        newRoomId: rescheduleModal.newRoomId ? Number(rescheduleModal.newRoomId) : null,
        newPanelMemberId: rescheduleModal.newPanelMemberId ? Number(rescheduleModal.newPanelMemberId) : null,
        reason: rescheduleModal.reason.trim(),
        notes: rescheduleModal.notes ? rescheduleModal.notes.trim() : null,
      });
      setSuccess(`Interview for ${updated.studentName || updated.studentEmail} successfully rescheduled to version ${updated.scheduleVersion}. Old candidate acknowledgement has been invalidated.`);
      setRescheduleModal({ show: false, allocation: null, reason: '', error: null });
      loadAllocations();
    } catch (err) {
      setRescheduleModal((prev) => ({ ...prev, error: err.message || 'Failed to reschedule interview allocation.' }));
    } finally {
      setSubmitting(false);
    }
  };

  const handleOpenCancelModal = (alloc) => {
    setCancelModal({
      show: true,
      allocation: alloc,
      reason: '',
      error: null,
    });
  };

  const handleConfirmCancel = async (e) => {
    e.preventDefault();
    if (!cancelModal.reason || !cancelModal.reason.trim()) {
      setCancelModal((prev) => ({ ...prev, error: 'A mandatory reason is required to cancel an interview allocation.' }));
      return;
    }

    try {
      setSubmitting(true);
      setCancelModal((prev) => ({ ...prev, error: null }));
      await cancelAllocationWithReason(cancelModal.allocation.id, cancelModal.reason.trim());
      setSuccess(`Interview allocation for ${cancelModal.allocation.studentName || cancelModal.allocation.studentEmail} cancelled and slot released.`);
      setCancelModal({ show: false, allocation: null, reason: '', error: null });
      loadAllocations();
      loadQueue();
    } catch (err) {
      setCancelModal((prev) => ({ ...prev, error: err.message || 'Failed to cancel allocation.' }));
    } finally {
      setSubmitting(false);
    }
  };

  const handleOpenHistoryModal = async (alloc) => {
    setHistoryModal({
      show: true,
      allocation: alloc,
      history: [],
      loading: true,
      error: null,
    });
    try {
      const data = await fetchAllocationHistory(alloc.id);
      setHistoryModal((prev) => ({
        ...prev,
        history: data || [],
        loading: false,
      }));
    } catch (err) {
      setHistoryModal((prev) => ({
        ...prev,
        loading: false,
        error: err.message || 'Failed to load allocation history timeline.',
      }));
    }
  };

  // Format date for display
  const formatDateTime = (dateStr) => {
    if (!dateStr) return '—';
    try {
      const d = new Date(dateStr);
      return d.toLocaleString('en-IN', {
        dateStyle: 'medium',
        timeStyle: 'short',
      });
    } catch {
      return dateStr;
    }
  };

  return (
    <div className="tpo-scheduling-page">
      <header className="tpo-scheduling-header">
        <nav className="tpo-scheduling-breadcrumb" aria-label="Breadcrumbs">
          <Link to="/tpo/drive-drafts">Drives</Link>
          <span className="separator">/</span>
          {filterDriveId && (
            <>
              <Link to={`/tpo/drives/${filterDriveId}/rounds`}>Ordered Rounds</Link>
              <span className="separator">/</span>
            </>
          )}
          <span className="current">Interview Scheduling Resources</span>
        </nav>

        <div className="tpo-scheduling-title-row">
          <div className="tpo-scheduling-title-group">
            <span className="tpo-scheduling-eyebrow">Interview Logistics</span>
            <h1>Interview Scheduling Resources</h1>
            <p className="tpo-scheduling-subtitle">
              Manage interview rooms, panel rosters, interviewer assignments, and calendar availability.
            </p>
          </div>
          <div className="tpo-scheduling-header-actions">
            <div className="tpo-scheduling-tz-pill" title="All interview availability is scheduled in college local time">
              <Clock size={12} aria-hidden="true" />
              <span>Campus Local Time (IST / UTC+5:30)</span>
            </div>
            <Link
              to="/tpo/placement-day"
              className="tpo-header-link-btn"
              title="Open Placement-Day Operations Board"
            >
              <CalendarCheck2 size={14} aria-hidden="true" />
              <span>Placement-Day Board →</span>
            </Link>
          </div>
        </div>
      </header>

      {/* Navigation Tabs */}
      <nav className="tpo-scheduling-tabs" aria-label="Scheduling resource tabs">
        <button
          type="button"
          className={`tpo-tab-btn ${activeTab === 'panels' ? 'active' : ''}`}
          onClick={() => handleTabChange('panels')}
        >
          Interview Panels &amp; Interviewers
        </button>
        <button
          type="button"
          className={`tpo-tab-btn ${activeTab === 'rooms' ? 'active' : ''}`}
          onClick={() => handleTabChange('rooms')}
        >
          Rooms &amp; Locations
        </button>
        <button
          type="button"
          className={`tpo-tab-btn ${activeTab === 'availability' ? 'active' : ''}`}
          onClick={() => handleTabChange('availability')}
        >
          Availability Slots
        </button>
        <button
          type="button"
          className={`tpo-tab-btn ${activeTab === 'allocations' ? 'active' : ''}`}
          onClick={() => handleTabChange('allocations')}
        >
          Interview Allocations
        </button>
      </nav>

      {/* Feedback Alerts */}
      {error && (
        <div className="tpo-scheduling-alert error">
          <span>{error}</span>
          <button type="button" onClick={() => setError('')}>&times;</button>
        </div>
      )}
      {success && (
        <div className="tpo-scheduling-alert success">
          <span>{success}</span>
          <button type="button" onClick={() => setSuccess('')}>&times;</button>
        </div>
      )}

      {/* =================================================================== */}
      {/* TAB 1: PANELS & MEMBERS */}
      {/* =================================================================== */}
      {activeTab === 'panels' && (
        <section className="tpo-scheduling-panels-section">
          {/* Integrated Modern Toolbar */}
          <div className="tpo-panel-toolbar">
            <div className="tpo-panel-toolbar__left">
              <label className="tpo-filter-checkbox-label">
                <input
                  type="checkbox"
                  checked={panelsActiveOnly}
                  onChange={(e) => setPanelsActiveOnly(e.target.checked)}
                />
                <span>Show active panels only</span>
              </label>
              {!loadingPanels && panels.length > 0 && (
                <span className="tpo-panel-count-indicator">
                  Showing {panels.length} panel{panels.length === 1 ? '' : 's'}
                </span>
              )}
            </div>
            <div className="tpo-panel-toolbar__right">
              <button
                type="button"
                className="tpo-btn-create-panel"
                onClick={() => handleOpenPanelModal()}
              >
                <span>+ Create Interview Panel</span>
              </button>
            </div>
          </div>

          {loadingPanels ? (
            <div className="tpo-empty-state">
              <div className="tpo-empty-icon-wrap">
                <Users size={28} className="spin" />
              </div>
              <p>Loading panels...</p>
            </div>
          ) : panels.length === 0 ? (
            <div className="tpo-empty-state">
              <div className="tpo-empty-icon-wrap">
                <Users size={32} />
              </div>
              <h3>No interview panels configured</h3>
              <p>Create panels to assign interviewers and organize technical or HR evaluations.</p>
              <button
                type="button"
                className="tpo-btn-create-panel"
                style={{ marginTop: '16px' }}
                onClick={() => handleOpenPanelModal()}
              >
                <span>+ Create Interview Panel</span>
              </button>
            </div>
          ) : (
            <div className="tpo-resource-grid">
              {panels.map((panel) => {
                const members = panel.members || [];
                return (
                  <article
                    key={panel.id}
                    className={`tpo-panel-card ${!panel.isActive ? 'is-inactive' : ''}`}
                    aria-label={`Panel ${panel.name}`}
                  >
                    {/* 1. Top Section: Name & Status */}
                    <header className="tpo-panel-card__header">
                      <div className="tpo-panel-card__header-main">
                        <h3 className="tpo-panel-card__title">{panel.name}</h3>
                        <span
                          className={`tpo-status-badge ${
                            panel.isActive ? 'tpo-status-badge--active' : 'tpo-status-badge--inactive'
                          }`}
                        >
                          <span className="tpo-status-dot" aria-hidden="true" />
                          {panel.isActive ? 'Active' : 'Disabled'}
                        </span>
                      </div>

                      {/* Context: Description & Meta Pills */}
                      {panel.description && (
                        <p className="tpo-panel-card__desc">{panel.description}</p>
                      )}

                      {(panel.driveTitle || panel.roundName) && (
                        <div className="tpo-panel-card__context-tags">
                          {panel.driveTitle && (
                            <span className="tpo-context-pill" title={`Associated Drive: ${panel.driveTitle}`}>
                              <Briefcase size={12} aria-hidden="true" />
                              <span>{panel.driveTitle}</span>
                            </span>
                          )}
                          {panel.roundName && (
                            <span className="tpo-context-pill" title={`Associated Round: ${panel.roundName}`}>
                              <Layers size={12} aria-hidden="true" />
                              <span>{panel.roundName}</span>
                            </span>
                          )}
                        </div>
                      )}
                    </header>

                    {/* 2. Interviewer Section */}
                    <div className="tpo-panel-card__interviewers">
                      <div className="tpo-panel-card__interviewers-header">
                        <span className="tpo-interviewers-title">
                          <Users size={14} aria-hidden="true" />
                          <span>Interviewers ({members.length})</span>
                        </span>
                        {panel.isActive && (
                          <button
                            type="button"
                            className="btn-assign-interviewer"
                            onClick={() => handleOpenMemberModal(panel)}
                            title="Assign a new interviewer to this panel"
                          >
                            <UserPlus size={13} aria-hidden="true" />
                            <span>Assign Interviewer</span>
                          </button>
                        )}
                      </div>

                      {members.length === 0 ? (
                        <div className="tpo-interviewers-empty">
                          <UserX size={15} aria-hidden="true" />
                          <span>No interviewers assigned yet.</span>
                        </div>
                      ) : (
                        <div className="tpo-interviewers-list">
                          {members.map((member) => (
                            <div
                              key={member.id}
                              className={`tpo-interviewer-row ${!member.isActive ? 'is-disabled' : ''}`}
                            >
                              <div className="tpo-interviewer-avatar" aria-hidden="true">
                                {member.name ? member.name.charAt(0).toUpperCase() : 'U'}
                              </div>
                              <div className="tpo-interviewer-info">
                                <div className="tpo-interviewer-name">
                                  {member.name}
                                  {!member.isActive && (
                                    <span className="tpo-interviewer-disabled-tag">Disabled</span>
                                  )}
                                </div>
                                <div className="tpo-interviewer-meta">
                                  <span>{member.email}</span>
                                  {member.roleTitle && <span>• {member.roleTitle}</span>}
                                </div>
                              </div>
                              <div className="tpo-interviewer-actions">
                                <button
                                  type="button"
                                  className="btn-interviewer-action btn-availability"
                                  onClick={() => handleManageAvailability(panel, member)}
                                  title="View and manage availability slots"
                                  aria-label={`Availability for ${member.name}`}
                                >
                                  <CalendarClock size={13} aria-hidden="true" />
                                  <span>Availability ({member.availabilitySlotCount || 0})</span>
                                </button>
                                <button
                                  type="button"
                                  className={`btn-interviewer-action btn-toggle-status ${
                                    member.isActive ? 'action-disable' : 'action-enable'
                                  }`}
                                  onClick={() => handleToggleMember(member.id, member.isActive)}
                                  title={member.isActive ? 'Disable interviewer' : 'Enable interviewer'}
                                >
                                  <span>{member.isActive ? 'Disable' : 'Enable'}</span>
                                </button>
                              </div>
                            </div>
                          ))}
                        </div>
                      )}
                    </div>

                    {/* 3. Card Footer with Action Hierarchy */}
                    <footer className="tpo-panel-card__footer">
                      <div className="tpo-panel-card__actions">
                        <button
                          type="button"
                          className="btn-panel-action btn-edit"
                          onClick={() => handleOpenPanelModal(panel)}
                          title="Edit panel details"
                        >
                          <Edit2 size={13} aria-hidden="true" />
                          <span>Edit Panel</span>
                        </button>
                        <button
                          type="button"
                          className={`btn-panel-action ${
                            panel.isActive ? 'btn-deactivate' : 'btn-activate'
                          }`}
                          onClick={() => handleTogglePanel(panel.id, panel.isActive)}
                          title={panel.isActive ? 'Deactivate panel' : 'Activate panel'}
                        >
                          {panel.isActive ? (
                            <PowerOff size={13} aria-hidden="true" />
                          ) : (
                            <Power size={13} aria-hidden="true" />
                          )}
                          <span>{panel.isActive ? 'Deactivate Panel' : 'Activate Panel'}</span>
                        </button>
                      </div>
                    </footer>
                  </article>
                );
              })}
            </div>
          )}
        </section>
      )}

      {/* =================================================================== */}
      {/* TAB 2: ROOMS & LOCATIONS */}
      {/* =================================================================== */}
      {activeTab === 'rooms' && (
        <section>
          <div className="tpo-section-actions">
            <div>
              <label style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', fontSize: '0.875rem' }}>
                <input
                  type="checkbox"
                  checked={roomsActiveOnly}
                  onChange={(e) => setRoomsActiveOnly(e.target.checked)}
                />
                Show active rooms only
              </label>
            </div>
            <button
              type="button"
              className="tpo-btn primary"
              onClick={() => handleOpenRoomModal()}
            >
              + Create Room / Venue
            </button>
          </div>

          {loadingRooms ? (
            <div className="tpo-empty-state">Loading rooms...</div>
          ) : rooms.length === 0 ? (
            <div className="tpo-empty-state">
              <h3>No interview rooms configured</h3>
              <p>Add interview venues, discussion rooms, or labs to assign during scheduling.</p>
            </div>
          ) : (
            <div className="tpo-table-container">
              <table className="tpo-table" aria-label="Campus interview rooms">
                <thead>
                  <tr>
                    <th scope="col">Room / Venue Name</th>
                    <th scope="col">Building</th>
                    <th scope="col">Location Details</th>
                    <th scope="col">Capacity</th>
                    <th scope="col">Status</th>
                    <th scope="col">Notes</th>
                    <th scope="col">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {rooms.map((room) => (
                    <tr key={room.id} className={!room.isActive ? 'inactive' : ''}>
                      <td style={{ fontWeight: 600, color: 'var(--color-text-primary)' }}>{room.name}</td>
                      <td>{room.building || '—'}</td>
                      <td>{room.locationDetail || '—'}</td>
                      <td>{room.capacity} {room.capacity === 1 ? 'interview' : 'interviews'}</td>
                      <td>
                        <span className={`tpo-badge ${room.isActive ? 'active' : 'inactive'}`}>
                          {room.isActive ? 'Active' : 'Inactive'}
                        </span>
                      </td>
                      <td>{room.notes || '—'}</td>
                      <td>
                        <div style={{ display: 'flex', gap: '6px' }}>
                          <button
                            type="button"
                            className="tpo-btn secondary sm"
                            onClick={() => handleOpenRoomModal(room)}
                          >
                            Edit
                          </button>
                          <button
                            type="button"
                            className="tpo-btn secondary sm"
                            onClick={() => handleToggleRoom(room.id, room.isActive)}
                          >
                            {room.isActive ? 'Disable' : 'Enable'}
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      )}

      {/* =================================================================== */}
      {/* TAB 3: AVAILABILITY SLOTS */}
      {/* =================================================================== */}
      {activeTab === 'availability' && (
        <section>
          {/* Member Selector Bar */}
          <div style={{ background: 'var(--color-surface)', padding: '16px', borderRadius: '8px', border: '1px solid var(--color-border)', marginBottom: '20px' }}>
            <div style={{ display: 'flex', gap: '16px', flexWrap: 'wrap', alignItems: 'center' }}>
              <div>
                <label style={{ display: 'block', fontSize: '0.75rem', fontWeight: 600, color: 'var(--color-text-secondary)', marginBottom: '4px' }}>
                  Select Interview Panel
                </label>
                <select
                  className="tpo-select"
                  style={{ minWidth: '220px' }}
                  value={selectedPanel?.id || ''}
                  onChange={(e) => {
                    const p = panels.find((item) => String(item.id) === e.target.value);
                    setSelectedPanel(p || null);
                    setSelectedMember(null);
                    setAvailabilitySlots([]);
                  }}
                >
                  <option value="">-- Choose Panel --</option>
                  {panels.map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.name} {!p.isActive ? '(Disabled)' : ''}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label style={{ display: 'block', fontSize: '0.75rem', fontWeight: 600, color: 'var(--color-text-secondary)', marginBottom: '4px' }}>
                  Select Interviewer
                </label>
                <select
                  className="tpo-select"
                  style={{ minWidth: '220px' }}
                  disabled={!selectedPanel}
                  value={selectedMember?.id || ''}
                  onChange={(e) => {
                    const m = selectedPanel?.members?.find((item) => String(item.id) === e.target.value);
                    setSelectedMember(m || null);
                  }}
                >
                  <option value="">-- Choose Interviewer --</option>
                  {selectedPanel?.members?.map((m) => (
                    <option key={m.id} value={m.id}>
                      {m.name} ({m.email}) {!m.isActive ? '(Disabled)' : ''}
                    </option>
                  ))}
                </select>
              </div>

              {selectedMember && (
                <div style={{ marginLeft: 'auto', display: 'flex', gap: '10px', alignItems: 'center' }}>
                  <label style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', fontSize: '0.875rem' }}>
                    <input
                      type="checkbox"
                      checked={slotsActiveOnly}
                      onChange={(e) => setSlotsActiveOnly(e.target.checked)}
                    />
                    Active slots only
                  </label>
                  <button
                    type="button"
                    className="tpo-btn primary"
                    disabled={!selectedMember.isActive || !selectedPanel?.isActive}
                    onClick={() => {
                      setSlotForm({ startTime: '', endTime: '', notes: '' });
                      setShowSlotModal(true);
                      setError('');
                    }}
                    title={
                      !selectedMember.isActive
                        ? 'Cannot add slots for inactive interviewer'
                        : !selectedPanel?.isActive
                        ? 'Cannot add slots for member of disabled panel'
                        : 'Add availability'
                    }
                  >
                    + Add Availability Slot
                  </button>
                </div>
              )}
            </div>

            {selectedMember && (!selectedMember.isActive || !selectedPanel?.isActive) && (
              <div style={{ marginTop: '12px', fontSize: '0.8125rem', color: 'var(--color-primary)' }}>
                This interviewer or their panel is inactive. Inactive interviewers cannot receive new availability slots.
              </div>
            )}
          </div>

          {/* Slots Table */}
          {!selectedMember ? (
            <div className="tpo-empty-state">
              <h3>Select an interviewer to view and manage availability</h3>
              <p>Choose an interview panel and interviewer from the dropdowns above.</p>
            </div>
          ) : loadingSlots ? (
            <div className="tpo-empty-state">Loading availability slots...</div>
          ) : availabilitySlots.length === 0 ? (
            <div className="tpo-empty-state">
              <h3>No availability slots recorded for {selectedMember.name}</h3>
              <p>Add available time intervals. Overlapping slots for the same interviewer will be automatically rejected.</p>
            </div>
          ) : (
            <div className="tpo-table-container">
              <table className="tpo-table" aria-label="Interviewer availability slots">
                <thead>
                  <tr>
                    <th scope="col">Start Time (Campus Time)</th>
                    <th scope="col">End Time (Campus Time)</th>
                    <th scope="col">Status</th>
                    <th scope="col">Notes</th>
                    <th scope="col">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {availabilitySlots.map((slot) => (
                    <tr key={slot.id} className={!slot.isActive ? 'inactive' : ''}>
                      <td style={{ fontWeight: 600, color: 'var(--color-text-primary)' }}>{formatDateTime(slot.startTime)}</td>
                      <td style={{ fontWeight: 600, color: 'var(--color-text-primary)' }}>{formatDateTime(slot.endTime)}</td>
                      <td>
                        <span className={`tpo-badge ${slot.isActive ? 'active' : 'inactive'}`}>
                          {slot.isActive ? 'Active' : 'Disabled'}
                        </span>
                      </td>
                      <td>{slot.notes || '—'}</td>
                      <td>
                        <button
                          type="button"
                          className="tpo-btn secondary sm"
                          onClick={() => handleToggleSlot(slot.id, slot.isActive)}
                        >
                          {slot.isActive ? 'Disable' : 'Enable'}
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      )}

      {/* =================================================================== */}
      {/* TAB 4: INTERVIEW ALLOCATIONS */}
      {/* =================================================================== */}
      {activeTab === 'allocations' && (
        <section>
          {/* Drive and Round Selection Bar */}
          <div className="tpo-resource-filter-card" style={{ marginBottom: '24px' }}>
            <div style={{ display: 'flex', gap: '16px', flexWrap: 'wrap', alignItems: 'center' }}>
              <div>
                <label style={{ display: 'block', fontSize: '0.75rem', fontWeight: 600, color: 'var(--color-text-secondary)', marginBottom: '4px' }}>
                  Select Drive *
                </label>
                <select
                  className="tpo-select"
                  style={{ minWidth: '240px' }}
                  value={allocationDriveId}
                  onChange={(e) => setAllocationDriveId(e.target.value)}
                >
                  <option value="">-- Choose Placement Drive --</option>
                  {drives.map((d) => (
                    <option key={d.id} value={d.id}>
                      {d.title} ({d.companyName || 'Company'})
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label style={{ display: 'block', fontSize: '0.75rem', fontWeight: 600, color: 'var(--color-text-secondary)', marginBottom: '4px' }}>
                  Select Round *
                </label>
                <select
                  className="tpo-select"
                  style={{ minWidth: '220px' }}
                  disabled={!allocationDriveId || roundsForDrive.length === 0}
                  value={allocationRoundId}
                  onChange={(e) => setAllocationRoundId(e.target.value)}
                >
                  <option value="">-- Choose Round --</option>
                  {roundsForDrive.map((r) => (
                    <option key={r.id} value={r.id}>
                      Round {r.roundSequence}: {r.name} ({r.roundType})
                    </option>
                  ))}
                </select>
              </div>

              {allocationRoundId && (
                <div style={{ marginLeft: 'auto', display: 'flex', gap: '10px', alignItems: 'center' }}>
                  <button
                    type="button"
                    className="tpo-btn secondary"
                    onClick={handleOpenProposalModal}
                    title="Generate conflict-safe deterministic proposals for qualified students"
                  >
                    Generate Proposal
                  </button>
                  <button
                    type="button"
                    className="tpo-btn primary"
                    onClick={() => handleOpenAllocationModal()}
                  >
                    + Schedule Interview
                  </button>
                </div>
              )}
            </div>
          </div>

          {!allocationDriveId || !allocationRoundId ? (
            <div className="tpo-empty-state">
              <h3>Select a Drive and Round to view interview allocations</h3>
              <p>Choose the placement drive and interview round from the dropdowns above to schedule and manage conflict-safe allocations.</p>
            </div>
          ) : (
            <>
              {/* Proposal Unallocated Diagnostic Warning */}
              {proposalResult && proposalResult.unallocatedCount > 0 && (
                <div className="tpo-conflict-box error" style={{ marginBottom: '24px' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
                    <div>
                      <strong>Insufficient Capacity Warning:</strong> {proposalResult.unallocatedCount} candidate(s) could not be scheduled in this proposal window.
                      <ul style={{ margin: '8px 0 0 18px', padding: 0, fontSize: '0.85rem' }}>
                        {proposalResult.unallocatedStudents?.map((u) => (
                          <li key={u.studentId}>
                            <strong>{u.studentName}</strong> ({u.rollNumber ? `Roll: ${u.rollNumber}` : 'No roll'}, {u.branch || '—'}) — <em>{u.reason}</em>: {u.diagnosticDetails}
                          </li>
                        ))}
                      </ul>
                    </div>
                    <button type="button" className="tpo-btn secondary sm" onClick={() => setProposalResult(null)}>
                      Dismiss
                    </button>
                  </div>
                </div>
              )}

              {/* Proposals Review Section */}
              {proposals.length > 0 && (
                <div style={{ marginBottom: '32px', background: 'var(--color-primary-subtle)', border: '1px solid var(--color-primary-border)', borderRadius: '8px', padding: '16px' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px', flexWrap: 'wrap', gap: '8px' }}>
                    <div>
                      <h3 style={{ margin: 0, fontSize: '1.05rem', color: 'var(--color-primary)', display: 'flex', alignItems: 'center', gap: '8px' }}>
                        <span>Deterministic Proposals Awaiting Review</span>
                        <span className="tpo-badge warning">{proposals.length} Proposed</span>
                      </h3>
                      <p style={{ margin: '4px 0 0 0', fontSize: '0.8125rem', color: 'var(--color-text-secondary)' }}>
                        Deterministic matching algorithm assigned earliest available slots without collisions. Accept, adjust, or reject slots.
                      </p>
                    </div>
                    <div style={{ display: 'flex', gap: '8px' }}>
                      <button
                        type="button"
                        className="tpo-btn primary sm"
                        onClick={handleAcceptAllProposals}
                      >
                        Accept All Proposals
                      </button>
                      <button
                        type="button"
                        className="tpo-btn secondary sm"
                        style={{ color: 'var(--color-primary)' }}
                        onClick={handleClearProposals}
                      >
                        Discard All
                      </button>
                    </div>
                  </div>

                  <div className="tpo-table-container">
                    <table className="tpo-table" aria-label="Automated scheduling proposals">
                      <thead>
                        <tr>
                          <th scope="col">Candidate</th>
                          <th scope="col">Room</th>
                          <th scope="col">Panel &amp; Interviewer</th>
                          <th scope="col">Proposed Time Slot</th>
                          <th scope="col" style={{ textAlign: 'right' }}>Actions</th>
                        </tr>
                      </thead>
                      <tbody>
                        {proposals.map((prop) => (
                          <tr key={prop.id}>
                            <td>
                              <div style={{ fontWeight: 600, color: 'var(--color-text-primary)' }}>{prop.studentName || prop.studentEmail}</div>
                              <div style={{ fontSize: '0.75rem', color: 'var(--color-text-secondary)' }}>
                                {prop.studentRollNumber ? `Roll: ${prop.studentRollNumber} • ` : ''}{prop.studentEmail}
                              </div>
                            </td>
                            <td>
                              <div style={{ fontWeight: 600 }}>{prop.roomName}</div>
                              <div style={{ fontSize: '0.75rem', color: 'var(--color-text-secondary)' }}>{prop.roomBuilding}</div>
                            </td>
                            <td>
                              <div style={{ fontWeight: 600 }}>{prop.panelName}</div>
                              <div style={{ fontSize: '0.75rem', color: 'var(--color-text-secondary)' }}>
                                {prop.panelMemberName ? `${prop.panelMemberName}` : 'Entire Panel'}
                              </div>
                            </td>
                            <td>
                              <div style={{ fontWeight: 500, color: 'var(--color-text-primary)' }}>
                                {formatDateTime(prop.startTime)}
                              </div>
                              <div style={{ fontSize: '0.75rem', color: 'var(--color-text-secondary)' }}>
                                to {formatDateTime(prop.endTime)}
                              </div>
                            </td>
                            <td style={{ textAlign: 'right' }}>
                              <div style={{ display: 'flex', gap: '6px', justifyContent: 'flex-end' }}>
                                <button
                                  type="button"
                                  className="tpo-btn primary sm"
                                  onClick={() => handleAcceptProposal(prop.id)}
                                >
                                  Accept
                                </button>
                                <button
                                  type="button"
                                  className="tpo-btn secondary sm"
                                  onClick={() => handleOpenAllocationModal(prop)}
                                >
                                  Adjust
                                </button>
                                <button
                                  type="button"
                                  className="tpo-btn secondary sm"
                                  style={{ color: 'var(--color-primary)' }}
                                  onClick={() => handleOpenRejectModal(prop)}
                                >
                                  Reject
                                </button>
                              </div>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}

              {/* T37: Candidate Scheduling Queue */}
              <div style={{ marginBottom: '32px' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px', flexWrap: 'wrap', gap: '8px' }}>
                  <div>
                    <h3 style={{ margin: 0, fontSize: '1.05rem', color: 'var(--color-text-primary)' }}>Candidate Scheduling Queue</h3>
                    <p style={{ margin: '4px 0 0 0', fontSize: '0.8125rem', color: 'var(--color-text-secondary)' }}>
                      Qualified applicants for this round. Unscheduled candidates can be manually allocated or deterministically scheduled.
                    </p>
                  </div>
                  <span className="tpo-scheduling-tz-pill">
                    {scheduleQueue.filter((q) => q.isAllocated).length} / {scheduleQueue.length} Candidates Scheduled
                  </span>
                </div>

                {loadingQueue ? (
                  <div className="tpo-empty-state">Loading candidate queue...</div>
                ) : scheduleQueue.length === 0 ? (
                  <div className="tpo-empty-state">
                    <h3>No qualified candidates found in queue</h3>
                    <p>Candidates must qualify from the previous round or have an applied status in round 1 to appear here.</p>
                  </div>
                ) : (
                  <div className="tpo-table-container">
                    <table className="tpo-table" aria-label="Candidate scheduling queue">
                      <thead>
                        <tr>
                          <th scope="col">Roll No</th>
                          <th scope="col">Candidate Name</th>
                          <th scope="col">Branch</th>
                          <th scope="col">Status</th>
                          <th scope="col">Allocated Time / Venue</th>
                          <th scope="col" style={{ textAlign: 'right' }}>Action</th>
                        </tr>
                      </thead>
                      <tbody>
                        {scheduleQueue.map((item) => (
                          <tr key={item.studentId}>
                            <td style={{ fontWeight: 600 }}>{item.rollNumber || '—'}</td>
                            <td>
                              <div style={{ fontWeight: 600, color: 'var(--color-text-primary)' }}>{item.fullName || item.email}</div>
                              <div style={{ fontSize: '0.75rem', color: 'var(--color-text-secondary)' }}>{item.email}</div>
                            </td>
                            <td>{item.branch || '—'}</td>
                            <td>
                              <span className={`tpo-badge ${item.isAllocated ? 'active' : 'inactive'}`}>
                                {item.allocationStatus}
                              </span>
                              {item.proposalStatus === 'PROPOSED' && (
                                <span className="tpo-badge warning" style={{ marginLeft: '4px' }}>
                                  Proposed
                                </span>
                              )}
                            </td>
                            <td>
                              {item.isAllocated && item.startTime ? (
                                <div style={{ fontSize: '0.8125rem' }}>
                                  <strong>{formatDateTime(item.startTime)}</strong>
                                  <div style={{ color: 'var(--color-text-secondary)' }}>{item.roomName} • {item.panelName}</div>
                                </div>
                              ) : (
                                <span style={{ color: 'var(--color-text-muted)' }}>Unscheduled</span>
                              )}
                            </td>
                            <td style={{ textAlign: 'right' }}>
                              {!item.isAllocated ? (
                                <button
                                  type="button"
                                  className="tpo-btn secondary sm"
                                  onClick={() => handleScheduleFromQueue(item)}
                                >
                                  + Schedule
                                </button>
                              ) : (
                                <span style={{ fontSize: '0.75rem', color: 'var(--color-primary)' }}>In Schedule</span>
                              )}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>

              {/* Confirmed / Saved Allocations Table */}
              <div style={{ marginBottom: '24px' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px', flexWrap: 'wrap', gap: '8px' }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
                    <h3 style={{ margin: 0, fontSize: '1.05rem', color: 'var(--color-text-primary)' }}>Interview Allocations</h3>
                    {allocations.some((a) => a.isPublished) ? (
                      <span className="tpo-badge active">
                        Published (Version {Math.max(...allocations.map((a) => a.scheduleVersion || 1))})
                      </span>
                    ) : (
                      <span className="tpo-badge inactive" style={{ background: 'var(--color-warning-light)', color: 'var(--color-warning-text)', border: '1px solid var(--color-warning-border)' }}>
                        Draft Version 1 (Unpublished)
                      </span>
                    )}
                  </div>
                  <div style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
                    <button
                      type="button"
                      className="tpo-btn secondary sm"
                      onClick={handleOpenVersionsModal}
                      title="View publication audit version history"
                      aria-label="View Version History"
                    >
                      <History size={13} style={{ marginRight: '5px' }} />
                      View Version History
                    </button>
                    {allocations.filter((a) => a.status === 'SCHEDULED').length > 0 && (
                      <button
                        type="button"
                        className="tpo-btn primary sm"
                        onClick={handleOpenPublishModal}
                        title="Revalidate conflicts transactionally and publish draft schedules to candidates"
                      >
                        Publish Schedule
                      </button>
                    )}
                  </div>
                </div>

                {loadingAllocations ? (
                  <div className="tpo-empty-state">Loading interview allocations...</div>
                ) : allocations.length === 0 ? (
                  <div className="tpo-empty-state">
                    <h3>No confirmed interview allocations scheduled yet for this round</h3>
                    <p>Schedule students manually from the queue or use deterministic proposal generation.</p>
                  </div>
                ) : (
                  <div className="tpo-table-container">
                    <table className="tpo-table" aria-label="Confirmed interview allocations">
                      <thead>
                        <tr>
                          <th scope="col">Student</th>
                          <th scope="col">Interview Room</th>
                          <th scope="col">Panel &amp; Interviewer</th>
                          <th scope="col">Time Slot (Campus Local)</th>
                          <th scope="col">Source &amp; Version</th>
                          <th scope="col">Ack Status</th>
                          <th scope="col">Status</th>
                          <th scope="col">Instructions</th>
                          <th scope="col" style={{ textAlign: 'right' }}>Actions</th>
                        </tr>
                      </thead>
                      <tbody>
                        {allocations.map((alloc) => (
                          <tr key={alloc.id} className={alloc.status === 'CANCELLED' ? 'inactive' : ''}>
                            <td>
                              <div style={{ fontWeight: 600, color: 'var(--color-text-primary)' }}>{alloc.studentName || alloc.studentEmail}</div>
                              <div style={{ fontSize: '0.75rem', color: 'var(--color-text-secondary)' }}>
                                {alloc.studentRollNumber ? `Roll: ${alloc.studentRollNumber} • ` : ''}{alloc.studentEmail}
                              </div>
                            </td>
                            <td>
                              <div style={{ fontWeight: 600 }}>{alloc.roomName}</div>
                              <div style={{ fontSize: '0.75rem', color: 'var(--color-text-secondary)' }}>
                                {alloc.roomBuilding}{alloc.roomCapacity ? ` (Cap: ${alloc.roomCapacity})` : ''}
                              </div>
                            </td>
                            <td>
                              <div style={{ fontWeight: 600 }}>{alloc.panelName}</div>
                              <div style={{ fontSize: '0.75rem', color: 'var(--color-text-secondary)' }}>
                                {alloc.panelMemberName ? `${alloc.panelMemberName} (${alloc.panelMemberEmail})` : 'Entire Panel'}
                              </div>
                            </td>
                            <td>
                              <div style={{ fontWeight: 500, color: 'var(--color-text-primary)' }}>
                                {formatDateTime(alloc.startTime)}
                              </div>
                              <div style={{ fontSize: '0.75rem', color: 'var(--color-text-secondary)' }}>
                                to {formatDateTime(alloc.endTime)}
                              </div>
                            </td>
                            <td>
                              <div style={{ fontSize: '0.8125rem' }}>
                                <span className={`tpo-badge ${alloc.isPublished ? 'active' : 'inactive'}`} style={{ fontSize: '0.7rem' }}>
                                  v{alloc.scheduleVersion || 1} • {alloc.isPublished ? 'Published' : 'Draft'}
                                </span>
                              </div>
                              <div style={{ fontSize: '0.7rem', color: 'var(--color-text-secondary)', marginTop: '2px' }}>
                                {alloc.generatedBy === 'SYSTEM_PROPOSAL' ? 'System Proposal' : 'Manual'}
                              </div>
                              {alloc.rescheduledAt && (
                                <div style={{ fontSize: '0.6875rem', color: 'var(--color-warning-text)', fontWeight: 500, marginTop: '2px' }}>
                                  Rescheduled
                                </div>
                              )}
                            </td>
                            <td>
                              {alloc.acknowledgementCount > 0 ? (
                                <span className="tpo-badge active" style={{ fontSize: '0.7rem' }}>
                                  Ack'd
                                </span>
                              ) : alloc.isPublished ? (
                                <span className="tpo-badge warning" style={{ fontSize: '0.7rem' }}>
                                  Pending Ack
                                </span>
                              ) : (
                                <span style={{ fontSize: '0.75rem', color: 'var(--color-text-muted)' }}>—</span>
                              )}
                            </td>
                            <td>
                              <span className={`tpo-badge ${alloc.status === 'SCHEDULED' ? 'active' : 'inactive'}`}>
                                {alloc.status}
                              </span>
                            </td>
                            <td style={{ maxWidth: '180px', fontSize: '0.8125rem' }}>
                              {alloc.notes || '—'}
                            </td>
                            <td style={{ textAlign: 'right' }}>
                              <div style={{ display: 'flex', gap: '6px', justifyContent: 'flex-end', alignItems: 'center' }}>
                                <button
                                  type="button"
                                  className="tpo-btn secondary sm"
                                  onClick={() => handleOpenHistoryModal(alloc)}
                                  title="View change history and audit timeline"
                                  aria-label="View History"
                                >
                                  <History size={13} style={{ marginRight: '4px' }} />
                                  View History
                                </button>
                                {alloc.status === 'SCHEDULED' && (
                                  <>
                                    <button
                                      type="button"
                                      className="tpo-btn secondary sm"
                                      onClick={() => handleOpenRescheduleModal(alloc)}
                                      title="Reschedule with conflict check and mandatory reason"
                                    >
                                      Reschedule
                                    </button>
                                    <button
                                      type="button"
                                      className="tpo-btn secondary sm"
                                      style={{ color: 'var(--color-primary)' }}
                                      onClick={() => handleOpenCancelModal(alloc)}
                                      title="Cancel interview allocation with mandatory reason"
                                    >
                                      Cancel
                                    </button>
                                  </>
                                )}
                                {alloc.status === 'CANCELLED' && (
                                  <span style={{ fontSize: '0.75rem', color: 'var(--color-text-muted)', fontStyle: 'italic' }}>
                                    Cancelled {alloc.cancellationReason ? `(${alloc.cancellationReason})` : ''}
                                  </span>
                                )}
                              </div>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            </>
          )}
        </section>
      )}

      {/* =================================================================== */}
      {/* MODALS */}
      {/* =================================================================== */}

      {/* Room Modal */}
      {showRoomModal && (
        <div className="tpo-modal-overlay">
          <div className="tpo-modal">
            <div className="tpo-modal-header">
              <h2>{editingRoom ? 'Edit Room' : 'Create Room / Venue'}</h2>
              <button type="button" className="tpo-btn secondary sm" onClick={() => setShowRoomModal(false)}>
                &times;
              </button>
            </div>
            <form onSubmit={handleSaveRoom}>
              <div className="tpo-form-group">
                <label htmlFor="room-name">Room / Venue Name *</label>
                <input
                  id="room-name"
                  type="text"
                  className="tpo-input"
                  placeholder="e.g. Lab 2, Conference Hall B"
                  value={roomForm.name}
                  onChange={(e) => setRoomForm({ ...roomForm, name: e.target.value })}
                  required
                />
              </div>

              <div className="tpo-form-group">
                <label htmlFor="room-building">Building</label>
                <input
                  id="room-building"
                  type="text"
                  className="tpo-input"
                  placeholder="e.g. Computer Science Block"
                  value={roomForm.building}
                  onChange={(e) => setRoomForm({ ...roomForm, building: e.target.value })}
                />
              </div>

              <div className="tpo-form-group">
                <label htmlFor="room-location">Location Detail / Floor</label>
                <input
                  id="room-location"
                  type="text"
                  className="tpo-input"
                  placeholder="e.g. 2nd Floor, Room 204"
                  value={roomForm.locationDetail}
                  onChange={(e) => setRoomForm({ ...roomForm, locationDetail: e.target.value })}
                />
              </div>

              <div className="tpo-form-group">
                <label htmlFor="room-capacity">Concurrent Interview Capacity *</label>
                <input
                  id="room-capacity"
                  type="number"
                  min="1"
                  className="tpo-input"
                  value={roomForm.capacity}
                  onChange={(e) => setRoomForm({ ...roomForm, capacity: e.target.value })}
                  required
                />
                <div className="tpo-form-help">Number of interview tables or candidates this room can host simultaneously.</div>
              </div>

              <div className="tpo-form-group">
                <label htmlFor="room-notes">Notes</label>
                <textarea
                  id="room-notes"
                  rows="2"
                  className="tpo-textarea"
                  placeholder="Whiteboard, projector, power backup, etc."
                  value={roomForm.notes}
                  onChange={(e) => setRoomForm({ ...roomForm, notes: e.target.value })}
                />
              </div>

              <div className="tpo-modal-actions">
                <button
                  type="button"
                  className="tpo-btn secondary"
                  onClick={() => setShowRoomModal(false)}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="tpo-btn primary"
                  disabled={submitting}
                >
                  {submitting ? 'Saving...' : editingRoom ? 'Update Room' : 'Create Room'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Panel Modal */}
      {showPanelModal && (
        <div className="tpo-modal-overlay">
          <div className="tpo-modal">
            <div className="tpo-modal-header">
              <h2>{editingPanel ? 'Edit Panel' : 'Create Interview Panel'}</h2>
              <button type="button" className="tpo-btn secondary sm" onClick={() => setShowPanelModal(false)}>
                &times;
              </button>
            </div>
            <form onSubmit={handleSavePanel}>
              <div className="tpo-form-group">
                <label htmlFor="panel-name">Panel Name *</label>
                <input
                  id="panel-name"
                  type="text"
                  className="tpo-input"
                  placeholder="e.g. Technical Panel A - Systems"
                  value={panelForm.name}
                  onChange={(e) => setPanelForm({ ...panelForm, name: e.target.value })}
                  required
                />
              </div>

              <div className="tpo-form-group">
                <label htmlFor="panel-drive">Associated Drive (Optional)</label>
                <select
                  id="panel-drive"
                  className="tpo-select"
                  value={panelForm.driveId}
                  onChange={(e) => setPanelForm({ ...panelForm, driveId: e.target.value })}
                >
                  <option value="">-- General College Panel Pool --</option>
                  {drives.map((d) => (
                    <option key={d.id} value={d.id}>
                      {d.title || `Drive #${d.id}`} ({d.status})
                    </option>
                  ))}
                </select>
                <div className="tpo-form-help">Leave empty to keep this panel in the college-wide interviewer pool.</div>
              </div>

              <div className="tpo-form-group">
                <label htmlFor="panel-desc">Description</label>
                <textarea
                  id="panel-desc"
                  rows="3"
                  className="tpo-textarea"
                  placeholder="Panel focus area, technical domains, or instructions"
                  value={panelForm.description}
                  onChange={(e) => setPanelForm({ ...panelForm, description: e.target.value })}
                />
              </div>

              <div className="tpo-modal-actions">
                <button
                  type="button"
                  className="tpo-btn secondary"
                  onClick={() => setShowPanelModal(false)}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="tpo-btn primary"
                  disabled={submitting}
                >
                  {submitting ? 'Saving...' : editingPanel ? 'Update Panel' : 'Create Panel'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Member Modal */}
      {showMemberModal && (
        <div className="tpo-modal-overlay">
          <div className="tpo-modal">
            <div className="tpo-modal-header">
              <h2>{editingMember ? 'Edit Interviewer' : `Assign Interviewer to ${selectedPanelForMember?.name}`}</h2>
              <button type="button" className="tpo-btn secondary sm" onClick={() => setShowMemberModal(false)}>
                &times;
              </button>
            </div>
            <form onSubmit={handleSaveMember}>
              <div className="tpo-form-group">
                <label htmlFor="member-name">Interviewer Full Name *</label>
                <input
                  id="member-name"
                  type="text"
                  className="tpo-input"
                  placeholder="e.g. Priya Sharma"
                  value={memberForm.name}
                  onChange={(e) => setMemberForm({ ...memberForm, name: e.target.value })}
                  required
                />
              </div>

              <div className="tpo-form-group">
                <label htmlFor="member-email">Interviewer Email *</label>
                <input
                  id="member-email"
                  type="email"
                  className="tpo-input"
                  placeholder="e.g. priya.sharma@company.com"
                  value={memberForm.email}
                  onChange={(e) => setMemberForm({ ...memberForm, email: e.target.value })}
                  required
                />
                <div className="tpo-form-help">Email must be unique within this interview panel.</div>
              </div>

              <div className="tpo-form-group">
                <label htmlFor="member-phone">Phone Number</label>
                <input
                  id="member-phone"
                  type="tel"
                  className="tpo-input"
                  placeholder="e.g. +91 98765 43210"
                  value={memberForm.phone}
                  onChange={(e) => setMemberForm({ ...memberForm, phone: e.target.value })}
                />
              </div>

              <div className="tpo-form-group">
                <label htmlFor="member-role">Role Title / Designation</label>
                <input
                  id="member-role"
                  type="text"
                  className="tpo-input"
                  placeholder="e.g. Senior Software Engineer / Hiring Manager"
                  value={memberForm.roleTitle}
                  onChange={(e) => setMemberForm({ ...memberForm, roleTitle: e.target.value })}
                />
              </div>

              <div className="tpo-modal-actions">
                <button
                  type="button"
                  className="tpo-btn secondary"
                  onClick={() => setShowMemberModal(false)}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="tpo-btn primary"
                  disabled={submitting}
                >
                  {submitting ? 'Saving...' : editingMember ? 'Update Interviewer' : 'Assign Interviewer'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Availability Slot Modal */}
      {showSlotModal && (
        <div className="tpo-modal-overlay">
          <div className="tpo-modal">
            <div className="tpo-modal-header">
              <h2>Add Availability Slot for {selectedMember?.name}</h2>
              <button type="button" className="tpo-btn secondary sm" onClick={() => setShowSlotModal(false)}>
                &times;
              </button>
            </div>
            <form onSubmit={handleSaveSlot}>
              <div style={{ background: 'var(--color-primary-subtle)', border: '1px solid var(--color-primary-border)', borderRadius: '6px', padding: '10px 12px', marginBottom: '16px', fontSize: '0.8125rem', color: 'var(--color-text-primary)' }}>
                ℹ️ <strong>Campus Local Date/Time:</strong> Inputs represent the physical campus schedule (IST). Overlapping availability intervals for the same interviewer will be rejected.
              </div>

              <div className="tpo-form-group">
                <label htmlFor="slot-start">Start Time *</label>
                <input
                  id="slot-start"
                  type="datetime-local"
                  className="tpo-input"
                  value={slotForm.startTime}
                  onChange={(e) => setSlotForm({ ...slotForm, startTime: e.target.value })}
                  required
                />
              </div>

              <div className="tpo-form-group">
                <label htmlFor="slot-end">End Time *</label>
                <input
                  id="slot-end"
                  type="datetime-local"
                  className="tpo-input"
                  value={slotForm.endTime}
                  onChange={(e) => setSlotForm({ ...slotForm, endTime: e.target.value })}
                  required
                />
                <div className="tpo-form-help">Must be strictly after the start time.</div>
              </div>

              <div className="tpo-form-group">
                <label htmlFor="slot-notes">Notes (Optional)</label>
                <input
                  id="slot-notes"
                  type="text"
                  className="tpo-input"
                  placeholder="e.g. Available for 45-min rounds, lunch break at 1 PM"
                  value={slotForm.notes}
                  onChange={(e) => setSlotForm({ ...slotForm, notes: e.target.value })}
                />
              </div>

              <div className="tpo-modal-actions">
                <button
                  type="button"
                  className="tpo-btn secondary"
                  onClick={() => setShowSlotModal(false)}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="tpo-btn primary"
                  disabled={submitting}
                >
                  {submitting ? 'Saving...' : 'Add Slot'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Allocation Modal */}
      {showAllocationModal && (
        <div className="tpo-modal-overlay">
          <div className="tpo-modal" style={{ maxWidth: '640px' }}>
            <div className="tpo-modal-header">
              <h2>{editingAllocation ? 'Reschedule Interview Allocation' : 'Schedule Interview Allocation'}</h2>
              <button type="button" className="tpo-btn secondary sm" onClick={() => setShowAllocationModal(false)}>
                &times;
              </button>
            </div>

            {modalConflictError && (
              <div className="tpo-scheduling-alert error" style={{ margin: '16px 24px 0 24px' }}>
                <span>{modalConflictError}</span>
              </div>
            )}

            {conflictCheckResult && (
              <div
                className={`tpo-conflict-box ${conflictCheckResult.hasConflict ? 'error' : 'success'}`}
                style={{ margin: '16px 24px 0 24px' }}
              >
                {conflictCheckResult.hasConflict ? (
                  <div>
                    <strong>Scheduling Conflict Detected:</strong> {conflictCheckResult.message}
                    {conflictCheckResult.details?.length > 0 && (
                      <ul style={{ margin: '6px 0 0 16px', padding: 0 }}>
                        {conflictCheckResult.details.map((d, i) => (
                          <li key={i}>{d}</li>
                        ))}
                      </ul>
                    )}
                  </div>
                ) : (
                  <div>All resources (room, student, interviewer) are available for this slot!</div>
                )}
              </div>
            )}

            <form onSubmit={handleSaveAllocation}>
              {/* Student selection (disabled if editing) */}
              <div className="tpo-form-group">
                <label htmlFor="alloc-student">Student Participant *</label>
                <select
                  id="alloc-student"
                  className="tpo-select"
                  disabled={Boolean(editingAllocation)}
                  value={allocationForm.studentId}
                  onChange={(e) => setAllocationForm({ ...allocationForm, studentId: e.target.value })}
                  required
                >
                  <option value="">-- Choose Student --</option>
                  {roundParticipants.map((p) => (
                    <option key={p.studentId} value={p.studentId}>
                      {p.studentName || p.studentEmail} {p.rollNumber ? `(${p.rollNumber})` : ''}
                    </option>
                  ))}
                </select>
                {roundParticipants.length === 0 && (
                  <div className="tpo-form-help" style={{ color: 'var(--color-primary)' }}>
                    No qualified applicants found for this round.
                  </div>
                )}
              </div>

              {/* Room selection */}
              <div className="tpo-form-group">
                <label htmlFor="alloc-room">Interview Room / Venue *</label>
                <select
                  id="alloc-room"
                  className="tpo-select"
                  value={allocationForm.roomId}
                  onChange={(e) => setAllocationForm({ ...allocationForm, roomId: e.target.value })}
                  required
                >
                  <option value="">-- Choose Room --</option>
                  {rooms.filter((r) => r.isActive).map((r) => (
                    <option key={r.id} value={r.id}>
                      {r.name} ({r.building || 'Campus Venue'}{r.capacity ? `, Cap: ${r.capacity}` : ''})
                    </option>
                  ))}
                </select>
              </div>

              {/* Panel selection */}
              <div className="tpo-form-row">
                <div className="tpo-form-group">
                  <label htmlFor="alloc-panel">Interview Panel *</label>
                  <select
                    id="alloc-panel"
                    className="tpo-select"
                    value={allocationForm.panelId}
                    onChange={(e) => {
                      setAllocationForm({
                        ...allocationForm,
                        panelId: e.target.value,
                        panelMemberId: '',
                      });
                    }}
                    required
                  >
                    <option value="">-- Choose Panel --</option>
                    {panels.filter((p) => p.isActive).map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.name}
                      </option>
                    ))}
                  </select>
                </div>

                <div className="tpo-form-group">
                  <label htmlFor="alloc-member">Interviewer (Optional)</label>
                  <select
                    id="alloc-member"
                    className="tpo-select"
                    value={allocationForm.panelMemberId}
                    onChange={(e) => setAllocationForm({ ...allocationForm, panelMemberId: e.target.value })}
                  >
                    <option value="">-- Entire Panel --</option>
                    {panels
                      .find((p) => String(p.id) === String(allocationForm.panelId))
                      ?.members?.filter((m) => m.isActive)
                      ?.map((m) => (
                        <option key={m.id} value={m.id}>
                          {m.name} ({m.email})
                        </option>
                      ))}
                  </select>
                </div>
              </div>

              {/* Time interval */}
              <div className="tpo-form-row">
                <div className="tpo-form-group">
                  <label htmlFor="alloc-start">Start Time (Campus Time) *</label>
                  <input
                    id="alloc-start"
                    type="datetime-local"
                    className="tpo-input"
                    value={allocationForm.startTime}
                    onChange={(e) => setAllocationForm({ ...allocationForm, startTime: e.target.value })}
                    required
                  />
                </div>
                <div className="tpo-form-group">
                  <label htmlFor="alloc-end">End Time (Campus Time) *</label>
                  <input
                    id="alloc-end"
                    type="datetime-local"
                    className="tpo-input"
                    value={allocationForm.endTime}
                    onChange={(e) => setAllocationForm({ ...allocationForm, endTime: e.target.value })}
                    required
                  />
                </div>
              </div>

              {/* Special Instructions */}
              <div className="tpo-form-group">
                <label htmlFor="alloc-notes">Special Instructions (Optional)</label>
                <textarea
                  id="alloc-notes"
                  className="tpo-input"
                  rows={2}
                  placeholder="e.g. Bring hard copy of resume and coding portfolio"
                  value={allocationForm.notes}
                  onChange={(e) => setAllocationForm({ ...allocationForm, notes: e.target.value })}
                />
              </div>

              {/* Pre-check Conflict Button & Actions */}
              <div className="tpo-modal-actions" style={{ justifyContent: 'space-between', alignItems: 'center' }}>
                <button
                  type="button"
                  className="tpo-btn secondary"
                  onClick={handleRunConflictCheck}
                  disabled={checkingConflict || !allocationForm.roomId || !allocationForm.startTime || !allocationForm.endTime}
                >
                  {checkingConflict ? 'Checking...' : 'Check Conflicts'}
                </button>

                <div style={{ display: 'flex', gap: '10px' }}>
                  <button
                    type="button"
                    className="tpo-btn secondary"
                    onClick={() => setShowAllocationModal(false)}
                  >
                    Cancel
                  </button>
                  <button
                    type="submit"
                    className="tpo-btn primary"
                    disabled={submitting}
                  >
                    {submitting ? 'Allocating...' : editingAllocation ? 'Update Allocation' : 'Confirm Allocation'}
                  </button>
                </div>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* T38: Deterministic Proposal Generation Modal */}
      {showProposalModal && (
        <div className="tpo-modal-overlay">
          <div className="tpo-modal" style={{ maxWidth: '640px' }}>
            <div className="tpo-modal-header">
              <h2>Generate Deterministic Schedule Proposal</h2>
              <button type="button" className="tpo-btn secondary sm" onClick={() => setShowProposalModal(false)}>
                &times;
              </button>
            </div>

            <p style={{ margin: '8px 24px 16px 24px', fontSize: '0.875rem', color: 'var(--color-text-secondary)' }}>
              The deterministic algorithm sorts candidates by roll number, matches them to earliest interviewer availability slots, and allocates available rooms without resource collisions.
            </p>

            <form onSubmit={handleGenerateProposal}>
              <div className="tpo-form-row">
                <div className="tpo-form-group">
                  <label htmlFor="prop-slot-duration">Interview Duration (Minutes) *</label>
                  <input
                    id="prop-slot-duration"
                    type="number"
                    min="15"
                    max="180"
                    step="5"
                    className="tpo-input"
                    value={proposalForm.slotDurationMinutes}
                    onChange={(e) => setProposalForm({ ...proposalForm, slotDurationMinutes: e.target.value })}
                    required
                  />
                  <div className="tpo-form-help">Default: 45 minutes</div>
                </div>

                <div className="tpo-form-group">
                  <label htmlFor="prop-break-duration">Break Between Slots (Minutes) *</label>
                  <input
                    id="prop-break-duration"
                    type="number"
                    min="0"
                    max="60"
                    step="5"
                    className="tpo-input"
                    value={proposalForm.breakDurationMinutes}
                    onChange={(e) => setProposalForm({ ...proposalForm, breakDurationMinutes: e.target.value })}
                    required
                  />
                  <div className="tpo-form-help">Default: 15 minutes</div>
                </div>
              </div>

              <div className="tpo-form-row">
                <div className="tpo-form-group">
                  <label htmlFor="prop-window-start">Window Start Time *</label>
                  <input
                    id="prop-window-start"
                    type="datetime-local"
                    className="tpo-input"
                    value={proposalForm.windowStart}
                    onChange={(e) => setProposalForm({ ...proposalForm, windowStart: e.target.value })}
                    required
                  />
                </div>

                <div className="tpo-form-group">
                  <label htmlFor="prop-window-end">Window End Time *</label>
                  <input
                    id="prop-window-end"
                    type="datetime-local"
                    className="tpo-input"
                    value={proposalForm.windowEnd}
                    onChange={(e) => setProposalForm({ ...proposalForm, windowEnd: e.target.value })}
                    required
                  />
                </div>
              </div>

              {/* Panel Selection Checkboxes */}
              <div className="tpo-form-group">
                <label>Eligible Interview Panels *</label>
                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(220px, 1fr))', gap: '8px', marginTop: '6px' }}>
                  {panels.filter((p) => p.isActive).map((panel) => {
                    const checked = proposalForm.panelIds.includes(panel.id);
                    return (
                      <label
                        key={panel.id}
                        style={{
                          display: 'flex',
                          alignItems: 'center',
                          gap: '8px',
                          padding: '6px 10px',
                          background: checked ? 'var(--color-input-bg)' : 'var(--color-surface)',
                          border: checked ? '1px solid var(--color-input-focus-border)' : '1px solid var(--color-border)',
                          borderRadius: '6px',
                          cursor: 'pointer',
                          fontSize: '0.85rem',
                        }}
                      >
                        <input
                          type="checkbox"
                          checked={checked}
                          onChange={(e) => {
                            if (e.target.checked) {
                              setProposalForm({ ...proposalForm, panelIds: [...proposalForm.panelIds, panel.id] });
                            } else {
                              setProposalForm({ ...proposalForm, panelIds: proposalForm.panelIds.filter((id) => id !== panel.id) });
                            }
                          }}
                        />
                        <span>{panel.name}</span>
                      </label>
                    );
                  })}
                </div>
                {panels.filter((p) => p.isActive).length === 0 && (
                  <div style={{ color: 'var(--color-primary)', fontSize: '0.8125rem' }}>No active panels available for this drive/round.</div>
                )}
              </div>

              {/* Room Selection Checkboxes */}
              <div className="tpo-form-group">
                <label>Eligible Interview Rooms *</label>
                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(220px, 1fr))', gap: '8px', marginTop: '6px' }}>
                  {rooms.filter((r) => r.isActive).map((room) => {
                    const checked = proposalForm.roomIds.includes(room.id);
                    return (
                      <label
                        key={room.id}
                        style={{
                          display: 'flex',
                          alignItems: 'center',
                          gap: '8px',
                          padding: '6px 10px',
                          background: checked ? 'var(--color-input-bg)' : 'var(--color-surface)',
                          border: checked ? '1px solid var(--color-input-focus-border)' : '1px solid var(--color-border)',
                          borderRadius: '6px',
                          cursor: 'pointer',
                          fontSize: '0.85rem',
                        }}
                      >
                        <input
                          type="checkbox"
                          checked={checked}
                          onChange={(e) => {
                            if (e.target.checked) {
                              setProposalForm({ ...proposalForm, roomIds: [...proposalForm.roomIds, room.id] });
                            } else {
                              setProposalForm({ ...proposalForm, roomIds: proposalForm.roomIds.filter((id) => id !== room.id) });
                            }
                          }}
                        />
                        <span>{room.name} ({room.building || 'Campus'})</span>
                      </label>
                    );
                  })}
                </div>
                {rooms.filter((r) => r.isActive).length === 0 && (
                  <div style={{ color: 'var(--color-primary)', fontSize: '0.8125rem' }}>No active interview rooms found.</div>
                )}
              </div>

              <div className="tpo-modal-actions">
                <button
                  type="button"
                  className="tpo-btn secondary"
                  onClick={() => setShowProposalModal(false)}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="tpo-btn primary"
                  disabled={submitting || proposalForm.panelIds.length === 0 || proposalForm.roomIds.length === 0}
                >
                  {submitting ? 'Computing Schedule...' : 'Generate Proposal'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Reject Proposal Reason Modal */}
      {rejectModal.show && (
        <div className="tpo-modal-overlay">
          <div className="tpo-modal" style={{ maxWidth: '480px' }}>
            <div className="tpo-modal-header">
              <h2>Reject Proposed Slot</h2>
              <button
                type="button"
                className="tpo-btn secondary sm"
                onClick={() => setRejectModal({ show: false, allocationId: null, studentName: '', reason: '' })}
              >
                &times;
              </button>
            </div>
            <form onSubmit={handleConfirmRejectProposal}>
              <div className="tpo-form-group">
                <p style={{ margin: '0 0 12px 0', fontSize: '0.875rem', color: 'var(--color-text-secondary)' }}>
                  Are you sure you want to reject the proposed interview for <strong>{rejectModal.studentName}</strong>?
                </p>
                <label htmlFor="reject-reason">Reason for Rejection</label>
                <textarea
                  id="reject-reason"
                  className="tpo-textarea"
                  rows="3"
                  placeholder="e.g. Panel time conflict, candidate requested change"
                  value={rejectModal.reason}
                  onChange={(e) => setRejectModal({ ...rejectModal, reason: e.target.value })}
                />
              </div>

              <div className="tpo-modal-actions">
                <button
                  type="button"
                  className="tpo-btn secondary"
                  onClick={() => setRejectModal({ show: false, allocationId: null, studentName: '', reason: '' })}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="tpo-btn primary"
                  disabled={submitting}
                >
                  {submitting ? 'Rejecting...' : 'Confirm Reject'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Day 20: Publish Schedule Modal */}
      {showPublishModal && (
        <div className="tpo-modal-overlay" onClick={() => setShowPublishModal(false)}>
          <div className="tpo-modal" onClick={(e) => e.stopPropagation()}>
            <div className="tpo-modal-header">
              <h2>Publish Interview Schedule</h2>
              <button
                type="button"
                className="tpo-btn secondary sm"
                onClick={() => setShowPublishModal(false)}
              >
                &times;
              </button>
            </div>
            <form onSubmit={handlePublishSchedule}>
              <div className="tpo-modal-body">
                <p style={{ margin: '0 0 12px 0', fontSize: '0.875rem', color: 'var(--color-text-primary)' }}>
                  You are publishing the schedule for <strong>Round {roundsForDrive.find((r) => String(r.id) === String(allocationRoundId))?.name || 'Round'}</strong>.
                </p>

                <div style={{ background: 'var(--color-primary-subtle)', border: '1px solid var(--color-primary-border)', borderRadius: '8px', padding: '12px', marginBottom: '16px', fontSize: '0.85rem', color: 'var(--color-text-primary)' }}>
                  <strong>Ready to Publish:</strong> {allocations.filter((a) => a.status === 'SCHEDULED').length} interview slot(s) will be published to candidate dashboards.
                </div>

                <div style={{ background: 'var(--color-warning-light)', border: '1px solid var(--color-warning-border)', borderRadius: '8px', padding: '12px', marginBottom: '16px', fontSize: '0.85rem', color: 'var(--color-warning-text)' }}>
                  <strong>Transactional Conflict Revalidation (T39):</strong>
                  <br />
                  Before publishing, the system validates room availability, panel member registrations, and candidate schedules transactionally. If any collision exists, the publication is aborted atomically with zero partial publishes.
                </div>

                {publishConflictError && (
                  <div className="tpo-conflict-box error" style={{ marginBottom: '16px' }}>
                    <strong>Publication Rejected (Conflict Found):</strong>
                    <div style={{ whiteSpace: 'pre-wrap', marginTop: '6px', fontSize: '0.85rem' }}>
                      {publishConflictError}
                    </div>
                  </div>
                )}

                <div className="tpo-form-group">
                  <label htmlFor="publish-notes">Publication Notes (Optional)</label>
                  <textarea
                    id="publish-notes"
                    className="tpo-textarea"
                    rows="3"
                    placeholder="e.g. Round 1 Technical interviews schedule. Please arrive 15 minutes before your slot."
                    value={publishNotes}
                    onChange={(e) => setPublishNotes(e.target.value)}
                  />
                </div>
              </div>

              <div className="tpo-modal-actions">
                <button
                  type="button"
                  className="tpo-btn secondary"
                  onClick={() => setShowPublishModal(false)}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="tpo-btn primary"
                  disabled={submitting}
                >
                  {submitting ? 'Validating & Publishing...' : 'Confirm & Publish Schedule'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Day 20: Published Schedule Versions Modal */}
      {showVersionsModal && (
        <div className="tpo-modal-overlay" onClick={() => setShowVersionsModal(false)}>
          <div className="tpo-modal" style={{ maxWidth: '680px' }} onClick={(e) => e.stopPropagation()}>
            <div className="tpo-modal-header">
              <h2>Published Schedule Versions</h2>
              <button
                type="button"
                className="tpo-btn secondary sm"
                onClick={() => setShowVersionsModal(false)}
              >
                &times;
              </button>
            </div>
            <div className="tpo-modal-body">
              {loadingVersions ? (
                <div style={{ textAlign: 'center', padding: '24px', color: 'var(--color-text-secondary)' }}>
                  Loading schedule versions...
                </div>
              ) : publishedVersions.length === 0 ? (
                <div className="tpo-empty-state">
                  <h3>No versions published yet</h3>
                  <p>When you publish a schedule, an immutable audit version record is created here.</p>
                </div>
              ) : (
                <div className="tpo-table-container">
                  <table className="tpo-table" aria-label="Schedule publication version history">
                    <thead>
                      <tr>
                        <th scope="col">Version</th>
                        <th scope="col">Published At</th>
                        <th scope="col">Published By</th>
                        <th scope="col">Allocations</th>
                        <th scope="col">Notes</th>
                      </tr>
                    </thead>
                    <tbody>
                      {publishedVersions.map((v) => (
                        <tr key={v.id}>
                          <td>
                            <span className="tpo-badge active">v{v.scheduleVersion}</span>
                          </td>
                          <td style={{ fontSize: '0.85rem' }}>{formatDateTime(v.publishedAt)}</td>
                          <td style={{ fontSize: '0.85rem', color: 'var(--color-text-primary)' }}>{v.publishedByEmail}</td>
                          <td style={{ fontWeight: 600 }}>{v.totalAllocations}</td>
                          <td style={{ fontSize: '0.85rem', color: 'var(--color-text-secondary)' }}>{v.notes || '—'}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
            <div className="tpo-modal-actions">
              <button
                type="button"
                className="tpo-btn secondary"
                onClick={() => setShowVersionsModal(false)}
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Day 20: Reschedule Modal (Mandatory Reason + Conflict Check) */}
      {rescheduleModal.show && rescheduleModal.allocation && (
        <div className="tpo-modal-overlay" onClick={() => setRescheduleModal({ ...rescheduleModal, show: false })}>
          <div className="tpo-modal" onClick={(e) => e.stopPropagation()}>
            <div className="tpo-modal-header">
              <h2>Reschedule Interview Slot (T40)</h2>
              <button
                type="button"
                className="tpo-btn secondary sm"
                onClick={() => setRescheduleModal({ ...rescheduleModal, show: false })}
              >
                &times;
              </button>
            </div>
            <form onSubmit={handleSaveReschedule}>
              <div className="tpo-modal-body">
                <div style={{ background: 'var(--color-surface)', border: '1px solid var(--color-border)', borderRadius: '8px', padding: '12px', marginBottom: '16px' }}>
                  <div style={{ fontWeight: 600, color: 'var(--color-text-primary)' }}>
                    {rescheduleModal.allocation.studentName || rescheduleModal.allocation.studentEmail}
                  </div>
                  <div style={{ fontSize: '0.8rem', color: 'var(--color-text-secondary)', marginTop: '2px' }}>
                    Current Slot: {formatDateTime(rescheduleModal.allocation.startTime)} to {formatDateTime(rescheduleModal.allocation.endTime)}
                  </div>
                  <div style={{ fontSize: '0.8rem', color: 'var(--color-text-secondary)' }}>
                    Current Venue: {rescheduleModal.allocation.roomName} • Panel: {rescheduleModal.allocation.panelName}
                  </div>
                  <div style={{ fontSize: '0.75rem', color: 'var(--color-warning-text)', marginTop: '4px', fontWeight: 500 }}>
                    Note: Rescheduling will increment schedule version from v{rescheduleModal.allocation.scheduleVersion || 1} to v{(rescheduleModal.allocation.scheduleVersion || 1) + 1} and invalidate candidate acknowledgement.
                  </div>
                </div>

                {rescheduleModal.error && (
                  <div className="tpo-conflict-box error" style={{ marginBottom: '14px' }}>
                    {rescheduleModal.error}
                  </div>
                )}

                {rescheduleModal.conflictResult && (
                  <div className={`tpo-conflict-box ${rescheduleModal.conflictResult.hasConflict ? 'error' : 'success'}`} style={{ marginBottom: '14px' }}>
                    {rescheduleModal.conflictResult.hasConflict ? (
                      <>
                        <strong>Scheduling Conflict Detected:</strong>
                        <ul style={{ margin: '6px 0 0 16px', padding: 0, fontSize: '0.85rem' }}>
                          {rescheduleModal.conflictResult.details?.map((d, i) => (
                            <li key={i}>{d}</li>
                          ))}
                        </ul>
                      </>
                    ) : (
                      <span>Replacement slot is verified collision-free.</span>
                    )}
                  </div>
                )}

                <div className="tpo-form-row">
                  <div className="tpo-form-group">
                    <label htmlFor="resched-start">New Start Time *</label>
                    <input
                      id="resched-start"
                      type="datetime-local"
                      className="tpo-input"
                      value={rescheduleModal.newStartTime}
                      onChange={(e) => setRescheduleModal({ ...rescheduleModal, newStartTime: e.target.value })}
                      required
                    />
                  </div>
                  <div className="tpo-form-group">
                    <label htmlFor="resched-end">New End Time *</label>
                    <input
                      id="resched-end"
                      type="datetime-local"
                      className="tpo-input"
                      value={rescheduleModal.newEndTime}
                      onChange={(e) => setRescheduleModal({ ...rescheduleModal, newEndTime: e.target.value })}
                      required
                    />
                  </div>
                </div>

                <div className="tpo-form-row">
                  <div className="tpo-form-group">
                    <label htmlFor="resched-room">Interview Room / Venue *</label>
                    <select
                      id="resched-room"
                      className="tpo-select"
                      value={rescheduleModal.newRoomId}
                      onChange={(e) => setRescheduleModal({ ...rescheduleModal, newRoomId: e.target.value })}
                      required
                    >
                      <option value="">-- Select Room --</option>
                      {rooms.filter((r) => r.isActive).map((r) => (
                        <option key={r.id} value={r.id}>
                          {r.name} ({r.building})
                        </option>
                      ))}
                    </select>
                  </div>

                  <div className="tpo-form-group">
                    <label htmlFor="resched-member">Interviewer (Optional)</label>
                    <select
                      id="resched-member"
                      className="tpo-select"
                      value={rescheduleModal.newPanelMemberId}
                      onChange={(e) => setRescheduleModal({ ...rescheduleModal, newPanelMemberId: e.target.value })}
                    >
                      <option value="">-- Assigned Panel Pool --</option>
                      {panels
                        .find((p) => p.id === rescheduleModal.allocation.panelId)
                        ?.members?.filter((m) => m.isActive)
                        ?.map((m) => (
                          <option key={m.id} value={m.id}>
                            {m.name} ({m.email})
                          </option>
                        ))}
                    </select>
                  </div>
                </div>

                <div style={{ marginBottom: '14px' }}>
                  <button
                    type="button"
                    className="tpo-btn secondary sm"
                    onClick={handleCheckRescheduleConflict}
                    disabled={rescheduleModal.checkingConflict}
                  >
                    {rescheduleModal.checkingConflict ? 'Checking Conflicts...' : 'Check Replacement Conflicts'}
                  </button>
                </div>

                <div className="tpo-form-group">
                  <label htmlFor="resched-reason" style={{ color: 'var(--color-primary)', fontWeight: 600 }}>
                    Mandatory Reason for Rescheduling *
                  </label>
                  <textarea
                    id="resched-reason"
                    className="tpo-textarea"
                    rows="3"
                    placeholder="e.g. Candidate medical emergency, Interviewer delayed due to faculty meeting"
                    value={rescheduleModal.reason}
                    onChange={(e) => setRescheduleModal({ ...rescheduleModal, reason: e.target.value })}
                    required
                  />
                  <div style={{ fontSize: '0.75rem', color: 'var(--color-text-secondary)', marginTop: '2px' }}>
                    Reason is logged in the permanent audit history and shown to the candidate.
                  </div>
                </div>

                <div className="tpo-form-group">
                  <label htmlFor="resched-notes">Additional Instructions / Notes</label>
                  <textarea
                    id="resched-notes"
                    className="tpo-textarea"
                    rows="2"
                    placeholder="e.g. Please bring updated printed resume"
                    value={rescheduleModal.notes}
                    onChange={(e) => setRescheduleModal({ ...rescheduleModal, notes: e.target.value })}
                  />
                </div>
              </div>

              <div className="tpo-modal-actions">
                <button
                  type="button"
                  className="tpo-btn secondary"
                  onClick={() => setRescheduleModal({ ...rescheduleModal, show: false })}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="tpo-btn primary"
                  disabled={submitting}
                >
                  {submitting ? 'Rescheduling...' : 'Confirm Reschedule'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Day 20: Cancel Allocation Modal (Mandatory Reason + Slot Release) */}
      {cancelModal.show && cancelModal.allocation && (
        <div className="tpo-modal-overlay" onClick={() => setCancelModal({ ...cancelModal, show: false })}>
          <div className="tpo-modal" onClick={(e) => e.stopPropagation()}>
            <div className="tpo-modal-header">
              <h2>Cancel Interview Allocation (T40)</h2>
              <button
                type="button"
                className="tpo-btn secondary sm"
                onClick={() => setCancelModal({ ...cancelModal, show: false })}
              >
                &times;
              </button>
            </div>
            <form onSubmit={handleConfirmCancel}>
              <div className="tpo-modal-body">
                <div style={{ background: 'var(--color-primary-subtle)', border: '1px solid var(--color-primary-border)', borderRadius: '8px', padding: '12px', marginBottom: '16px' }}>
                  <div style={{ fontWeight: 600, color: 'var(--color-primary)' }}>
                    Candidate: {cancelModal.allocation.studentName || cancelModal.allocation.studentEmail}
                  </div>
                  <div style={{ fontSize: '0.8rem', color: 'var(--color-text-secondary)', marginTop: '2px' }}>
                    Slot: {formatDateTime(cancelModal.allocation.startTime)} in {cancelModal.allocation.roomName}
                  </div>
                  <div style={{ fontSize: '0.775rem', color: 'var(--color-primary)', marginTop: '4px' }}>
                    Cancelling this allocation immediately frees the room and interviewer slot for re-allocation, suppresses pending reminders, and notifies the candidate.
                  </div>
                </div>

                {cancelModal.error && (
                  <div className="tpo-conflict-box error" style={{ marginBottom: '14px' }}>
                    {cancelModal.error}
                  </div>
                )}

                <div className="tpo-form-group">
                  <label htmlFor="cancel-reason" style={{ color: 'var(--color-primary)', fontWeight: 600 }}>
                    Mandatory Cancellation Reason *
                  </label>
                  <textarea
                    id="cancel-reason"
                    className="tpo-textarea"
                    rows="3"
                    placeholder="e.g. Candidate withdrew application, Candidate absent / unreachable, Drive cancelled by company"
                    value={cancelModal.reason}
                    onChange={(e) => setCancelModal({ ...cancelModal, reason: e.target.value })}
                    required
                  />
                </div>
              </div>

              <div className="tpo-modal-actions">
                <button
                  type="button"
                  className="tpo-btn secondary"
                  onClick={() => setCancelModal({ ...cancelModal, show: false })}
                >
                  Close
                </button>
                <button
                  type="submit"
                  className="tpo-btn primary"
                  disabled={submitting}
                >
                  {submitting ? 'Cancelling...' : 'Confirm Cancellation'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Day 20: History Timeline Modal (Previous vs New Slot, Actor, Timestamp, Reason) */}
      {historyModal.show && historyModal.allocation && (
        <div className="tpo-modal-overlay" onClick={() => setHistoryModal({ ...historyModal, show: false })}>
          <div className="tpo-modal" style={{ maxWidth: '720px' }} onClick={(e) => e.stopPropagation()}>
            <div className="tpo-modal-header">
              <div>
                <h2>Audit &amp; Change History Timeline</h2>
                <div style={{ fontSize: '0.8125rem', color: 'var(--color-text-secondary)', marginTop: '2px' }}>
                  Candidate: <strong>{historyModal.allocation.studentName || historyModal.allocation.studentEmail}</strong> • Round {historyModal.allocation.roundName}
                </div>
              </div>
              <button
                type="button"
                className="tpo-btn secondary sm"
                onClick={() => setHistoryModal({ ...historyModal, show: false })}
              >
                &times;
              </button>
            </div>
            <div className="tpo-modal-body">
              {historyModal.loading ? (
                <div style={{ textAlign: 'center', padding: '24px', color: 'var(--color-text-secondary)' }}>
                  Loading history timeline...
                </div>
              ) : historyModal.error ? (
                <div className="tpo-conflict-box error">{historyModal.error}</div>
              ) : historyModal.history.length === 0 ? (
                <div className="tpo-empty-state">
                  <h3>No change history</h3>
                  <p>No changes or actions have been logged for this allocation yet.</p>
                </div>
              ) : (
                <div style={{ display: 'flex', flexDirection: 'column', gap: '14px', borderLeft: '2px solid var(--color-border)', paddingLeft: '16px', marginLeft: '6px' }}>
                  {historyModal.history.map((h) => (
                    <div key={h.id} style={{ position: 'relative' }}>
                      <div
                        style={{
                          position: 'absolute',
                          left: '-23px',
                          top: '6px',
                          width: '12px',
                          height: '12px',
                          borderRadius: '50%',
                          background:
                            h.actionType === 'PUBLISHED'
                              ? 'var(--color-primary)'
                              : h.actionType === 'RESCHEDULED'
                              ? 'var(--color-surface-muted)'
                              : 'var(--color-primary-light)',
                          border: '2px solid var(--color-surface)',
                        }}
                      />
                      <div style={{ background: 'var(--color-surface)', border: '1px solid var(--color-border)', borderRadius: '8px', padding: '12px 14px' }}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '6px', marginBottom: '6px' }}>
                          <span className={`tpo-badge ${h.actionType === 'PUBLISHED' ? 'active' : h.actionType === 'RESCHEDULED' ? 'warning' : 'inactive'}`}>
                            {h.actionType} (v{h.scheduleVersion})
                          </span>
                          <span style={{ fontSize: '0.75rem', color: 'var(--color-text-secondary)' }}>
                            {formatDateTime(h.createdAt)}
                          </span>
                        </div>

                        {h.actionType === 'RESCHEDULED' && (
                          <div style={{ fontSize: '0.8125rem', margin: '6px 0', color: 'var(--color-text-primary)' }}>
                            <div>
                              <strong>Previous Slot:</strong> {formatDateTime(h.previousStartTime)} to {formatDateTime(h.previousEndTime)} in {h.previousRoomName || 'Room'}
                              {h.previousMemberName ? ` (${h.previousMemberName})` : ''}
                            </div>
                            <div style={{ marginTop: '2px' }}>
                              <strong>Updated Slot:</strong> {formatDateTime(h.newStartTime)} to {formatDateTime(h.newEndTime)} in {h.newRoomName || 'Room'}
                              {h.newMemberName ? ` (${h.newMemberName})` : ''}
                            </div>
                          </div>
                        )}

                        {h.actionType === 'CANCELLED' && h.previousStartTime && (
                          <div style={{ fontSize: '0.8125rem', margin: '6px 0', color: 'var(--color-text-primary)' }}>
                            <strong>Cancelled Slot:</strong> {formatDateTime(h.previousStartTime)} in {h.previousRoomName}
                          </div>
                        )}

                        {h.reason && (
                          <div style={{ fontSize: '0.8125rem', color: 'var(--color-text-secondary)', marginTop: '4px' }}>
                            <strong>Reason:</strong> {h.reason}
                          </div>
                        )}

                        <div style={{ fontSize: '0.75rem', color: 'var(--color-text-muted)', marginTop: '6px' }}>
                          Actor: <strong>{h.actorEmail}</strong>
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
            <div className="tpo-modal-actions">
              <button
                type="button"
                className="tpo-btn secondary"
                onClick={() => setHistoryModal({ ...historyModal, show: false })}
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}

      {proposalsConfirm.isOpen && (
        <div
          className="tpo-modal-overlay"
          onClick={() => setProposalsConfirm({ isOpen: false, type: null, title: '', message: '', confirmLabel: '', isDestructive: false })}
          role="presentation"
        >
          <div
            className="tpo-modal"
            style={{ maxWidth: '440px' }}
            onClick={(e) => e.stopPropagation()}
            role="dialog"
            aria-modal="true"
            aria-labelledby="proposals-confirm-title"
          >
            <div className="tpo-modal-header">
              <h2 id="proposals-confirm-title" style={{ fontSize: '1.1rem', margin: 0 }}>
                {proposalsConfirm.title}
              </h2>
              <button
                type="button"
                className="tpo-btn secondary sm"
                onClick={() => setProposalsConfirm({ isOpen: false, type: null, title: '', message: '', confirmLabel: '', isDestructive: false })}
                aria-label="Close dialog"
              >
                <X size={16} />
              </button>
            </div>
            <div className="tpo-modal-body" style={{ padding: '20px 24px' }}>
              <p style={{ margin: '0 0 20px', color: 'var(--color-text-secondary)', fontSize: '0.875rem', lineHeight: 1.5 }}>
                {proposalsConfirm.message}
              </p>
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '10px' }}>
                <button
                  type="button"
                  className="tpo-btn secondary"
                  onClick={() => setProposalsConfirm({ isOpen: false, type: null, title: '', message: '', confirmLabel: '', isDestructive: false })}
                >
                  Cancel
                </button>
                <button
                  type="button"
                  className="tpo-btn primary"
                  style={proposalsConfirm.isDestructive ? { background: 'var(--color-danger)', borderColor: 'var(--color-danger)', color: 'var(--color-on-primary, #ffffff)' } : {}}
                  onClick={executeProposalsConfirm}
                >
                  {proposalsConfirm.confirmLabel}
                </button>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
