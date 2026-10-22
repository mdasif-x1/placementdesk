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
} from '../api/authApi';
import './TpoSchedulingPage.css';

export default function TpoSchedulingPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const initialTab = searchParams.get('tab') || 'panels';
  const filterDriveId = searchParams.get('driveId') || '';
  const filterRoundId = searchParams.get('roundId') || '';

  const [activeTab, setActiveTab] = useState(initialTab);
  const [drives, setDrives] = useState([]);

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
    </div>
  );
}
