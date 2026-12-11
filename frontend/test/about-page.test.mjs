import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { MemoryRouter } from 'react-router-dom';
import { transformWithOxc } from 'vite';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

describe('PlacementDesk — About & How It Works Page Verification', () => {
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-about');

  async function compileComponent(relPath, baseName, mockAuthUser = null) {
    if (!fs.existsSync(tempDir)) {
      fs.mkdirSync(tempDir, { recursive: true });
    }

    // Compile BrandLogo to .mjs in tempDir if not already compiled
    const brandLogoPath = path.join(tempDir, 'BrandLogo.mjs');
    if (!fs.existsSync(brandLogoPath)) {
      let logoSrc = fs.readFileSync(path.resolve(frontendRoot, 'src/components/Brand/BrandLogo.jsx'), 'utf8');
      logoSrc = logoSrc.replace(/import\s+['"][^'"]+\.css['"];?/g, '// css omitted');
      const transformedLogo = await transformWithOxc(logoSrc, 'BrandLogo.jsx');
      fs.writeFileSync(brandLogoPath, transformedLogo.code, 'utf8');
    }

    const fullPath = path.resolve(frontendRoot, relPath);
    let src = fs.readFileSync(fullPath, 'utf8');
    src = src.replace(/import\s+['"][^'"]+\.css['"];?/g, '// css omitted');
    src = src.replace(/from\s+['"]\.\.\/components\/Brand\/BrandLogo['"]/g, "from './BrandLogo.mjs'");
    src = src.replace(/import\s*{\s*useAuth\s*}\s*from\s*['"][^'"]+['"];?/g, `const useAuth = () => ({ user: ${JSON.stringify(mockAuthUser)}, logout: () => {} });`);

    const transformed = await transformWithOxc(src, baseName);
    const compiledPath = path.join(tempDir, baseName.replace(/\.jsx$/, '.mjs'));
    fs.writeFileSync(compiledPath, transformed.code, 'utf8');
    const mod = await import('file:///' + compiledPath.replace(/\\/g, '/'));
    return mod.default;
  }

  it('AboutPage renders hero without decorative eyebrows and renders public CTAs when unauthenticated', async () => {
    const AboutPage = await compileComponent('src/routes/AboutPage.jsx', 'AboutPagePublic.jsx', null);
    const html = renderToString(
      React.createElement(MemoryRouter, null, React.createElement(AboutPage))
    );

    assert.ok(html.includes('How PlacementDesk Works'), 'Hero title must be present');
    assert.strictEqual(html.includes('about-hero__badge'), false, 'Decorative hero eyebrow badge must be removed');
    assert.strictEqual(html.includes('about-section__tag'), false, 'Decorative section eyebrow tags must be removed');
    assert.ok(html.includes('Dedicated Workspaces for Students &amp; TPOs'), 'Updated workspace heading must be present');
    assert.ok(html.includes('Register as Student'), 'Public register CTA must be present');
    assert.ok(html.includes('Sign In to Your Account'), 'Public sign-in CTA must be present');
    assert.ok(html.includes('href="/register"'), 'Must link to /register');
    assert.ok(html.includes('href="/login"'), 'Must link to /login');
  });

  it('AboutPage renders student-specific dashboard CTA when authenticated as STUDENT', async () => {
    const studentUser = { fullName: 'Jane Doe', email: 'jane@example.com', role: 'STUDENT' };
    const AboutPage = await compileComponent('src/routes/AboutPage.jsx', 'AboutPageStudent.jsx', studentUser);
    const html = renderToString(
      React.createElement(MemoryRouter, null, React.createElement(AboutPage))
    );

    assert.ok(html.includes('Go to Student Dashboard'), 'Student dashboard CTA must be present');
    assert.ok(html.includes('Browse Available Drives'), 'Student drives CTA must be present');
    assert.ok(html.includes('href="/dashboard"'), 'Must link to /dashboard');
    assert.ok(html.includes('href="/drives"'), 'Must link to /drives');
  });

  it('AboutPage renders TPO-specific mission control CTA when authenticated as TPO', async () => {
    const tpoUser = { fullName: 'TPO Officer', email: 'tpo@kit.ac.in', role: 'TPO' };
    const AboutPage = await compileComponent('src/routes/AboutPage.jsx', 'AboutPageTpo.jsx', tpoUser);
    const html = renderToString(
      React.createElement(MemoryRouter, null, React.createElement(AboutPage))
    );

    assert.ok(html.includes('Go to TPO Workspace'), 'TPO workspace CTA must be present');
    assert.ok(html.includes('Manage Recruitment Drives'), 'TPO drives CTA must be present');
    assert.ok(html.includes('href="/tpo/dashboard"'), 'Must link to /tpo/dashboard');
    assert.ok(html.includes('href="/tpo/drive-drafts"'), 'Must link to /tpo/drive-drafts');
  });

  it('AboutPage documents the complete 6-stage campus recruitment journey', async () => {
    const AboutPage = await compileComponent('src/routes/AboutPage.jsx', 'AboutPageJourney.jsx', null);
    const html = renderToString(
      React.createElement(MemoryRouter, null, React.createElement(AboutPage))
    );

    assert.ok(html.includes('Profile &amp; Verification') || html.includes('Profile & Verification'), 'Stage 1 title present');
    assert.ok(html.includes('Drive Publishing'), 'Stage 2 title present');
    assert.ok(html.includes('Eligibility &amp; Application') || html.includes('Eligibility & Application'), 'Stage 3 title present');
    assert.ok(html.includes('Multi-Round Selection'), 'Stage 4 title present');
    assert.ok(html.includes('Interview Scheduling'), 'Stage 5 title present');
    assert.ok(html.includes('Offer Release &amp; Acceptance') || html.includes('Offer Release & Acceptance'), 'Stage 6 title present');
  });

  it('AboutPage details authentic Student and TPO capabilities without exaggerated claims', async () => {
    const AboutPage = await compileComponent('src/routes/AboutPage.jsx', 'AboutPageRoles.jsx', null);
    const html = renderToString(
      React.createElement(MemoryRouter, null, React.createElement(AboutPage))
    );

    // Student capabilities
    assert.ok(html.includes('4-Card Complete Profile'), 'Student 4-card profile detailed');
    assert.ok(html.includes('Dual Academic Verification'), 'Dual academic verification detailed');
    assert.ok(html.includes('Multi-Resume Vault'), 'Multi-resume vault detailed');
    assert.ok(html.includes('Criteria-Based Eligibility Validation') || html.includes('Eligibility Validation'), 'Eligibility validation detailed');
    assert.ok(html.includes('One-Click Applications'), 'One-click applications detailed');
    assert.ok(html.includes('Interview Schedules &amp; Venue Details') || html.includes('Interview Schedules'), 'Interview schedules detailed');
    assert.ok(html.includes('Formal Offer Management'), 'Formal offer management detailed');

    // TPO capabilities
    assert.ok(html.includes('Student &amp; Academic Approvals') || html.includes('Student & Academic Approvals'), 'TPO approvals detailed');
    assert.ok(html.includes('Company &amp; Drive Pipelines') || html.includes('Company & Drive Pipelines'), 'TPO pipelines detailed');
    assert.ok(html.includes('Applicant Screening &amp; Shortlisting') || html.includes('Applicant Screening & Shortlisting'), 'TPO screening detailed');
    assert.ok(html.includes('Clash-Free Interview Scheduling'), 'TPO scheduling detailed');
    assert.ok(html.includes('Placement-Day Operations Board'), 'Placement-day board detailed');
    assert.ok(html.includes('Offer Issuance &amp; Conversion Tracking') || html.includes('Offer Issuance & Conversion Tracking'), 'Offer issuance detailed');
    assert.ok(html.includes('Reliability Queue (Failed Work)'), 'Reliability queue detailed');
  });

  it('AboutPage presents the 4 core platform integrity pillars', async () => {
    const AboutPage = await compileComponent('src/routes/AboutPage.jsx', 'AboutPagePillars.jsx', null);
    const html = renderToString(
      React.createElement(MemoryRouter, null, React.createElement(AboutPage))
    );

    assert.ok(html.includes('Institution-Verified Academics') || html.includes('Tamper-Proof Academics'), 'Institution-verified academics pillar present');
    assert.ok(html.includes('Automated Eligibility Rules'), 'Automated eligibility rules pillar present');
    assert.ok(html.includes('Time-Zone Synchronized'), 'Timezone synchronization pillar present');
    assert.ok(html.includes('Operational Resilience'), 'Operational resilience pillar present');
  });

  it('AboutPage contains structured FAQ addressing real candidate and TPO questions', async () => {
    const AboutPage = await compileComponent('src/routes/AboutPage.jsx', 'AboutPageFaq.jsx', null);
    const html = renderToString(
      React.createElement(MemoryRouter, null, React.createElement(AboutPage))
    );

    assert.ok(html.includes('How is candidate eligibility calculated'), 'Eligibility FAQ present');
    assert.ok(html.includes('What if my academic CGPA or backlog count is incorrect'), 'Correction FAQ present');
    assert.ok(html.includes('Can I upload multiple resumes'), 'Resume FAQ present');
    assert.ok(html.includes('How are interview rounds and schedules communicated'), 'Schedules FAQ present');
    assert.ok(html.includes('What happens when a company issues a placement offer'), 'Offers FAQ present');
    assert.ok(
      html.includes('How does PlacementDesk maintain operational reliability') ||
      html.includes('How does PlacementDesk guarantee reliability'),
      'Reliability FAQ present'
    );
  });

  it('AppShell public header integrates single intentional How It Works link without duplicates in forms', async () => {
    const appShellPath = path.resolve(frontendRoot, 'src/components/AppShell/AppShell.jsx');
    const appShellSrc = fs.readFileSync(appShellPath, 'utf8');
    assert.ok(appShellSrc.includes("navigate('/about')"), 'AppShell must navigate to /about');
    assert.ok(appShellSrc.includes('How It Works'), 'AppShell must have clear How It Works label');

    const loginPath = path.resolve(frontendRoot, 'src/components/LoginForm/LoginForm.jsx');
    const loginSrc = fs.readFileSync(loginPath, 'utf8');
    assert.strictEqual(loginSrc.includes('login-form__subfooter'), false, 'LoginForm must not duplicate How It Works link in subfooter');
    assert.ok(loginSrc.includes('to="/register"'), 'LoginForm must link to /register in footer');

    const regPath = path.resolve(frontendRoot, 'src/components/RegisterForm/RegisterForm.jsx');
    const regSrc = fs.readFileSync(regPath, 'utf8');
    assert.strictEqual(regSrc.includes('register-form__subfooter'), false, 'RegisterForm must not duplicate How It Works link in subfooter');
    assert.ok(regSrc.includes('to="/login"'), 'RegisterForm must link to /login in footer');
  });

  it('AppShell navigation items include How It Works for both STUDENT and TPO roles', () => {
    const appShellPath = path.resolve(frontendRoot, 'src/components/AppShell/AppShell.jsx');
    const appShellSrc = fs.readFileSync(appShellPath, 'utf8');

    assert.ok(appShellSrc.includes("path: '/about'"), 'AppShell must register /about path in nav items');
    assert.ok(appShellSrc.includes("label: 'How It Works'"), 'AppShell must label the nav item How It Works');
    assert.ok(appShellSrc.includes("roles: ['STUDENT', 'TPO']"), 'How It Works must be available to both roles');
    assert.ok(appShellSrc.includes('app-shell__public-nav'), 'AppShell public header must render public nav');
  });

  it('Dashboard renders dismissible guide introduction linking to /about', () => {
    const dashPath = path.resolve(frontendRoot, 'src/routes/Dashboard.jsx');
    const dashSrc = fs.readFileSync(dashPath, 'utf8');

    assert.ok(dashSrc.includes('student-dashboard__intro-banner'), 'Dashboard must define intro banner element');
    assert.ok(dashSrc.includes('New to PlacementDesk?'), 'Dashboard must display friendly guide prompt');
    assert.ok(dashSrc.includes('to="/about"'), 'Dashboard intro banner must link to /about');
    assert.ok(dashSrc.includes('placementdesk_dismiss_about_banner'), 'Dashboard must persist dismissal to localStorage');
  });
});
