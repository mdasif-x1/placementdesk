import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Eye, EyeOff } from 'lucide-react';
import { loginUser } from '../../api/authApi';
import './LoginForm.css';

export default function LoginForm({ onLoginSuccess, themeToggle = null }) {
  const [form, setForm] = useState({ email: '', password: '' });
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [showPassword, setShowPassword] = useState(false);

  function handleChange(e) {
    const { name, value } = e.target;
    setForm((prev) => ({ ...prev, [name]: value }));
  }

  async function handleSubmit(e) {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const user = await loginUser(form);
      onLoginSuccess(user);
    } catch (err) {
      setError(err.message || 'Invalid email or password. Please try again.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <form className="login-form" onSubmit={handleSubmit} noValidate>
      <div className="login-form__header">
        <h2>Login</h2>
        {themeToggle}
      </div>

      {error && (
        <div className="login-form__server-error" role="alert" id="login-error">
          {error}
        </div>
      )}

      <div className="login-form__field">
        <label htmlFor="email">Email</label>
        <input
          id="email"
          name="email"
          type="email"
          value={form.email}
          onChange={handleChange}
          aria-invalid={Boolean(error)}
          aria-describedby={error ? 'login-error' : undefined}
          autoComplete="username"
          required
        />
      </div>

      <div className="login-form__field">
        <div className="login-form__label-row">
          <label htmlFor="password">Password</label>
          <Link to="/reset-password" className="login-form__forgot-link">
            Forgot password?
          </Link>
        </div>
        <div className="login-form__password-wrapper">
          <input
            id="password"
            name="password"
            type={showPassword ? 'text' : 'password'}
            value={form.password}
            onChange={handleChange}
            aria-invalid={Boolean(error)}
            aria-describedby={error ? 'login-error' : undefined}
            autoComplete="current-password"
            required
          />
          <button
            type="button"
            className="login-form__password-toggle"
            onClick={() => setShowPassword((prev) => !prev)}
            onMouseDown={(e) => e.preventDefault()}
            aria-label={showPassword ? 'Hide password' : 'Show password'}
            title={showPassword ? 'Hide password' : 'Show password'}
            aria-pressed={showPassword}
          >
            {showPassword ? (
              <EyeOff size={17} aria-hidden="true" />
            ) : (
              <Eye size={17} aria-hidden="true" />
            )}
          </button>
        </div>
      </div>

      <button
        type="submit"
        className="login-form__submit-btn"
        disabled={submitting}
      >
        {submitting ? 'Logging in...' : 'Login'}
      </button>

      <div className="login-form__footer">
        <span>Don't have an account? </span>
        <Link to="/register" className="login-form__register-link">
          Register as a Student
        </Link>
      </div>
    </form>
  );
}
