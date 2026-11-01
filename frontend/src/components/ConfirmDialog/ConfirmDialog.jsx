import React, { useRef } from 'react';
import { AlertCircle, HelpCircle, X } from 'lucide-react';
import { useModalFocus } from '../../hooks/useModalFocus';
import './ConfirmDialog.css';

/**
 * ConfirmDialog
 * Accessible, enterprise-grade replacement for window.confirm() and destructive prompts.
 */
export default function ConfirmDialog({
  isOpen,
  title = 'Please Confirm',
  message,
  confirmLabel = 'Confirm',
  cancelLabel = 'Cancel',
  isDestructive = false,
  isLoading = false,
  onConfirm,
  onCancel,
}) {
  const modalRef = useRef(null);
  const confirmBtnRef = useRef(null);

  useModalFocus({
    isOpen,
    onClose: isLoading ? () => {} : onCancel,
    modalRef,
    initialFocusRef: confirmBtnRef,
    closeOnEscape: !isLoading,
  });

  if (!isOpen) return null;

  return (
    <div
      className="confirm-dialog-overlay"
      onClick={(e) => {
        if (!isLoading && e.target === e.currentTarget && onCancel) {
          onCancel();
        }
      }}
      role="presentation"
    >
      <div
        className="confirm-dialog-container"
        ref={modalRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby="confirm-dialog-title"
        aria-describedby="confirm-dialog-desc"
      >
        <div className="confirm-dialog-header">
          <div className={`confirm-dialog-icon ${isDestructive ? 'destructive' : 'default'}`}>
            {isDestructive ? <AlertCircle size={20} /> : <HelpCircle size={20} />}
          </div>
          <h2 id="confirm-dialog-title" className="confirm-dialog-title">
            {title}
          </h2>
          <button
            type="button"
            className="confirm-dialog-close"
            onClick={onCancel}
            disabled={isLoading}
            aria-label="Close dialog"
          >
            <X size={18} />
          </button>
        </div>

        <div className="confirm-dialog-body">
          <p id="confirm-dialog-desc" className="confirm-dialog-message">
            {message}
          </p>
        </div>

        <div className="confirm-dialog-actions">
          <button
            type="button"
            className="confirm-dialog-btn cancel"
            onClick={onCancel}
            disabled={isLoading}
          >
            {cancelLabel}
          </button>
          <button
            type="button"
            ref={confirmBtnRef}
            className={`confirm-dialog-btn confirm ${isDestructive ? 'destructive' : 'primary'}`}
            onClick={onConfirm}
            disabled={isLoading}
          >
            {isLoading ? 'Processing...' : confirmLabel}
          </button>
        </div>
      </div>
    </div>
  );
}

