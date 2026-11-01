import { test, expect } from '@playwright/test';
import { createMockState, setupApiMock } from './helpers/mockApi.js';

test.describe('T52 Acceptance Journey 2: Drive to Placement Offer Workflow', () => {
  let state;

  test.beforeEach(async ({ page }) => {
    state = createMockState();
    // Auto-accept confirmation dialogs
    page.on('dialog', (dialog) => dialog.accept());

    // Default logged in as TPO Officer for operational journey
    state.currentUser = {
      id: 1,
      fullName: 'Campus TPO Officer',
      email: 'tpo@college.edu',
      role: 'TPO',
    };
    await setupApiMock(page, state);
  });

  test('Complete journey: TPO publish drive -> results -> schedule -> placement board -> offer', async ({ page }) => {
    // -------------------------------------------------------------------------
    // Step 1: TPO Publish Drive (/tpo/drive-drafts)
    // -------------------------------------------------------------------------
    await page.goto('/tpo/drive-drafts');
    await expect(page.locator('.tpo-drive-page')).toBeVisible();

    // Verify draft drive is listed
    const draftCard = page.locator('.tpo-drive-draft-card', {
      hasText: 'Microsoft Azure Systems Engineer',
    });
    await expect(draftCard).toBeVisible();

    // Click "Publish drive" action button
    const publishBtn = draftCard.locator('button.tpo-drive-draft-card__publish');
    await expect(publishBtn).toBeVisible();
    await publishBtn.click();

    // Confirm publication if confirmation modal is rendered
    const confirmModalBtn = page.locator('.tpo-drive-modal-content button:has-text("Yes, publish")');
    if (await confirmModalBtn.isVisible({ timeout: 2000 }).catch(() => false)) {
      await confirmModalBtn.click();
    }

    // State-based assertion: Notice appears
    await expect(page.locator('.tpo-drive-page__notice')).toBeVisible();

    // -------------------------------------------------------------------------
    // Step 2: Drive Rounds & Candidate Evaluation Results (/tpo/drives/501/rounds)
    // -------------------------------------------------------------------------
    await page.goto('/tpo/drives/501/rounds');
    await expect(page.locator('.tpo-rounds-page')).toBeVisible();

    // Select Round 1 from sequence list to view participants
    const roundCard = page.locator('.round-card', { hasText: 'Online Technical Assessment' });
    await expect(roundCard).toBeVisible();
    await roundCard.click();

    // Verify round participants table renders candidate with recorded outcome
    const participantRow = page.locator('tr', { hasText: 'Aarav Sharma' });
    await expect(participantRow).toBeVisible();
    await expect(participantRow).toContainText(/QUALIFIED|Qualified/);

    // -------------------------------------------------------------------------
    // Step 3: Scheduling Management & Allocations (/tpo/scheduling)
    // -------------------------------------------------------------------------
    await page.goto('/tpo/scheduling?tab=allocations&driveId=501&roundId=601');
    await expect(page.locator('.tpo-scheduling-page')).toBeVisible();

    // Verify confirmed interview allocation table has room & candidate
    const allocationRow = page.locator(
      'table[aria-label="Confirmed interview allocations"] tr',
      { hasText: 'Aarav Sharma' },
    );
    await expect(allocationRow).toBeVisible();
    await expect(allocationRow).toContainText('Tech Interview Suite A');

    // -------------------------------------------------------------------------
    // Step 4: Placement-Day Operations Board (/tpo/placement-day)
    // -------------------------------------------------------------------------
    await page.goto('/tpo/placement-day');
    await expect(page.locator('.placement-board-page')).toBeVisible();

    // State-based assertion: Operations board displays completed interview session
    const sessionCard = page.locator('.board-candidate-card', {
      hasText: 'Aarav Sharma',
    });
    await expect(sessionCard.first()).toBeVisible();
    await expect(page.locator('.board-column.completed')).toContainText('Aarav Sharma');

    // -------------------------------------------------------------------------
    // Step 5: Placement Offer Issuance (/tpo/offers)
    // -------------------------------------------------------------------------
    await page.goto('/tpo/offers');
    await expect(page.locator('.tpo-offers-page')).toBeVisible();

    // In Eligible Candidates table, find Aarav Sharma who cleared final round
    const candidateRow = page.locator('tr', { hasText: 'Aarav Sharma' });
    await expect(candidateRow).toBeVisible();

    // Click "Issue Offer"
    const issueBtn = candidateRow.locator('button', { hasText: /Issue Offer/i });
    await expect(issueBtn).toBeVisible();
    await issueBtn.click();

    // Fill Offer Details in Modal
    const offerModal = page.locator('.modal-overlay');
    await expect(offerModal).toBeVisible();
    await page.fill('#issue-role', 'Associate Cloud Solutions Engineer');
    await page.fill('#issue-comp', '18,00,000 INR');

    // Submit offer issuance
    const confirmIssueBtn = offerModal.locator('button.btn-primary-action');
    await confirmIssueBtn.click();

    // State-based assertion: Modal closes and offer is registered
    await expect(offerModal).not.toBeVisible();

    // Switch to Issued Offers tab to confirm offer record
    const offersTab = page.locator('button.tab-btn', { hasText: /Issued Offers/i });
    await expect(offersTab).toBeVisible();
    await offersTab.click();

    // Verify issued offer row appears in table
    const issuedRow = page.locator('tr', { hasText: 'Associate Cloud Solutions Engineer' });
    await expect(issuedRow).toBeVisible();
    await expect(issuedRow).toContainText(/Issued|ISSUED/i);
  });
});

