import { useEffect, useRef } from 'react';

let activeModalCount = 0;
let originalOverflow = '';

/**
 * Focusable selector covering standard interactive controls.
 */
const FOCUSABLE_SELECTOR = [
  'a[href]',
  'area[href]',
  'input:not([disabled]):not([type="hidden"])',
  'select:not([disabled])',
  'textarea:not([disabled])',
  'button:not([disabled])',
  'iframe',
  'object',
  'embed',
  '[tabindex]:not([tabindex="-1"])',
  '[contenteditable]',
].join(', ');

/**
 * useModalFocus
 * Reusable accessible modal dialog focus management hook:
 * - Traps Tab and Shift+Tab within the dialog
 * - Dismisses dialog on Escape key
 * - Locks background document body scroll while active
 * - Places initial focus upon open
 * - Restores focus to the trigger element on close
 *
 * @param {Object} options
 * @param {boolean} options.isOpen - Whether the modal is open
 * @param {Function} options.onClose - Callback to dismiss the modal
 * @param {React.RefObject} options.modalRef - Ref to the modal dialog DOM element
 * @param {React.RefObject} [options.initialFocusRef] - Optional ref to focus first
 * @param {boolean} [options.closeOnEscape=true] - Whether Escape closes dialog
 * @param {boolean} [options.lockScroll=true] - Whether to lock body scroll while modal is open
 */
export function useModalFocus({
  isOpen,
  onClose,
  modalRef,
  initialFocusRef,
  closeOnEscape = true,
  lockScroll = true,
}) {
  const previousFocusRef = useRef(null);

  useEffect(() => {
    if (typeof document === 'undefined') return;

    if (isOpen) {
      if (lockScroll) {
        if (activeModalCount === 0) {
          originalOverflow = document.body.style.overflow || '';
          document.body.style.overflow = 'hidden';
        }
        activeModalCount += 1;
      }

      // Store the element that had focus before the modal opened
      previousFocusRef.current = document.activeElement;

      // Transfer focus into modal
      const timer = setTimeout(() => {
        if (initialFocusRef && initialFocusRef.current) {
          initialFocusRef.current.focus();
        } else if (modalRef && modalRef.current) {
          const focusables = modalRef.current.querySelectorAll(FOCUSABLE_SELECTOR);
          if (focusables.length > 0) {
            focusables[0].focus();
          } else {
            modalRef.current.setAttribute('tabindex', '-1');
            modalRef.current.focus();
          }
        }
      }, 10);

      // Keydown listener for Tab trapping and Escape closing
      const handleKeyDown = (e) => {
        if (!modalRef.current) return;

        if (e.key === 'Escape' && closeOnEscape) {
          e.preventDefault();
          e.stopPropagation();
          if (onClose) onClose();
          return;
        }

        if (e.key === 'Tab') {
          const focusables = Array.from(
            modalRef.current.querySelectorAll(FOCUSABLE_SELECTOR)
          ).filter((el) => el.offsetParent !== null || el === document.activeElement);

          if (focusables.length === 0) {
            e.preventDefault();
            return;
          }

          const firstEl = focusables[0];
          const lastEl = focusables[focusables.length - 1];

          if (e.shiftKey) {
            // Shift + Tab: if on first element, wrap to last
            if (document.activeElement === firstEl || !modalRef.current.contains(document.activeElement)) {
              e.preventDefault();
              lastEl.focus();
            }
          } else {
            // Tab: if on last element, wrap to first
            if (document.activeElement === lastEl || !modalRef.current.contains(document.activeElement)) {
              e.preventDefault();
              firstEl.focus();
            }
          }
        }
      };

      document.addEventListener('keydown', handleKeyDown);

      return () => {
        clearTimeout(timer);
        document.removeEventListener('keydown', handleKeyDown);

        if (lockScroll) {
          activeModalCount = Math.max(0, activeModalCount - 1);
          if (activeModalCount === 0) {
            document.body.style.overflow = originalOverflow;
          }
        }

        // Restore focus to original trigger element upon close
        if (
          previousFocusRef.current &&
          typeof previousFocusRef.current.focus === 'function'
        ) {
          try {
            previousFocusRef.current.focus();
          } catch {
            // Ignore focus error if element was unmounted
          }
        }
      };
    }
  }, [isOpen, onClose, modalRef, initialFocusRef, closeOnEscape, lockScroll]);
}

export default useModalFocus;

