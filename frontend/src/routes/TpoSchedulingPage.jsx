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
  cancelAllocation,
  fetchScheduleQueue,
  generateScheduleProposal,
  fetchRoundProposals,
  acceptProposal,
  rejectProposal,
  acceptAllProposals,
  clearProposals,
} from '../api/authApi';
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
      .then((data) => setDrives(data || []))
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

  const handleCancelAllocation = async (alloc) => {
    const confirmCancel = window.confirm(`Cancel interview for ${alloc.studentName || alloc.studentEmail}? This will free the room and slot.`);
    if (!confirmCancel) return;
    try {
      setError('');
      await cancelAllocation(alloc.id, 'Cancelled by TPO');
      setSuccess('Interview allocation cancelled successfully.');
      loadAllocations();
      loadQueue();
    } catch (err) {
      setError(err.message || 'Failed to cancel allocation');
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

  const handleAcceptAllProposals = async () => {
    if (!window.confirm('Accept all proposed interview allocations? They will be locked into the draft schedule.')) {
      return;
    }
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
  };

  const handleClearProposals = async () => {
    if (!window.confirm('Discard all pending schedule proposals? This cannot be undone.')) {
      return;
    }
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
        <div className="tpo-scheduling-breadcrumb">
          <Link to="/tpo/drive-drafts">← Drives</Link>
          {filterDriveId && (
            <>
              <span className="separator">/</span>
              <Link to={`/tpo/drives/${filterDriveId}/rounds`}>Ordered Rounds</Link>
            </>
          )}
          <span className="separator">/</span>
          <span>Interview Scheduling Resources</span>
        </div>

        <div className="tpo-scheduling-title-row">
          <div>
            <h1>Interview Scheduling Resources</h1>
            <p className="tpo-scheduling-subtitle">
              Manage interview rooms, panel rosters, interviewer assignments, and calendar availability.
            </p>
          </div>
          <div className="tpo-scheduling-tz-pill" title="All interview availability is scheduled in college local time">
            <span>🕒 Campus Local Time (IST / UTC+5:30)</span>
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
        <section>
          <div className="tpo-section-actions">
            <div>
              <label style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', fontSize: '0.875rem' }}>
                <input
                  type="checkbox"
                  checked={panelsActiveOnly}
                  onChange={(e) => setPanelsActiveOnly(e.target.checked)}
                />
                Show active panels only
              </label>
            </div>
            <button
              type="button"
              className="tpo-btn primary"
              onClick={() => handleOpenPanelModal()}
            >
              + Create Interview Panel
            </button>
          </div>

          {loadingPanels ? (
            <div className="tpo-empty-state">Loading panels...</div>
          ) : panels.length === 0 ? (
            <div className="tpo-empty-state">
              <h3>No interview panels configured</h3>
              <p>Create panels to assign interviewers and organize technical or HR evaluations.</p>
            </div>
          ) : (
            <div className="tpo-resource-grid">
              {panels.map((panel) => (
                <div key={panel.id} className={`tpo-card ${!panel.isActive ? 'inactive' : ''}`}>
                  <div className="tpo-card-header">
                    <h3 className="tpo-card-title">{panel.name}</h3>
                    <span className={`tpo-badge ${panel.isActive ? 'active' : 'inactive'}`}>
                      {panel.isActive ? 'Active' : 'Disabled'}
                    </span>
                  </div>
                  <div className="tpo-card-body">
                    {panel.description && <p style={{ margin: '0 0 10px 0' }}>{panel.description}</p>}
                    {panel.driveTitle && (
                      <div className="tpo-card-field">
                        <strong>Drive:</strong> {panel.driveTitle}
                      </div>
                    )}
                    {panel.roundName && (
                      <div className="tpo-card-field">
                        <strong>Round:</strong> {panel.roundName}
                      </div>
                    )}

                    <div style={{ marginTop: '16px' }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '8px' }}>
                        <strong>Interviewers ({panel.members?.length || 0})</strong>
                        {panel.isActive && (
                          <button
                            type="button"
                            className="tpo-btn secondary sm"
                            onClick={() => handleOpenMemberModal(panel)}
                          >
                            + Assign Interviewer
                          </button>
                        )}
                      </div>

                      {panel.members?.length === 0 ? (
                        <p style={{ fontStyle: 'italic', color: '#94a3b8', margin: 0 }}>
                          No interviewers assigned yet.
                        </p>
                      ) : (
                        <div style={{ display: 'flex', flexDirection: 'column', gap: '8px' }}>
                          {panel.members.map((member) => (
                            <div
                              key={member.id}
                              style={{
                                padding: '8px 12px',
                                background: member.isActive ? '#f8fafc' : '#f1f5f9',
                                border: '1px solid #e2e8f0',
                                borderRadius: '6px',
                                display: 'flex',
                                justifyContent: 'space-between',
                                alignItems: 'center',
                                opacity: member.isActive ? 1 : 0.6,
                              }}
                            >
                              <div>
                                <div style={{ fontWeight: 600, color: '#0f172a' }}>{member.name}</div>
                                <div style={{ fontSize: '0.75rem', color: '#64748b' }}>
                                  {member.email} {member.roleTitle && `• ${member.roleTitle}`}
                                </div>
                              </div>
                              <div style={{ display: 'flex', gap: '6px' }}>
                                <button
                                  type="button"
                                  className="tpo-btn secondary sm"
                                  onClick={() => handleManageAvailability(panel, member)}
                                  title="View and manage availability slots"
                                >
                                  Availability ({member.availabilitySlotCount || 0})
                                </button>
                                <button
                                  type="button"
                                  className="tpo-btn secondary sm"
                                  onClick={() => handleToggleMember(member.id, member.isActive)}
                                >
                                  {member.isActive ? 'Disable' : 'Enable'}
                                </button>
                              </div>
                            </div>
                          ))}
                        </div>
                      )}
                    </div>
                  </div>

                  <div className="tpo-card-actions">
                    <button
                      type="button"
                      className="tpo-btn secondary sm"
                      onClick={() => handleOpenPanelModal(panel)}
                    >
                      Edit Panel
                    </button>
                    <button
                      type="button"
                      className="tpo-btn secondary sm"
                      onClick={() => handleTogglePanel(panel.id, panel.isActive)}
                    >
                      {panel.isActive ? 'Deactivate Panel' : 'Activate Panel'}
                    </button>
                  </div>
                </div>
              ))}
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
              <table className="tpo-table">
                <thead>
                  <tr>
                    <th>Room / Venue Name</th>
                    <th>Building</th>
                    <th>Location Details</th>
                    <th>Capacity</th>
                    <th>Status</th>
                    <th>Notes</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {rooms.map((room) => (
                    <tr key={room.id} className={!room.isActive ? 'inactive' : ''}>
                      <td style={{ fontWeight: 600, color: '#0f172a' }}>{room.name}</td>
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
          <div style={{ background: '#f8fafc', padding: '16px', borderRadius: '8px', border: '1px solid #e2e8f0', marginBottom: '20px' }}>
            <div style={{ display: 'flex', gap: '16px', flexWrap: 'wrap', alignItems: 'center' }}>
              <div>
                <label style={{ display: 'block', fontSize: '0.75rem', fontWeight: 600, color: '#64748b', marginBottom: '4px' }}>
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
                <label style={{ display: 'block', fontSize: '0.75rem', fontWeight: 600, color: '#64748b', marginBottom: '4px' }}>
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
              <div style={{ marginTop: '12px', fontSize: '0.8125rem', color: '#b91c1c' }}>
                ⚠️ This interviewer or their panel is inactive. Inactive interviewers cannot receive new availability slots.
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
              <table className="tpo-table">
                <thead>
                  <tr>
                    <th>Start Time (Campus Time)</th>
                    <th>End Time (Campus Time)</th>
                    <th>Status</th>
                    <th>Notes</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {availabilitySlots.map((slot) => (
                    <tr key={slot.id} className={!slot.isActive ? 'inactive' : ''}>
                      <td style={{ fontWeight: 600, color: '#0f172a' }}>{formatDateTime(slot.startTime)}</td>
                      <td style={{ fontWeight: 600, color: '#0f172a' }}>{formatDateTime(slot.endTime)}</td>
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
                <label style={{ display: 'block', fontSize: '0.75rem', fontWeight: 600, color: '#475569', marginBottom: '4px' }}>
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
                <label style={{ display: 'block', fontSize: '0.75rem', fontWeight: 600, color: '#475569', marginBottom: '4px' }}>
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
                    ⚡ Generate Proposal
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
                      <strong>⚠️ Insufficient Capacity Warning:</strong> {proposalResult.unallocatedCount} candidate(s) could not be scheduled in this proposal window.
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
                <div style={{ marginBottom: '32px', background: '#fffbeb', border: '1px solid #fde68a', borderRadius: '8px', padding: '16px' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px', flexWrap: 'wrap', gap: '8px' }}>
                    <div>
                      <h3 style={{ margin: 0, fontSize: '1.05rem', color: '#92400e', display: 'flex', alignItems: 'center', gap: '8px' }}>
                        <span>📋 Deterministic Proposals Awaiting Review</span>
                        <span className="tpo-badge warning">{proposals.length} Proposed</span>
                      </h3>
                      <p style={{ margin: '4px 0 0 0', fontSize: '0.8125rem', color: '#b45309' }}>
                        Deterministic matching algorithm assigned earliest available slots without collisions. Accept, adjust, or reject slots.
                      </p>
                    </div>
                    <div style={{ display: 'flex', gap: '8px' }}>
                      <button
                        type="button"
                        className="tpo-btn primary sm"
                        onClick={handleAcceptAllProposals}
                      >
                        ✓ Accept All Proposals
                      </button>
                      <button
                        type="button"
                        className="tpo-btn secondary sm"
                        style={{ color: '#b91c1c' }}
                        onClick={handleClearProposals}
                      >
                        Discard All
                      </button>
                    </div>
                  </div>

                  <div className="tpo-table-container">
                    <table className="tpo-table">
                      <thead>
                        <tr>
                          <th>Candidate</th>
                          <th>Room</th>
                          <th>Panel &amp; Interviewer</th>
                          <th>Proposed Time Slot</th>
                          <th style={{ textAlign: 'right' }}>Actions</th>
                        </tr>
                      </thead>
                      <tbody>
                        {proposals.map((prop) => (
                          <tr key={prop.id}>
                            <td>
                              <div style={{ fontWeight: 600, color: '#0f172a' }}>{prop.studentName || prop.studentEmail}</div>
                              <div style={{ fontSize: '0.75rem', color: '#64748b' }}>
                                {prop.studentRollNumber ? `Roll: ${prop.studentRollNumber} • ` : ''}{prop.studentEmail}
                              </div>
                            </td>
                            <td>
                              <div style={{ fontWeight: 600 }}>{prop.roomName}</div>
                              <div style={{ fontSize: '0.75rem', color: '#64748b' }}>{prop.roomBuilding}</div>
                            </td>
                            <td>
                              <div style={{ fontWeight: 600 }}>{prop.panelName}</div>
                              <div style={{ fontSize: '0.75rem', color: '#64748b' }}>
                                {prop.panelMemberName ? `${prop.panelMemberName}` : 'Entire Panel'}
                              </div>
                            </td>
                            <td>
                              <div style={{ fontWeight: 500, color: '#1e293b' }}>
                                {formatDateTime(prop.startTime)}
                              </div>
                              <div style={{ fontSize: '0.75rem', color: '#64748b' }}>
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
                                  style={{ color: '#b91c1c' }}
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
                    <h3 style={{ margin: 0, fontSize: '1.05rem', color: '#0f172a' }}>Candidate Scheduling Queue</h3>
                    <p style={{ margin: '4px 0 0 0', fontSize: '0.8125rem', color: '#64748b' }}>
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
                    <table className="tpo-table">
                      <thead>
                        <tr>
                          <th>Roll No</th>
                          <th>Candidate Name</th>
                          <th>Branch</th>
                          <th>Status</th>
                          <th>Allocated Time / Venue</th>
                          <th style={{ textAlign: 'right' }}>Action</th>
                        </tr>
                      </thead>
                      <tbody>
                        {scheduleQueue.map((item) => (
                          <tr key={item.studentId}>
                            <td style={{ fontWeight: 600 }}>{item.rollNumber || '—'}</td>
                            <td>
                              <div style={{ fontWeight: 600, color: '#0f172a' }}>{item.fullName || item.email}</div>
                              <div style={{ fontSize: '0.75rem', color: '#64748b' }}>{item.email}</div>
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
                                  <div style={{ color: '#64748b' }}>{item.roomName} • {item.panelName}</div>
                                </div>
                              ) : (
                                <span style={{ color: '#94a3b8' }}>Unscheduled</span>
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
                                <span style={{ fontSize: '0.75rem', color: '#16a34a' }}>✓ In Schedule</span>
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
                    <h3 style={{ margin: 0, fontSize: '1.05rem', color: '#0f172a' }}>Interview Allocations</h3>
                    <span className="tpo-badge inactive" style={{ background: '#f1f5f9', color: '#475569' }}>
                      Draft Version 1 (Unpublished)
                    </span>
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
                    <table className="tpo-table">
                      <thead>
                        <tr>
                          <th>Student</th>
                          <th>Interview Room</th>
                          <th>Panel &amp; Interviewer</th>
                          <th>Time Slot (Campus Local)</th>
                          <th>Source &amp; Version</th>
                          <th>Status</th>
                          <th>Instructions</th>
                          <th style={{ textAlign: 'right' }}>Actions</th>
                        </tr>
                      </thead>
                      <tbody>
                        {allocations.map((alloc) => (
                          <tr key={alloc.id} className={alloc.status === 'CANCELLED' ? 'inactive' : ''}>
                            <td>
                              <div style={{ fontWeight: 600, color: '#0f172a' }}>{alloc.studentName || alloc.studentEmail}</div>
                              <div style={{ fontSize: '0.75rem', color: '#64748b' }}>
                                {alloc.studentRollNumber ? `Roll: ${alloc.studentRollNumber} • ` : ''}{alloc.studentEmail}
                              </div>
                            </td>
                            <td>
                              <div style={{ fontWeight: 600 }}>{alloc.roomName}</div>
                              <div style={{ fontSize: '0.75rem', color: '#64748b' }}>
                                {alloc.roomBuilding}{alloc.roomCapacity ? ` (Cap: ${alloc.roomCapacity})` : ''}
                              </div>
                            </td>
                            <td>
                              <div style={{ fontWeight: 600 }}>{alloc.panelName}</div>
                              <div style={{ fontSize: '0.75rem', color: '#64748b' }}>
                                {alloc.panelMemberName ? `${alloc.panelMemberName} (${alloc.panelMemberEmail})` : 'Entire Panel'}
                              </div>
                            </td>
                            <td>
                              <div style={{ fontWeight: 500, color: '#1e293b' }}>
                                {formatDateTime(alloc.startTime)}
                              </div>
                              <div style={{ fontSize: '0.75rem', color: '#64748b' }}>
                                to {formatDateTime(alloc.endTime)}
                              </div>
                            </td>
                            <td>
                              <div style={{ fontSize: '0.8125rem' }}>
                                <span className="tpo-badge inactive" style={{ fontSize: '0.7rem' }}>
                                  v{alloc.scheduleVersion || 1} • {alloc.isPublished ? 'Published' : 'Draft'}
                                </span>
                              </div>
                              <div style={{ fontSize: '0.7rem', color: '#64748b', marginTop: '2px' }}>
                                {alloc.generatedBy === 'SYSTEM_PROPOSAL' ? 'System Proposal' : 'Manual'}
                              </div>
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
                              {alloc.status === 'SCHEDULED' && (
                                <div style={{ display: 'flex', gap: '6px', justifyContent: 'flex-end' }}>
                                  <button
                                    type="button"
                                    className="tpo-btn secondary sm"
                                    onClick={() => handleOpenAllocationModal(alloc)}
                                  >
                                    Reschedule
                                  </button>
                                  <button
                                    type="button"
                                    className="tpo-btn secondary sm"
                                    style={{ color: '#b91c1c' }}
                                    onClick={() => handleCancelAllocation(alloc)}
                                  >
                                    Cancel
                                  </button>
                                </div>
                              )}
                              {alloc.status === 'CANCELLED' && (
                                <span style={{ fontSize: '0.75rem', color: '#94a3b8', fontStyle: 'italic' }}>
                                  Cancelled {alloc.cancellationReason ? `(${alloc.cancellationReason})` : ''}
                                </span>
                              )}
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
              <div style={{ background: '#eff6ff', border: '1px solid #bfdbfe', borderRadius: '6px', padding: '10px 12px', marginBottom: '16px', fontSize: '0.8125rem', color: '#1e40af' }}>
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
                    <strong>⚠️ Scheduling Conflict Detected:</strong> {conflictCheckResult.message}
                    {conflictCheckResult.details?.length > 0 && (
                      <ul style={{ margin: '6px 0 0 16px', padding: 0 }}>
                        {conflictCheckResult.details.map((d, i) => (
                          <li key={i}>{d}</li>
                        ))}
                      </ul>
                    )}
                  </div>
                ) : (
                  <div>✓ All resources (room, student, interviewer) are available for this slot!</div>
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
                  <div className="tpo-form-help" style={{ color: '#b91c1c' }}>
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
                  {checkingConflict ? 'Checking...' : '🔍 Check Conflicts'}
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
              <h2>⚡ Generate Deterministic Schedule Proposal</h2>
              <button type="button" className="tpo-btn secondary sm" onClick={() => setShowProposalModal(false)}>
                &times;
              </button>
            </div>

            <p style={{ margin: '8px 24px 16px 24px', fontSize: '0.875rem', color: '#64748b' }}>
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
                          background: checked ? '#eff6ff' : '#f8fafc',
                          border: checked ? '1px solid #bfdbfe' : '1px solid #e2e8f0',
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
                  <div style={{ color: '#b91c1c', fontSize: '0.8125rem' }}>No active panels available for this drive/round.</div>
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
                          background: checked ? '#eff6ff' : '#f8fafc',
                          border: checked ? '1px solid #bfdbfe' : '1px solid #e2e8f0',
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
                  <div style={{ color: '#b91c1c', fontSize: '0.8125rem' }}>No active interview rooms found.</div>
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
                  {submitting ? 'Computing Schedule...' : '⚡ Generate Proposal'}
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
                <p style={{ margin: '0 0 12px 0', fontSize: '0.875rem', color: '#475569' }}>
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
                  style={{ background: '#dc2626', borderColor: '#dc2626' }}
                  disabled={submitting}
                >
                  {submitting ? 'Rejecting...' : 'Confirm Reject'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
