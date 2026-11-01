import { useState } from 'react';
import { useSearchParams, useNavigate } from 'react-router-dom';
import { confirmPasswordReset } from '../api/authApi';
import './ResetPasswordPage.css';

export default function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();

  const token = searchParams.get('token') || '';

  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event) {
    event.preventDefault();

    setMessage('');
    setError('');

    if (!token) {
      setError('Reset link is missing or invalid.');
      return;
    }

    if (newPassword !== confirmPassword) {
      setError('Passwords do not match.');
      return;
    }

    setSubmitting(true);

    try {
      const response = await confirmPasswordReset({
        token,
        newPassword,
      });

      setMessage(response.message);
      setNewPassword('');
      setConfirmPassword('');
    } catch (requestError) {
      setError(
        requestError.message ||
          'This reset link is expired or has already been used.'
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="reset-password-page">
      <form
        className="reset-password-form"
        onSubmit={handleSubmit}
        noValidate
      >
        <h1>Reset password</h1>
        <p>Choose a new password for your PlacementDesk account.</p>

        {message && (
          <div className="reset-password-form__success" role="status" aria-live="polite">
            {message}
          </div>
        )}

        {error && (
          <div className="reset-password-form__error" role="alert" id="reset-password-error">
            {error}
          </div>
        )}

        <label htmlFor="new-password">New password</label>
        <input
          id="new-password"
          type="password"
          value={newPassword}
          onChange={(event) => setNewPassword(event.target.value)}
          minLength={8}
          maxLength={72}
          aria-invalid={Boolean(error)}
          aria-describedby={error ? 'reset-password-error' : undefined}
          required
          disabled={Boolean(message)}
        />

        <label htmlFor="confirm-password">Confirm password</label>
        <input
          id="confirm-password"
          type="password"
          value={confirmPassword}
          onChange={(event) => setConfirmPassword(event.target.value)}
          minLength={8}
          maxLength={72}
          aria-invalid={Boolean(error)}
          aria-describedby={error ? 'reset-password-error' : undefined}
          required
          disabled={Boolean(message)}
        />

        <button type="submit" disabled={submitting || Boolean(message)}>
          {submitting ? 'Resetting...' : 'Reset password'}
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
