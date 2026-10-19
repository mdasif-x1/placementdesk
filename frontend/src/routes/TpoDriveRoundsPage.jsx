import { useCallback, useEffect, useState, useMemo } from 'react';
import { useParams, Link } from 'react-router-dom';
import {
  fetchDriveRounds,
  createDriveRound,
  updateDriveRound,
  deleteDriveRound,
  fetchRoundParticipants,
  recordRoundResults,
  publishRoundResults,
  fetchRoundPreview,
  fetchTpoDriveDraft,
  uploadRoundResultsCsv,
  getRoundResultsCsvTemplateUrl,
  fetchStagingBatches,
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

  // Filter & bulk edit state (Day 14)
  const [searchQuery, setSearchQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [selectedStudentIds, setSelectedStudentIds] = useState(new Set());
  const [bulkStatus, setBulkStatus] = useState('QUALIFIED');

  // Preview & publish state (Day 14)
  const [showPreviewModal, setShowPreviewModal] = useState(false);
  const [previewData, setPreviewData] = useState(null);
  const [loadingPreview, setLoadingPreview] = useState(false);

  // CSV Staging state (Day 15 T30)
  const [showCsvModal, setShowCsvModal] = useState(false);
  const [csvFile, setCsvFile] = useState(null);
  const [uploadingCsv, setUploadingCsv] = useState(false);
  const [csvError, setCsvError] = useState('');
  const [stagingBatch, setStagingBatch] = useState(null);
  const [_stagingBatches, setStagingBatches] = useState([]);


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
        setSelectedStudentIds(new Set());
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
    setSelectedStudentIds(new Set());
    setSearchQuery('');
    setStatusFilter('ALL');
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

  const filteredParticipants = useMemo(() => {
    return participants.filter((p) => {
      const q = searchQuery.trim().toLowerCase();
      const matchesSearch =
        !q ||
        (p.fullName && p.fullName.toLowerCase().includes(q)) ||
        (p.email && p.email.toLowerCase().includes(q)) ||
        (p.rollNumber && p.rollNumber.toLowerCase().includes(q)) ||
        (p.branch && p.branch.toLowerCase().includes(q));

      const draftStatus =
        participantDrafts[p.studentId]?.qualificationStatus || p.qualificationStatus || 'PENDING';
      const matchesStatus = statusFilter === 'ALL' || draftStatus === statusFilter;

      return matchesSearch && matchesStatus;
    });
  }, [participants, searchQuery, statusFilter, participantDrafts]);

  const handleToggleSelectAll = () => {
    if (selectedStudentIds.size === filteredParticipants.length && filteredParticipants.length > 0) {
      setSelectedStudentIds(new Set());
    } else {
      setSelectedStudentIds(new Set(filteredParticipants.map((p) => p.studentId)));
    }
  };

  const handleToggleSelectParticipant = (studentId) => {
    setSelectedStudentIds((prev) => {
      const next = new Set(prev);
      if (next.has(studentId)) {
        next.delete(studentId);
      } else {
        next.add(studentId);
      }
      return next;
    });
  };

  const handleApplyBulkStatus = () => {
    if (selectedStudentIds.size === 0) return;
    setParticipantDrafts((prev) => {
      const next = { ...prev };
      selectedStudentIds.forEach((id) => {
        next[id] = {
          ...next[id],
          qualificationStatus: bulkStatus,
        };
      });
      return next;
    });
    setSuccessMessage(
      `Updated status to ${bulkStatus} for ${selectedStudentIds.size} student(s). Remember to click "Save Draft Results".`,
    );
    setSelectedStudentIds(new Set());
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

  const handleOpenPreviewModal = async () => {
    if (!selectedRound) return;
    try {
      setLoadingPreview(true);
      setError('');
      const preview = await fetchRoundPreview(driveId, selectedRound.id);
      setPreviewData(preview);
      setShowPreviewModal(true);
    } catch (err) {
      setError(err.message || 'Failed to fetch round publication preview');
    } finally {
      setLoadingPreview(false);
    }
  };

  const handleConfirmPublish = async () => {
    if (!selectedRound) return;
    try {
      setSubmitting(true);
      setError('');
      const updated = await publishRoundResults(driveId, selectedRound.id);
      setSuccessMessage('Results published successfully! Next round participants are now unlocked.');
      setSelectedRound(updated);
      setShowPreviewModal(false);
      setPreviewData(null);
      await loadRounds();
      await loadParticipants(updated);
    } catch (err) {
      setError(err.message || 'Failed to publish results');
    } finally {
      setSubmitting(false);
    }
  };

  const handleOpenCsvModal = async () => {
    if (!selectedRound) return;
    setShowCsvModal(true);
    setCsvError('');
    setCsvFile(null);
    try {
      const batches = await fetchStagingBatches(driveId, selectedRound.id);
      setStagingBatches(batches || []);
      if (batches && batches.length > 0) {
        setStagingBatch(batches[0]);
      } else {
        setStagingBatch(null);
      }
    } catch {
      // non-blocking
    }
  };

  const handleCloseCsvModal = () => {
    setShowCsvModal(false);
    setCsvError('');
    setCsvFile(null);
  };

  const handleCsvFileChange = (e) => {
    if (e.target.files && e.target.files[0]) {
      setCsvFile(e.target.files[0]);
      setCsvError('');
    }
  };

  const handleUploadCsv = async () => {
    if (!csvFile || !selectedRound) return;
    setUploadingCsv(true);
    setCsvError('');
    try {
      const batch = await uploadRoundResultsCsv(driveId, selectedRound.id, csvFile);
      setStagingBatch(batch);
      setStagingBatches((prev) => [batch, ...prev.filter((b) => b.batchId !== batch.batchId)]);
      setCsvFile(null);
      setSuccessMessage(
        `CSV staged successfully: ${batch.validRows} valid rows, ${batch.invalidRows} invalid rows. Live results remain untouched.`,
      );
    } catch (err) {
      setCsvError(err.message || 'Failed to upload and stage CSV file');
    } finally {
      setUploadingCsv(false);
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
                        className="tpo-rounds-btn secondary csv-btn"
                        onClick={handleOpenCsvModal}
                        disabled={submitting}
                        title="Upload and validate candidate results from CSV in a staging sandbox"
                      >
                        📂 CSV Staging
                      </button>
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
                        onClick={handleOpenPreviewModal}
                        disabled={submitting || loadingPreview}
                      >
                        {loadingPreview ? 'Loading Preview...' : 'Review & Publish Results'}
                      </button>
                    </>

                  ) : (
                    <div className="locked-badge">
                      🔒 Results Published &amp; Locked ({selectedRound.publishedAt?.slice(0, 10)})
                    </div>
                  )}
                </div>
              </div>

              {/* Filter and Bulk Actions Bar (Day 14) */}
              <div className="participants-toolbar">
                <div className="participants-search-filters">
                  <input
                    type="text"
                    placeholder="Search by name, roll, email, branch..."
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                    className="participants-search-input"
                  />
                  <select
                    value={statusFilter}
                    onChange={(e) => setStatusFilter(e.target.value)}
                    className="participants-filter-select"
                  >
                    <option value="ALL">All Statuses</option>
                    {QUALIFICATION_STATUSES.map((st) => (
                      <option key={st.value} value={st.value}>
                        {st.label}
                      </option>
                    ))}
                  </select>
                  <span className="results-count-text">
                    Showing {filteredParticipants.length} of {participants.length} candidates
                  </span>
                </div>

                {!selectedRound.resultsPublished && participants.length > 0 && (
                  <div className="bulk-actions-bar">
                    <span className="bulk-selected-count">
                      {selectedStudentIds.size} selected
                    </span>
                    <select
                      value={bulkStatus}
                      onChange={(e) => setBulkStatus(e.target.value)}
                      className="bulk-status-select"
                    >
                      {QUALIFICATION_STATUSES.map((st) => (
                        <option key={st.value} value={st.value}>
                          Set to {st.label}
                        </option>
                      ))}
                    </select>
                    <button
                      type="button"
                      className="tpo-rounds-btn secondary"
                      onClick={handleApplyBulkStatus}
                      disabled={selectedStudentIds.size === 0}
                    >
                      Apply Status
                    </button>
                  </div>
                )}
              </div>

              {loadingParticipants ? (
                <div className="tpo-rounds-loading">Loading participants...</div>
              ) : filteredParticipants.length === 0 ? (
                <div className="tpo-rounds-empty">
                  <p>
                    {participants.length === 0
                      ? selectedRound.roundSequence === 1
                        ? 'No eligible applicants found for this drive.'
                        : `No qualified students from Round ${
                            selectedRound.roundSequence - 1
                          } or previous round results have not been published yet.`
                      : 'No candidates matched the current search or status filter.'}
                  </p>
                </div>
              ) : (
                <div className="table-responsive">
                  <table className="participants-table">
                    <thead>
                      <tr>
                        {!selectedRound.resultsPublished && (
                          <th style={{ width: '40px', textAlign: 'center' }}>
                            <input
                              type="checkbox"
                              checked={
                                filteredParticipants.length > 0 &&
                                selectedStudentIds.size === filteredParticipants.length
                              }
                              onChange={handleToggleSelectAll}
                              title="Select all visible candidates"
                            />
                          </th>
                        )}
                        <th>Student</th>
                        <th>Roll / Branch</th>
                        <th>CGPA</th>
                        <th>Qualification Status</th>
                        <th>Score</th>
                        <th>Remarks / Feedback</th>
                      </tr>
                    </thead>
                    <tbody>
                      {filteredParticipants.map((p) => {
                        const draft = participantDrafts[p.studentId] || {};
                        const isLocked = selectedRound.resultsPublished;
                        const isSelected = selectedStudentIds.has(p.studentId);
                        return (
                          <tr key={p.studentId} className={isSelected ? 'selected-row' : ''}>
                            {!isLocked && (
                              <td style={{ textAlign: 'center' }}>
                                <input
                                  type="checkbox"
                                  checked={isSelected}
                                  onChange={() => handleToggleSelectParticipant(p.studentId)}
                                />
                              </td>
                            )}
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

      {/* Modal for Publication Preview & Confirmation (Day 14) */}
      {showPreviewModal && previewData && (
        <div className="modal-backdrop" onClick={() => setShowPreviewModal(false)}>
          <div className="modal-content preview-modal-content" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <h3>Round Publication Preview</h3>
              <button
                type="button"
                className="close-btn"
                onClick={() => setShowPreviewModal(false)}
              >
                ✕
              </button>
            </div>

            <div className="preview-modal-body">
              <p className="preview-intro">
                Review candidate evaluation distribution for <strong>{previewData.roundName}</strong> (Round {previewData.roundSequence}) before finalizing publication:
              </p>

              {previewData.warnings && previewData.warnings.length > 0 && (
                <div className="preview-warnings-box">
                  <div className="warning-title">⚠️ Attention Required:</div>
                  <ul>
                    {previewData.warnings.map((w, idx) => (
                      <li key={idx}>{w}</li>
                    ))}
                  </ul>
                </div>
              )}

              <div className="preview-stats-grid">
                <div className="stat-card">
                  <div className="stat-label">Total Participants</div>
                  <div className="stat-val">{previewData.totalParticipants}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Evaluated</div>
                  <div className="stat-val highlight">{previewData.evaluatedCount}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Unevaluated (Pending)</div>
                  <div className="stat-val warning">{previewData.unevaluatedCount}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Qualified (Next Round)</div>
                  <div className="stat-val success">{previewData.shortlistedCount}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Eliminated / Rejected</div>
                  <div className="stat-val danger">{previewData.rejectedCount}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">On Hold</div>
                  <div className="stat-val">{previewData.onHoldCount}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Attended</div>
                  <div className="stat-val">{previewData.attendedCount}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Absent</div>
                  <div className="stat-val">{previewData.absentCount}</div>
                </div>
              </div>

              <div className="preview-impact-notice">
                <strong>Publication Impact:</strong>
                <ul>
                  <li>Round results will be <strong>permanently locked</strong> and cannot be modified.</li>
                  <li><strong>{previewData.shortlistedCount}</strong> qualified candidates will be unlocked for Round {previewData.roundSequence + 1}.</li>
                  <li>Candidate email and in-app notifications will be atomically queued via the durable job processor.</li>
                </ul>
              </div>
            </div>

            <div className="modal-actions">
              <button
                type="button"
                className="tpo-rounds-btn secondary"
                onClick={() => setShowPreviewModal(false)}
                disabled={submitting}
              >
                Cancel &amp; Continue Editing
              </button>
              <button
                type="button"
                className="tpo-rounds-btn primary confirm-publish-btn"
                onClick={handleConfirmPublish}
                disabled={submitting}
              >
                {submitting ? 'Publishing Atomically...' : 'Confirm & Atomically Publish'}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* CSV Result Staging Modal (Day 15 T30) */}
      {showCsvModal && selectedRound && (
        <div className="modal-backdrop" onClick={handleCloseCsvModal}>
          <div
            className="modal-content csv-staging-modal"
            onClick={(e) => e.stopPropagation()}
            style={{ maxWidth: '850px' }}
          >
            <div className="modal-header">
              <div>
                <h3>
                  CSV Result Staging — Round {selectedRound.roundSequence}: {selectedRound.name}
                </h3>
                <span className="staging-subtitle" style={{ fontSize: '0.85rem', color: '#64748b' }}>
                  Upload candidate evaluation CSV into staging sandbox for validation
                </span>
              </div>
              <button
                type="button"
                className="close-btn"
                onClick={handleCloseCsvModal}
                disabled={uploadingCsv}
              >
                ✕
              </button>
            </div>

            <div className="csv-staging-modal-body" style={{ padding: '20px 24px' }}>
              {/* Sandbox Disclaimer */}
              <div
                className="staging-sandbox-notice"
                style={{
                  display: 'flex',
                  alignItems: 'flex-start',
                  gap: '12px',
                  background: '#f0fdf4',
                  border: '1px solid #86efac',
                  borderRadius: '8px',
                  padding: '12px 16px',
                  marginBottom: '18px',
                  color: '#166534',
                }}
              >
                <span style={{ fontSize: '1.25rem' }}>🛡️</span>
                <div>
                  <strong>Staging Sandbox Guarantee:</strong>
                  <p style={{ margin: '3px 0 0', fontSize: '0.88rem', lineHeight: '1.4' }}>
                    Uploading a CSV stages and validates candidate evaluation rows in an isolated sandbox.
                    <strong> Live drive round results, student statuses, and qualification states are NOT modified during upload.</strong>
                  </p>
                </div>
              </div>

              {/* Upload & Template Control Row */}
              <div
                className="csv-upload-controls"
                style={{
                  display: 'flex',
                  flexWrap: 'wrap',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  gap: '12px',
                  background: '#f8fafc',
                  border: '1px solid #e2e8f0',
                  borderRadius: '8px',
                  padding: '14px 16px',
                }}
              >
                <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
                  <label htmlFor="csv-file-input" style={{ fontWeight: '600', fontSize: '0.9rem' }}>
                    CSV File:
                  </label>
                  <input
                    id="csv-file-input"
                    type="file"
                    accept=".csv"
                    onChange={handleCsvFileChange}
                    disabled={uploadingCsv}
                  />
                </div>

                <div style={{ display: 'flex', gap: '10px' }}>
                  <a
                    href={getRoundResultsCsvTemplateUrl(driveId, selectedRound.id)}
                    download
                    className="tpo-rounds-btn secondary"
                    title="Download a blank CSV template with required columns"
                    style={{ textDecoration: 'none', display: 'inline-flex', alignItems: 'center', gap: '6px' }}
                  >
                    📥 Template
                  </a>
                  <button
                    type="button"
                    className="tpo-rounds-btn primary"
                    onClick={handleUploadCsv}
                    disabled={!csvFile || uploadingCsv}
                  >
                    {uploadingCsv ? 'Validating...' : 'Upload & Validate'}
                  </button>
                </div>
              </div>

              {csvError && (
                <div className="preview-warnings-box" style={{ marginTop: '16px' }}>
                  <div className="warning-title">❌ Upload Error:</div>
                  <p style={{ margin: '4px 0 0' }}>{csvError}</p>
                </div>
              )}

              {/* Batch Summary */}
              {stagingBatch && (
                <div className="staging-batch-result" style={{ marginTop: '20px' }}>
                  <div
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'space-between',
                      marginBottom: '10px',
                    }}
                  >
                    <h4 style={{ margin: 0 }}>Staged Batch Summary ({stagingBatch.originalFilename})</h4>
                    <span
                      className={`status-badge ${
                        stagingBatch.status === 'VALIDATED' ? 'qualified' : 'rejected'
                      }`}
                    >
                      {stagingBatch.status}
                    </span>
                  </div>

                  <div className="preview-stats-grid" style={{ marginTop: '10px' }}>
                    <div className="stat-card">
                      <div className="stat-label">Total Rows</div>
                      <div className="stat-val">{stagingBatch.totalRows}</div>
                    </div>
                    <div className="stat-card">
                      <div className="stat-label">Valid Rows</div>
                      <div className="stat-val success">{stagingBatch.validRows}</div>
                    </div>
                    <div className="stat-card">
                      <div className="stat-label">Invalid Rows</div>
                      <div
                        className={`stat-val ${
                          stagingBatch.invalidRows > 0 ? 'danger' : 'highlight'
                        }`}
                      >
                        {stagingBatch.invalidRows}
                      </div>
                    </div>
                  </div>

                  {stagingBatch.invalidRows > 0 && (
                    <div className="preview-warnings-box" style={{ marginTop: '14px' }}>
                      <div className="warning-title">⚠️ Validation Issues Detected:</div>
                      <p style={{ margin: '4px 0 0', fontSize: '0.88rem' }}>
                        {stagingBatch.invalidRows} row(s) contain validation errors (e.g. roll mismatch,
                        unknown ID, duplicate entry). Correct the CSV and re-upload.
                      </p>
                    </div>
                  )}

                  {/* Rows Table */}
                  <div className="table-responsive" style={{ marginTop: '16px', maxHeight: '300px', overflowY: 'auto' }}>
                    <table className="participants-table">
                      <thead>
                        <tr>
                          <th style={{ width: '60px' }}>Row #</th>
                          <th>App ID</th>
                          <th>Roll</th>
                          <th>Status</th>
                          <th>Note</th>
                          <th>Validation Result</th>
                        </tr>
                      </thead>
                      <tbody>
                        {stagingBatch.rows && stagingBatch.rows.length > 0 ? (
                          stagingBatch.rows.map((row) => (
                            <tr
                              key={row.rowId || row.rowIndex}
                              style={{
                                backgroundColor: row.valid ? 'inherit' : '#fff5f5',
                              }}
                            >
                              <td>{row.rowIndex}</td>
                              <td>{row.applicationId || '—'}</td>
                              <td>{row.studentRoll || '—'}</td>
                              <td>
                                <span
                                  className={`status-badge ${
                                    row.status === 'QUALIFIED'
                                      ? 'qualified'
                                      : row.status === 'REJECTED'
                                      ? 'rejected'
                                      : 'pending'
                                  }`}
                                >
                                  {row.status || '—'}
                                </span>
                              </td>
                              <td>{row.note || '—'}</td>
                              <td>
                                {row.valid ? (
                                  <span style={{ color: '#16a34a', fontWeight: '600' }}>
                                    ✓ Valid
                                  </span>
                                ) : (
                                  <span style={{ color: '#dc2626', fontWeight: '600', fontSize: '0.82rem' }}>
                                    ✕ {row.errorMessage}
                                  </span>
                                )}
                              </td>
                            </tr>
                          ))
                        ) : (
                          <tr>
                            <td colSpan="6" style={{ textAlign: 'center', padding: '16px' }}>
                              No rows in this batch.
                            </td>
                          </tr>
                        )}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}
            </div>

            <div className="modal-actions" style={{ padding: '14px 24px', borderTop: '1px solid #e2e8f0', display: 'flex', justifyContent: 'flex-end' }}>
              <button
                type="button"
                className="tpo-rounds-btn secondary"
                onClick={handleCloseCsvModal}
                disabled={uploadingCsv}
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
