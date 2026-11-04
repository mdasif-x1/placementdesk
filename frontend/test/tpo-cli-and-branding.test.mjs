import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

describe('TPO CLI Workflow, Branding & Header Minimalism Verification', () => {
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  const projectRoot = path.resolve(frontendRoot, '..');

  it('scripts/create-tpo.ps1 exists and defines secure operator workflow', () => {
    const scriptPath = path.join(projectRoot, 'scripts/create-tpo.ps1');
    assert.ok(fs.existsSync(scriptPath), 'scripts/create-tpo.ps1 must exist');

    const content = fs.readFileSync(scriptPath, 'utf8');

    // Parameters
    assert.ok(content.includes('[string]$Email'), 'Must define $Email parameter');
    assert.ok(content.includes('[ValidateSet("local", "prod")]'), 'Must enforce local and prod environment set');

    // Secure password handling
    assert.ok(content.includes('Read-Host -AsSecureString'), 'Must collect password using Read-Host -AsSecureString');
    assert.ok(content.includes('Confirm TPO Password'), 'Must prompt for password confirmation');
    assert.ok(content.includes('Length -lt 12'), 'Must validate minimum 12 characters');
    assert.ok(content.includes('$PlainPassword -ne $PlainConfirm'), 'Must verify password match');

    // Spring Boot CLI Execution
    assert.ok(content.includes('--spring.main.web-application-type=none'), 'Must run with web-application-type=none');
    assert.ok(content.includes('bootstrap-tpo'), 'Must activate bootstrap-tpo profile');

    // Production safeguards against silent local fallback
    assert.ok(content.includes('SPRING_DATASOURCE_URL is not set in this session'), 'Must fail fast if SPRING_DATASOURCE_URL is missing in prod');
    assert.ok(content.includes('SPRING_DATASOURCE_USERNAME is not set in this session'), 'Must fail fast if SPRING_DATASOURCE_USERNAME is missing in prod');
    assert.ok(content.includes('SPRING_DATASOURCE_PASSWORD is not set in this session'), 'Must fail fast if SPRING_DATASOURCE_PASSWORD is missing in prod');

    // Environment hygiene in finally block
    assert.ok(content.includes('finally'), 'Must define finally block for cleanup');
    assert.ok(content.includes('Remove-Item Env:\\PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD'), 'Must clear password from environment');
  });

  it('AppShell branding displays Placement & Career Platform and eliminates Campus Management', () => {
    const appShellPath = path.join(frontendRoot, 'src/components/AppShell/AppShell.jsx');
    const content = fs.readFileSync(appShellPath, 'utf8');

    assert.ok(
      content.includes('roleTag="Placement & Career Platform"'),
      'Public header must display Placement & Career Platform descriptor'
    );
    assert.ok(
      !content.includes('roleTag="Campus Management"'),
      'Must eliminate inaccurate Campus Management wording'
    );
  });

  it('Header minimalism eliminates internal handbook task tags across pages', () => {
    const routesDir = path.join(frontendRoot, 'src/routes');

    // TpoPlacementBoardPage
    const boardContent = fs.readFileSync(path.join(routesDir, 'TpoPlacementBoardPage.jsx'), 'utf8');
    assert.ok(!boardContent.includes('(T42)'), 'TpoPlacementBoardPage must not contain internal task tag (T42)');
    assert.ok(boardContent.includes('Placement-Day Operations Board'), 'Must retain professional heading');

    // TpoFailedWorkQueuePage
    const failedContent = fs.readFileSync(path.join(routesDir, 'TpoFailedWorkQueuePage.jsx'), 'utf8');
    assert.ok(!failedContent.includes('(T44)'), 'TpoFailedWorkQueuePage must not contain internal task tag (T44)');
    assert.ok(failedContent.includes('Scheduling Reliability & Failed-Work Review'), 'Must retain professional heading');

    // StudentSchedulePage
    const schedContent = fs.readFileSync(path.join(routesDir, 'StudentSchedulePage.jsx'), 'utf8');
    assert.ok(schedContent.includes('Asia/Kolkata campus time'), 'Must keep operational timezone');
    assert.ok(
      !schedContent.includes('Published interview slots and venue details for your drive applications (Asia/Kolkata'),
      'Must eliminate redundant description sentence'
    );
  });

  it('Dashboard renders concise profile reminder instead of verbose warning', () => {
    const dashContent = fs.readFileSync(path.join(frontendRoot, 'src/routes/Dashboard.jsx'), 'utf8');
    assert.ok(dashContent.includes('Profile incomplete'), 'Must display concise Profile incomplete header');
    assert.ok(dashContent.includes('Complete your profile to apply for drives.'), 'Must display concise action copy');
    assert.ok(dashContent.includes('Complete profile'), 'Button must state Complete profile');
    assert.ok(
      !dashContent.includes('Profile Incomplete — Placement Registration Incomplete'),
      'Must remove verbose heading'
    );
  });

  it('docs/manual-operations.md documents create-tpo.ps1 with security standards', () => {
    const docPath = path.join(projectRoot, 'docs/manual-operations.md');
    const content = fs.readFileSync(docPath, 'utf8');

    assert.ok(content.includes('scripts/create-tpo.ps1'), 'Must document create-tpo.ps1');
    assert.ok(content.includes('-Environment local'), 'Must document local execution example');
    assert.ok(content.includes('-Environment prod'), 'Must document production execution example');
    assert.ok(content.includes('Read-Host -AsSecureString'), 'Must document secure string collection');
  });
});
