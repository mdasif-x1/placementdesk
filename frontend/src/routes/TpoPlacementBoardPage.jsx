import { useState, useEffect, useCallback, useMemo } from 'react';
import { Link } from 'react-router-dom';
import {
  Calendar,
  Clock,
  MapPin,
  Users,
  CheckCircle2,
  AlertTriangle,
  RefreshCw,
  Search,
  Filter,
  Play,
  CheckCheck,
  UserX,
  UserCheck,
  PhoneCall,
  X,
  FileText,
  Building,
  AlertCircle,
} from 'lucide-react';
import {
  fetchTpoDriveDrafts,
  fetchDriveRounds,
  fetchPanels,
  fetchRooms,
  fetchPlacementBoard,
  transitionInterviewSession,
  getBoardEventsUrl,
} from '../api/authApi';
import { useLiveUpdates } from '../hooks/useLiveUpdates';
import './TpoPlacementBoardPage.css';

function formatTimeOnly(value) {
  if (!value) return '—';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return value;
  return d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}

function formatFullDateTime(value) {
  if (!value) return '—';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return value;
  return d.toLocaleString([], { dateStyle: 'short', timeStyle: 'short' });
}

export default function TpoPlacementBoardPage() {
  // Drives & Rounds
  const [drives, setDrives] = useState([]);
  const [selectedDriveId, setSelectedDriveId] = useState('');
  const [rounds, setRounds] = useState([]);
  const [selectedRoundId, setSelectedRoundId] = useState('');

  // Panels & Rooms for filters
  const [panels, setPanels] = useState([]);
  const [rooms, setRooms] = useState([]);
  const [selectedPanelId, setSelectedPanelId] = useState('');
  const [selectedRoomId, setSelectedRoomId] = useState('');

  // Search filter
  const [searchQuery, setSearchQuery] = useState('');

  // Mobile Column Selector
  const [activeMobileColumn, setActiveMobileColumn] = useState('ALL');

  // Board Data
  const [boardData, setBoardData] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [actionInProgressId, setActionInProgressId] = useState(null);

  // Action Note Modal
  const [noteModal, setNoteModal] = useState({
    show: false,
    session: null,
    action: '',
    actionTitle: '',
    notes: '',
  });

  // Load initial drives, panels, and rooms
  useEffect(() => {
    async function loadInitial() {
      try {
        const [driveList, panelList, roomList] = await Promise.all([
          fetchTpoDriveDrafts(),
          fetchPanels(),
          fetchRooms(),
        ]);
        const actualDrives = Array.isArray(driveList) ? driveList : driveList?.content || [];
        setDrives(actualDrives);
        setPanels(panelList || []);
        setRooms(roomList || []);

        if (actualDrives.length > 0) {
          setSelectedDriveId(String(actualDrives[0].id));
        }
      } catch (err) {
        setError(err.message || 'Failed to initialize placement day board');
      }
    }
    loadInitial();
  }, []);

  // When drive changes, load rounds
  useEffect(() => {
    if (!selectedDriveId) {
      setRounds([]);
      setSelectedRoundId('');
      return;
    }

    async function loadRounds() {
      try {
        const roundList = await fetchDriveRounds(selectedDriveId);
        setRounds(roundList || []);
        if (roundList && roundList.length > 0) {
          setSelectedRoundId(String(roundList[0].id));
        } else {
          setSelectedRoundId('');
        }
      } catch (err) {
        setError(err.message || 'Failed to load drive rounds');
      }
    }
    loadRounds();
  }, [selectedDriveId]);

  // Load Board Sessions
  const loadBoard = useCallback(async () => {
    if (!selectedRoundId) {
      setBoardData(null);
      return;
    }

    try {
      setLoading(true);
      setError('');
      const data = await fetchPlacementBoard(selectedRoundId, {
        panelId: selectedPanelId || undefined,
        roomId: selectedRoomId || undefined,
      });
      setBoardData(data);
    } catch (err) {
      setError(err.message || 'Failed to load placement-day board');
    } finally {
      setLoading(false);
    }
  }, [selectedRoundId, selectedPanelId, selectedRoomId]);

  useEffect(() => {
    loadBoard();
  }, [loadBoard]);

  // T43: Real-time board updates via SSE with polling fallback
  const { isConnected, isPolling } = useLiveUpdates({
    url: selectedRoundId ? getBoardEventsUrl(selectedRoundId) : null,
    enabled: Boolean(selectedRoundId),
    onEvent: useCallback(() => {
      loadBoard();
    }, [loadBoard]),
  });

  // Execute State Transition
  const executeTransition = async (session, action, notes = '') => {
    try {
      setActionInProgressId(session.id);
      setError('');
      await transitionInterviewSession(session.id, action, notes);
      setSuccess(`Student ${session.studentName} updated: ${action}`);
      await loadBoard();
    } catch (err) {
      setError(err.message || `Failed to perform ${action}`);
    } finally {
      setActionInProgressId(null);
    }
  };

  const handleOpenNoteModal = (session, action, actionTitle) => {
    setNoteModal({
      show: true,
      session,
      action,
      actionTitle,
      notes: '',
    });
  };

  const handleConfirmActionWithNotes = async (e) => {
    e.preventDefault();
    if (!noteModal.session) return;
    const { session, action, notes } = noteModal;
    setNoteModal({ show: false, session: null, action: '', actionTitle: '', notes: '' });
    await executeTransition(session, action, notes);
  };

  // Filter sessions by search query
  const filteredSessions = useMemo(() => {
    if (!boardData?.sessions) return [];
    if (!searchQuery.trim()) return boardData.sessions;

    const q = searchQuery.toLowerCase();
    return boardData.sessions.filter(
      (s) =>
        (s.studentName && s.studentName.toLowerCase().includes(q)) ||
        (s.studentRollNumber && s.studentRollNumber.toLowerCase().includes(q)) ||
        (s.studentEmail && s.studentEmail.toLowerCase().includes(q)) ||
        (s.roomName && s.roomName.toLowerCase().includes(q)) ||
        (s.panelName && s.panelName.toLowerCase().includes(q))
    );
  }, [boardData, searchQuery]);

  // Group by columns
  const columns = useMemo(() => {
    const cols = {
      SCHEDULED: [],
      CHECKED_IN: [],
      WAITING: [],
      IN_PROGRESS: [],
      COMPLETED: [],
      ABSENT: [],
    };

    for (const s of filteredSessions) {
      if (cols[s.state]) {
        cols[s.state].push(s);
      }
    }
    return cols;
  }, [filteredSessions]);

  return (
    <div className="placement-board-page">
      {/* Page Header */}
      <header className="placement-board-header">
        <div>
          <span className="placement-board-eyebrow">Live Operations</span>
          <h1>Placement-Day Operations Board</h1>
          <p>Real-time check-in, queue orchestration, and live interview attendance tracking</p>
        </div>

        <div className="board-header-actions">
          <div
            className="live-status-pill"
            title={isConnected ? 'Live updates active via Server-Sent Events' : isPolling ? 'Polling fallback active (every 15s)' : 'Select round to connect'}
            aria-label="Live updates connection status"
          >
            <span className={`live-status-dot ${isConnected ? 'live-status-dot--connected' : isPolling ? 'live-status-dot--polling' : ''}`} />
            <span>{isConnected ? 'Live' : isPolling ? 'Polling' : 'Offline'}</span>
          </div>

          <Link to="/tpo/failed-work" className="btn-failed-work-link" title="Open Failed-Work Queue & Reliability Review">
            <AlertCircle size={15} />
            Reliability Review
          </Link>

          <button
            type="button"
            className="btn-board-refresh"
            onClick={loadBoard}
            disabled={loading || !selectedRoundId}
            aria-label="Refresh board"
          >
            <RefreshCw size={16} className={loading ? 'spin' : ''} />
            Refresh Board
          </button>
        </div>
      </header>

      {/* Selectors & Filters Bar */}
      <div className="placement-board-filters-card">
        <div className="board-filters-grid">
          {/* Drive Selector */}
          <div className="board-filter-group">
            <label htmlFor="drive-select">Drive</label>
            <select
              id="drive-select"
              value={selectedDriveId}
              onChange={(e) => setSelectedDriveId(e.target.value)}
              className="board-select"
            >
              <option value="" disabled>Select Placement Drive</option>
              {drives.map((d) => (
                <option key={d.id} value={d.id}>
                  {d.title} ({d.companyName || 'Company'})
                </option>
              ))}
            </select>
          </div>

          {/* Round Selector */}
          <div className="board-filter-group">
            <label htmlFor="round-select">Round</label>
            <select
              id="round-select"
              value={selectedRoundId}
              onChange={(e) => setSelectedRoundId(e.target.value)}
              className="board-select"
              disabled={rounds.length === 0}
            >
              <option value="" disabled>Select Interview Round</option>
              {rounds.map((r) => (
                <option key={r.id} value={r.id}>
                  Round {r.roundSequence}: {r.name}
                </option>
              ))}
            </select>
          </div>

          {/* Panel Filter */}
          <div className="board-filter-group">
            <label htmlFor="panel-select">Filter by Panel</label>
            <select
              id="panel-select"
              value={selectedPanelId}
              onChange={(e) => setSelectedPanelId(e.target.value)}
              className="board-select"
            >
              <option value="">All Panels</option>
              {panels.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name}
                </option>
              ))}
            </select>
          </div>

          {/* Room Filter */}
          <div className="board-filter-group">
            <label htmlFor="room-select">Filter by Room</label>
            <select
              id="room-select"
              value={selectedRoomId}
              onChange={(e) => setSelectedRoomId(e.target.value)}
              className="board-select"
            >
              <option value="">All Rooms</option>
              {rooms.map((r) => (
                <option key={r.id} value={r.id}>
                  {r.name} ({r.building || 'Main'})
                </option>
              ))}
            </select>
          </div>

          {/* Candidate Search */}
          <div className="board-filter-group search-group">
            <label htmlFor="candidate-search">Search Candidate</label>
            <div className="search-input-wrapper">
              <Search size={16} className="search-icon" />
              <input
                id="candidate-search"
                type="text"
                placeholder="Name, roll number, email..."
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                className="board-search-input"
              />
              {searchQuery && (
                <button
                  type="button"
                  className="search-clear-btn"
                  onClick={() => setSearchQuery('')}
                  aria-label="Clear search"
                >
                  <X size={14} />
                </button>
              )}
            </div>
          </div>
        </div>
      </div>

      {/* Alerts */}
      {error && (
        <div className="board-alert error" role="alert">
          <AlertTriangle size={18} />
          <span>{error}</span>
          <button
            type="button"
            onClick={() => setError('')}
            className="alert-close-btn"
            aria-label="Dismiss error"
          >
            <X size={16} />
          </button>
        </div>
      )}

      {success && (
        <div className="board-alert success" role="alert">
          <CheckCircle2 size={18} />
          <span>{success}</span>
          <button
            type="button"
            onClick={() => setSuccess('')}
            className="alert-close-btn"
            aria-label="Dismiss message"
          >
            <X size={16} />
          </button>
        </div>
      )}

      {/* Statistics Banner */}
      {boardData && (
        <div className="board-stats-banner">
          <div className="stat-item total">
            <span className="stat-label">Total Assigned</span>
            <span className="stat-value">{boardData.totalCount}</span>
          </div>
          <div className="stat-item scheduled">
            <span className="stat-label">Scheduled</span>
            <span className="stat-value">{boardData.scheduledCount}</span>
          </div>
          <div className="stat-item checked-in">
            <span className="stat-label">Checked In</span>
            <span className="stat-value">{boardData.checkedInCount}</span>
          </div>
          <div className="stat-item waiting">
            <span className="stat-label">Waiting</span>
            <span className="stat-value">{boardData.waitingCount}</span>
          </div>
          <div className="stat-item in-progress">
            <span className="stat-label">In Progress</span>
            <span className="stat-value">{boardData.inProgressCount}</span>
          </div>
          <div className="stat-item completed">
            <span className="stat-label">Completed</span>
            <span className="stat-value">{boardData.completedCount}</span>
          </div>
          <div className="stat-item absent">
            <span className="stat-label">Absent</span>
            <span className="stat-value">{boardData.absentCount}</span>
          </div>
        </div>
      )}

      {/* Board Columns Grid */}
      {!selectedRoundId ? (
        <div className="board-empty-state">
          <Calendar size={36} style={{ color: 'var(--color-text-muted)', marginBottom: '12px' }} />
          <h3>Select a Drive and Round to view Placement-Day Board</h3>
          <p>Track candidate check-ins, waiting queues, interviews in progress, and completions live.</p>
        </div>
      ) : loading && !boardData ? (
        <div className="board-empty-state">
          <RefreshCw size={24} className="spin" style={{ marginBottom: '12px' }} />
          <p>Loading placement operations board...</p>
        </div>
      ) : (
        <>
          {boardData && (
            <div className="board-mobile-column-tabs" role="tablist" aria-label="Kanban columns">
              {[
                { key: 'ALL', label: 'All Stages', count: boardData.totalCount },
                { key: 'SCHEDULED', label: 'Scheduled', count: boardData.scheduledCount },
                { key: 'CHECKED_IN', label: 'Checked In', count: boardData.checkedInCount },
                { key: 'WAITING', label: 'Waiting', count: boardData.waitingCount },
                { key: 'IN_PROGRESS', label: 'In Progress', count: boardData.inProgressCount },
                { key: 'COMPLETED', label: 'Completed', count: boardData.completedCount },
                { key: 'ABSENT', label: 'Absent', count: boardData.absentCount },
              ].map((tab) => (
                <button
                  key={tab.key}
                  type="button"
                  role="tab"
                  aria-selected={activeMobileColumn === tab.key}
                  className={`board-mobile-tab-btn ${activeMobileColumn === tab.key ? 'active' : ''}`}
                  onClick={() => setActiveMobileColumn(tab.key)}
                >
                  <span>{tab.label}</span>
                  <span className="board-mobile-tab-count">{tab.count}</span>
                </button>
              ))}
            </div>
          )}
          <div className="board-columns-grid">
          {/* 1. Scheduled Column */}
          {renderColumn(
            'Scheduled',
            'scheduled',
            columns.SCHEDULED,
            'Awaiting arrival / check-in'
          )}

          {/* 2. Checked In Column */}
          {renderColumn(
            'Checked In',
            'checked-in',
            columns.CHECKED_IN,
            'Candidate arrived on campus'
          )}

          {/* 3. Waiting Column */}
          {renderColumn(
            'Waiting',
            'waiting',
            columns.WAITING,
            'Outside interview room'
          )}

          {/* 4. In Progress Column */}
          {renderColumn(
            'In Progress',
            'in-progress',
            columns.IN_PROGRESS,
            'Interview underway'
          )}

          {/* 5. Completed Column */}
          {renderColumn(
            'Completed',
            'completed',
            columns.COMPLETED,
            'Interview finished'
          )}

          {/* 6. Absent Column */}
          {renderColumn(
            'Absent',
            'absent',
            columns.ABSENT,
            'No-show / missing candidate'
          )}
        </div>
        </>
      )}

      {/* Action / Notes Modal */}
      {noteModal.show && (
        <div className="board-modal-overlay" onClick={() => setNoteModal({ show: false, session: null, action: '', actionTitle: '', notes: '' })}>
          <div className="board-modal" onClick={(e) => e.stopPropagation()}>
            <div className="board-modal-header">
              <h3>{noteModal.actionTitle}</h3>
              <button
                type="button"
                className="modal-close-btn"
                onClick={() => setNoteModal({ show: false, session: null, action: '', actionTitle: '', notes: '' })}
              >
                <X size={18} />
              </button>
            </div>

            <form onSubmit={handleConfirmActionWithNotes} className="board-modal-body">
              <div className="modal-session-summary">
                <strong>{noteModal.session?.studentName}</strong>
                {noteModal.session?.studentRollNumber && ` (${noteModal.session.studentRollNumber})`}
                <div>{noteModal.session?.roomName} • {noteModal.session?.panelName}</div>
              </div>

              <div className="board-modal-field">
                <label htmlFor="action-notes">Optional Operational Note / Remark:</label>
                <textarea
                  id="action-notes"
                  rows={3}
                  value={noteModal.notes}
                  onChange={(e) => setNoteModal((prev) => ({ ...prev, notes: e.target.value }))}
                  placeholder="e.g. Arrived 10 mins early, called to Room 102, tech issue resolved..."
                  className="board-textarea"
                />
              </div>

              <div className="board-modal-footer">
                <button
                  type="button"
                  className="btn-modal-cancel"
                  onClick={() => setNoteModal({ show: false, session: null, action: '', actionTitle: '', notes: '' })}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="btn-modal-confirm"
                  disabled={actionInProgressId === noteModal.session?.id}
                >
                  Confirm {noteModal.actionTitle}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );

  function renderColumn(title, colClass, sessionsList, subtext) {
    const isVisibleOnMobile =
      activeMobileColumn === 'ALL' ||
      activeMobileColumn === colClass.toUpperCase().replace('-', '_');

    return (
      <div className={`board-column ${colClass} ${isVisibleOnMobile ? '' : 'mobile-hidden'}`}>
        <div className="board-column-header">
          <div className="column-title-wrap">
            <span className="column-indicator-dot" />
            <span className="column-title">{title}</span>
          </div>
          <span className="column-count-badge">{sessionsList.length}</span>
        </div>
        <div className="column-subtext">{subtext}</div>

        <div className="board-column-cards">
          {sessionsList.length === 0 ? (
            <div className="column-empty-placeholder">No candidates in this stage</div>
          ) : (
            sessionsList.map((session) => renderSessionCard(session))
          )}
        </div>
      </div>
    );
  }

  function renderSessionCard(session) {
    const isBusy = actionInProgressId === session.id;

    return (
      <div key={session.id} className="board-candidate-card">
        <div className="card-top-row">
          <div className="candidate-name" title={session.studentName}>
            {session.studentName}
          </div>
          <span className="candidate-branch-badge">
            {session.studentBranch || 'Student'}
          </span>
        </div>

        <div className="candidate-roll">
          {session.studentRollNumber ? `Roll: ${session.studentRollNumber}` : session.studentEmail}
        </div>

        <div className="card-details-box">
          <div className="card-detail-line">
            <Clock size={13} className="card-icon" />
            <span>{formatTimeOnly(session.startTime)} – {formatTimeOnly(session.endTime)}</span>
          </div>

          <div className="card-detail-line">
            <MapPin size={13} className="card-icon" />
            <span>{session.roomName || 'Room TBD'} {session.roomBuilding ? `(${session.roomBuilding})` : ''}</span>
          </div>

          <div className="card-detail-line">
            <Users size={13} className="card-icon" />
            <span>{session.panelName || 'Panel'} {session.panelMemberName ? `• ${session.panelMemberName}` : ''}</span>
          </div>
        </div>

        {/* Timestamps if progressed */}
        <div className="card-timeline-status">
          {session.checkedInAt && (
            <div className="timeline-mini-tag">
              Check-in: {formatTimeOnly(session.checkedInAt)}
            </div>
          )}
          {session.startedAt && (
            <div className="timeline-mini-tag">
              Started: {formatTimeOnly(session.startedAt)}
            </div>
          )}
          {session.completedAt && (
            <div className="timeline-mini-tag completed">
              Done: {formatTimeOnly(session.completedAt)}
            </div>
          )}
          {session.absentAt && (
            <div className="timeline-mini-tag absent">
              Absent: {formatTimeOnly(session.absentAt)}
            </div>
          )}
        </div>

        {session.notes && (
          <div className="card-notes-preview" title={session.notes}>
            <FileText size={12} style={{ flexShrink: 0, marginTop: '2px' }} />
            <span>{session.notes}</span>
          </div>
        )}

        {/* Contextual Action Buttons */}
        <div className="card-actions-bar">
          {session.state === 'SCHEDULED' && (
            <>
              <button
                type="button"
                className="btn-action checkin"
                onClick={() => executeTransition(session, 'CHECK_IN')}
                disabled={isBusy}
                title="Mark candidate checked-in"
              >
                <UserCheck size={14} />
                Check In
              </button>
              <button
                type="button"
                className="btn-action absent"
                onClick={() => handleOpenNoteModal(session, 'MARK_ABSENT', 'Mark Absent')}
                disabled={isBusy}
                title="Mark candidate absent"
              >
                <UserX size={14} />
                Absent
              </button>
            </>
          )}

          {session.state === 'CHECKED_IN' && (
            <>
              <button
                type="button"
                className="btn-action wait"
                onClick={() => executeTransition(session, 'WAIT')}
                disabled={isBusy}
                title="Call student to wait outside interview room"
              >
                <PhoneCall size={14} />
                Call / Wait
              </button>
              <button
                type="button"
                className="btn-action start"
                onClick={() => executeTransition(session, 'START')}
                disabled={isBusy}
                title="Start interview immediately"
              >
                <Play size={14} />
                Start
              </button>
              <button
                type="button"
                className="btn-action absent"
                onClick={() => handleOpenNoteModal(session, 'MARK_ABSENT', 'Mark Absent')}
                disabled={isBusy}
                title="Mark absent"
              >
                <UserX size={14} />
              </button>
            </>
          )}

          {session.state === 'WAITING' && (
            <>
              <button
                type="button"
                className="btn-action start"
                onClick={() => executeTransition(session, 'START')}
                disabled={isBusy}
                title="Candidate called inside, start interview"
              >
                <Play size={14} />
                Start Interview
              </button>
              <button
                type="button"
                className="btn-action absent"
                onClick={() => handleOpenNoteModal(session, 'MARK_ABSENT', 'Mark Absent')}
                disabled={isBusy}
                title="Mark absent"
              >
                <UserX size={14} />
                Absent
              </button>
            </>
          )}

          {session.state === 'IN_PROGRESS' && (
            <>
              <button
                type="button"
                className="btn-action complete"
                onClick={() => handleOpenNoteModal(session, 'COMPLETE', 'Complete Interview')}
                disabled={isBusy}
                title="Interview concluded"
              >
                <CheckCheck size={14} />
                Complete Interview
              </button>
              <button
                type="button"
                className="btn-action absent"
                onClick={() => handleOpenNoteModal(session, 'MARK_ABSENT', 'Mark Absent')}
                disabled={isBusy}
                title="Left/Absent during interview"
              >
                <UserX size={14} />
              </button>
            </>
          )}

          {session.state === 'COMPLETED' && (
            <div className="completed-label">
              <CheckCircle2 size={15} style={{ color: 'var(--color-primary)' }} />
              <span>Interview Concluded</span>
            </div>
          )}

          {session.state === 'ABSENT' && (
            <button
              type="button"
              className="btn-action re-checkin"
              onClick={() => handleOpenNoteModal(session, 'RE_CHECK_IN', 'Re-Admit Candidate')}
              disabled={isBusy}
              title="Candidate arrived late, override and check in"
            >
              <UserCheck size={14} />
              Re-Check In (Late Arrival)
            </button>
          )}
        </div>
      </div>
    );
  }
}
