import { useState, useEffect, useCallback, useMemo } from 'react';
import {
  Calendar as CalendarIcon,
  Clock,
  MapPin,
  Users,
  CheckCircle2,
  AlertTriangle,
  History,
  RefreshCw,
  X,
  XCircle,
  FileText,
  List,
  Download,
  CalendarDays,
  ChevronLeft,
  ChevronRight,
} from 'lucide-react';
import {
  fetchStudentPublishedSchedules,
  acknowledgeStudentSchedule,
  fetchStudentScheduleHistory,
  downloadScheduleIcs,
  downloadAllSchedulesIcs,
  getStudentEventsUrl,
} from '../api/authApi';
import { useLiveUpdates } from '../hooks/useLiveUpdates';
import './StudentSchedulePage.css';

function formatDateTime(value) {
  if (!value) return '—';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return value;
  return d.toLocaleString([], {
    dateStyle: 'medium',
    timeStyle: 'short',
  });
}

function formatDateHeader(dateKey) {
  if (!dateKey) return 'Date TBD';
  const today = new Date();
  const todayKey = today.toISOString().split('T')[0];

  const tomorrow = new Date(today);
  tomorrow.setDate(tomorrow.getDate() + 1);
  const tomorrowKey = tomorrow.toISOString().split('T')[0];

  const parts = dateKey.split('-');
  if (parts.length === 3) {
    const d = new Date(Number(parts[0]), Number(parts[1]) - 1, Number(parts[2]));
    const formatted = d.toLocaleDateString([], {
      weekday: 'long',
      year: 'numeric',
      month: 'short',
      day: 'numeric',
    });

    if (dateKey === todayKey) {
      return `Today — ${formatted}`;
    }
    if (dateKey === tomorrowKey) {
      return `Tomorrow — ${formatted}`;
    }
    return formatted;
  }
  return dateKey;
}

export default function StudentSchedulePage() {
  const [schedules, setSchedules] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [retryInfo, setRetryInfo] = useState(null);
  const [acknowledgingId, setAcknowledgingId] = useState(null);
  const [downloadingId, setDownloadingId] = useState(null);
  const [downloadingAll, setDownloadingAll] = useState(false);

  // View mode: 'list' or 'calendar'
  const [viewMode, setViewMode] = useState('list');

  // Status filter: 'all', 'upcoming', 'past', 'cancelled'
  const [statusFilter, setStatusFilter] = useState('all');

  // Calendar view selected date
  const [selectedCalendarDate, setSelectedCalendarDate] = useState(null);
  const [currentCalendarMonth, setCurrentCalendarMonth] = useState(() => new Date());

  // History modal state
  const [historyModal, setHistoryModal] = useState({
    show: false,
    schedule: null,
    history: [],
    loading: false,
    error: null,
  });

  const loadSchedules = useCallback(async () => {
    try {
      setLoading(true);
      setError('');
      setRetryInfo(null);
      const data = await fetchStudentPublishedSchedules({
        onRetry: ({ attempt, maxRetries }) => {
          setRetryInfo(`Reconnecting to server (attempt ${attempt} of ${maxRetries})...`);
        },
      });
      setSchedules(data || []);
      setRetryInfo(null);
    } catch (err) {
      setError(err.message || 'Failed to load interview schedules');
      setRetryInfo(null);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadSchedules();
  }, [loadSchedules]);

  // Live updates via SSE with polling fallback
  const { isConnected, isPolling } = useLiveUpdates({
    url: getStudentEventsUrl(),
    enabled: true,
    onEvent: useCallback(() => {
      loadSchedules();
    }, [loadSchedules]),
  });

  // Escape key handler for history modal
  useEffect(() => {
    function handleKeyDown(e) {
      if (e.key === 'Escape' && historyModal.show) {
        handleCloseHistory();
      }
    }
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [historyModal.show]);

  // Compute filtered schedules
  const now = useMemo(() => new Date(), []);

  const filteredSchedules = useMemo(() => {
    return schedules.filter((item) => {
      const endTime = item.endTime ? new Date(item.endTime) : (item.startTime ? new Date(item.startTime) : null);
      const isPast = endTime && !Number.isNaN(endTime.getTime()) && endTime < now;
      const isCancelled = item.status === 'CANCELLED';

      if (statusFilter === 'cancelled') {
        return isCancelled;
      }
      if (statusFilter === 'upcoming') {
        return !isCancelled && !isPast;
      }
      if (statusFilter === 'past') {
        return !isCancelled && isPast;
      }
      return true;
    });
  }, [schedules, statusFilter, now]);

  // Group schedules by date key (YYYY-MM-DD)
  const groupedSchedules = useMemo(() => {
    const groups = {};
    for (const item of filteredSchedules) {
      const dateKey = item.startTime ? item.startTime.split('T')[0] : 'undated';
      if (!groups[dateKey]) {
        groups[dateKey] = [];
      }
      groups[dateKey].push(item);
    }
    return Object.keys(groups)
      .sort()
      .map((key) => ({
        dateKey: key,
        dateHeader: formatDateHeader(key),
        items: groups[key],
      }));
  }, [filteredSchedules]);

  // Dates with schedules map for calendar view
  const scheduleDatesSet = useMemo(() => {
    const set = new Set();
    for (const item of schedules) {
      if (item.startTime) {
        set.add(item.startTime.split('T')[0]);
      }
    }
    return set;
  }, [schedules]);

  const handleAcknowledge = async (allocId) => {
    try {
      setAcknowledgingId(allocId);
      setError('');
      const res = await acknowledgeStudentSchedule(allocId);
      setSuccess(`Schedule slot acknowledged successfully on ${formatDateTime(res.acknowledgedAt)}.`);

      setSchedules((prev) =>
        prev.map((s) =>
          s.allocationId === allocId
            ? { ...s, isAcknowledged: true, acknowledgedAt: res.acknowledgedAt }
            : s
        )
      );
    } catch (err) {
      setError(err.message || 'Failed to acknowledge interview schedule');
    } finally {
      setAcknowledgingId(null);
    }
  };

  const handleDownloadIcs = async (allocId) => {
    try {
      setDownloadingId(allocId);
      setError('');
      await downloadScheduleIcs(allocId);
    } catch (err) {
      setError(err.message || 'Failed to download calendar event');
    } finally {
      setDownloadingId(null);
    }
  };

  const handleDownloadAllIcs = async () => {
    try {
      setDownloadingAll(true);
      setError('');
      await downloadAllSchedulesIcs();
    } catch (err) {
      setError(err.message || 'Failed to export calendar feed');
    } finally {
      setDownloadingAll(false);
    }
  };

  const handleOpenHistory = async (schedule) => {
    setHistoryModal({
      show: true,
      schedule,
      history: [],
      loading: true,
      error: null,
    });

    try {
      const data = await fetchStudentScheduleHistory(schedule.allocationId);
      setHistoryModal((prev) => ({
        ...prev,
        history: data || [],
        loading: false,
      }));
    } catch (err) {
      setHistoryModal((prev) => ({
        ...prev,
        loading: false,
        error: err.message || 'Failed to load schedule history',
      }));
    }
  };

  const handleCloseHistory = () => {
    setHistoryModal({
      show: false,
      schedule: null,
      history: [],
      loading: false,
      error: null,
    });
  };

  // Calendar rendering helper
  const calendarDays = useMemo(() => {
    const year = currentCalendarMonth.getFullYear();
    const month = currentCalendarMonth.getMonth();
    const firstDay = new Date(year, month, 1).getDay();
    const daysInMonth = new Date(year, month + 1, 0).getDate();

    const days = [];
    for (let i = 0; i < firstDay; i++) {
      days.push(null);
    }
    for (let d = 1; d <= daysInMonth; d++) {
      const dateStr = `${year}-${String(month + 1).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
      days.push({
        dayNumber: d,
        dateStr,
        hasSchedules: scheduleDatesSet.has(dateStr),
      });
    }
    return days;
  }, [currentCalendarMonth, scheduleDatesSet]);

  return (
    <main className="student-schedule-page">
      {/* 1. Executive Header */}
      <header className="student-schedule-header">
        <div>
          <span className="student-schedule__eyebrow">Interview Logistics</span>
          <h1>My Interview Schedules</h1>
          <p className="student-schedule-subtitle">Asia/Kolkata campus time</p>
        </div>
        <div className="student-schedule-header-actions">
          <div
            className="live-status-pill"
            title={isConnected ? 'Live updates active via Server-Sent Events' : isPolling ? 'Polling fallback active (every 15s)' : 'Connecting live stream...'}
            aria-label="Live updates connection status"
          >
            <span className={`live-status-dot ${isConnected ? 'live-status-dot--connected' : isPolling ? 'live-status-dot--polling' : ''}`} />
            <span>{isConnected ? 'Live' : isPolling ? 'Polling' : 'Connecting'}</span>
          </div>
          <button
            type="button"
            className="btn-export-calendar"
            onClick={handleDownloadAllIcs}
            disabled={downloadingAll || schedules.length === 0}
            title="Download iCalendar (.ics) feed for all published interviews"
            aria-label="Download calendar feed"
          >
            <Download size={14} aria-hidden="true" />
            <span>{downloadingAll ? 'Exporting...' : 'Export All (.ics)'}</span>
          </button>
          <button
            type="button"
            className="btn-history-outline"
            onClick={loadSchedules}
            disabled={loading}
            title="Refresh interview schedules"
            aria-label="Refresh interview schedules"
          >
            <RefreshCw size={14} className={loading ? 'spin' : ''} aria-hidden="true" />
            <span>Refresh</span>
          </button>
        </div>
      </header>

      {/* 2. Controls Bar: View Switcher & Status Filters */}
      <section className="student-schedule-controls-bar" aria-label="Schedule controls">
        {/* View Switcher: List vs Calendar */}
        <div className="schedule-view-switcher" role="radiogroup" aria-label="Schedule View">
          <button
            type="button"
            className={`view-switch-btn ${viewMode === 'list' ? 'active' : ''}`}
            onClick={() => setViewMode('list')}
            aria-checked={viewMode === 'list'}
            role="radio"
          >
            <List size={15} aria-hidden="true" />
            <span>List View</span>
          </button>
          <button
            type="button"
            className={`view-switch-btn ${viewMode === 'calendar' ? 'active' : ''}`}
            onClick={() => setViewMode('calendar')}
            aria-checked={viewMode === 'calendar'}
            role="radio"
          >
            <CalendarIcon size={15} aria-hidden="true" />
            <span>Calendar View</span>
          </button>
        </div>

        {/* Status Filters */}
        <div className="schedule-status-filters" role="tablist" aria-label="Status Filters">
          {[
            { id: 'all', label: 'All', count: schedules.length },
            {
              id: 'upcoming',
              label: 'Upcoming',
              count: schedules.filter((s) => s.status !== 'CANCELLED' && new Date(s.endTime || s.startTime) >= now).length,
            },
            {
              id: 'past',
              label: 'Past',
              count: schedules.filter((s) => s.status !== 'CANCELLED' && new Date(s.endTime || s.startTime) < now).length,
            },
            {
              id: 'cancelled',
              label: 'Cancelled',
              count: schedules.filter((s) => s.status === 'CANCELLED').length,
            },
          ].map((f) => (
            <button
              key={f.id}
              type="button"
              className={`status-filter-pill ${statusFilter === f.id ? 'active' : ''}`}
              onClick={() => setStatusFilter(f.id)}
              role="tab"
              aria-selected={statusFilter === f.id}
            >
              <span>{f.label}</span>
              <span className="status-filter-count">{f.count}</span>
            </button>
          ))}
        </div>
      </section>

      {/* 3. Global Feedback Alerts */}
      {retryInfo && (
        <div className="student-schedule-alert info" role="status">
          <RefreshCw size={15} className="spin" aria-hidden="true" />
          <span>{retryInfo}</span>
        </div>
      )}

      {error && (
        <div className="student-schedule-alert error" role="alert">
          <AlertTriangle size={16} aria-hidden="true" />
          <span>{error}</span>
          <button
            type="button"
            onClick={() => setError('')}
            className="alert-dismiss-btn"
            aria-label="Dismiss error"
          >
            <X size={15} />
          </button>
        </div>
      )}

      {success && (
        <div className="student-schedule-alert success" role="alert">
          <CheckCircle2 size={16} aria-hidden="true" />
          <span>{success}</span>
          <button
            type="button"
            onClick={() => setSuccess('')}
            className="alert-dismiss-btn"
            aria-label="Dismiss message"
          >
            <X size={15} />
          </button>
        </div>
      )}

      {/* 4. Main Content Area */}
      {loading ? (
        <div className="student-empty-schedules" role="status">
          <RefreshCw size={24} className="spin" aria-hidden="true" />
          <p>Loading your interview schedules...</p>
        </div>
      ) : schedules.length === 0 ? (
        <div className="student-empty-schedules">
          <div className="empty-schedule-icon-wrap">
            <CalendarIcon size={36} aria-hidden="true" />
          </div>
          <h3>No published interview schedules yet</h3>
          <p>
            When the Training &amp; Placement Office publishes interview slots for your shortlisted applications,
            they will appear here with venue, time, and acknowledgement details. Draft schedules remain hidden.
          </p>
        </div>
      ) : filteredSchedules.length === 0 ? (
        <div className="student-empty-schedules">
          <CalendarDays size={32} aria-hidden="true" />
          <h3>No {statusFilter} interviews found</h3>
          <p>You have no interview schedules matching the &quot;{statusFilter}&quot; filter.</p>
        </div>
      ) : viewMode === 'calendar' ? (
        /* Calendar View */
        <div className="student-calendar-view-container">
          <div className="calendar-picker-card">
            <div className="calendar-month-header">
              <button
                type="button"
                className="calendar-nav-btn"
                onClick={() =>
                  setCurrentCalendarMonth(
                    new Date(currentCalendarMonth.getFullYear(), currentCalendarMonth.getMonth() - 1, 1)
                  )
                }
                aria-label="Previous month"
              >
                <ChevronLeft size={16} />
              </button>
              <h3 className="calendar-month-title">
                {currentCalendarMonth.toLocaleDateString([], { month: 'long', year: 'numeric' })}
              </h3>
              <button
                type="button"
                className="calendar-nav-btn"
                onClick={() =>
                  setCurrentCalendarMonth(
                    new Date(currentCalendarMonth.getFullYear(), currentCalendarMonth.getMonth() + 1, 1)
                  )
                }
                aria-label="Next month"
              >
                <ChevronRight size={16} />
              </button>
            </div>

            <div className="calendar-grid">
              {['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'].map((d) => (
                <div key={d} className="calendar-weekday-header">
                  {d}
                </div>
              ))}
              {calendarDays.map((cell, idx) =>
                cell ? (
                  <button
                    key={cell.dateStr}
                    type="button"
                    className={`calendar-day-cell ${cell.hasSchedules ? 'has-event' : ''} ${
                      selectedCalendarDate === cell.dateStr ? 'selected' : ''
                    }`}
                    onClick={() =>
                      setSelectedCalendarDate(selectedCalendarDate === cell.dateStr ? null : cell.dateStr)
                    }
                    aria-label={`${cell.dateStr}${cell.hasSchedules ? ' has scheduled interviews' : ''}`}
                  >
                    <span>{cell.dayNumber}</span>
                    {cell.hasSchedules && <div className="calendar-event-dot" />}
                  </button>
                ) : (
                  <div key={`empty-${idx}`} className="calendar-day-cell empty" />
                )
              )}
            </div>
          </div>

          {/* Schedule list for the selected calendar date or all */}
          <div className="calendar-selected-date-schedules">
            <div className="calendar-schedules-header">
              <h3>
                {selectedCalendarDate
                  ? `Interviews on ${formatDateHeader(selectedCalendarDate)}`
                  : 'All Scheduled Interviews (Click a calendar date to filter)'}
              </h3>
              {selectedCalendarDate && (
                <button
                  type="button"
                  className="btn-clear-date-filter"
                  onClick={() => setSelectedCalendarDate(null)}
                >
                  Show All Dates
                </button>
              )}
            </div>

            <div className="student-schedule-grid">
              {(selectedCalendarDate
                ? filteredSchedules.filter((s) => s.startTime && s.startTime.startsWith(selectedCalendarDate))
                : filteredSchedules
              ).map((item) => renderScheduleCard(item))}
            </div>
          </div>
        </div>
      ) : (
        /* List View with Date Grouping */
        <div className="student-schedule-grouped-list">
          {groupedSchedules.map((group) => (
            <div key={group.dateKey} className="schedule-date-group">
              <div className="schedule-date-group-header">
                <div className="date-group-title">
                  <CalendarDays size={18} className="date-group-icon" aria-hidden="true" />
                  <span>{group.dateHeader}</span>
                </div>
                <span className="date-group-count">
                  {group.items.length} {group.items.length === 1 ? 'interview' : 'interviews'}
                </span>
              </div>

              <div className="student-schedule-grid">
                {group.items.map((item) => renderScheduleCard(item))}
              </div>
            </div>
          ))}
        </div>
      )}

      {/* 5. History Timeline Modal */}
      {historyModal.show && (
        <div className="schedule-history-modal-overlay" onClick={handleCloseHistory} role="dialog" aria-modal="true">
          <div className="schedule-history-modal" onClick={(e) => e.stopPropagation()}>
            <div className="schedule-history-modal-header">
              <div>
                <p className="student-schedule__modal-eyebrow">SLOT AUDIT TRAIL</p>
                <h3 className="schedule-history-modal-title">
                  Interview Schedule History
                </h3>
                <p className="schedule-history-modal-subtitle">
                  {historyModal.schedule?.roundName} • {historyModal.schedule?.companyName}
                </p>
              </div>
              <button
                type="button"
                onClick={handleCloseHistory}
                className="modal-close-btn"
                aria-label="Close history modal"
              >
                <X size={18} />
              </button>
            </div>

            <div className="schedule-history-modal-body">
              {historyModal.loading ? (
                <div className="modal-loading-state">
                  <RefreshCw size={20} className="spin" />
                  <p>Loading audit timeline...</p>
                </div>
              ) : historyModal.error ? (
                <div className="student-schedule-alert error">
                  {historyModal.error}
                </div>
              ) : historyModal.history.length === 0 ? (
                <div className="modal-empty-state">
                  No historical changes recorded for this schedule slot.
                </div>
              ) : (
                <div className="schedule-timeline">
                  {historyModal.history.map((h) => (
                    <div key={h.id} className="schedule-timeline-item">
                      <div
                        className={`schedule-timeline-dot ${
                          h.actionType === 'PUBLISHED'
                            ? 'published'
                            : h.actionType === 'RESCHEDULED'
                            ? 'rescheduled'
                            : 'cancelled'
                        }`}
                      />
                      <div className="schedule-timeline-card">
                        <div className="schedule-timeline-header">
                          <span
                            className={`schedule-badge ${
                              h.actionType === 'PUBLISHED'
                                ? 'scheduled'
                                : h.actionType === 'RESCHEDULED'
                                ? 'changed'
                                : 'cancelled'
                            }`}
                          >
                            {h.actionType} (v{h.scheduleVersion})
                          </span>
                          <span className="schedule-timeline-time">
                            {formatDateTime(h.createdAt)}
                          </span>
                        </div>

                        {h.actionType === 'RESCHEDULED' && (
                          <div className="schedule-timeline-diff">
                            <div>
                              <strong>Previous:</strong> {formatDateTime(h.previousStartTime)} in {h.previousRoomName || 'Room'}
                              {h.previousMemberName ? ` (${h.previousMemberName})` : ''}
                            </div>
                            <div>
                              <strong>Updated to:</strong> {formatDateTime(h.newStartTime)} in {h.newRoomName || 'Room'}
                              {h.newMemberName ? ` (${h.newMemberName})` : ''}
                            </div>
                          </div>
                        )}

                        {h.actionType === 'CANCELLED' && h.previousStartTime && (
                          <div className="schedule-timeline-diff">
                            <strong>Cancelled Slot:</strong> {formatDateTime(h.previousStartTime)} in {h.previousRoomName}
                          </div>
                        )}

                        {h.reason && (
                          <div className="schedule-timeline-reason">
                            <strong>Reason:</strong> {h.reason}
                          </div>
                        )}

                        <div className="schedule-timeline-actor">
                          Updated by: {h.actorEmail}
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="schedule-history-modal-footer">
              <button
                type="button"
                className="btn-modal-close"
                onClick={handleCloseHistory}
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}
    </main>
  );

  function renderScheduleCard(item) {
    return (
      <article
        key={item.allocationId}
        className={`student-schedule-card ${item.isChanged ? 'changed' : ''} ${item.status === 'CANCELLED' ? 'cancelled' : ''}`}
      >
        <div className="student-schedule-card-top">
          <div>
            <div className="student-schedule-company">
              {item.companyName || item.driveTitle}
            </div>
            <h2 className="student-schedule-round">
              Round {item.roundSequence}: {item.roundName}
            </h2>
          </div>

          <div className="student-schedule-badges">
            {item.isChanged && (
              <span className="schedule-badge changed">
                <AlertTriangle size={12} aria-hidden="true" /> Changed (v{item.scheduleVersion})
              </span>
            )}
            <span className="schedule-badge version">
              Version {item.scheduleVersion}
            </span>
            <span className={`schedule-badge ${item.status === 'SCHEDULED' ? 'scheduled' : item.status === 'CANCELLED' ? 'cancelled' : 'completed'}`}>
              {item.status}
            </span>
            {item.isAcknowledged ? (
              <span className="schedule-badge acknowledged">
                <CheckCircle2 size={12} aria-hidden="true" /> Acknowledged
              </span>
            ) : item.status === 'SCHEDULED' ? (
              <span className="schedule-badge pending-ack">
                <Clock size={12} aria-hidden="true" /> Awaiting Ack
              </span>
            ) : null}
          </div>
        </div>

        {/* Schedule Changed Notice Banner */}
        {item.isChanged && (
          <div className="student-schedule-changed-banner">
            <div className="changed-banner-title">
              <AlertTriangle size={15} aria-hidden="true" />
              <span>Your interview slot was updated by the TPO (Schedule v{item.scheduleVersion})</span>
            </div>
            {item.previousSlotSummary && (
              <div className="changed-banner-prev">
                <strong>Previous Slot:</strong> {item.previousSlotSummary}
              </div>
            )}
            <div className="changed-banner-note">
              Please review your updated interview time and venue below, and confirm your acknowledgement.
            </div>
          </div>
        )}

        {/* Cancellation Notice Banner */}
        {item.status === 'CANCELLED' && (
          <div className="student-schedule-cancelled-banner">
            <div className="cancelled-banner-title">
              <XCircle size={15} aria-hidden="true" />
              <span>Interview Allocation Cancelled</span>
            </div>
            {item.cancellationReason && (
              <div className="cancelled-banner-reason">
                <strong>Reason:</strong> {item.cancellationReason}
              </div>
            )}
          </div>
        )}

        {/* Interview Details Grid */}
        <div className="student-schedule-details-grid">
          <div className="schedule-detail-item">
            <Clock size={18} className="schedule-detail-icon" aria-hidden="true" />
            <div>
              <div className="schedule-detail-label">Interview Time</div>
              <div className="schedule-detail-value">{formatDateTime(item.startTime)}</div>
              <div className="schedule-detail-subtext">to {formatDateTime(item.endTime)}</div>
            </div>
          </div>

          <div className="schedule-detail-item">
            <MapPin size={18} className="schedule-detail-icon" aria-hidden="true" />
            <div>
              <div className="schedule-detail-label">Venue / Room</div>
              <div className="schedule-detail-value">{item.roomName}</div>
              <div className="schedule-detail-subtext">{item.roomBuilding}</div>
            </div>
          </div>

          <div className="schedule-detail-item">
            <Users size={18} className="schedule-detail-icon" aria-hidden="true" />
            <div>
              <div className="schedule-detail-label">Panel &amp; Interviewer</div>
              <div className="schedule-detail-value">{item.panelName}</div>
              <div className="schedule-detail-subtext">
                {item.interviewerName ? item.interviewerName : 'Assigned Panel'}
              </div>
            </div>
          </div>

          {item.notes && (
            <div className="schedule-detail-item">
              <FileText size={18} className="schedule-detail-icon" aria-hidden="true" />
              <div>
                <div className="schedule-detail-label">Instructions / Notes</div>
                <div className="schedule-detail-value notes-text">
                  {item.notes}
                </div>
              </div>
            </div>
          )}
        </div>

        {/* Action Buttons */}
        <div className="student-schedule-card-actions">
          <div className="schedule-actions-left">
            {item.isAcknowledged ? (
              <span className="ack-status-text">
                <CheckCircle2 size={15} aria-hidden="true" />
                Acknowledged on {formatDateTime(item.acknowledgedAt)}
              </span>
            ) : item.status === 'SCHEDULED' ? (
              <button
                type="button"
                className="btn-ack"
                onClick={() => handleAcknowledge(item.allocationId)}
                disabled={acknowledgingId === item.allocationId}
              >
                <CheckCircle2 size={15} aria-hidden="true" />
                <span>{acknowledgingId === item.allocationId ? 'Acknowledging...' : 'Acknowledge Interview Slot'}</span>
              </button>
            ) : (
              <span className="ack-not-required">
                No acknowledgement required
              </span>
            )}

            {/* Add to Calendar (.ics) Download Button */}
            <button
              type="button"
              className="btn-calendar-ics"
              onClick={() => handleDownloadIcs(item.allocationId)}
              disabled={downloadingId === item.allocationId}
              title="Add this interview to Google/Apple/Outlook Calendar (.ics)"
              aria-label="Add to Calendar"
            >
              <Download size={14} aria-hidden="true" />
              <span>{downloadingId === item.allocationId ? 'Downloading...' : 'Add to Calendar (.ics)'}</span>
            </button>
          </div>

          <button
            type="button"
            className="btn-history-outline"
            onClick={() => handleOpenHistory(item)}
            title="View History"
            aria-label="View History"
          >
            <History size={14} aria-hidden="true" />
            <span>View History</span>
          </button>
        </div>
      </article>
    );
  }
}
