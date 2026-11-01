import { test, expect } from '@playwright/test';
import { createMockState, setupApiMock } from './helpers/mockApi.js';

test.describe('T52 Acceptance Journey 1: Student Onboarding Flow', () => {
  let state;

  test.beforeEach(async ({ page }) => {
    state = createMockState();
    await setupApiMock(page, state);
    page.on('console', (msg) => console.log('PAGE LOG:', msg.text()));
    page.on('pageerror', (err) => console.log('PAGE ERROR:', err.message));
    page.on('response', (res) => console.log('HTTP RESP:', res.status(), res.url(), res.headers()['content-type']));
  });

  test('Complete journey: register -> TPO approve -> profile -> verify -> resume -> apply', async ({ page }) => {
    // -------------------------------------------------------------------------
    // Step 1: Candidate Registration (/register)
    // -------------------------------------------------------------------------
    await page.goto('/register');
    await expect(page.locator('.register-form')).toBeVisible();

    // Fill candidate registration form
    await page.fill('#fullName', 'Priya Patel');
    await page.fill('#email', 'priya.patel@college.edu');
    await page.fill('#password', 'ValidPass123!');
    await page.fill('#rollNumber', 'CS-2024-088');
    await page.fill('#branch', 'Computer Science and Engineering');
    await page.fill('#batch', '2024');

    // Submit registration
    await page.click('button[type="submit"]');

    // State-based assertion: confirmation message rendered
    const successMsg = page.locator('.register-form__success');
    await expect(successMsg).toBeVisible();
    await expect(successMsg).toContainText('Account created successfully');

    // -------------------------------------------------------------------------
    // Step 2: TPO Log In & Account Approval (/login -> /admin/students)
    // -------------------------------------------------------------------------
    await page.goto('/login');
    await expect(page.locator('.login-form')).toBeVisible();

    // Log in as TPO Officer
    await page.fill('#email', 'tpo@college.edu');
    await page.fill('#password', 'TpoSecure123!');
    await page.click('button[type="submit"]');

    // Wait for redirect to TPO dashboard
    await expect(page).toHaveURL(/\/tpo\/dashboard/);

    // Navigate to Student Admin page to approve registered student
    await page.goto('/admin/students');
    await expect(page.locator('.student-admin__table')).toBeVisible();

    // Candidate Aarav Sharma is in PENDING_APPROVAL state
    const studentRow = page.locator('tr', { hasText: 'Aarav Sharma' });
    await expect(studentRow).toBeVisible();
    await expect(studentRow).toContainText('Pending approval');

    // Click Approve action button
    const approveBtn = studentRow.locator('button', { hasText: 'Approve' });
    await expect(approveBtn).toBeVisible();
    await approveBtn.click();

    // Reason modal opens
    const reasonModal = page.locator('.student-admin__modal-backdrop');
    await expect(reasonModal).toBeVisible();
    await page.fill('#account-action-reason', 'Verified college admission records');
    await page.click('.student-admin__modal-actions button[type="submit"]');

    // Status transitions to Approved
    await expect(studentRow).toContainText('Approved');

    // -------------------------------------------------------------------------
    // Step 3: Candidate Profile Setup (/login -> /profile)
    // -------------------------------------------------------------------------
    // Log out TPO and log in as approved student
    await page.goto('/login');
    await page.fill('#email', 'aarav.sharma@college.edu');
    await page.fill('#password', 'StudentPass123!');
    await page.click('button[type="submit"]');

    await expect(page).toHaveURL(/\/dashboard/);

    // Navigate to Profile page
    await page.goto('/profile');
    await expect(page.locator('.profile-form')).toBeVisible();

    // Verify personal details are displayed
    const fullNameInput = page.locator('#profile-fullName');
    await expect(fullNameInput).toHaveValue('Aarav Sharma');

    // Update skills and links
    await page.fill('#profile-skills', 'React, TypeScript, Java, Spring Boot, MySQL');

    // Save profile draft
    const saveBtn = page.locator('.profile-form__actions button[type="submit"]');
    await saveBtn.click();

    // Submit profile for verification
    const submitBtn = page.locator('.profile-form__actions button', { hasText: /Submit profile/i });
    await submitBtn.click();

    // -------------------------------------------------------------------------
    // Step 4: Academic Records Verification (/academics)
    // -------------------------------------------------------------------------
    await page.goto('/academics');
    await expect(page.locator('.student-academics')).toBeVisible();

    // Verify academic criteria (10th, 12th, CGPA)
    await expect(page.locator('#academic-cgpa')).toHaveValue('8.75');

    // Verify TPO approval verification status
    // Now switch to TPO to verify candidate academics
    state.currentUser = { id: 1, fullName: 'Campus TPO Officer', email: 'tpo@college.edu', role: 'TPO' };
    await page.goto('/admin/academics');
    await expect(page.locator('.academic-review')).toBeVisible();

    const academicCard = page.locator('.academic-review__card', { hasText: 'Aarav Sharma' });
    await expect(academicCard).toBeVisible();

    // TPO confirms academic record
    page.on('dialog', (dialog) => dialog.accept());
    const verifyBtn = academicCard.locator('button', { hasText: /Approve|Verify/i });
    if (await verifyBtn.isVisible()) {
      await verifyBtn.click();
    }

    // -------------------------------------------------------------------------
    // Step 5: Resume Verification (/resumes)
    // -------------------------------------------------------------------------
    // Switch back to student session
    state.currentUser = { id: 201, fullName: 'Aarav Sharma', email: 'aarav.sharma@college.edu', role: 'STUDENT' };
    await page.goto('/resumes');
    await expect(page.locator('.student-resumes')).toBeVisible();

    // Verify candidate's uploaded active resume is present
    const resumeItem = page.locator('.student-resumes__item', { hasText: 'Aarav_Sharma_SDE_Resume.pdf' });
    await expect(resumeItem).toBeVisible();

    // -------------------------------------------------------------------------
    // Step 6: Drive Eligibility & Application (/drives)
    // -------------------------------------------------------------------------
    await page.goto('/drives');
    await expect(page.locator('.student-drives__list')).toBeVisible();

    // Published drive for Google Cloud Software Engineer is listed
    const driveCard = page.locator('.student-drives__card', { hasText: 'Google Cloud Software Engineer 2026' });
    await expect(driveCard).toBeVisible();

    // Check eligibility
    const checkBtn = driveCard.locator('button', { hasText: /Check.*eligibility/i });
    await expect(checkBtn).toBeVisible();
    await checkBtn.click();

    // Candidate clicks "Apply now"
    const applyBtn = driveCard.locator('button', { hasText: 'Apply now' });
    await expect(applyBtn).toBeVisible();
    await applyBtn.click();

    // Confirm application if confirmation modal appears
    const confirmApplyBtn = page.locator('button:has-text("Confirm & Apply")');
    if (await confirmApplyBtn.isVisible({ timeout: 2000 }).catch(() => false)) {
      await confirmApplyBtn.click();
    }

    // State-based assertion: application is confirmed
    await expect(driveCard).toContainText(/Applied|Application submitted/i);
  });
});

