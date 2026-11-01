import React, { useState } from 'react';
import { History, ChevronDown, ChevronUp, AlertCircle, RefreshCw } from 'lucide-react';
import './HistoryViewer.css';

/**
 * HistoryViewer
 * Accessible, collapsible container for on-demand historical records.
 * Follows PlacementDesk's Burgundy/Rose design system and on-demand visibility rule.
 */
export default function HistoryViewer({
  title = 'History',
  count,
  defaultExpanded = false,
  isExpanded: controlledExpanded,
  onToggle,
  onFetch,
  loading = false,
  error = '',
  onRetry,
  emptyMessage = 'No history records found.',
  viewLabel,
  hideLabel = 'Hide History',
  variant = 'default',
  disabled = false,
  ariaLabel,
  children,
}) {
  const [internalExpanded, setInternalExpanded] = useState(defaultExpanded);
  const isControlled = controlledExpanded !== undefined;
  const expanded = isControlled ? controlledExpanded : internalExpanded;

  const handleToggle = () => {
    if (disabled || loading) return;
    const nextState = !expanded;
    if (!isControlled) {
      setInternalExpanded(nextState);
    }
    if (nextState && onFetch) {
      onFetch();
    }
    if (onToggle) {
      onToggle(nextState);
    }
  };

  const buttonText = expanded
    ? hideLabel
    : viewLabel || (count !== undefined ? `View History (${count})` : 'View History');

  const contentId = `history-viewer-content-${title.toLowerCase().replace(/[^a-z0-9]/g, '-')}`;

  return (
    <div className={`history-viewer history-viewer--${variant}`}>
      <div className="history-viewer-header">
        {title && <span className="history-viewer-title">{title}</span>}
        <button
          type="button"
          className={`history-viewer-toggle ${expanded ? 'active' : ''}`}
          onClick={handleToggle}
          aria-expanded={expanded}
          aria-controls={contentId}
          aria-label={ariaLabel || buttonText}
          disabled={disabled || loading}
        >
          <History size={14} className="history-viewer-icon" aria-hidden="true" />
          <span>{buttonText}</span>
          {expanded ? (
            <ChevronUp size={13} className="history-viewer-chevron" aria-hidden="true" />
          ) : (
            <ChevronDown size={13} className="history-viewer-chevron" aria-hidden="true" />
          )}
        </button>
      </div>

      <div
        id={contentId}
        className={`history-viewer-panel ${expanded ? 'expanded' : 'collapsed'}`}
        style={{ display: expanded ? 'block' : 'none' }}
        hidden={!expanded}
        role="region"
        aria-label={title || 'Historical records'}
      >
        {loading ? (
          <div className="history-viewer-loading">
            <RefreshCw size={15} className="spin" />
            <span>Loading history records...</span>
          </div>
        ) : error ? (
          <div className="history-viewer-error" role="alert">
            <AlertCircle size={15} />
            <span>{error}</span>
            {onRetry && (
              <button type="button" onClick={onRetry} className="history-viewer-retry-btn">
                Retry
              </button>
            )}
          </div>
        ) : count === 0 && !children ? (
          <p className="history-viewer-empty">{emptyMessage}</p>
        ) : (
          children
        )}
      </div>
    </div>
  );
}

