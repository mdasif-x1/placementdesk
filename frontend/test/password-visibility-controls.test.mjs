import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { MemoryRouter } from 'react-router-dom';
import { transformWithOxc } from 'vite';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

describe('Password Visibility Controls & Toggle Architecture Verification', () => {
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-pwd');

  async function compileComponent(relPath, baseName) {
    if (!fs.existsSync(tempDir)) {
      fs.mkdirSync(tempDir, { recursive: true });
    }
    const fullPath = path.resolve(frontendRoot, relPath);
    let src = fs.readFileSync(fullPath, 'utf8');
    src = src.replace(/import\s+['"][^'"]+\.css['"];?/g, '// css omitted');
    src = src.replace(/from\s+['"]\.\.\/api\/authApi['"];?/g, "from '../helpers/mockAuthApi.mjs';");
    src = src.replace(/from\s+['"]\.\.\/\.\.\/api\/authApi['"];?/g, "from '../../test/helpers/mockAuthApi.mjs';");

    const transformed = await transformWithOxc(src, baseName);
    const compiledPath = path.join(tempDir, baseName.replace(/\.jsx$/, '.mjs'));
    fs.writeFileSync(compiledPath, transformed.code, 'utf8');
    return import('file:///' + compiledPath.replace(/\\/g, '/')).then((m) => m.default);
  }

  it('LoginForm renders eye visibility toggle button with accessible aria attributes', async () => {
    const LoginForm = await compileComponent('src/components/LoginForm/LoginForm.jsx', 'LoginFormPwd.jsx');
    const html = renderToString(
      React.createElement(MemoryRouter, null, React.createElement(LoginForm, { onLoginSuccess: () => {} }))
    );

    assert.ok(html.includes('login-form__password-wrapper'), 'Password input must be in wrapper container');
    assert.ok(html.includes('login-form__password-toggle'), 'Must render toggle button');
    assert.ok(html.includes('type="password"'), 'Default input type must be password');
    assert.ok(html.includes('type="button"'), 'Toggle button must be type="button" to prevent form submission');
    assert.ok(html.includes('aria-label="Show password"'), 'Must have accessible Show password label');
    assert.ok(html.includes('aria-pressed="false"'), 'Must report aria-pressed state');
  });

  it('RegisterForm renders eye visibility toggle button with accessible aria attributes', async () => {
    const RegisterForm = await compileComponent('src/components/RegisterForm/RegisterForm.jsx', 'RegisterFormPwd.jsx');
    const html = renderToString(
      React.createElement(MemoryRouter, null, React.createElement(RegisterForm))
    );

    assert.ok(html.includes('register-form__password-wrapper'), 'Password input must be in wrapper container');
    assert.ok(html.includes('register-form__password-toggle'), 'Must render toggle button');
    assert.ok(html.includes('type="password"'), 'Default input type must be password');
    assert.ok(html.includes('type="button"'), 'Toggle button must be type="button" to prevent form submission');
    assert.ok(html.includes('aria-label="Show password"'), 'Must have accessible Show password label');
    assert.ok(html.includes('aria-pressed="false"'), 'Must report aria-pressed state');
  });

  it('ResetPasswordPage renders independent eye visibility toggles for new and confirm passwords', async () => {
    const ResetPasswordPage = await compileComponent('src/routes/ResetPasswordPage.jsx', 'ResetPasswordPagePwd.jsx');
    const html = renderToString(
      React.createElement(
        MemoryRouter,
        { initialEntries: ['/reset-password?token=sample-reset-token'] },
        React.createElement(ResetPasswordPage)
      )
    );

    assert.ok(html.includes('reset-password-form__password-wrapper'), 'Must render password wrapper containers');
    assert.ok(html.includes('reset-password-form__password-toggle'), 'Must render toggle buttons');

    // Count toggle buttons
    const toggleMatches = html.match(/reset-password-form__password-toggle/g);
    assert.equal(toggleMatches?.length, 2, 'Must render two independent toggle buttons for new & confirm password');

    // Both default to password
    assert.ok(html.includes('id="new-password"'), 'Must have new password input');
    assert.ok(html.includes('id="confirm-password"'), 'Must have confirm password input');
  });

  it('LoginForm.css enforces layout stability, box-sizing, and active transform locks', () => {
    const cssPath = path.resolve(frontendRoot, 'src/components/LoginForm/LoginForm.css');
    const css = fs.readFileSync(cssPath, 'utf8');

    assert.ok(css.includes('.login-form__password-wrapper {'), 'Must define password wrapper');
    assert.ok(css.includes('box-sizing: border-box;'), 'Must enforce border-box on layout elements');
    assert.ok(css.includes('padding-right: 44px;'), 'Must reserve right padding for eye button');
    assert.ok(css.includes('transform: translateY(-50%);'), 'Must center vertically with translateY(-50%)');
    assert.ok(css.includes('.login-form__password-toggle:active'), 'Must define active state');
    assert.ok(css.includes('::-ms-reveal'), 'Must suppress Edge native reveal icon');
    assert.ok(css.includes('pointer-events: none;'), 'SVG must ignore pointer events to avoid click interception');
    assert.ok(css.includes('prefers-reduced-motion'), 'Must support prefers-reduced-motion');
  });

  it('RegisterForm.css isolates submit button from password toggle and locks geometry', () => {
    const cssPath = path.resolve(frontendRoot, 'src/components/RegisterForm/RegisterForm.css');
    const css = fs.readFileSync(cssPath, 'utf8');

    assert.ok(
      css.includes('.register-form button:not(.register-form__password-toggle)'),
      'Must exclude toggle button from general button styles to prevent margin/height contamination'
    );
    assert.ok(css.includes('.register-form__password-wrapper {'), 'Must define password wrapper');
    assert.ok(css.includes('box-sizing: border-box;'), 'Must enforce border-box on layout elements');
    assert.ok(css.includes('padding-right: 44px;'), 'Must reserve right padding for eye button');
    assert.ok(css.includes('right: 8px;'), 'Must anchor toggle cleanly inside input');
    assert.ok(css.includes('transform: translateY(-50%);'), 'Must center vertically with translateY(-50%)');
    assert.ok(css.includes('.register-form__password-toggle:active'), 'Must define active state with transform lock');
    assert.ok(css.includes('::-ms-reveal'), 'Must suppress Edge native reveal icon');
    assert.ok(css.includes('pointer-events: none;'), 'SVG must ignore pointer events to avoid click interception');
    assert.ok(css.includes('prefers-reduced-motion'), 'Must support prefers-reduced-motion');
  });
});
