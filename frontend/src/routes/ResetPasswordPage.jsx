import { useState } from 'react';
import { Eye, EyeOff } from 'lucide-react';
import { useSearchParams, useNavigate } from 'react-router-dom';
import { requestPasswordReset, confirmPasswordReset } from '../api/authApi';
import './ResetPasswordPage.css';

export default function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();

  const token = searchParams.get('token') || '';
  const isConfirmMode = Boolean(token.trim());

  // Request form state
  const [email, setEmail] = useState('');
  const [requestMessage, setRequestMessage] = useState('');
  const [requestError, setRequestError] = useState('');
  const [requestSubmitting, setRequestSubmitting] = useState(false);

  // Confirm form state
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [confirmMessage, setConfirmMessage] = useState('');
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [confirmError, setConfirmError] = useState('');
  const [confirmSubmitting, setConfirmSubmitting] = useState(false);

  // Email format validation helper
  const isValidEmail = (val) => /^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(val.trim());

  async function handleRequestSubmit(event) {
    event.preventDefault();
    setRequestError('');
    setRequestMessage('');

    const trimmedEmail = email.trim();
    if (!trimmedEmail) {
      setRequestError('Email is required.');
      return;
    }

    if (!isValidEmail(trimmedEmail)) {
      setRequestError('Please enter a valid email address.');
      return;
    }

    setRequestSubmitting(true);
    try {
      const response = await requestPasswordReset(trimmedEmail.toLowerCase());
      setRequestMessage(
        response.message || 'If the account exists, a reset email will be sent.'
      );
    } catch {
      // Always show generic success message even on errors to prevent account enumeration
      setRequestMessage('If the account exists, a reset email will be sent.');
    } finally {
      setRequestSubmitting(false);
    }
  }

  async function handleConfirmSubmit(event) {
    event.preventDefault();
    setConfirmError('');
    setConfirmMessage('');

    if (!newPassword) {
      setConfirmError('New password is required.');
      return;
    }

    if (newPassword.length < 8) {
      setConfirmError('Password must be at least 8 characters.');
      return;
    }

    if (newPassword !== confirmPassword) {
      setConfirmError('Passwords do not match.');
      return;
    }

    setConfirmSubmitting(true);
    try {
      const response = await confirmPasswordReset({
        token,
        newPassword,
      });

      setConfirmMessage(response.message || 'Password reset successfully');
      setNewPassword('');
      setConfirmPassword('');
    } catch (requestError) {
      setConfirmError(
        requestError.message ||
          'This reset link is expired or has already been used.'
      );
    } finally {
      setConfirmSubmitting(false);
    }
  }

  if (!isConfirmMode) {
    return (
      <div className="reset-password-page">
        <form
          className="reset-password-form"
          onSubmit={handleRequestSubmit}
          noValidate
        >
          <h1>Forgot password</h1>
          <p>Enter your registered college email and we'll send you a password recovery link.</p>

          {requestMessage && (
            <div className="reset-password-form__success" role="status" aria-live="polite">
              {requestMessage}
            </div>
          )}

          {requestError && (
            <div className="reset-password-form__error" role="alert" id="reset-email-error">
              {requestError}
            </div>
          )}

          <label htmlFor="email">Email</label>
          <input
            id="email"
            type="email"
            autoComplete="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            aria-invalid={Boolean(requestError)}
            aria-describedby={requestError ? 'reset-email-error' : undefined}
            required
            disabled={Boolean(requestMessage) || requestSubmitting}
            placeholder="you@college.edu"
          />

          <button
            type="submit"
            disabled={requestSubmitting || Boolean(requestMessage)}
          >
            {requestSubmitting ? 'Sending link...' : 'Send reset link'}
          </button>

          <button
            type="button"
            className="reset-password-form__back"
            onClick={() => navigate('/login')}
          >
            Back to login
          </button>
        </form>
      </div>
    );
  }

  return (
    <div className="reset-password-page">
      <form
        className="reset-password-form"
        onSubmit={handleConfirmSubmit}
        noValidate
      >
        <h1>Reset password</h1>
        <p>Choose a new password for your PlacementDesk account.</p>

        {confirmMessage && (
          <div className="reset-password-form__success" role="status" aria-live="polite">
            {confirmMessage}
          </div>
        )}

        {confirmError && (
          <div className="reset-password-form__error" role="alert" id="reset-password-error">
            {confirmError}
          </div>
        )}

        <label htmlFor="new-password">New password</label>
        <div className="reset-password-form__password-wrapper">
          <input
            id="new-password"
            type={showNewPassword ? 'text' : 'password'}
            value={newPassword}
            onChange={(event) => setNewPassword(event.target.value)}
            minLength={8}
            maxLength={72}
            aria-invalid={Boolean(confirmError)}
            aria-describedby={confirmError ? 'reset-password-error' : undefined}
            autoComplete="new-password"
            required
            disabled={Boolean(confirmMessage) || confirmSubmitting}
          />
          <button
            type="button"
            className="reset-password-form__password-toggle"
            onClick={() => setShowNewPassword((prev) => !prev)}
            aria-label={showNewPassword ? 'Hide password' : 'Show password'}
            title={showNewPassword ? 'Hide password' : 'Show password'}
            aria-pressed={showNewPassword}
            disabled={Boolean(confirmMessage) || confirmSubmitting}
          >
            {showNewPassword ? (
              <EyeOff size={17} aria-hidden="true" />
            ) : (
              <Eye size={17} aria-hidden="true" />
            )}
          </button>
        </div>

        <label htmlFor="confirm-password">Confirm password</label>
        <div className="reset-password-form__password-wrapper">
          <input
            id="confirm-password"
            type={showConfirmPassword ? 'text' : 'password'}
            value={confirmPassword}
            onChange={(event) => setConfirmPassword(event.target.value)}
            minLength={8}
            maxLength={72}
            aria-invalid={Boolean(confirmError)}
            aria-describedby={confirmError ? 'reset-password-error' : undefined}
            autoComplete="new-password"
            required
            disabled={Boolean(confirmMessage) || confirmSubmitting}
          />
          <button
            type="button"
            className="reset-password-form__password-toggle"
            onClick={() => setShowConfirmPassword((prev) => !prev)}
            aria-label={showConfirmPassword ? 'Hide password' : 'Show password'}
            title={showConfirmPassword ? 'Hide password' : 'Show password'}
            aria-pressed={showConfirmPassword}
            disabled={Boolean(confirmMessage) || confirmSubmitting}
          >
            {showConfirmPassword ? (
              <EyeOff size={17} aria-hidden="true" />
            ) : (
              <Eye size={17} aria-hidden="true" />
            )}
          </button>
        </div>

        <button
          type="submit"
          disabled={confirmSubmitting || Boolean(confirmMessage)}
        >
          {confirmSubmitting ? 'Resetting...' : 'Reset password'}
        </button>

        <button
          type="button"
          className="reset-password-form__back"
          onClick={() => navigate('/login')}
        >
          Back to login
        </button>
      </form>
    </div>
  );
}
