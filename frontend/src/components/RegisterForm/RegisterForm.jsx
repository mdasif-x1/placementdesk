import { useState } from 'react';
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

export default function RegisterForm() {
  const [form, setForm] = useState(INITIAL_FORM);
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState('');
  const [success, setSuccess] = useState(null);
  const [submitting, setSubmitting] = useState(false);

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
      <div className="register-form register-form__success">
        <h2>Registration Successful</h2>
        <p>{success.message}</p>
        <p className="register-form__status-badge">Status: {success.accountState}</p>
      </div>
    );
  }

  return (
    <form className="register-form" onSubmit={handleSubmit} noValidate>
      <h2>Student Registration</h2>

      {serverError && <div className="register-form__server-error">{serverError}</div>}

      <div className="register-form__field">
        <label htmlFor="fullName">Full Name</label>
        <input
          id="fullName"
          name="fullName"
          type="text"
          value={form.fullName}
          onChange={handleChange}
        />
        {errors.fullName && <span className="register-form__error">{errors.fullName}</span>}
      </div>

      <div className="register-form__field">
        <label htmlFor="email">Email</label>
        <input
          id="email"
          name="email"
          type="email"
          value={form.email}
          onChange={handleChange}
        />
        {errors.email && <span className="register-form__error">{errors.email}</span>}
      </div>

      <div className="register-form__field">
        <label htmlFor="password">Password</label>
        <input
          id="password"
          name="password"
          type="password"
          value={form.password}
          onChange={handleChange}
        />
        {errors.password && <span className="register-form__error">{errors.password}</span>}
      </div>

      <div className="register-form__field">
        <label htmlFor="rollNumber">Roll Number</label>
        <input
          id="rollNumber"
          name="rollNumber"
          type="text"
          value={form.rollNumber}
          onChange={handleChange}
        />
        {errors.rollNumber && <span className="register-form__error">{errors.rollNumber}</span>}
      </div>

      <div className="register-form__field">
        <label htmlFor="branch">Branch</label>
        <input
          id="branch"
          name="branch"
          type="text"
          value={form.branch}
          onChange={handleChange}
        />
        {errors.branch && <span className="register-form__error">{errors.branch}</span>}
      </div>

      <div className="register-form__field">
        <label htmlFor="batch">Batch</label>
        <input
          id="batch"
          name="batch"
          type="text"
          value={form.batch}
          onChange={handleChange}
        />
        {errors.batch && <span className="register-form__error">{errors.batch}</span>}
      </div>

      <button type="submit" disabled={submitting}>
        {submitting ? 'Registering...' : 'Register'}
      </button>
    </form>
  );
}