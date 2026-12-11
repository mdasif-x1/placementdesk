import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Eye, EyeOff } from 'lucide-react';
import { registerStudent } from '../../api/authApi';
import './RegisterForm.css';

const INITIAL_FORM = {
  fullName: '',
  email: '',
  password: '',
  rollNumber: '',
  branch: '',
  batch: '',
};

export default function RegisterForm({ themeToggle = null }) {
  const [form, setForm] = useState(INITIAL_FORM);
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState('');
  const [success, setSuccess] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [showPassword, setShowPassword] = useState(false);

  function handleChange(e) {
    const { name, value } = e.target;
    setForm((prev) => ({ ...prev, [name]: value }));
    setErrors((prev) => ({ ...prev, [name]: '' }));
  }

  function validate() {
    const newErrors = {};
    if (!form.fullName.trim()) newErrors.fullName = 'Full name is required';
    if (!form.email.trim()) newErrors.email = 'Email is required';
    else if (!/\S+@\S+\.\S+/.test(form.email)) newErrors.email = 'Enter a valid email';
    if (!form.password) newErrors.password = 'Password is required';
    else if (form.password.length < 8) newErrors.password = 'At least 8 characters';
    if (!form.rollNumber.trim()) newErrors.rollNumber = 'Roll number is required';
    if (!form.branch.trim()) newErrors.branch = 'Branch is required';
    if (!form.batch.trim()) newErrors.batch = 'Batch is required';
    return newErrors;
  }

  async function handleSubmit(e) {
    e.preventDefault();
    setServerError('');
    setSuccess(null);

    const validationErrors = validate();
    if (Object.keys(validationErrors).length > 0) {
      setErrors(validationErrors);
      return;
    }

    setSubmitting(true);
    try {
      const result = await registerStudent(form);
      setSuccess(result);
      setForm(INITIAL_FORM);
    } catch (err) {
      setServerError(err.message);
    } finally {
      setSubmitting(false);
    }
  }

  if (success) {
    return (
      <div className="register-form register-form__success" role="status" aria-live="polite">
        <h2>Registration Successful</h2>
        <p>{success.message}</p>
        <p className="register-form__status-badge">Status: {success.accountState}</p>
        <p className="register-form__instructions">
          You can now log in to complete your candidate profile and upload your resume while waiting for placement office verification.
        </p>
        <div className="register-form__actions">
          <Link to="/login" className="register-form__login-btn">
            Proceed to Login
          </Link>
        </div>
      </div>
    );
  }

  return (
    <form className="register-form" onSubmit={handleSubmit} noValidate>
      <div className="register-form__header">
        <h2>Student Registration</h2>
        {themeToggle}
      </div>

      {serverError && (
        <div className="register-form__server-error" role="alert" id="register-server-error">
          {serverError}
        </div>
      )}

      <div className="register-form__field">
        <label htmlFor="fullName">Full Name</label>
        <input
          id="fullName"
          name="fullName"
          type="text"
          value={form.fullName}
          onChange={handleChange}
          aria-invalid={Boolean(errors.fullName)}
          aria-describedby={errors.fullName ? 'fullName-error' : undefined}
          required
        />
        {errors.fullName && (
          <span className="register-form__error" id="fullName-error" role="alert">
            {errors.fullName}
          </span>
        )}
      </div>

      <div className="register-form__field">
        <label htmlFor="email">Email</label>
        <input
          id="email"
          name="email"
          type="email"
          value={form.email}
          onChange={handleChange}
          aria-invalid={Boolean(errors.email)}
          aria-describedby={errors.email ? 'email-error' : undefined}
          required
        />
        {errors.email && (
          <span className="register-form__error" id="email-error" role="alert">
            {errors.email}
          </span>
        )}
      </div>

      <div className="register-form__field">
        <label htmlFor="password">Password</label>
        <div className="register-form__password-wrapper">
          <input
            id="password"
            name="password"
            type={showPassword ? 'text' : 'password'}
            value={form.password}
            onChange={handleChange}
            aria-invalid={Boolean(errors.password)}
            aria-describedby={errors.password ? 'password-error' : undefined}
            autoComplete="new-password"
            required
          />
          <button
            type="button"
            className="register-form__password-toggle"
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
        {errors.password && (
          <span className="register-form__error" id="password-error" role="alert">
            {errors.password}
          </span>
        )}
      </div>

      <div className="register-form__field">
        <label htmlFor="rollNumber">Roll Number</label>
        <input
          id="rollNumber"
          name="rollNumber"
          type="text"
          value={form.rollNumber}
          onChange={handleChange}
          aria-invalid={Boolean(errors.rollNumber)}
          aria-describedby={errors.rollNumber ? 'rollNumber-error' : undefined}
          required
        />
        {errors.rollNumber && (
          <span className="register-form__error" id="rollNumber-error" role="alert">
            {errors.rollNumber}
          </span>
        )}
      </div>

      <div className="register-form__field">
        <label htmlFor="branch">Branch</label>
        <input
          id="branch"
          name="branch"
          type="text"
          value={form.branch}
          onChange={handleChange}
          aria-invalid={Boolean(errors.branch)}
          aria-describedby={errors.branch ? 'branch-error' : undefined}
          required
        />
        {errors.branch && (
          <span className="register-form__error" id="branch-error" role="alert">
            {errors.branch}
          </span>
        )}
      </div>

      <div className="register-form__field">
        <label htmlFor="batch">Batch</label>
        <input
          id="batch"
          name="batch"
          type="text"
          value={form.batch}
          onChange={handleChange}
          aria-invalid={Boolean(errors.batch)}
          aria-describedby={errors.batch ? 'batch-error' : undefined}
          required
        />
        {errors.batch && (
          <span className="register-form__error" id="batch-error" role="alert">
            {errors.batch}
          </span>
        )}
      </div>

      <button type="submit" className="register-form__submit-btn" disabled={submitting}>
        {submitting ? 'Registering...' : 'Register'}
      </button>

      <div className="register-form__footer">
        <span>Already have an account? </span>
        <Link to="/login" className="register-form__login-link">
          Sign in
        </Link>
      </div>
    </form>
  );
}
