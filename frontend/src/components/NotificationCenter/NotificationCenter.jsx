import React, { useState, useEffect } from 'react';
import { Bell, Check, Eye, AlertCircle, RefreshCw, X } from 'lucide-react';
import {
  fetchMyNotifications,
  fetchUnreadNotificationCount,
  markNotificationAsRead,
  markNotificationAsAcknowledged,
  fetchMyAnnouncements,
} from '../../api/authApi';
import './NotificationCenter.css';

export default function NotificationCenter({ onClose }) {
  const [activeTab, setActiveTab] = useState('notifications');
  const [notifications, setNotifications] = useState([]);
  const [announcements, setAnnouncements] = useState([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [actionError, setActionError] = useState('');
  const [actionInProgress, setActionInProgress] = useState(null);

  useEffect(() => {
    loadData();
  }, [activeTab]);

  async function loadData() {
    setLoading(true);
    setError('');
    setActionError('');
    try {
      const [countRes, notifRes, annRes] = await Promise.all([
        fetchUnreadNotificationCount(),
        fetchMyNotifications({ page: 0, size: 20 }),
        fetchMyAnnouncements({ page: 0, size: 20 }),
      ]);
      setUnreadCount(countRes.unreadCount || 0);
      setNotifications(notifRes.content || []);
      setAnnouncements(annRes.content || []);
    } catch (err) {
      setError(err.message || 'Failed to load notifications');
    } finally {
      setLoading(false);
    }
  }

  async function handleMarkRead(id) {
    setActionInProgress(id);
    setActionError('');
    try {
      await markNotificationAsRead(id);
      setNotifications((prev) =>
        prev.map((n) => (n.id === id ? { ...n, status: 'READ', readAt: new Date().toISOString() } : n))
      );
      setUnreadCount((c) => Math.max(0, c - 1));
    } catch (err) {
      setActionError(err.message || 'Unable to update notification');
    } finally {
      setActionInProgress(null);
    }
  }

  async function handleAcknowledge(id) {
    setActionInProgress(id);
    setActionError('');
    try {
      await markNotificationAsAcknowledged(id);
      setNotifications((prev) =>
        prev.map((n) =>
          n.id === id ? { ...n, status: 'ACKNOWLEDGED', acknowledgedAt: new Date().toISOString() } : n
        )
      );
      setUnreadCount((c) => Math.max(0, c - 1));
    } catch (err) {
      setActionError(err.message || 'Unable to acknowledge notification');
    } finally {
      setActionInProgress(null);
    }
  }

  return (
    <div className="notification-center-overlay" onClick={onClose} role="presentation">
      <div className="notification-center-drawer" onClick={(e) => e.stopPropagation()} role="dialog" aria-modal="true" aria-label="Notifications and Announcements">
        <div className="notification-center-header">
          <div className="notification-header-title">
            <Bell size={20} />
            <h3>Notification Center</h3>
            {unreadCount > 0 && <span className="notification-badge-pill">{unreadCount}</span>}
          </div>
          <button className="notification-close-btn" onClick={onClose} aria-label="Close notification center">
            <X size={18} />
          </button>
        </div>

        <div className="notification-tabs">
          <button
            type="button"
            className={`notification-tab-btn ${activeTab === 'notifications' ? 'active' : ''}`}
            onClick={() => setActiveTab('notifications')}
          >
            Notifications ({notifications.length})
          </button>
          <button
            type="button"
            className={`notification-tab-btn ${activeTab === 'announcements' ? 'active' : ''}`}
            onClick={() => setActiveTab('announcements')}
          >
            Announcements ({announcements.length})
          </button>
        </div>

        <div className="notification-center-body">
          {actionError && (
            <div className="notification-action-error" role="alert">
              <AlertCircle size={16} />
              <span>{actionError}</span>
              <button type="button" onClick={() => setActionError('')} aria-label="Dismiss error">
                <X size={14} />
              </button>
            </div>
          )}

          {loading && (
            <div className="notification-loading">
              <RefreshCw className="spin" size={24} />
              <p>Loading updates...</p>
            </div>
          )}

          {error && (
            <div className="notification-error" role="alert">
              <AlertCircle size={20} />
              <p>{error}</p>
              <button type="button" onClick={loadData}>Retry</button>
            </div>
          )}

          {!loading && !error && activeTab === 'notifications' && (
            <div className="notification-list">
              {notifications.length === 0 ? (
                <div className="notification-empty">
                  <p>No notifications at this time.</p>
                </div>
              ) : (
                notifications.map((item) => (
                  <div key={item.id} className={`notification-item status-${item.status.toLowerCase()}`}>
                    <div className="notification-item-top">
                      <span className="notification-type-tag">{item.notificationType}</span>
                      <span className={`notification-status-tag tag-${item.status.toLowerCase()}`}>
                        {item.status}
                      </span>
                    </div>
                    <h4 className="notification-item-title">{item.title}</h4>
                    <p className="notification-item-msg">{item.message}</p>
                    <div className="notification-item-footer">
                      <span className="notification-time">
                        {item.createdAt ? new Date(item.createdAt).toLocaleDateString() : ''}
                      </span>
                      <div className="notification-actions">
                        {item.status === 'ACCEPTED' || item.status === 'DELIVERED' ? (
                          <button
                            type="button"
                            className="btn-mark-read"
                            disabled={actionInProgress === item.id}
                            onClick={() => handleMarkRead(item.id)}
                            title="Mark as read"
                          >
                            <Eye size={14} /> Read
                          </button>
                        ) : null}
                        {item.status !== 'ACKNOWLEDGED' && (
                          <button
                            type="button"
                            className="btn-mark-ack"
                            disabled={actionInProgress === item.id}
                            onClick={() => handleAcknowledge(item.id)}
                            title="Acknowledge"
                          >
                            <Check size={14} /> Ack
                          </button>
                        )}
                      </div>
                    </div>
                  </div>
                ))
              )}
            </div>
          )}

          {!loading && !error && activeTab === 'announcements' && (
            <div className="announcement-list">
              {announcements.length === 0 ? (
                <div className="notification-empty">
                  <p>No announcements found for your profile.</p>
                </div>
              ) : (
                announcements.map((item) => (
                  <div key={item.id} className="announcement-card">
                    <div className="announcement-card-meta">
                      <span className="announcement-audience-badge">Audience: {item.targetAudience}</span>
                      <span className="announcement-date">
                        {item.createdAt ? new Date(item.createdAt).toLocaleDateString() : ''}
                      </span>
                    </div>
                    <h4 className="announcement-title">{item.title}</h4>
                    <p className="announcement-message">{item.message}</p>
                    <div className="announcement-by">Posted by: {item.createdByName || 'TPO'}</div>
                  </div>
                ))
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
