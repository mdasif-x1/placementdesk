import { useState, useEffect, useCallback } from 'react';
import {
  Calendar,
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
} from 'lucide-react';
import {
  fetchStudentPublishedSchedules,
  acknowledgeStudentSchedule,
  fetchStudentScheduleHistory,
} from '../api/authApi';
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

export default function StudentSchedulePage() {
  const [schedules, setSchedules] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [acknowledgingId, setAcknowledgingId] = useState(null);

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
      const data = await fetchStudentPublishedSchedules();
      setSchedules(data || []);
    } catch (err) {
      setError(err.message || 'Failed to load interview schedules');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadSchedules();
  }, [loadSchedules]);

  const handleAcknowledge = async (allocId) => {
    try {
      setAcknowledgingId(allocId);
      setError('');
      const res = await acknowledgeStudentSchedule(allocId);
      setSuccess(`Schedule slot acknowledged successfully on ${formatDateTime(res.acknowledgedAt)}.`);
      
      // Update local state to reflect acknowledged version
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

  return (
    <div className="student-schedule-page">
      <div className="student-schedule-header">
        <div>
          <h1>My Interview Schedules</h1>
          <p>Published interview slots and venue details for your drive applications (Asia/Kolkata campus time)</p>
        </div>
        <button
          type="button"
          className="btn-history-outline"
          onClick={loadSchedules}
          disabled={loading}
          title="Refresh interview schedules"
        >
          <RefreshCw size={15} className={loading ? 'spin' : ''} />
          Refresh
        </button>
      </div>

      {error && (
        <div className="student-schedule-alert error" role="alert">
          <AlertTriangle size={18} />
          <span>{error}</span>
          <button
            type="button"
            onClick={() => setError('')}
            style={{ marginLeft: 'auto', background: 'none', border: 'none', cursor: 'pointer', color: 'inherit' }}
          >
            <X size={16} />
          </button>
        </div>
      )}

      {success && (
        <div className="student-schedule-alert success" role="alert">
          <CheckCircle2 size={18} />
          <span>{success}</span>
          <button
            type="button"
            onClick={() => setSuccess('')}
            style={{ marginLeft: 'auto', background: 'none', border: 'none', cursor: 'pointer', color: 'inherit' }}
          >
            <X size={16} />
          </button>
        </div>
      )}

      {loading ? (
        <div className="student-empty-schedules">
          <RefreshCw size={24} className="spin" style={{ marginBottom: '12px' }} />
          <p>Loading your interview schedules...</p>
        </div>
      ) : schedules.length === 0 ? (
        <div className="student-empty-schedules">
          <Calendar size={36} style={{ color: '#94a3b8', marginBottom: '12px' }} />
          <h3>No published interview schedules yet</h3>
          <p>
            When the Training &amp; Placement Office publishes interview slots for your shortlisted applications,
            they will appear here with venue, time, and acknowledgement details. Draft schedules remain hidden.
          </p>
        </div>
      ) : (
        <div className="student-schedule-grid">
          {schedules.map((item) => (
            <div
              key={item.allocationId}
              className={`student-schedule-card ${item.isChanged ? 'changed' : ''} ${item.status === 'CANCELLED' ? 'cancelled' : ''}`}
            >
              <div className="student-schedule-card-top">
                <div>
                  <div className="student-schedule-company">
                    {item.companyName || item.driveTitle}
                  </div>
                  <div className="student-schedule-round">
                    Round {item.roundSequence}: {item.roundName}
                  </div>
                </div>

                <div className="student-schedule-badges">
                  {item.isChanged && (
                    <span className="schedule-badge changed">
                      <AlertTriangle size={12} /> Changed (v{item.scheduleVersion})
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
                      <CheckCircle2 size={12} /> Acknowledged
                    </span>
                  ) : item.status === 'SCHEDULED' ? (
                    <span className="schedule-badge pending-ack">
                      ⚠️ Awaiting Ack
                    </span>
                  ) : null}
                </div>
              </div>

              {/* Schedule Changed Notice Banner */}
              {item.isChanged && (
                <div className="student-schedule-changed-banner">
                  <div style={{ display: 'flex', alignItems: 'center', gap: '8px', fontWeight: 600 }}>
                    <AlertTriangle size={16} />
                    <span>Your interview slot was updated by the TPO (Schedule v{item.scheduleVersion})</span>
                  </div>
                  {item.previousSlotSummary && (
                    <div style={{ marginTop: '4px', fontSize: '0.8rem' }}>
                      <strong>Previous Slot:</strong> {item.previousSlotSummary}
                    </div>
                  )}
                  <div style={{ marginTop: '2px', fontSize: '0.775rem', opacity: 0.9 }}>
                    Please review your updated interview time and venue below, and confirm your acknowledgement.
                  </div>
                </div>
              )}

              {/* Cancellation Notice Banner */}
              {item.status === 'CANCELLED' && (
                <div className="student-schedule-cancelled-banner">
                  <div style={{ display: 'flex', alignItems: 'center', gap: '8px', fontWeight: 600 }}>
                    <XCircle size={16} />
                    <span>Interview Allocation Cancelled</span>
                  </div>
                  {item.cancellationReason && (
                    <div style={{ marginTop: '4px', fontSize: '0.8125rem' }}>
                      <strong>Reason:</strong> {item.cancellationReason}
                    </div>
                  )}
                </div>
              )}

              {/* Interview Details Grid */}
              <div className="student-schedule-details-grid">
                <div className="schedule-detail-item">
                  <Clock size={18} className="schedule-detail-icon" />
                  <div>
                    <div className="schedule-detail-label">Interview Time</div>
                    <div className="schedule-detail-value">{formatDateTime(item.startTime)}</div>
                    <div className="schedule-detail-subtext">to {formatDateTime(item.endTime)}</div>
                  </div>
                </div>

                <div className="schedule-detail-item">
                  <MapPin size={18} className="schedule-detail-icon" />
                  <div>
                    <div className="schedule-detail-label">Venue / Room</div>
                    <div className="schedule-detail-value">{item.roomName}</div>
                    <div className="schedule-detail-subtext">{item.roomBuilding}</div>
                  </div>
                </div>

                <div className="schedule-detail-item">
                  <Users size={18} className="schedule-detail-icon" />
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
                    <FileText size={18} className="schedule-detail-icon" />
                    <div>
                      <div className="schedule-detail-label">Instructions / Notes</div>
                      <div className="schedule-detail-value" style={{ fontSize: '0.8125rem', fontWeight: 400 }}>
                        {item.notes}
                      </div>
                    </div>
                  </div>
                )}
              </div>

              {/* Action Buttons */}
              <div className="student-schedule-card-actions">
                <div>
                  {item.isAcknowledged ? (
                    <span style={{ fontSize: '0.8125rem', color: '#166534', display: 'flex', alignItems: 'center', gap: '6px', fontWeight: 500 }}>
                      <CheckCircle2 size={16} />
                      Acknowledged on {formatDateTime(item.acknowledgedAt)}
                    </span>
                  ) : item.status === 'SCHEDULED' ? (
                    <button
                      type="button"
                      className="btn-ack"
                      onClick={() => handleAcknowledge(item.allocationId)}
                      disabled={acknowledgingId === item.allocationId}
                    >
                      <CheckCircle2 size={16} />
                      {acknowledgingId === item.allocationId ? 'Acknowledging...' : 'Acknowledge Interview Slot'}
                    </button>
                  ) : (
                    <span style={{ fontSize: '0.8125rem', color: '#64748b' }}>
                      No acknowledgement required
                    </span>
                  )}
                </div>

                <button
                  type="button"
                  className="btn-history-outline"
                  onClick={() => handleOpenHistory(item)}
                >
                  <History size={14} />
                  Change History
                </button>
              </div>
            </div>
          ))}
        </div>
      )}

      {/* History Timeline Modal */}
      {historyModal.show && (
        <div className="schedule-history-modal-overlay" onClick={handleCloseHistory}>
          <div className="schedule-history-modal" onClick={(e) => e.stopPropagation()}>
            <div className="schedule-history-modal-header">
              <div>
                <h3 style={{ margin: 0, fontSize: '1.1rem', color: '#0f172a' }}>
                  Interview Schedule History
                </h3>
                <p style={{ margin: '2px 0 0 0', fontSize: '0.8125rem', color: '#64748b' }}>
                  {historyModal.schedule?.roundName} • {historyModal.schedule?.companyName}
                </p>
              </div>
              <button
                type="button"
                onClick={handleCloseHistory}
                style={{ background: 'none', border: 'none', cursor: 'pointer', color: '#64748b' }}
              >
                <X size={20} />
              </button>
            </div>

            <div className="schedule-history-modal-body">
              {historyModal.loading ? (
                <div style={{ textAlign: 'center', padding: '24px', color: '#64748b' }}>
                  <RefreshCw size={20} className="spin" style={{ marginBottom: '8px' }} />
                  <p>Loading audit timeline...</p>
                </div>
              ) : historyModal.error ? (
                <div className="student-schedule-alert error">
                  {historyModal.error}
                </div>
              ) : historyModal.history.length === 0 ? (
                <div style={{ textAlign: 'center', padding: '24px', color: '#64748b' }}>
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
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '6px' }}>
                          <span
                            className={`schedule-badge ${
                              h.actionType === 'PUBLISHED'
                                ? 'scheduled'
                                : h.actionType === 'RESCHEDULED'
                                ? 'changed'
                                : 'cancelled'
                            }`}
                            style={{ animation: 'none' }}
                          >
                            {h.actionType} (v{h.scheduleVersion})
                          </span>
                          <span style={{ fontSize: '0.75rem', color: '#64748b' }}>
                            {formatDateTime(h.createdAt)}
                          </span>
                        </div>

                        {h.actionType === 'RESCHEDULED' && (
                          <div style={{ fontSize: '0.8125rem', margin: '6px 0', color: '#334155' }}>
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
                          <div style={{ fontSize: '0.8125rem', margin: '6px 0', color: '#334155' }}>
                            <strong>Cancelled Slot:</strong> {formatDateTime(h.previousStartTime)} in {h.previousRoomName}
                          </div>
                        )}

                        {h.reason && (
                          <div style={{ fontSize: '0.8125rem', color: '#475569', marginTop: '4px' }}>
                            <strong>Reason:</strong> {h.reason}
                          </div>
                        )}

                        <div style={{ fontSize: '0.75rem', color: '#94a3b8', marginTop: '4px' }}>
                          Updated by: {h.actorEmail}
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
