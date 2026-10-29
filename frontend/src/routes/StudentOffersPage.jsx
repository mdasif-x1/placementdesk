import { useState, useEffect, useCallback } from 'react';
import {
  Award,
  CheckCircle2,
  XCircle,
  Clock,
  AlertCircle,
  Building,
  MapPin,
  Calendar,
  FileText,
  History,
  ChevronRight,
  RefreshCw,
  X,
  Send,
  HelpCircle,
  Info,
} from 'lucide-react';
import {
  fetchStudentOffers,
  fetchStudentOfferDetails,
  fetchStudentOfferHistory,
  respondToOffer,
} from '../api/authApi';
import './StudentOffersPage.css';

export default function StudentOffersPage() {
  const [offers, setOffers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [successMessage, setSuccessMessage] = useState(null);

  // Modals
  const [responseModalOpen, setResponseModalOpen] = useState(false);
  const [detailsModalOpen, setDetailsModalOpen] = useState(false);
  const [historyModalOpen, setHistoryModalOpen] = useState(false);

  // Active targets
  const [targetOffer, setTargetOffer] = useState(null);
  const [responseAction, setResponseAction] = useState('ACCEPT'); // 'ACCEPT' | 'REJECT' | 'DEFER'
  const [responseNotes, setResponseNotes] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [modalError, setModalError] = useState(null);

  // History state
  const [historyList, setHistoryList] = useState([]);
  const [historyLoading, setHistoryLoading] = useState(false);

  const loadOffers = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchStudentOffers();
      setOffers(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || 'Failed to load offers');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadOffers();
  }, [loadOffers]);

  // Open Response Modal
  const openResponseModal = (offer, action) => {
    setTargetOffer(offer);
    setResponseAction(action);
    setResponseNotes('');
    setModalError(null);
    setResponseModalOpen(true);
  };

  // Open Details Modal
  const openDetailsModal = (offer) => {
    setTargetOffer(offer);
    setDetailsModalOpen(true);
  };

  // Open History Modal
  const openHistoryModal = async (offerId) => {
    setHistoryModalOpen(true);
    setHistoryLoading(true);
    try {
      const hist = await fetchStudentOfferHistory(offerId);
      setHistoryList(Array.isArray(hist) ? hist : []);
    } catch (err) {
      setModalError(err.message || 'Failed to load history');
    } finally {
      setHistoryLoading(false);
    }
  };

  // Submit Offer Response
  const handleResponseSubmit = async (e) => {
    e.preventDefault();
    if (!targetOffer) return;

    if (responseAction === 'REJECT' && !responseNotes.trim()) {
      setModalError('Please provide a reason for declining the offer.');
      return;
    }

    if (responseAction === 'DEFER' && !responseNotes.trim()) {
      setModalError('Please specify your reason or requested date for deferral.');
      return;
    }

    setSubmitting(true);
    setModalError(null);

    try {
      await respondToOffer(targetOffer.id, {
        action: responseAction,
        offerVersion: targetOffer.version,
        responseNotes: responseNotes.trim() || null,
      });

      const actionPast =
        responseAction === 'ACCEPT'
          ? 'accepted'
          : responseAction === 'REJECT'
          ? 'declined'
          : 'deferred';

      setSuccessMessage(`You have successfully ${actionPast} the offer from ${targetOffer.driveTitle || 'the recruiter'}.`);
      setResponseModalOpen(false);
      loadOffers();
    } catch (err) {
      if (err.message && (err.message.includes('version') || err.message.includes('revised'))) {
        setModalError('This offer has been revised with new terms. Please close this dialog and refresh your page to review the updated offer.');
      } else {
        setModalError(err.message || 'Failed to submit response.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  const isExpired = (expiresAt) => {
    if (!expiresAt) return false;
    return new Date(expiresAt).getTime() < Date.now();
  };

  const getStatusBadge = (status, expiresAt) => {
    if (status === 'ISSUED' && isExpired(expiresAt)) {
      return (
        <span className="status-badge status-expired">
          <AlertCircle size={13} /> Expired
        </span>
      );
    }
    switch (status) {
      case 'ISSUED':
        return (
          <span className="status-badge status-issued">
            <Clock size={13} /> Action Required
          </span>
        );
      case 'ACCEPTED':
        return (
          <span className="status-badge status-accepted">
            <CheckCircle2 size={13} /> Offer Accepted
          </span>
        );
      case 'REJECTED':
        return (
          <span className="status-badge status-rejected">
            <XCircle size={13} /> Offer Declined
          </span>
        );
      case 'DEFERRED':
        return (
          <span className="status-badge status-deferred">
            <Clock size={13} /> Deferral Requested
          </span>
        );
      case 'EXPIRED':
        return (
          <span className="status-badge status-expired">
            <AlertCircle size={13} /> Expired
          </span>
        );
      case 'WITHDRAWN':
        return (
          <span className="status-badge status-withdrawn">
            <XCircle size={13} /> Withdrawn
          </span>
        );
      default:
        return <span className="status-badge">{status}</span>;
    }
  };

  return (
    <div className="student-offers-page">
      {/* Header */}
      <div className="student-offers-header">
        <div>
          <h1 className="student-offers-title">
            <Award className="title-icon" /> My Placement Offers
          </h1>
          <p className="student-offers-subtitle">
            Review formal job offers issued to you, inspect compensation terms, and submit your response before the deadline.
          </p>
        </div>
        <button
          type="button"
          className="btn-refresh"
          onClick={loadOffers}
          disabled={loading}
          title="Refresh offers"
        >
          <RefreshCw size={16} className={loading ? 'spinning' : ''} />
          <span>Refresh</span>
        </button>
      </div>

      {/* Alerts */}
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

      {/* Informational Policy Banner */}
      <div className="policy-info-card">
        <Info size={18} className="policy-icon" />
        <div className="policy-text">
          <strong>Compensation Transparency:</strong> All package breakdowns, CTC figures, and bonus incentives shown below are for informational purposes only.
        </div>
      </div>

      {/* Main Content */}
      {loading ? (
        <div className="loading-state">
          <RefreshCw size={28} className="spinning" />
          <p>Loading your placement offers...</p>
        </div>
      ) : offers.length === 0 ? (
        <div className="empty-offers-state">
          <Award size={48} className="empty-offers-icon" />
          <h3>No Placement Offers Yet</h3>
          <p>
            When recruiters or the TPO issue official placement offers after your final rounds,
            they will appear here with full compensation details, deadlines, and response controls.
          </p>
        </div>
      ) : (
        <div className="offers-list">
          {offers.map((offer) => {
            const offerExpired = isExpired(offer.expiresAt);
            const canRespond = offer.status === 'ISSUED' && !offerExpired;

            return (
              <div key={offer.id} className={`offer-card ${offer.status.toLowerCase()}`}>
                <div className="offer-card-header">
                  <div>
                    <div className="offer-company-title">
                      <Building size={18} className="company-icon" />
                      <h2>{offer.driveTitle || 'Recruiting Company'}</h2>
                      <span className="version-pill">v{offer.version}</span>
                    </div>
                    <div className="offer-role-title">{offer.roleDesignation || offer.jobRole}</div>
                  </div>
                  <div className="offer-header-badge">
                    {getStatusBadge(offer.status, offer.expiresAt)}
                  </div>
                </div>

                <div className="offer-card-body">
                  <div className="offer-meta-grid">
                    <div className="meta-item">
                      <span className="meta-label">Total Compensation (CTC)</span>
                      <span className="meta-value text-emerald-700 font-bold">
                        {offer.compensationText}
                      </span>
                    </div>
                    {offer.baseSalary && (
                      <div className="meta-item">
                        <span className="meta-label">Base Salary</span>
                        <span className="meta-value font-mono">
                          ₹{offer.baseSalary.toLocaleString()}
                        </span>
                      </div>
                    )}
                    {(offer.joiningLocation || offer.location) && (
                      <div className="meta-item">
                        <span className="meta-label">Location</span>
                        <span className="meta-value flex items-center gap-1">
                          <MapPin size={13} /> {offer.joiningLocation || offer.location}
                        </span>
                      </div>
                    )}
                    {(offer.tentativeJoiningDate || offer.joiningDate) && (
                      <div className="meta-item">
                        <span className="meta-label">Tentative Joining</span>
                        <span className="meta-value flex items-center gap-1">
                          <Calendar size={13} /> {offer.tentativeJoiningDate || offer.joiningDate}
                        </span>
                      </div>
                    )}
                  </div>

                  {/* Expiry Warning / Info */}
                  <div className={`expiry-indicator ${offerExpired ? 'expired' : ''}`}>
                    <Clock size={14} />
                    <span>
                      {offerExpired
                        ? `Expired on ${new Date(offer.expiresAt).toLocaleString()}`
                        : `Decision Deadline: ${new Date(offer.expiresAt).toLocaleString()}`}
                    </span>
                  </div>

                  {/* Withdrawn Notice (T47) */}
                  {offer.status === 'WITHDRAWN' && (
                    <div className="withdrawal-notice-box">
                      <div className="withdrawal-notice-header">
                        <XCircle size={16} className="text-rose-600" />
                        <strong>Offer Withdrawn by Placement Office</strong>
                        {offer.withdrawnAt && (
                          <span className="text-xs text-slate-500">
                            on {new Date(offer.withdrawnAt).toLocaleString()}
                          </span>
                        )}
                      </div>
                      {offer.withdrawalReason && (
                        <div className="withdrawal-reason-text">
                          <strong>Reason:</strong> {offer.withdrawalReason}
                        </div>
                      )}
                    </div>
                  )}

                  {/* Decision summary if already responded */}
                  {offer.status !== 'ISSUED' && offer.respondedAt && (
                    <div className="response-summary-box">
                      <div className="response-header">
                        <strong>Your Decision:</strong> {offer.status} on{' '}
                        {new Date(offer.respondedAt).toLocaleString()}
                      </div>
                      {offer.responseNotes && (
                        <div className="response-notes">
                          <em>&ldquo;{offer.responseNotes}&rdquo;</em>
                        </div>
                      )}
                    </div>
                  )}
                </div>

                <div className="offer-card-footer">
                  <div className="footer-links">
                    <button
                      type="button"
                      className="btn-link"
                      onClick={() => openDetailsModal(offer)}
                    >
                      <FileText size={14} />
                      <span>View Offer Letter</span>
                    </button>
                    <button
                      type="button"
                      className="btn-link"
                      onClick={() => openHistoryModal(offer.id)}
                    >
                      <History size={14} />
                      <span>Revision History</span>
                    </button>
                  </div>

                  {canRespond && (
                    <div className="footer-actions">
                      <button
                        type="button"
                        className="btn-action-decline"
                        onClick={() => openResponseModal(offer, 'REJECT')}
                      >
                        <XCircle size={15} />
                        <span>Decline</span>
                      </button>
                      <button
                        type="button"
                        className="btn-action-defer"
                        onClick={() => openResponseModal(offer, 'DEFER')}
                      >
                        <Clock size={15} />
                        <span>Request Deferral</span>
                      </button>
                      <button
                        type="button"
                        className="btn-action-accept"
                        onClick={() => openResponseModal(offer, 'ACCEPT')}
                      >
                        <CheckCircle2 size={16} />
                        <span>Accept Offer</span>
                      </button>
                    </div>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* Modal: Interactive Response */}
      {responseModalOpen && targetOffer && (
        <div className="modal-overlay" role="dialog" aria-modal="true">
          <div className="modal-container">
            <div className="modal-header">
              <div>
                <h2 className="modal-title">
                  {responseAction === 'ACCEPT' && 'Accept Placement Offer'}
                  {responseAction === 'REJECT' && 'Decline Placement Offer'}
                  {responseAction === 'DEFER' && 'Request Offer Deferral'}
                </h2>
                <p className="modal-subtitle">
                  {targetOffer.jobRole} at {targetOffer.driveTitle || 'Recruiting Company'} (Version {targetOffer.version})
                </p>
              </div>
              <button
                type="button"
                className="modal-close"
                onClick={() => setResponseModalOpen(false)}
                aria-label="Close"
              >
                <X size={18} />
              </button>
            </div>

            <form onSubmit={handleResponseSubmit} className="modal-form">
              {modalError && (
                <div className="form-error-alert">
                  <AlertCircle size={15} />
                  <span>{modalError}</span>
                </div>
              )}

              {responseAction === 'ACCEPT' && (
                <div className="confirmation-box accept-box">
                  <CheckCircle2 size={24} className="text-emerald-600 mb-2" />
                  <p className="font-semibold text-slate-900">
                    You are accepting the offer for {targetOffer.jobRole} with compensation {targetOffer.compensationText}.
                  </p>
                  <p className="text-xs text-slate-600 mt-1">
                    Your acceptance will be recorded officially under offer version {targetOffer.version} and transmitted to the Placement Office.
                  </p>
                </div>
              )}

              {responseAction === 'REJECT' && (
                <div className="confirmation-box reject-box">
                  <AlertCircle size={24} className="text-rose-600 mb-2" />
                  <p className="font-semibold text-slate-900">
                    Are you sure you want to decline this offer?
                  </p>
                  <p className="text-xs text-slate-600 mt-1">
                    Declining is a significant decision. You may provide feedback to the recruiter below.
                  </p>
                </div>
              )}

              {responseAction === 'DEFER' && (
                <div className="confirmation-box defer-box">
                  <Clock size={24} className="text-amber-600 mb-2" />
                  <p className="font-semibold text-slate-900">
                    Requesting a timeline extension or joining deferral
                  </p>
                  <p className="text-xs text-slate-600 mt-1">
                    Explain your reasons or proposed joining timeframe below for the TPO and recruiter to review.
                  </p>
                </div>
              )}

              <div className="form-group mt-4">
                <label className="form-label" htmlFor="response-notes">
                  {responseAction === 'ACCEPT' && 'Optional Note to Placement Cell / Recruiter'}
                  {responseAction === 'REJECT' && (
                    <>Reason for Declining <span className="req">*</span></>
                  )}
                  {responseAction === 'DEFER' && (
                    <>Reason / Requested Timeline <span className="req">*</span></>
                  )}
                </label>
                <textarea
                  id="response-notes"
                  className="form-textarea"
                  rows="3"
                  value={responseNotes}
                  onChange={(e) => setResponseNotes(e.target.value)}
                  placeholder={
                    responseAction === 'ACCEPT'
                      ? 'e.g. Thank you for this opportunity! Looking forward to joining.'
                      : responseAction === 'REJECT'
                      ? 'e.g. Decided to pursue higher studies / accepted another opportunity.'
                      : 'e.g. Requesting extension until July due to final semester capstone schedule.'
                  }
                  required={responseAction !== 'ACCEPT'}
                />
              </div>

              <div className="modal-footer">
                <button
                  type="button"
                  className="btn-cancel"
                  onClick={() => setResponseModalOpen(false)}
                  disabled={submitting}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className={`btn-primary-action ${
                    responseAction === 'ACCEPT'
                      ? 'btn-emerald'
                      : responseAction === 'REJECT'
                      ? 'btn-rose'
                      : 'btn-amber'
                  }`}
                  disabled={submitting}
                >
                  {submitting ? (
                    <>
                      <RefreshCw size={14} className="spinning" />
                      <span>Submitting...</span>
                    </>
                  ) : (
                    <>
                      <Send size={15} />
                      <span>
                        {responseAction === 'ACCEPT' && 'Confirm Acceptance'}
                        {responseAction === 'REJECT' && 'Confirm Decline'}
                        {responseAction === 'DEFER' && 'Submit Deferral'}
                      </span>
                    </>
                  )}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Modal: View Offer Letter Details */}
      {detailsModalOpen && targetOffer && (
        <div className="modal-overlay" role="dialog" aria-modal="true">
          <div className="modal-container">
            <div className="modal-header">
              <div>
                <h2 className="modal-title">Formal Offer Letter</h2>
                <p className="modal-subtitle">
                  {targetOffer.driveTitle || 'Recruiting Company'} — Version {targetOffer.version}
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
                  <span className="label">Designation / Role</span>
                  <span className="value font-semibold">{targetOffer.jobRole}</span>
                </div>
                <div>
                  <span className="label">Total Compensation (CTC)</span>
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
                  <span className="value">{targetOffer.location || 'To be communicated'}</span>
                </div>
                <div>
                  <span className="label">Tentative Joining Date</span>
                  <span className="value">{targetOffer.joiningDate || 'TBD'}</span>
                </div>
                <div>
                  <span className="label">Response Deadline</span>
                  <span className="value text-rose-700 font-medium">
                    {new Date(targetOffer.expiresAt).toLocaleString()}
                  </span>
                </div>
                <div>
                  <span className="label">Current Status</span>
                  <span className="value">{getStatusBadge(targetOffer.status, targetOffer.expiresAt)}</span>
                </div>
              </div>

              {targetOffer.offerLetterText ? (
                <div className="letter-text-box">
                  <h4 className="letter-heading">Offer Stipulations & Conditions</h4>
                  <pre className="letter-content">{targetOffer.offerLetterText}</pre>
                </div>
              ) : (
                <div className="letter-text-box italic text-slate-500 text-sm">
                  No additional stipulations or text notes were provided for this offer.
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

      {/* Modal: Version History */}
      {historyModalOpen && (
        <div className="modal-overlay" role="dialog" aria-modal="true">
          <div className="modal-container history-modal">
            <div className="modal-header">
              <div>
                <h2 className="modal-title">Offer Revision & Response History</h2>
                <p className="modal-subtitle">Immutable audit trail of terms and responses</p>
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
              ) : historyList.length === 0 ? (
                <div className="empty-state">
                  <History size={36} className="empty-icon" />
                  <p>No prior revision history recorded.</p>
                </div>
              ) : (
                <div className="history-timeline">
                  {historyList.map((item, idx) => (
                    <div key={item.id || idx} className="history-timeline-item">
                      <div className="timeline-marker" />
                      <div className="timeline-card">
                        <div className="timeline-header">
                          <div className="timeline-title">
                            <span className="version-pill">v{item.version}</span>
                            <span className="action-tag">{item.action}</span>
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
                            <strong>Your Response Note:</strong> {item.studentResponseNotes}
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
    </div>
  );
}
