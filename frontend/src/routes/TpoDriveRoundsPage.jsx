import { useCallback, useEffect, useState } from 'react';
import { useParams, Link } from 'react-router-dom';
import {
  fetchDriveRounds,
  createDriveRound,
  updateDriveRound,
  deleteDriveRound,
  fetchRoundParticipants,
  recordRoundResults,
  publishRoundResults,
  fetchTpoDriveDraft,
} from '../api/authApi';
import './TpoDriveRoundsPage.css';

const ROUND_TYPES = [
  { value: 'ONLINE_TEST', label: 'Online Coding / Aptitude Test' },
  { value: 'TECHNICAL_INTERVIEW', label: 'Technical Interview' },
  { value: 'HR_INTERVIEW', label: 'HR Interview' },
  { value: 'GROUP_DISCUSSION', label: 'Group Discussion' },
  { value: 'APTITUDE_TEST', label: 'Aptitude Test' },
  { value: 'OTHER', label: 'Other Assessment' },
];

const QUALIFICATION_STATUSES = [
  { value: 'PENDING', label: 'Pending Review' },
  { value: 'QUALIFIED', label: 'Qualified (Next Round)' },
  { value: 'REJECTED', label: 'Eliminated / Rejected' },
  { value: 'ON_HOLD', label: 'On Hold' },
  { value: 'ATTENDED', label: 'Attended' },
  { value: 'ABSENT', label: 'Absent' },
];

export default function TpoDriveRoundsPage() {
  const { driveId } = useParams();

  const [drive, setDrive] = useState(null);
  const [rounds, setRounds] = useState([]);
  const [selectedRound, setSelectedRound] = useState(null);
  const [participants, setParticipants] = useState([]);
  const [participantDrafts, setParticipantDrafts] = useState({});

  const [_loadingDrive, setLoadingDrive] = useState(true);
  const [loadingRounds, setLoadingRounds] = useState(false);
  const [loadingParticipants, setLoadingParticipants] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  const [error, setError] = useState('');
  const [successMessage, setSuccessMessage] = useState('');

  // Form states for creating a new round
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [newRoundSequence, setNewRoundSequence] = useState(1);
  const [newRoundName, setNewRoundName] = useState('');
  const [newRoundType, setNewRoundType] = useState('ONLINE_TEST');
  const [newRoundDescription, setNewRoundDescription] = useState('');

  // Edit round state
  const [editingRound, setEditingRound] = useState(null);

  const loadDriveDetails = useCallback(async () => {
    try {
      setLoadingDrive(true);
      const data = await fetchTpoDriveDraft(driveId);
      setDrive(data);
    } catch (err) {
      setError(err.message || 'Failed to load drive details');
    } finally {
      setLoadingDrive(false);
    }
  }, [driveId]);

  const loadRounds = useCallback(async () => {
    try {
      setLoadingRounds(true);
      setError('');
      const data = await fetchDriveRounds(driveId);
      setRounds(data || []);
      // Suggest next sequence
      if (data && data.length > 0) {
        const maxSeq = Math.max(...data.map((r) => r.roundSequence));
        setNewRoundSequence(maxSeq + 1);
      } else {
        setNewRoundSequence(1);
      }
    } catch (err) {
      setError(err.message || 'Failed to load drive rounds');
    } finally {
      setLoadingRounds(false);
    }
  }, [driveId]);

  const loadParticipants = useCallback(
    async (round) => {
      try {
        setLoadingParticipants(true);
        setError('');
        const data = await fetchRoundParticipants(driveId, round.id);
        setParticipants(data || []);

        // Initialize draft state for editing
        const drafts = {};
        (data || []).forEach((p) => {
          drafts[p.studentId] = {
            qualificationStatus: p.qualificationStatus || 'PENDING',
            score: p.score || '',
            remarks: p.remarks || '',
          };
        });
        setParticipantDrafts(drafts);
      } catch (err) {
        setError(err.message || 'Failed to load round participants');
      } finally {
        setLoadingParticipants(false);
      }
    },
    [driveId],
  );

  useEffect(() => {
    loadDriveDetails();
    loadRounds();
  }, [loadDriveDetails, loadRounds]);

  const handleSelectRound = (round) => {
    setSelectedRound(round);
    loadParticipants(round);
  };

  const handleCreateRound = async (e) => {
    e.preventDefault();
    if (!newRoundName.trim()) {
      setError('Round name is required');
      return;
    }

    try {
      setSubmitting(true);
      setError('');
      await createDriveRound(driveId, {
        roundSequence: Number(newRoundSequence),
        name: newRoundName.trim(),
        roundType: newRoundType,
        description: newRoundDescription.trim() || null,
      });

      setSuccessMessage('Round created successfully!');
      setShowCreateModal(false);
      setNewRoundName('');
      setNewRoundDescription('');
      await loadRounds();
    } catch (err) {
      setError(err.message || 'Failed to create round');
    } finally {
      setSubmitting(false);
    }
  };

  const handleUpdateRound = async (e) => {
    e.preventDefault();
    if (!editingRound || !editingRound.name.trim()) return;

    try {
      setSubmitting(true);
      setError('');
      await updateDriveRound(driveId, editingRound.id, {
        name: editingRound.name.trim(),
        roundType: editingRound.roundType,
        description: editingRound.description?.trim() || null,
      });

      setSuccessMessage('Round updated successfully!');
      setEditingRound(null);
      await loadRounds();
    } catch (err) {
      setError(err.message || 'Failed to update round');
    } finally {
      setSubmitting(false);
    }
  };

  const handleDeleteRound = async (roundId) => {
    if (!window.confirm('Are you sure you want to delete this round?')) return;

    try {
      setSubmitting(true);
      setError('');
      await deleteDriveRound(driveId, roundId);
      setSuccessMessage('Round deleted successfully');
      if (selectedRound && selectedRound.id === roundId) {
        setSelectedRound(null);
        setParticipants([]);
      }
      await loadRounds();
    } catch (err) {
      setError(err.message || 'Failed to delete round');
    } finally {
      setSubmitting(false);
    }
  };

  const handleDraftChange = (studentId, field, value) => {
    setParticipantDrafts((prev) => ({
      ...prev,
      [studentId]: {
        ...prev[studentId],
        [field]: value,
      },
    }));
  };

  const handleSaveResults = async () => {
    if (!selectedRound) return;

    const payload = Object.entries(participantDrafts).map(([studentId, data]) => ({
      studentId: Number(studentId),
      status: data.qualificationStatus,
      score: data.score?.trim() || null,
      remarks: data.remarks?.trim() || null,
    }));

    try {
      setSubmitting(true);
      setError('');
      await recordRoundResults(driveId, selectedRound.id, payload);
      setSuccessMessage('Round results saved successfully!');
      await loadRounds();
      await loadParticipants(selectedRound);
    } catch (err) {
      setError(err.message || 'Failed to save round results');
    } finally {
      setSubmitting(false);
    }
  };

  const handlePublishResults = async () => {
    if (!selectedRound) return;
    if (
      !window.confirm(
        'Are you sure you want to publish results for this round? Once published, results are locked and cannot be edited.',
      )
    ) {
      return;
    }

    try {
      setSubmitting(true);
      setError('');
      const updated = await publishRoundResults(driveId, selectedRound.id);
      setSuccessMessage('Results published successfully! Next round participants are now unlocked.');
      setSelectedRound(updated);
      await loadRounds();
      await loadParticipants(updated);
    } catch (err) {
      setError(err.message || 'Failed to publish results');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="tpo-rounds-page">
      <header className="tpo-rounds-header">
        <div className="tpo-rounds-breadcrumb">
          <Link to="/tpo/drive-drafts">← Back to Drives</Link>
          <span className="separator">/</span>
          <span>Ordered Drive Rounds</span>
        </div>
        <div className="tpo-rounds-title-row">
          <div>
            <h1>Ordered Rounds &amp; Prerequisites</h1>
            {drive && (
              <p className="tpo-rounds-subtitle">
                Drive: <strong>{drive.title || 'Untitled Drive'}</strong> ({drive.status}) —{' '}
                {drive.companyName || 'Company'}
              </p>
            )}
          </div>
          <button
            type="button"
            className="tpo-rounds-btn primary"
            onClick={() => setShowCreateModal(true)}
            disabled={submitting}
          >
            + Add New Round
          </button>
        </div>
      </header>

      {error && <div className="tpo-rounds-alert error">{error}</div>}
      {successMessage && <div className="tpo-rounds-alert success">{successMessage}</div>}

      <div className="tpo-rounds-layout">
        {/* Left column: Rounds sequence */}
        <section className="tpo-rounds-list-panel">
          <div className="panel-header">
            <h3>Round Sequence</h3>
            <span className="count-pill">{rounds.length} Rounds</span>
          </div>

          {loadingRounds ? (
            <div className="tpo-rounds-loading">Loading rounds...</div>
          ) : rounds.length === 0 ? (
            <div className="tpo-rounds-empty">
              <p>No rounds configured yet.</p>
              <button
                type="button"
                className="tpo-rounds-btn secondary"
                onClick={() => setShowCreateModal(true)}
              >
                Create Round 1
              </button>
            </div>
          ) : (
            <div className="rounds-timeline">
              {rounds.map((round) => {
                const isSelected = selectedRound?.id === round.id;
                return (
                  <div
                    key={round.id}
                    className={`round-card ${isSelected ? 'active' : ''} ${
                      round.resultsPublished ? 'published' : ''
                    }`}
                    onClick={() => handleSelectRound(round)}
                  >
                    <div className="round-sequence-badge">Round {round.roundSequence}</div>
                    <div className="round-card-content">
                      <div className="round-card-title-row">
                        <h4>{round.name}</h4>
                        {round.resultsPublished ? (
                          <span className="status-tag published">Results Published</span>
                        ) : (
                          <span className="status-tag draft">Draft Results</span>
                        )}
                      </div>
                      <div className="round-meta">
                        <span className="round-type-tag">{round.roundType}</span>
                        {round.roundSequence > 1 && (
                          <span className="prereq-tag">Requires Round {round.roundSequence - 1} Qualification</span>
                        )}
                      </div>
                      {round.description && <p className="round-desc">{round.description}</p>}
                      <div className="round-stats">
                        <span>Participants: {round.totalParticipants}</span>
                        <span>Qualified: {round.qualifiedCount}</span>
                      </div>
                    </div>
                    {!round.resultsPublished && (
                      <div className="round-card-actions" onClick={(e) => e.stopPropagation()}>
                        <button
                          type="button"
                          className="action-icon-btn edit"
                          title="Edit round"
                          onClick={() => setEditingRound(round)}
                        >
                          ✎
                        </button>
                        <button
                          type="button"
                          className="action-icon-btn delete"
                          title="Delete round"
                          onClick={() => handleDeleteRound(round.id)}
                        >
                          ✕
                        </button>
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          )}
        </section>

        {/* Right column: Selected round participants & result entry */}
        <section className="tpo-participants-panel">
          {selectedRound ? (
            <div>
              <div className="panel-header participants-header">
                <div>
                  <h3>
                    Round {selectedRound.roundSequence}: {selectedRound.name}
                  </h3>
                  <p className="prereq-note">
                    {selectedRound.roundSequence === 1
                      ? 'Participants derived from submitted applicants who have not withdrawn.'
                      : `Strict Prerequisite: Participants dynamically derived ONLY from Round ${
                          selectedRound.roundSequence - 1
                        } QUALIFIED candidates.`}
                  </p>
                </div>
                <div className="round-actions-bar">
                  {!selectedRound.resultsPublished ? (
                    <>
                      <button
                        type="button"
                        className="tpo-rounds-btn secondary"
                        onClick={handleSaveResults}
                        disabled={submitting}
                      >
                        Save Draft Results
                      </button>
                      <button
                        type="button"
                        className="tpo-rounds-btn primary"
                        onClick={handlePublishResults}
                        disabled={submitting}
                      >
                        Publish Results
                      </button>
                    </>
                  ) : (
                    <div className="locked-badge">
                      🔒 Results Published &amp; Locked ({selectedRound.publishedAt?.slice(0, 10)})
                    </div>
                  )}
                </div>
              </div>

              {loadingParticipants ? (
                <div className="tpo-rounds-loading">Loading participants...</div>
              ) : participants.length === 0 ? (
                <div className="tpo-rounds-empty">
                  <p>
                    {selectedRound.roundSequence === 1
                      ? 'No eligible applicants found for this drive.'
                      : `No qualified students from Round ${
                          selectedRound.roundSequence - 1
                        } or previous round results have not been published yet.`}
                  </p>
                </div>
              ) : (
                <div className="table-responsive">
                  <table className="participants-table">
                    <thead>
                      <tr>
                        <th>Student</th>
                        <th>Roll / Branch</th>
                        <th>CGPA</th>
                        <th>Qualification Status</th>
                        <th>Score</th>
                        <th>Remarks / Feedback</th>
                      </tr>
                    </thead>
                    <tbody>
                      {participants.map((p) => {
                        const draft = participantDrafts[p.studentId] || {};
                        const isLocked = selectedRound.resultsPublished;
                        return (
                          <tr key={p.studentId}>
                            <td>
                              <div className="student-name">{p.fullName}</div>
                              <div className="student-email">{p.email}</div>
                            </td>
                            <td>
                              <div>{p.rollNumber || '—'}</div>
                              <div className="student-branch">{p.branch || '—'}</div>
                            </td>
                            <td>
                              <strong>{p.cgpa != null ? Number(p.cgpa).toFixed(2) : '—'}</strong>
                            </td>
                            <td>
                              {isLocked ? (
                                <span className={`status-pill ${p.qualificationStatus.toLowerCase()}`}>
                                  {p.qualificationStatus}
                                </span>
                              ) : (
                                <select
                                  value={draft.qualificationStatus || 'PENDING'}
                                  onChange={(e) =>
                                    handleDraftChange(p.studentId, 'qualificationStatus', e.target.value)
                                  }
                                  className="status-select"
                                >
                                  {QUALIFICATION_STATUSES.map((st) => (
                                    <option key={st.value} value={st.value}>
                                      {st.label}
                                    </option>
                                  ))}
                                </select>
                              )}
                            </td>
                            <td>
                              {isLocked ? (
                                <span>{p.score || '—'}</span>
                              ) : (
                                <input
                                  type="text"
                                  value={draft.score || ''}
                                  placeholder="e.g. 85/100"
                                  className="score-input"
                                  onChange={(e) => handleDraftChange(p.studentId, 'score', e.target.value)}
                                />
                              )}
                            </td>
                            <td>
                              {isLocked ? (
                                <span className="remarks-text">{p.remarks || '—'}</span>
                              ) : (
                                <input
                                  type="text"
                                  value={draft.remarks || ''}
                                  placeholder="Candidate feedback"
                                  className="remarks-input"
                                  onChange={(e) =>
                                    handleDraftChange(p.studentId, 'remarks', e.target.value)
                                  }
                                />
                              )}
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          ) : (
            <div className="tpo-rounds-placeholder">
              <div className="placeholder-icon">📋</div>
              <h3>Select a Round to Manage Results</h3>
              <p>
                Click on any round from the left sequence to view its participant qualification list, enter
                draft scores, and publish round results.
              </p>
            </div>
          )}
        </section>
      </div>

      {/* Modal for Creating Round */}
      {showCreateModal && (
        <div className="modal-backdrop" onClick={() => setShowCreateModal(false)}>
          <div className="modal-content" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <h3>Add Drive Round</h3>
              <button
                type="button"
                className="close-btn"
                onClick={() => setShowCreateModal(false)}
              >
                ✕
              </button>
            </div>
            <form onSubmit={handleCreateRound}>
              <div className="form-group">
                <label>Round Sequence</label>
                <input
                  type="number"
                  min="1"
                  value={newRoundSequence}
                  onChange={(e) => setNewRoundSequence(e.target.value)}
                  required
                />
                <small className="help-text">Rounds execute sequentially. Duplicate sequences are rejected.</small>
              </div>

              <div className="form-group">
                <label>Round Name</label>
                <input
                  type="text"
                  placeholder="e.g. Online Coding Assessment"
                  value={newRoundName}
                  onChange={(e) => setNewRoundName(e.target.value)}
                  required
                />
              </div>

              <div className="form-group">
                <label>Round Type</label>
                <select
                  value={newRoundType}
                  onChange={(e) => setNewRoundType(e.target.value)}
                  required
                >
                  {ROUND_TYPES.map((t) => (
                    <option key={t.value} value={t.value}>
                      {t.label}
                    </option>
                  ))}
                </select>
              </div>

              <div className="form-group">
                <label>Description (Optional)</label>
                <textarea
                  rows="3"
                  placeholder="Duration, guidelines, platform links or requirements"
                  value={newRoundDescription}
                  onChange={(e) => setNewRoundDescription(e.target.value)}
                />
              </div>

              <div className="modal-actions">
                <button
                  type="button"
                  className="tpo-rounds-btn secondary"
                  onClick={() => setShowCreateModal(false)}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="tpo-rounds-btn primary"
                  disabled={submitting}
                >
                  {submitting ? 'Creating...' : 'Create Round'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Modal for Editing Round */}
      {editingRound && (
        <div className="modal-backdrop" onClick={() => setEditingRound(null)}>
          <div className="modal-content" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <h3>Edit Round {editingRound.roundSequence}</h3>
              <button
                type="button"
                className="close-btn"
                onClick={() => setEditingRound(null)}
              >
                ✕
              </button>
            </div>
            <form onSubmit={handleUpdateRound}>
              <div className="form-group">
                <label>Round Name</label>
                <input
                  type="text"
                  value={editingRound.name}
                  onChange={(e) =>
                    setEditingRound({ ...editingRound, name: e.target.value })
                  }
                  required
                />
              </div>

              <div className="form-group">
                <label>Round Type</label>
                <select
                  value={editingRound.roundType}
                  onChange={(e) =>
                    setEditingRound({ ...editingRound, roundType: e.target.value })
                  }
                  required
                >
                  {ROUND_TYPES.map((t) => (
                    <option key={t.value} value={t.value}>
                      {t.label}
                    </option>
                  ))}
                </select>
              </div>

              <div className="form-group">
                <label>Description</label>
                <textarea
                  rows="3"
                  value={editingRound.description || ''}
                  onChange={(e) =>
                    setEditingRound({ ...editingRound, description: e.target.value })
                  }
                />
              </div>

              <div className="modal-actions">
                <button
                  type="button"
                  className="tpo-rounds-btn secondary"
                  onClick={() => setEditingRound(null)}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="tpo-rounds-btn primary"
                  disabled={submitting}
                >
                  {submitting ? 'Updating...' : 'Save Changes'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
