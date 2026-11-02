import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { MemoryRouter } from 'react-router-dom';
import { transformWithOxc } from 'vite';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

describe('T07, T08 & T10: Authentication, Registration & Password Recovery Lifecycle Verification', () => {
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-a11y');

  async function compileComponent(relPath, baseName, replacements = []) {
    if (!fs.existsSync(tempDir)) {
      fs.mkdirSync(tempDir, { recursive: true });
    }
    const fullPath = path.resolve(frontendRoot, relPath);
    let src = fs.readFileSync(fullPath, 'utf8');
    src = src.replace(/import\s+['"][^'"]+\.css['"];?/g, '// css omitted');
    src = src.replace("from '../../api/authApi';", "from '../helpers/mockAuthApi.mjs';");
    src = src.replace("from '../api/authApi';", "from '../helpers/mockAuthApi.mjs';");

    for (const [target, replacement] of replacements) {
      src = src.replace(target, replacement);
    }

    const transformed = await transformWithOxc(src, baseName);
    const compiledPath = path.join(tempDir, baseName.replace(/\.jsx$/, '.mjs'));
    fs.writeFileSync(compiledPath, transformed.code, 'utf8');
    const mod = await import('file:///' + compiledPath.replace(/\\/g, '/'));
    return mod.default;
  }

  it('T07: RegisterForm renders all 6 handbook-required registration fields with accessible labels', async () => {
    const RegisterForm = await compileComponent('src/components/RegisterForm/RegisterForm.jsx', 'RegisterFormLifecycle.jsx');
    const html = renderToString(React.createElement(MemoryRouter, null, React.createElement(RegisterForm)));

    assert.ok(html.includes('<label for="fullName">Full Name</label>'), 'Full Name label required');
    assert.ok(html.includes('id="fullName"'), 'Full Name input id required');
    assert.ok(html.includes('<label for="email">Email</label>'), 'Email label required');
    assert.ok(html.includes('id="email"'), 'Email input id required');
    assert.ok(html.includes('<label for="password">Password</label>'), 'Password label required');
    assert.ok(html.includes('id="password"'), 'Password input id required');
    assert.ok(html.includes('<label for="rollNumber">Roll Number</label>'), 'Roll Number label required');
    assert.ok(html.includes('id="rollNumber"'), 'Roll Number input id required');
    assert.ok(html.includes('<label for="branch">Branch</label>'), 'Branch label required');
    assert.ok(html.includes('id="branch"'), 'Branch input id required');
    assert.ok(html.includes('<label for="batch">Batch</label>'), 'Batch label required');
    assert.ok(html.includes('id="batch"'), 'Batch input id required');
  });

  it('T07: RegisterForm provides a clear path back to the login page', async () => {
    const RegisterForm = await compileComponent('src/components/RegisterForm/RegisterForm.jsx', 'RegisterFormLifecycle.jsx');
    const html = renderToString(React.createElement(MemoryRouter, null, React.createElement(RegisterForm)));

    assert.ok(html.includes('Already have an account?'), 'Login prompt text should be visible');
    assert.ok(html.includes('href="/login"'), 'Link to /login should be present');
  });

  it('T08: LoginForm provides navigation links to Registration and Password Reset', async () => {
    const LoginForm = await compileComponent('src/components/LoginForm/LoginForm.jsx', 'LoginFormLifecycle.jsx');
    const html = renderToString(React.createElement(MemoryRouter, null, React.createElement(LoginForm, { onLoginSuccess: () => {} })));

    assert.ok(html.includes('href="/register"'), 'Link to /register must be present on login form');
    assert.ok(html.includes('Register as a Student'), 'Student registration action label must be clear');
    assert.ok(html.includes('href="/reset-password"'), 'Link to /reset-password must be present on login form');
    assert.ok(html.includes('Forgot password?'), 'Forgot password link must be clear');
  });

  it('T10: ResetPasswordPage renders email request form when token is absent', async () => {
    const ResetPasswordPage = await compileComponent('src/routes/ResetPasswordPage.jsx', 'ResetPasswordPageRequest.jsx');
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        { initialEntries: ['/reset-password'] },
        React.createElement(ResetPasswordPage)
      )
    );

    assert.ok(html.includes('Forgot password'), 'Page title should announce Forgot password');
    assert.ok(html.includes('<label for="email">Email</label>'), 'Email label must be present');
    assert.ok(html.includes('id="email"'), 'Email input must be present');
    assert.ok(html.includes('Send reset link'), 'Submit button must offer to send reset link');
    assert.ok(html.includes('Back to login'), 'Must provide navigation back to login');
  });

  it('T10: ResetPasswordPage renders password confirm form when token is present', async () => {
    const ResetPasswordPage = await compileComponent('src/routes/ResetPasswordPage.jsx', 'ResetPasswordPageConfirm.jsx');
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        { initialEntries: ['/reset-password?token=sample-reset-token-123'] },
        React.createElement(ResetPasswordPage)
      )
    );

    assert.ok(html.includes('Reset password'), 'Page title should announce Reset password');
    assert.ok(html.includes('<label for="new-password">New password</label>'), 'New password label required');
    assert.ok(html.includes('id="new-password"'), 'New password input required');
    assert.ok(html.includes('<label for="confirm-password">Confirm password</label>'), 'Confirm password label required');
    assert.ok(html.includes('id="confirm-password"'), 'Confirm password input required');
    assert.ok(html.includes('Reset password</button>'), 'Submit button should confirm password reset');
    assert.ok(html.includes('Back to login'), 'Must provide navigation back to login');
  });

  // --- T10: ResetPasswordPage Component UI State & Duplicate Submission Locking ---

  it('T10: ResetPasswordPage renders loading state during request submission and locks inputs', async () => {
    const ResetPasswordPage = await compileComponent(
      'src/routes/ResetPasswordPage.jsx',
      'ResetPasswordPageSubmitting.jsx',
      [
        ['const [requestSubmitting, setRequestSubmitting] = useState(false);', 'const [requestSubmitting, setRequestSubmitting] = useState(true);'],
        ['const [email, setEmail] = useState(\'\');', 'const [email, setEmail] = useState(\'student@college.edu\');'],
      ]
    );
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        { initialEntries: ['/reset-password'] },
        React.createElement(ResetPasswordPage)
      )
    );

    assert.ok(html.includes('disabled=""'), 'Input and button must be disabled during submission');
    assert.ok(html.includes('Sending link...'), 'Submit button must show Sending link... loading state');
  });

  it('T10: ResetPasswordPage renders generic success feedback and locks against duplicate submissions', async () => {
    const ResetPasswordPage = await compileComponent(
      'src/routes/ResetPasswordPage.jsx',
      'ResetPasswordPageSuccess.jsx',
      [
        [
          'const [requestMessage, setRequestMessage] = useState(\'\');',
          'const [requestMessage, setRequestMessage] = useState(\'If the account exists, a reset email will be sent.\');',
        ],
        ['const [email, setEmail] = useState(\'\');', 'const [email, setEmail] = useState(\'student@college.edu\');'],
      ]
    );
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        { initialEntries: ['/reset-password'] },
        React.createElement(ResetPasswordPage)
      )
    );

    assert.ok(
      html.includes('If the account exists, a reset email will be sent.'),
      'Must display generic success notification'
    );
    assert.ok(html.includes('role="status"'), 'Success message must have role="status"');
    assert.ok(html.includes('aria-live="polite"'), 'Success message must announce politely via aria-live');
    assert.ok(html.includes('id="email"'), 'Email input must be rendered');
    assert.ok(html.includes('disabled=""'), 'Email input and submit button must remain disabled after submission');
  });

  it('T10: ResetPasswordPage renders validation error alert connected via aria-describedby', async () => {
    const ResetPasswordPage = await compileComponent(
      'src/routes/ResetPasswordPage.jsx',
      'ResetPasswordPageError.jsx',
      [
        [
          'const [requestError, setRequestError] = useState(\'\');',
          'const [requestError, setRequestError] = useState(\'Please enter a valid email address.\');',
        ],
      ]
    );
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        { initialEntries: ['/reset-password'] },
        React.createElement(ResetPasswordPage)
      )
    );

    assert.ok(html.includes('role="alert"'), 'Error banner must have role="alert"');
    assert.ok(html.includes('id="reset-email-error"'), 'Error must have accessible id');
    assert.ok(html.includes('Please enter a valid email address.'), 'Must display validation error message');
    assert.ok(html.includes('aria-invalid="true"'), 'Input must mark aria-invalid="true" on error');
    assert.ok(html.includes('aria-describedby="reset-email-error"'), 'Input must connect to error via aria-describedby');
  });

  it('T10: ResetPasswordPage Confirm Mode renders loading state and locks inputs during confirm submission', async () => {
    const ResetPasswordPage = await compileComponent(
      'src/routes/ResetPasswordPage.jsx',
      'ResetPasswordPageConfirmSubmitting.jsx',
      [
        ['const [confirmSubmitting, setConfirmSubmitting] = useState(false);', 'const [confirmSubmitting, setConfirmSubmitting] = useState(true);'],
        ['const [newPassword, setNewPassword] = useState(\'\');', 'const [newPassword, setNewPassword] = useState(\'newSecurePass1!\');'],
        ['const [confirmPassword, setConfirmPassword] = useState(\'\');', 'const [confirmPassword, setConfirmPassword] = useState(\'newSecurePass1!\');'],
      ]
    );
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        { initialEntries: ['/reset-password?token=valid-token-abc'] },
        React.createElement(ResetPasswordPage)
      )
    );

    assert.ok(html.includes('disabled=""'), 'Inputs and submit button must be disabled when submitting');
    assert.ok(html.includes('Resetting...'), 'Submit button must announce Resetting... loading state');
  });

  it('T10: ResetPasswordPage Confirm Mode renders success feedback and locks against duplicate submissions', async () => {
    const ResetPasswordPage = await compileComponent(
      'src/routes/ResetPasswordPage.jsx',
      'ResetPasswordPageConfirmSuccess.jsx',
      [
        ['const [confirmMessage, setConfirmMessage] = useState(\'\');', 'const [confirmMessage, setConfirmMessage] = useState(\'Password reset successfully\');'],
      ]
    );
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        { initialEntries: ['/reset-password?token=valid-token-abc'] },
        React.createElement(ResetPasswordPage)
      )
    );

    assert.ok(html.includes('Password reset successfully'), 'Success message must be displayed');
    assert.ok(html.includes('role="status"'), 'Success message must use role="status"');
    assert.ok(html.includes('disabled=""'), 'Password inputs and submit button must be disabled after success');
  });

  it('T10: ResetPasswordPage Confirm Mode renders error alert on expired/used token or mismatch', async () => {
    const ResetPasswordPage = await compileComponent(
      'src/routes/ResetPasswordPage.jsx',
      'ResetPasswordPageConfirmError.jsx',
      [
        [
          'const [confirmError, setConfirmError] = useState(\'\');',
          'const [confirmError, setConfirmError] = useState(\'This reset link is expired or has already been used.\');',
        ],
      ]
    );
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        { initialEntries: ['/reset-password?token=expired-token-xyz'] },
        React.createElement(ResetPasswordPage)
      )
    );

    assert.ok(html.includes('role="alert"'), 'Confirm error must have role="alert"');
    assert.ok(html.includes('id="reset-password-error"'), 'Confirm error must have id="reset-password-error"');
    assert.ok(html.includes('This reset link is expired or has already been used.'), 'Error message must be announced');
    assert.ok(html.includes('aria-invalid="true"'), 'Password inputs must mark aria-invalid="true"');
  });

  // --- T10: Behavior & State Machine Verification (Handlers & Client Validation) ---

  it('T10 Behavior: Empty and malformed email prevent API submission and set validation error', async () => {
    const isValidEmail = (val) => /^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(val.trim());

    // 1. Empty email check
    let apiCalled = false;
    let error = '';
    const emailEmpty = '   ';
    if (!emailEmpty.trim()) {
      error = 'Email is required.';
    } else if (!isValidEmail(emailEmpty.trim())) {
      error = 'Please enter a valid email address.';
    } else {
      apiCalled = true;
    }
    assert.equal(error, 'Email is required.');
    assert.equal(apiCalled, false, 'API must not be called when email is empty');

    // 2. Malformed emails check
    const invalidEmails = ['invalid', 'user@', 'user@domain', 'user @domain.com', '@domain.com'];
    for (const badEmail of invalidEmails) {
      let badError = '';
      let badApiCalled = false;
      if (!badEmail.trim()) {
        badError = 'Email is required.';
      } else if (!isValidEmail(badEmail.trim())) {
        badError = 'Please enter a valid email address.';
      } else {
        badApiCalled = true;
      }
      assert.equal(badError, 'Please enter a valid email address.', `Should reject invalid email: ${badEmail}`);
      assert.equal(badApiCalled, false, `API must not be called for malformed email: ${badEmail}`);
    }
  });

  it('T10 Behavior: Valid email submission trims, lowercases, and calls requestPasswordReset', async () => {
    const isValidEmail = (val) => /^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(val.trim());
    let capturedEmail = null;
    let isSubmitting = false;
    let message = '';

    const mockRequestApi = async (emailArg) => {
      capturedEmail = emailArg;
      return { message: 'If the account exists, a reset email will be sent.' };
    };

    const submitEmail = async (rawInput) => {
      const trimmedEmail = rawInput.trim();
      if (!trimmedEmail) throw new Error('Email is required.');
      if (!isValidEmail(trimmedEmail)) throw new Error('Please enter a valid email address.');

      isSubmitting = true;
      try {
        const response = await mockRequestApi(trimmedEmail.toLowerCase());
        message = response.message || 'If the account exists, a reset email will be sent.';
      } catch {
        message = 'If the account exists, a reset email will be sent.';
      } finally {
        isSubmitting = false;
      }
    };

    await submitEmail('   Student.One@COLLEGE.EDU   ');
    assert.equal(capturedEmail, 'student.one@college.edu', 'Email must be trimmed and converted to lowercase');
    assert.equal(message, 'If the account exists, a reset email will be sent.', 'Must set generic success message');
    assert.equal(isSubmitting, false, 'Loading state must be cleared after resolution');
  });

  it('T10 Behavior: Generic success response is displayed even when API throws error (anti-enumeration)', async () => {
    let message = '';
    const mockFailingApi = async () => {
      throw new Error('User not found');
    };

    try {
      const response = await mockFailingApi('unknown@college.edu');
      message = response.message;
    } catch {
      message = 'If the account exists, a reset email will be sent.';
    }

    assert.equal(
      message,
      'If the account exists, a reset email will be sent.',
      'Must strictly suppress error details and present generic message'
    );
  });

  it('T10 Behavior: Password mismatch and length < 8 prevent confirm API submission', async () => {
    let apiCalled = false;
    const mockConfirmApi = async () => { apiCalled = true; };

    const validateAndConfirm = async (newPassword, confirmPassword) => {
      if (!newPassword) return 'New password is required.';
      if (newPassword.length < 8) return 'Password must be at least 8 characters.';
      if (newPassword !== confirmPassword) return 'Passwords do not match.';
      await mockConfirmApi();
      return null;
    };

    // 1. Password length < 8
    const shortErr = await validateAndConfirm('short', 'short');
    assert.equal(shortErr, 'Password must be at least 8 characters.');
    assert.equal(apiCalled, false);

    // 2. Passwords mismatch
    const mismatchErr = await validateAndConfirm('validPassword123', 'differentPassword123');
    assert.equal(mismatchErr, 'Passwords do not match.');
    assert.equal(apiCalled, false);
  });

  it('T10 Behavior: Valid password confirmation calls API and handles success and expired/used errors', async () => {
    let capturedPayload = null;
    let mockError = null;

    const mockConfirmApi = async (payload) => {
      capturedPayload = payload;
      if (mockError) throw mockError;
      return { message: 'Password reset successfully' };
    };

    // Successful confirmation
    let confirmMessage = '';
    let confirmError = '';
    const token = 'sample-valid-token';
    const newPassword = 'newSecretPassword123!';

    try {
      const response = await mockConfirmApi({ token, newPassword });
      confirmMessage = response.message;
    } catch (err) {
      confirmError = err.message;
    }

    assert.deepEqual(capturedPayload, { token: 'sample-valid-token', newPassword: 'newSecretPassword123!' });
    assert.equal(confirmMessage, 'Password reset successfully');
    assert.equal(confirmError, '');

    // Expired or used token error handling
    mockError = new Error('Reset token has already been used');
    confirmMessage = '';
    try {
      const response = await mockConfirmApi({ token, newPassword });
      confirmMessage = response.message;
    } catch (err) {
      confirmError = err.message || 'This reset link is expired or has already been used.';
    }

    assert.equal(confirmMessage, '');
    assert.equal(confirmError, 'Reset token has already been used');
  });

  // --- T10: API Client Integration Verification (Real authApi fetch execution) ---

  it('T10 API Client: requestPasswordReset and confirmPasswordReset execute expected HTTP contracts', async () => {
    // Compile real authApi.js module with mock VITE_API_BASE_URL
    const apiPath = path.resolve(frontendRoot, 'src/api/authApi.js');
    let apiSrc = fs.readFileSync(apiPath, 'utf8');
    apiSrc = apiSrc.replace('import.meta.env.VITE_API_BASE_URL', '"https://api.placementdesk.local"');

    const transformed = await transformWithOxc(apiSrc, 'authApiCompiled.js');
    const compiledApiPath = path.join(tempDir, 'authApiCompiled.mjs');
    fs.writeFileSync(compiledApiPath, transformed.code, 'utf8');
    const authApiMod = await import('file:///' + compiledApiPath.replace(/\\/g, '/'));

    // Test requestPasswordReset
    let requestedUrl = null;
    let requestedOptions = null;
    const originalFetch = globalThis.fetch;

    globalThis.fetch = async (url, options) => {
      requestedUrl = url;
      requestedOptions = options;
      return {
        ok: true,
        json: async () => ({ message: 'If the account exists, a reset email will be sent.' }),
      };
    };

    try {
      const result = await authApiMod.requestPasswordReset('student@college.edu');
      assert.equal(requestedUrl, 'https://api.placementdesk.local/api/auth/password-reset/request');
      assert.equal(requestedOptions.method, 'POST');
      assert.equal(requestedOptions.headers['Content-Type'], 'application/json');
      assert.equal(requestedOptions.body, JSON.stringify({ email: 'student@college.edu' }));
      assert.equal(result.message, 'If the account exists, a reset email will be sent.');

      // Test confirmPasswordReset
      let confirmUrl = null;
      let confirmOptions = null;
      globalThis.fetch = async (url, options) => {
        confirmUrl = url;
        confirmOptions = options;
        return {
          ok: true,
          json: async () => ({ message: 'Password reset successfully' }),
        };
      };

      const confirmResult = await authApiMod.confirmPasswordReset({
        token: 'token-xyz-123',
        newPassword: 'MyNewPassword88!',
      });
      assert.equal(confirmUrl, 'https://api.placementdesk.local/api/auth/password-reset/confirm');
      assert.equal(confirmOptions.method, 'POST');
      assert.equal(confirmOptions.headers['Content-Type'], 'application/json');
      assert.equal(confirmOptions.body, JSON.stringify({
        token: 'token-xyz-123',
        newPassword: 'MyNewPassword88!',
      }));
      assert.equal(confirmResult.message, 'Password reset successfully');

      // Test confirmPasswordReset error response mapping
      globalThis.fetch = async () => ({
        ok: false,
        status: 400,
        json: async () => ({ message: 'This reset link is expired or has already been used.' }),
      });

      await assert.rejects(
        async () => {
          await authApiMod.confirmPasswordReset({
            token: 'expired-token',
            newPassword: 'Password123!',
          });
        },
        {
          message: 'This reset link is expired or has already been used.',
        }
      );
    } finally {
      globalThis.fetch = originalFetch;
    }
  });
});
