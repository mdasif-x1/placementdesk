import { useState, useEffect, useCallback } from 'react';
import {
  Award,
  Search,
  Filter,
  RefreshCw,
  PlusCircle,
  Edit3,
  History,
  FileText,
  AlertCircle,
  CheckCircle2,
  Clock,
  XCircle,
  ChevronRight,
  X,
  Calendar,
  MapPin,
  Building,
  User,
  Info,
} from 'lucide-react';
import {
  fetchTpoDriveDrafts,
  fetchSelectedCandidates,
  fetchTpoOffers,
  fetchOfferHistory,
  issuePlacementOffer,
  revisePlacementOffer,
  withdrawPlacementOffer,
} from '../api/authApi';
import './TpoOffersPage.css';

export default function TpoOffersPage() {
  const [drives, setDrives] = useState([]);
  const [selectedDriveId, setSelectedDriveId] = useState('');
  const [activeTab, setActiveTab] = useState('selected'); // 'selected' | 'issued'
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [successMessage, setSuccessMessage] = useState(null);

  // Candidates & Offers
  const [candidates, setCandidates] = useState([]);
  const [offers, setOffers] = useState([]);
  const [searchQuery, setSearchQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');

  // Modals
  const [issueModalOpen, setIssueModalOpen] = useState(false);
  const [reviseModalOpen, setReviseModalOpen] = useState(false);
  const [historyModalOpen, setHistoryModalOpen] = useState(false);
  const [detailsModalOpen, setDetailsModalOpen] = useState(false);
  const [withdrawModalOpen, setWithdrawModalOpen] = useState(false);

  // Selected entities for modals
  const [targetCandidate, setTargetCandidate] = useState(null);
  const [targetOffer, setTargetOffer] = useState(null);
  const [offerHistory, setOfferHistory] = useState([]);
  const [historyLoading, setHistoryLoading] = useState(false);

  // Withdraw state
  const [withdrawReason, setWithdrawReason] = useState('');
  const [confirmAcceptedWithdrawal, setConfirmAcceptedWithdrawal] = useState(false);
  const [withdrawSubmitting, setWithdrawSubmitting] = useState(false);
  const [withdrawError, setWithdrawError] = useState(null);

  // Form State
  const [formData, setFormData] = useState({
    jobRole: '',
    compensationText: '',
    ctcAmount: '',
    baseSalary: '',
    joiningBonus: '',
    location: '',
    joiningDate: '',
    expiresAt: '',
    offerLetterText: '',
    revisionReason: '',
  });
  const [formSubmitting, setFormSubmitting] = useState(false);
  const [formError, setFormError] = useState(null);

  // Load drives on mount
  useEffect(() => {
    async function loadDrives() {
      try {
        setLoading(true);
        const res = await fetchTpoDriveDrafts();
        const driveList = Array.isArray(res) ? res : res.content || [];
        setDrives(driveList);
        if (driveList.length > 0) {
          setSelectedDriveId(String(driveList[0].id));
        }
      } catch (err) {
        setError(err.message || 'Failed to load drives');
      } finally {
        setLoading(false);
      }
    }
    loadDrives();
  }, []);

  // Fetch data when selected drive or tab changes
  const loadTabData = useCallback(async () => {
    if (!selectedDriveId) return;
    setLoading(true);
    setError(null);
    try {
      if (activeTab === 'selected') {
        const cList = await fetchSelectedCandidates(selectedDriveId);
        const resolvedList = typeof cList?.json === 'function' ? await cList.json() : cList;
        setCandidates(Array.isArray(resolvedList) ? resolvedList : resolvedList?.content || []);
      } else {
        const oList = await fetchTpoOffers(selectedDriveId);
        const resolvedOffers = typeof oList?.json === 'function' ? await oList.json() : oList;
        setOffers(Array.isArray(resolvedOffers) ? resolvedOffers : resolvedOffers?.content || []);
      }
    } catch (err) {
      setError(err.message || 'Failed to fetch tab data');
    } finally {
      setLoading(false);
    }
  }, [selectedDriveId, activeTab]);

  useEffect(() => {
    loadTabData();
  }, [loadTabData]);

  // Open Issue Modal
  const openIssueModal = (candidate) => {
    setTargetCandidate(candidate);
    const drive = drives.find((d) => String(d.id) === String(selectedDriveId));
    // Default expiry 7 days from now
    const defaultExpiry = new Date();
    defaultExpiry.setDate(defaultExpiry.getDate() + 7);
    const expiryStr = defaultExpiry.toISOString().slice(0, 16);

    setFormData({
      jobRole: drive?.jobTitle || '',
      compensationText: drive?.salaryDetails || '',
      ctcAmount: '',
      baseSalary: '',
      joiningBonus: '',
      location: '',
      joiningDate: '',
      expiresAt: expiryStr,
      offerLetterText: '',
      revisionReason: '',
    });
    setFormError(null);
    setIssueModalOpen(true);
  };

  // Open Revise Modal
  const openReviseModal = (offer) => {
    setTargetOffer(offer);
    const expiryStr = offer.expiresAt ? offer.expiresAt.slice(0, 16) : '';
    setFormData({
      jobRole: offer.jobRole || '',
      compensationText: offer.compensationText || '',
      ctcAmount: offer.ctcAmount != null ? String(offer.ctcAmount) : '',
      baseSalary: offer.baseSalary != null ? String(offer.baseSalary) : '',
      joiningBonus: offer.joiningBonus != null ? String(offer.joiningBonus) : '',
      location: offer.location || '',
      joiningDate: offer.joiningDate || '',
      expiresAt: expiryStr,
      offerLetterText: offer.offerLetterText || '',
      revisionReason: '',
    });
    setFormError(null);
    setReviseModalOpen(true);
  };

  // Open History Modal
  const openHistoryModal = async (offerId) => {
    setHistoryModalOpen(true);
    setHistoryLoading(true);
    try {
      const hist = await fetchOfferHistory(offerId);
      setOfferHistory(Array.isArray(hist) ? hist : []);
    } catch (err) {
      setFormError(err.message || 'Failed to fetch offer history');
    } finally {
      setHistoryLoading(false);
    }
  };

  // Open Details Modal
  const openDetailsModal = (offer) => {
    setTargetOffer(offer);
    setDetailsModalOpen(true);
  };

  // Open Withdraw Modal
  const openWithdrawModal = (offer) => {
    setTargetOffer(offer);
    setWithdrawReason('');
    setConfirmAcceptedWithdrawal(false);
    setWithdrawError(null);
    setWithdrawModalOpen(true);
  };

  // Handle Withdraw Submit
  const handleWithdrawSubmit = async (e) => {
    e.preventDefault();
    if (!withdrawReason.trim()) {
      setWithdrawError('Withdrawal reason is mandatory and cannot be blank.');
      return;
    }
    if (targetOffer?.status === 'ACCEPTED' && !confirmAcceptedWithdrawal) {
      setWithdrawError('You must explicitly confirm withdrawal of this already accepted offer.');
      return;
    }
    setWithdrawSubmitting(true);
    setWithdrawError(null);
    try {
      await withdrawPlacementOffer(targetOffer.id, {
        withdrawalReason: withdrawReason.trim(),
        confirmAcceptedWithdrawal,
      });
      setSuccessMessage(`Offer #${targetOffer.id} for ${targetOffer.studentName} has been withdrawn.`);
      setWithdrawModalOpen(false);
      loadTabData();
    } catch (err) {
      setWithdrawError(err.message || 'Failed to withdraw offer.');
    } finally {
      setWithdrawSubmitting(false);
    }
  };

  // Handle Issue Submit
  const handleIssueSubmit = async (e) => {
    e.preventDefault();
    if (!formData.jobRole.trim() || !formData.compensationText.trim() || !formData.expiresAt) {
      setFormError('Please fill in Job Role, Compensation, and Expiry Date.');
      return;
    }
    setFormSubmitting(true);
    setFormError(null);
    try {
      await issuePlacementOffer({
        driveId: Number(selectedDriveId),
        studentId: targetCandidate.studentId,
        jobRole: formData.jobRole.trim(),
        compensationText: formData.compensationText.trim(),
        ctcAmount: formData.ctcAmount ? parseFloat(formData.ctcAmount) : null,
        baseSalary: formData.baseSalary ? parseFloat(formData.baseSalary) : null,
        joiningBonus: formData.joiningBonus ? parseFloat(formData.joiningBonus) : null,
        location: formData.location.trim() || null,
        joiningDate: formData.joiningDate || null,
        expiresAt: new Date(formData.expiresAt).toISOString(),
        offerLetterText: formData.offerLetterText.trim() || null,
      });
      setSuccessMessage(`Offer successfully issued to ${targetCandidate.studentName}!`);
      setIssueModalOpen(false);
      loadTabData();
    } catch (err) {
      setFormError(err.message || 'Failed to issue offer.');
    } finally {
      setFormSubmitting(false);
    }
  };

  // Handle Revise Submit
  const handleReviseSubmit = async (e) => {
    e.preventDefault();
    if (!formData.revisionReason.trim()) {
      setFormError('Revision reason is mandatory for auditing purposes.');
      return;
    }
    if (!formData.jobRole.trim() || !formData.compensationText.trim() || !formData.expiresAt) {
      setFormError('Please fill in Job Role, Compensation, and Expiry Date.');
      return;
    }
    setFormSubmitting(true);
    setFormError(null);
    try {
      await revisePlacementOffer(targetOffer.id, {
        jobRole: formData.jobRole.trim(),
        compensationText: formData.compensationText.trim(),
        ctcAmount: formData.ctcAmount ? parseFloat(formData.ctcAmount) : null,
        baseSalary: formData.baseSalary ? parseFloat(formData.baseSalary) : null,
        joiningBonus: formData.joiningBonus ? parseFloat(formData.joiningBonus) : null,
        location: formData.location.trim() || null,
        joiningDate: formData.joiningDate || null,
        expiresAt: new Date(formData.expiresAt).toISOString(),
        offerLetterText: formData.offerLetterText.trim() || null,
        revisionReason: formData.revisionReason.trim(),
      });
      setSuccessMessage(`Offer #${targetOffer.id} revised successfully (now Version ${targetOffer.version + 1})!`);
      setReviseModalOpen(false);
      loadTabData();
    } catch (err) {
      setFormError(err.message || 'Failed to revise offer.');
    } finally {
      setFormSubmitting(false);
    }
  };

  // Filtered Candidates
  const filteredCandidates = candidates.filter((c) => {
    const q = searchQuery.toLowerCase();
    const matchesQuery =
      c.studentName?.toLowerCase().includes(q) ||
      c.rollNumber?.toLowerCase().includes(q);
    if (statusFilter === 'ALL') return matchesQuery;
    return matchesQuery && (c.offerStatus || 'NOT_OFFERED') === statusFilter;
  });

  // Filtered Offers
  const filteredOffers = offers.filter((o) => {
    const q = searchQuery.toLowerCase();
    const matchesQuery =
      o.studentName?.toLowerCase().includes(q) ||
      o.rollNumber?.toLowerCase().includes(q) ||
      o.jobRole?.toLowerCase().includes(q);
    if (statusFilter === 'ALL') return matchesQuery;
    return matchesQuery && o.status === statusFilter;
  });

  const getStatusBadge = (status) => {
    switch (status) {
      case 'ISSUED':
        return <span className="status-badge status-issued"><Clock size={13} /> Issued</span>;
      case 'ACCEPTED':
        return <span className="status-badge status-accepted"><CheckCircle2 size={13} /> Accepted</span>;
      case 'REJECTED':
        return <span className="status-badge status-rejected"><XCircle size={13} /> Declined</span>;
      case 'DEFERRED':
        return <span className="status-badge status-deferred"><Clock size={13} /> Deferred</span>;
      case 'EXPIRED':
        return <span className="status-badge status-expired"><AlertCircle size={13} /> Expired</span>;
      case 'WITHDRAWN':
        return <span className="status-badge status-withdrawn"><XCircle size={13} /> Withdrawn</span>;
      default:
        return <span className="status-badge status-unoffered">Not Offered</span>;
    }
  };

  return (
    <div className="tpo-offers-page">
      {/* Page Header */}
      <header className="tpo-offers-header">
        <div>
          <span className="tpo-offers-eyebrow">Placement Outcomes</span>
          <h1 className="tpo-offers-title">
            <Award className="header-icon" /> Placement Offer Management
          </h1>
          <p className="tpo-offers-subtitle">
            Issue formal offers to candidates who cleared final evaluation rounds, manage version revisions, and inspect responses.
          </p>
        </div>
        <div className="header-actions">
          <button
            type="button"
            className="btn-refresh"
            onClick={loadTabData}
            disabled={loading}
            title="Refresh current view"
          >
            <RefreshCw size={16} className={loading ? 'spinning' : ''} />
            <span>Refresh</span>
          </button>
        </div>
      </header>

      {/* Success / Error Alerts */}
      {successMessage && (
        <div className="alert-banner alert-success">
          <CheckCircle2 size={16} />
          <span>{successMessage}</span>
          <button type="button" onClick={() => setSuccessMessage(null)} className="alert-close">
            <X size={14} />
          </button>
        </div>
      )}
      {error && (
        <div className="alert-banner alert-error">
          <AlertCircle size={16} />
          <span>{error}</span>
          <button type="button" onClick={() => setError(null)} className="alert-close">
            <X size={14} />
          </button>
        </div>
      )}

      {/* Drive Selector Card */}
      <div className="tpo-offers-controls-card">
        <div className="control-group">
          <label htmlFor="drive-select" className="control-label">
            <Building size={15} /> Select Drive:
          </label>
          <select
            id="drive-select"
            className="form-select drive-selector"
            value={selectedDriveId}
            onChange={(e) => setSelectedDriveId(e.target.value)}
          >
            {drives.length === 0 ? (
              <option value="">No active drives found</option>
            ) : (
              drives.map((d) => (
                <option key={d.id} value={d.id}>
                  {d.companyName ? `${d.companyName} — ` : ''}{d.jobTitle} (ID: {d.id})
                </option>
              ))
            )}
          </select>
        </div>

        {/* Tab Navigation */}
        <div className="tabs-container">
          <button
            type="button"
            className={`tab-btn ${activeTab === 'selected' ? 'active' : ''}`}
            onClick={() => setActiveTab('selected')}
          >
            <CheckCircle2 size={16} />
            Selected Candidates ({candidates.length})
          </button>
          <button
            type="button"
            className={`tab-btn ${activeTab === 'issued' ? 'active' : ''}`}
            onClick={() => setActiveTab('issued')}
          >
            <Award size={16} />
            Issued Offers ({offers.length})
          </button>
        </div>
      </div>

      {/* Filter and Search Bar */}
      <div className="offers-filter-bar">
        <div className="search-box">
          <Search size={16} className="search-icon" />
          <input
            type="text"
            placeholder="Search by student name or roll number..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            className="search-input"
          />
          {searchQuery && (
            <button type="button" className="clear-search" onClick={() => setSearchQuery('')}>
              <X size={14} />
            </button>
          )}
        </div>

        <div className="filter-group">
          <Filter size={15} className="filter-icon" />
          <select
            className="form-select status-select"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
          >
            <option value="ALL">All Statuses</option>
            {activeTab === 'selected' && <option value="NOT_OFFERED">Not Offered</option>}
            <option value="ISSUED">Issued</option>
            <option value="ACCEPTED">Accepted</option>
            <option value="REJECTED">Declined</option>
            <option value="DEFERRED">Deferred</option>
            <option value="EXPIRED">Expired</option>
            <option value="WITHDRAWN">Withdrawn</option>
          </select>
        </div>
      </div>

      {/* Information Boundary Notice */}
      <div className="info-boundary-callout">
        <Info size={16} className="callout-icon" />
        <div className="callout-text">
          <strong>Compensation Transparency Policy:</strong> All CTC and compensation figures displayed are purely informational. They do not enforce package multipliers or block student placement eligibility.
        </div>
      </div>

      {/* Tab Content: Selected Candidates */}
      {activeTab === 'selected' && (
        <div className="tab-panel">
          {loading ? (
            <div className="loading-state">
              <RefreshCw size={24} className="spinning" />
              <p>Loading candidates who cleared final round...</p>
            </div>
          ) : filteredCandidates.length === 0 ? (
            <div className="empty-state">
              <User size={40} className="empty-icon" />
              <h3>No selected candidates found</h3>
              <p>
                {candidates.length === 0
                  ? 'No candidates have been marked QUALIFIED in the final evaluation round for this drive yet.'
                  : 'No candidates matched your search or status filter.'}
              </p>
            </div>
          ) : (
            <div className="candidates-table-wrapper">
              <table className="offers-table" aria-label="Eligible candidates for offer issuance">
                <thead>
                  <tr>
                    <th scope="col">Candidate</th>
                    <th scope="col">Roll Number</th>
                    <th scope="col">Final Round Cleared</th>
                    <th scope="col">Offer Status</th>
                    <th scope="col">Current Version</th>
                    <th scope="col" className="text-right">Action</th>
                  </tr>
                </thead>
                <tbody>
                  {filteredCandidates.map((cand) => (
                    <tr key={cand.studentId}>
                      <td className="candidate-name-cell">
                        <div className="font-semibold text-slate-900">{cand.studentName}</div>
                      </td>
                      <td className="text-slate-600 font-mono text-sm">{cand.rollNumber || '—'}</td>
                      <td>
                        <span className="round-badge">{cand.finalRoundName || 'Final Round'}</span>
                      </td>
                      <td>{getStatusBadge(cand.offerStatus)}</td>
                      <td>
                        {cand.currentVersion ? (
                          <span className="version-pill">v{cand.currentVersion}</span>
                        ) : (
                          <span className="text-slate-400 text-sm">—</span>
                        )}
                      </td>
                      <td className="text-right actions-cell">
                        {!cand.existingOfferId || cand.offerStatus === 'EXPIRED' || cand.offerStatus === 'REJECTED' ? (
                          <button
                            type="button"
                            className="btn-action-primary"
                            onClick={() => openIssueModal(cand)}
                          >
                            <PlusCircle size={14} />
                            <span>Issue Offer</span>
                          </button>
                        ) : (
                          <div className="action-buttons-group">
                            <button
                              type="button"
                              className="btn-action-secondary"
                              onClick={() => {
                                const off = offers.find((o) => o.id === cand.existingOfferId);
                                if (off) openReviseModal(off);
                                else {
                                  // Fetch or switch to issued tab
                                  setActiveTab('issued');
                                }
                              }}
                            >
                              <Edit3 size={13} />
                              <span>Revise</span>
                            </button>
                            <button
                              type="button"
                              className="btn-action-icon"
                              onClick={() => openHistoryModal(cand.existingOfferId)}
                              title="View History"
                              aria-label="View History"
                            >
                              <History size={14} />
                            </button>
                          </div>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* Tab Content: Issued Offers */}
      {activeTab === 'issued' && (
        <div className="tab-panel">
          {loading ? (
            <div className="loading-state">
              <RefreshCw size={24} className="spinning" />
              <p>Loading issued placement offers...</p>
            </div>
          ) : filteredOffers.length === 0 ? (
            <div className="empty-state">
              <Award size={40} className="empty-icon" />
              <h3>No offers issued yet</h3>
              <p>
                {offers.length === 0
                  ? 'Switch to the "Selected Candidates" tab to issue offers to qualified students.'
                  : 'No offers matched your filter criteria.'}
              </p>
            </div>
          ) : (
            <div className="candidates-table-wrapper">
              <table className="offers-table" aria-label="Issued placement offers">
                <thead>
                  <tr>
                    <th scope="col">Candidate</th>
                    <th scope="col">Role</th>
                    <th scope="col">Compensation</th>
                    <th scope="col">Status</th>
                    <th scope="col">Version</th>
                    <th scope="col">Expires At</th>
                    <th scope="col" className="text-right">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {filteredOffers.map((off) => (
                    <tr key={off.id}>
                      <td>
                        <div className="font-semibold text-slate-900">{off.studentName}</div>
                        <div className="font-mono text-xs text-slate-500">{off.studentRollNumber || off.rollNumber}</div>
                      </td>
                      <td className="text-slate-800 font-medium">{off.roleDesignation || off.jobRole}</td>
                      <td>
                        <div className="font-semibold text-emerald-700">{off.compensationText}</div>
                        {off.baseSalary && (
                          <div className="text-xs text-slate-500">Base: ₹{off.baseSalary.toLocaleString()}</div>
                        )}
                      </td>
                      <td>{getStatusBadge(off.status)}</td>
                      <td>
                        <span className="version-pill">v{off.version}</span>
                      </td>
                      <td>
                        <div className="text-xs text-slate-700 flex items-center gap-1">
                          <Calendar size={12} />
                          {new Date(off.expiresAt).toLocaleDateString([], {
                            month: 'short',
                            day: 'numeric',
                            year: 'numeric',
                          })}
                        </div>
                      </td>
                      <td className="text-right actions-cell">
                        <div className="action-buttons-group">
                          <button
                            type="button"
                            className="btn-action-icon"
                            onClick={() => openDetailsModal(off)}
                            title="View Offer Details"
                          >
                            <FileText size={14} />
                          </button>
                          {off.status === 'ISSUED' && (
                            <button
                              type="button"
                              className="btn-action-secondary"
                              onClick={() => openReviseModal(off)}
                              title="Revise Offer Terms"
                            >
                              <Edit3 size={13} />
                              <span>Revise</span>
                            </button>
                          )}
                          {['ISSUED', 'DEFERRED', 'ACCEPTED'].includes(off.status) && (
                            <button
                              type="button"
                              className="btn-action-danger"
                              onClick={() => openWithdrawModal(off)}
                              title="Withdraw Offer"
                            >
                              <XCircle size={13} />
                              <span>Withdraw</span>
                            </button>
                          )}
                          <button
                            type="button"
                            className="btn-action-icon"
                            onClick={() => openHistoryModal(off.id)}
                            title="View History"
                            aria-label="View History"
                          >
                            <History size={14} />
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* Modal: Issue Offer */}
      {issueModalOpen && (
        <div className="modal-overlay" role="dialog" aria-modal="true">
          <div className="modal-container">
            <div className="modal-header">
              <div>
                <h2 className="modal-title">Issue Placement Offer</h2>
                <p className="modal-subtitle">
                  Student: <strong>{targetCandidate?.studentName}</strong> ({targetCandidate?.rollNumber})
                </p>
              </div>
              <button
                type="button"
                className="modal-close"
                onClick={() => setIssueModalOpen(false)}
                aria-label="Close"
              >
                <X size={18} />
              </button>
            </div>

            <form onSubmit={handleIssueSubmit} className="modal-form">
              {formError && (
                <div className="form-error-alert">
                  <AlertCircle size={15} />
                  <span>{formError}</span>
                </div>
              )}

              <div className="form-row">
                <div className="form-group flex-1">
                  <label className="form-label" htmlFor="issue-role">
                    Job Role / Designation <span className="req">*</span>
                  </label>
                  <input
                    id="issue-role"
                    type="text"
                    className="form-input"
                    value={formData.jobRole}
                    onChange={(e) => setFormData({ ...formData, jobRole: e.target.value })}
                    placeholder="e.g. Associate Software Engineer"
                    required
                  />
                </div>
                <div className="form-group flex-1">
                  <label className="form-label" htmlFor="issue-comp">
                    Compensation Overview (CTC) <span className="req">*</span>
                  </label>
                  <input
                    id="issue-comp"
                    type="text"
                    className="form-input"
                    value={formData.compensationText}
                    onChange={(e) => setFormData({ ...formData, compensationText: e.target.value })}
                    placeholder="e.g. ₹12.5 LPA or 12,50,000 INR"
                    required
                  />
                </div>
              </div>

              <div className="form-row">
                <div className="form-group flex-1">
                  <label className="form-label" htmlFor="issue-ctc-num">
                    Annual CTC Amount (₹)
                  </label>
                  <input
                    id="issue-ctc-num"
                    type="number"
                    step="any"
                    className="form-input"
                    value={formData.ctcAmount}
                    onChange={(e) => setFormData({ ...formData, ctcAmount: e.target.value })}
                    placeholder="e.g. 1250000"
                  />
                </div>
                <div className="form-group flex-1">
                  <label className="form-label" htmlFor="issue-base">
                    Base Salary (₹)
                  </label>
                  <input
                    id="issue-base"
                    type="number"
                    step="any"
                    className="form-input"
                    value={formData.baseSalary}
                    onChange={(e) => setFormData({ ...formData, baseSalary: e.target.value })}
                    placeholder="e.g. 1000000"
                  />
                </div>
                <div className="form-group flex-1">
                  <label className="form-label" htmlFor="issue-bonus">
                    Joining Bonus (₹)
                  </label>
                  <input
                    id="issue-bonus"
                    type="number"
                    step="any"
                    className="form-input"
                    value={formData.joiningBonus}
                    onChange={(e) => setFormData({ ...formData, joiningBonus: e.target.value })}
                    placeholder="e.g. 150000"
                  />
                </div>
              </div>

              <div className="form-row">
                <div className="form-group flex-1">
                  <label className="form-label" htmlFor="issue-location">
                    Joining Location
                  </label>
                  <input
                    id="issue-location"
                    type="text"
                    className="form-input"
                    value={formData.location}
                    onChange={(e) => setFormData({ ...formData, location: e.target.value })}
                    placeholder="e.g. Bengaluru / Hyderabad / Remote"
                  />
                </div>
                <div className="form-group flex-1">
                  <label className="form-label" htmlFor="issue-join-date">
                    Tentative Joining Date
                  </label>
                  <input
                    id="issue-join-date"
                    type="date"
                    className="form-input"
                    value={formData.joiningDate}
                    onChange={(e) => setFormData({ ...formData, joiningDate: e.target.value })}
                  />
                </div>
                <div className="form-group flex-1">
                  <label className="form-label" htmlFor="issue-expires">
                    Response Expiry Deadline <span className="req">*</span>
                  </label>
                  <input
                    id="issue-expires"
                    type="datetime-local"
                    className="form-input"
                    value={formData.expiresAt}
                    onChange={(e) => setFormData({ ...formData, expiresAt: e.target.value })}
                    required
                  />
                </div>
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="issue-letter">
                  Offer Letter / Terms & Conditions
                </label>
                <textarea
                  id="issue-letter"
                  className="form-textarea"
                  rows="4"
                  value={formData.offerLetterText}
                  onChange={(e) => setFormData({ ...formData, offerLetterText: e.target.value })}
                  placeholder="Insert offer letter stipulations, bond requirements (if any), probation terms, or joining instructions..."
                />
              </div>

              <div className="modal-footer">
                <button
                  type="button"
                  className="btn-cancel"
                  onClick={() => setIssueModalOpen(false)}
                  disabled={formSubmitting}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="btn-primary-action"
                  disabled={formSubmitting}
                >
                  {formSubmitting ? (
                    <>
                      <RefreshCw size={14} className="spinning" />
                      <span>Issuing...</span>
                    </>
                  ) : (
                    <>
                      <Award size={15} />
                      <span>Issue Formal Offer</span>
                    </>
                  )}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Modal: Revise Offer */}
      {reviseModalOpen && (
        <div className="modal-overlay" role="dialog" aria-modal="true">
          <div className="modal-container">
            <div className="modal-header">
              <div>
                <h2 className="modal-title">Revise Offer Terms (Version {targetOffer?.version + 1})</h2>
                <p className="modal-subtitle">
                  Student: <strong>{targetOffer?.studentName}</strong> ({targetOffer?.rollNumber})
                </p>
              </div>
              <button
                type="button"
                className="modal-close"
                onClick={() => setReviseModalOpen(false)}
                aria-label="Close"
              >
                <X size={18} />
              </button>
            </div>

            <form onSubmit={handleReviseSubmit} className="modal-form">
              <div className="info-boundary-callout" style={{ background: 'var(--color-warning-light)', borderColor: 'var(--color-warning-border)', color: 'var(--color-warning-text)' }}>
                <AlertCircle size={16} style={{ color: 'var(--color-warning)', flexShrink: 0, marginTop: '2px' }} />
                <div style={{ color: 'var(--color-warning-text)', fontSize: '0.75rem', lineHeight: 1.5 }}>
                  <strong>Revision Workflow Notice:</strong> Revising terms will snapshot the existing version into immutable history, increment the offer version, and reset the student&apos;s response requirement to <strong>ISSUED</strong>.
                </div>
              </div>

              {formError && (
                <div className="form-error-alert">
                  <AlertCircle size={15} />
                  <span>{formError}</span>
                </div>
              )}

              <div className="form-group">
                <label className="form-label" htmlFor="revise-reason">
                  Mandatory Revision Reason / Change Summary <span className="req">*</span>
                </label>
                <input
                  id="revise-reason"
                  type="text"
                  className="form-input highlight-reason"
                  value={formData.revisionReason}
                  onChange={(e) => setFormData({ ...formData, revisionReason: e.target.value })}
                  placeholder="e.g. Base salary increased following candidate negotiation"
                  required
                />
              </div>

              <div className="form-row">
                <div className="form-group flex-1">
                  <label className="form-label" htmlFor="revise-role">
                    Job Role / Designation <span className="req">*</span>
                  </label>
                  <input
                    id="revise-role"
                    type="text"
                    className="form-input"
                    value={formData.jobRole}
                    onChange={(e) => setFormData({ ...formData, jobRole: e.target.value })}
                    required
                  />
                </div>
                <div className="form-group flex-1">
                  <label className="form-label" htmlFor="revise-comp">
                    Compensation (CTC) <span className="req">*</span>
                  </label>
                  <input
                    id="revise-comp"
                    type="text"
                    className="form-input"
                    value={formData.compensationText}
                    onChange={(e) => setFormData({ ...formData, compensationText: e.target.value })}
                    required
                  />
                </div>
              </div>

              <div className="form-row">
                <div className="form-group flex-1">
                  <label className="form-label" htmlFor="revise-ctc">Annual CTC (₹)</label>
                  <input
                    id="revise-ctc"
                    type="number"
                    step="any"
                    className="form-input"
                    value={formData.ctcAmount}
                    onChange={(e) => setFormData({ ...formData, ctcAmount: e.target.value })}
                  />
                </div>
                <div className="form-group flex-1">
                  <label className="form-label" htmlFor="revise-base">Base (₹)</label>
                  <input
                    id="revise-base"
                    type="number"
                    step="any"
                    className="form-input"
                    value={formData.baseSalary}
                    onChange={(e) => setFormData({ ...formData, baseSalary: e.target.value })}
                  />
                </div>
                <div className="form-group flex-1">
                  <label className="form-label" htmlFor="revise-bonus">Bonus (₹)</label>
                  <input
                    id="revise-bonus"
                    type="number"
                    step="any"
                    className="form-input"
                    value={formData.joiningBonus}
                    onChange={(e) => setFormData({ ...formData, joiningBonus: e.target.value })}
                  />
                </div>
              </div>

              <div className="form-row">
                <div className="form-group flex-1">
                  <label className="form-label" htmlFor="revise-location">Location</label>
                  <input
                    id="revise-location"
                    type="text"
                    className="form-input"
                    value={formData.location}
                    onChange={(e) => setFormData({ ...formData, location: e.target.value })}
                  />
                </div>
                <div className="form-group flex-1">
                  <label className="form-label" htmlFor="revise-join-date">Joining Date</label>
                  <input
                    id="revise-join-date"
                    type="date"
                    className="form-input"
                    value={formData.joiningDate}
                    onChange={(e) => setFormData({ ...formData, joiningDate: e.target.value })}
                  />
                </div>
                <div className="form-group flex-1">
                  <label className="form-label" htmlFor="revise-expires">Expiry Deadline <span className="req">*</span></label>
                  <input
                    id="revise-expires"
                    type="datetime-local"
                    className="form-input"
                    value={formData.expiresAt}
                    onChange={(e) => setFormData({ ...formData, expiresAt: e.target.value })}
                    required
                  />
                </div>
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="revise-letter">Offer Letter / Terms</label>
                <textarea
                  id="revise-letter"
                  className="form-textarea"
                  rows="4"
                  value={formData.offerLetterText}
                  onChange={(e) => setFormData({ ...formData, offerLetterText: e.target.value })}
                />
              </div>

              <div className="modal-footer">
                <button
                  type="button"
                  className="btn-cancel"
                  onClick={() => setReviseModalOpen(false)}
                  disabled={formSubmitting}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="btn-primary-action btn-warning"
                  disabled={formSubmitting}
                >
                  {formSubmitting ? (
                    <>
                      <RefreshCw size={14} className="spinning" />
                      <span>Submitting Revision...</span>
                    </>
                  ) : (
                    <>
                      <Edit3 size={15} />
                      <span>Commit Version {targetOffer?.version + 1}</span>
                    </>
                  )}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Modal: History Timeline */}
      {historyModalOpen && (
        <div className="modal-overlay" role="dialog" aria-modal="true">
          <div className="modal-container history-modal">
            <div className="modal-header">
              <div>
                <h2 className="modal-title">Offer Revision & Response History</h2>
                <p className="modal-subtitle">Full immutable audit trail for this candidate&apos;s offer</p>
              </div>
              <button
                type="button"
                className="modal-close"
                onClick={() => setHistoryModalOpen(false)}
                aria-label="Close"
              >
                <X size={18} />
              </button>
            </div>

            <div className="history-content">
              {historyLoading ? (
                <div className="loading-state">
                  <RefreshCw size={24} className="spinning" />
                  <p>Loading history records...</p>
                </div>
              ) : offerHistory.length === 0 ? (
                <div className="empty-state">
                  <History size={36} className="empty-icon" />
                  <p>No history entries recorded yet.</p>
                </div>
              ) : (
                <div className="history-timeline">
                  {offerHistory.map((item, idx) => (
                    <div key={item.id || idx} className="history-timeline-item">
                      <div className="timeline-marker" />
                      <div className="timeline-card">
                        <div className="timeline-header">
                          <div className="timeline-title">
                            <span className="version-pill">v{item.version}</span>
                            <span className="action-tag">{item.action}</span>
                            <span className="timeline-actor">by User #{item.actorUserId}</span>
                          </div>
                          <span className="timeline-time">
                            {new Date(item.createdAt).toLocaleString()}
                          </span>
                        </div>

                        {item.changeSummary && (
                          <div className="timeline-reason">
                            <strong>Reason:</strong> {item.changeSummary}
                          </div>
                        )}

                        {item.studentResponseNotes && (
                          <div className="timeline-student-notes">
                            <strong>Student Note:</strong> {item.studentResponseNotes}
                          </div>
                        )}

                        <div className="timeline-snapshot-box">
                          <div><strong>Role:</strong> {item.jobRole || '—'}</div>
                          <div><strong>Compensation:</strong> {item.compensationText || '—'}</div>
                          {item.location && <div><strong>Location:</strong> {item.location}</div>}
                          {item.joiningDate && <div><strong>Joining:</strong> {item.joiningDate}</div>}
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="modal-footer">
              <button
                type="button"
                className="btn-cancel"
                onClick={() => setHistoryModalOpen(false)}
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Modal: View Details */}
      {detailsModalOpen && targetOffer && (
        <div className="modal-overlay" role="dialog" aria-modal="true">
          <div className="modal-container">
            <div className="modal-header">
              <div>
                <h2 className="modal-title">Offer Letter Details</h2>
                <p className="modal-subtitle">
                  {targetOffer.studentName} ({targetOffer.rollNumber}) — Version {targetOffer.version}
                </p>
              </div>
              <button
                type="button"
                className="modal-close"
                onClick={() => setDetailsModalOpen(false)}
                aria-label="Close"
              >
                <X size={18} />
              </button>
            </div>

            <div className="offer-details-body">
              <div className="details-grid">
                <div>
                  <span className="label">Designation</span>
                  <span className="value font-semibold">{targetOffer.jobRole}</span>
                </div>
                <div>
                  <span className="label">Package (CTC)</span>
                  <span className="value text-emerald-700 font-bold">{targetOffer.compensationText}</span>
                </div>
                {targetOffer.baseSalary && (
                  <div>
                    <span className="label">Base Salary</span>
                    <span className="value font-mono">₹{targetOffer.baseSalary.toLocaleString()}</span>
                  </div>
                )}
                {targetOffer.joiningBonus && (
                  <div>
                    <span className="label">Joining Bonus</span>
                    <span className="value font-mono">₹{targetOffer.joiningBonus.toLocaleString()}</span>
                  </div>
                )}
                <div>
                  <span className="label">Location</span>
                  <span className="value">{targetOffer.location || 'Not Specified'}</span>
                </div>
                <div>
                  <span className="label">Tentative Joining</span>
                  <span className="value">{targetOffer.joiningDate || 'TBD'}</span>
                </div>
                <div>
                  <span className="label">Status</span>
                  <span className="value">{getStatusBadge(targetOffer.status)}</span>
                </div>
                <div>
                  <span className="label">Response Deadline</span>
                  <span className="value text-rose-700 font-medium">
                    {new Date(targetOffer.expiresAt).toLocaleString()}
                  </span>
                </div>
              </div>

              {targetOffer.offerLetterText && (
                <div className="letter-text-box">
                  <h4 className="letter-heading">Offer Terms & Stipulations</h4>
                  <pre className="letter-content">{targetOffer.offerLetterText}</pre>
                </div>
              )}
            </div>

            <div className="modal-footer">
              <button
                type="button"
                className="btn-cancel"
                onClick={() => setDetailsModalOpen(false)}
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Withdraw Offer Modal */}
      {withdrawModalOpen && targetOffer && (
        <div className="modal-backdrop">
          <div className="modal-card modal-withdraw">
            <div className="modal-header">
              <div>
                <h2 className="modal-title text-rose-700 flex items-center gap-2">
                  <AlertCircle size={20} /> Withdraw Placement Offer
                </h2>
                <p className="modal-subtitle">
                  {targetOffer.studentName} ({targetOffer.studentRollNumber || targetOffer.rollNumber}) — Version {targetOffer.version}
                </p>
              </div>
              <button
                type="button"
                className="modal-close"
                onClick={() => setWithdrawModalOpen(false)}
                aria-label="Close"
              >
                <X size={18} />
              </button>
            </div>

            <form onSubmit={handleWithdrawSubmit}>
              <div className="modal-body">
                {withdrawError && (
                  <div className="form-error-banner">
                    <AlertCircle size={16} />
                    <span>{withdrawError}</span>
                  </div>
                )}

                <div className="offer-summary-box">
                  <div className="summary-row">
                    <span className="summary-label">Candidate:</span>
                    <span className="summary-value font-semibold">{targetOffer.studentName}</span>
                  </div>
                  <div className="summary-row">
                    <span className="summary-label">Role Designation:</span>
                    <span className="summary-value">{targetOffer.roleDesignation || targetOffer.jobRole}</span>
                  </div>
                  <div className="summary-row">
                    <span className="summary-label">Compensation:</span>
                    <span className="summary-value text-emerald-700 font-semibold">{targetOffer.compensationText}</span>
                  </div>
                  <div className="summary-row">
                    <span className="summary-label">Current Status:</span>
                    <span className="summary-value">{getStatusBadge(targetOffer.status)}</span>
                  </div>
                </div>

                {targetOffer.status === 'ACCEPTED' && (
                  <div className="accepted-warning-box">
                    <div className="accepted-warning-header">
                      <AlertCircle size={18} style={{ color: 'var(--color-warning)' }} />
                      <strong>Warning: Candidate Already Accepted</strong>
                    </div>
                    <p className="accepted-warning-text">
                      The candidate has accepted this offer. Withdrawing an accepted offer is a serious action
                      that affects student placement status and compliance records.
                    </p>
                    <label className="accepted-confirm-checkbox">
                      <input
                        type="checkbox"
                        checked={confirmAcceptedWithdrawal}
                        onChange={(e) => setConfirmAcceptedWithdrawal(e.target.checked)}
                      />
                      <span>I confirm the withdrawal of this already accepted offer.</span>
                    </label>
                  </div>
                )}

                <div className="form-group">
                  <label htmlFor="withdrawal-reason">
                    Reason for Withdrawal <span className="required">*</span>
                  </label>
                  <textarea
                    id="withdrawal-reason"
                    rows={4}
                    placeholder="Provide a detailed, mandatory business or policy reason for withdrawing this offer..."
                    value={withdrawReason}
                    onChange={(e) => setWithdrawReason(e.target.value)}
                    required
                  />
                  <small className="help-text">
                    This reason will be recorded in the audit history and communicated to the candidate.
                  </small>
                </div>
              </div>

              <div className="modal-footer">
                <button
                  type="button"
                  className="btn-cancel"
                  onClick={() => setWithdrawModalOpen(false)}
                  disabled={withdrawSubmitting}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="btn-danger-submit"
                  disabled={
                    withdrawSubmitting ||
                    !withdrawReason.trim() ||
                    (targetOffer.status === 'ACCEPTED' && !confirmAcceptedWithdrawal)
                  }
                >
                  {withdrawSubmitting ? (
                    <>
                      <RefreshCw size={14} className="spinning" />
                      <span>Withdrawing...</span>
                    </>
                  ) : (
                    <span>Confirm Withdrawal</span>
                  )}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
