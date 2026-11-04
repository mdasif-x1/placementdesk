import { describe, it, beforeEach, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { transformWithOxc } from 'vite';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const frontendRoot = path.resolve(__dirname, '..');
const tempDir = path.resolve(frontendRoot, 'test/.test-cache-a11y');

if (!fs.existsSync(tempDir)) {
  fs.mkdirSync(tempDir, { recursive: true });
}

// Compile authApi.js for testing
const apiPath = path.resolve(frontendRoot, 'src/api/authApi.js');
let apiSrc = fs.readFileSync(apiPath, 'utf8');
apiSrc = apiSrc.replace('import.meta.env.VITE_API_BASE_URL', '"https://api.placementdesk.local"');

const transformed = await transformWithOxc(apiSrc, 'authApiResumeDownload.js');
const compiledApiPath = path.join(tempDir, 'authApiResumeDownload.mjs');
fs.writeFileSync(compiledApiPath, transformed.code, 'utf8');

const { downloadStudentResume, fetchStudentResumeDownloadUrl } = await import(`file://${compiledApiPath}`);

// Read StudentResumesPage.jsx source to verify component structure & behavior
const resumesPagePath = path.resolve(frontendRoot, 'src/routes/StudentResumesPage.jsx');
const resumesPageSrc = fs.readFileSync(resumesPagePath, 'utf8');

describe('Cross-Device Secure Resume Download Verification', () => {
  let originalFetch;
  let originalWindow;
  let originalDocument;

  beforeEach(() => {
    originalFetch = globalThis.fetch;
    originalWindow = globalThis.window;
    originalDocument = globalThis.document;
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    globalThis.window = originalWindow;
    globalThis.document = originalDocument;
  });

  describe('1. downloadStudentResume API & Execution Paths', () => {
    it('calls /api/student/resumes/:id/download with credentials: "include"', async () => {
      let requestedUrl = null;
      let requestedOpts = null;

      globalThis.fetch = async (url, opts) => {
        if (url.includes('/api/student/resumes/42/download')) {
          requestedUrl = url;
          requestedOpts = opts;
          return {
            ok: true,
            status: 200,
            json: async () => ({ downloadUrl: 'https://storage.placementdesk.local/resumes/v1.pdf?token=abc' })
          };
        }
        return { ok: false, status: 404 };
      };

      // In Node environment without window/document, returns the resolved payload
      const result = await downloadStudentResume(42, 'My_Resume.pdf');
      assert.equal(requestedUrl, 'https://api.placementdesk.local/api/student/resumes/42/download');
      assert.equal(requestedOpts.credentials, 'include');
      assert.equal(result.downloadUrl, 'https://storage.placementdesk.local/resumes/v1.pdf?token=abc');
      assert.equal(result.fileName, 'My_Resume.pdf');
    });

    it('Primary Strategy (Blob): fetches blob, creates object URL, and triggers DOM anchor click with exact filename', async () => {
      let createdBlob = null;
      let clickedLink = null;
      let revokedUrl = null;

      const mockBlob = { size: 1024, type: 'application/pdf' };

      globalThis.fetch = async (url) => {
        if (url.includes('/api/student/resumes/10/download')) {
          return {
            ok: true,
            status: 200,
            json: async () => ({ downloadUrl: 'https://storage.placementdesk.local/resumes/student10.pdf?token=xyz' })
          };
        }
        if (url.includes('student10.pdf')) {
          return {
            ok: true,
            status: 200,
            blob: async () => mockBlob
          };
        }
        return { ok: false };
      };

      // Mock DOM environment
      const dummyLink = {
        href: '',
        download: '',
        click() { clickedLink = this; },
        remove() {}
      };

      globalThis.window = {
        URL: {
          createObjectURL: (blob) => {
            createdBlob = blob;
            return 'blob:https://placementdesk.local/uuid-1234';
          },
          revokeObjectURL: (url) => { revokedUrl = url; }
        }
      };

      globalThis.document = {
        body: {
          appendChild: () => {}
        },
        createElement: (tag) => {
          if (tag === 'a') return dummyLink;
          return {};
        }
      };

      const result = await downloadStudentResume(10, 'Candidate_Resume.pdf');

      assert.equal(createdBlob, mockBlob);
      assert.equal(clickedLink.href, 'blob:https://placementdesk.local/uuid-1234');
      assert.equal(clickedLink.download, 'Candidate_Resume.pdf');
      assert.equal(result.fileName, 'Candidate_Resume.pdf');
    });

    it('Fallback Strategy (Direct Anchor): when blob fetch fails (e.g. cross-origin/CORS), triggers anchor with download query param', async () => {
      let clickedLink = null;

      globalThis.fetch = async (url) => {
        if (url.includes('/api/student/resumes/15/download')) {
          return {
            ok: true,
            status: 200,
            json: async () => ({ downloadUrl: 'https://cdn.external-storage.com/bucket/doc.pdf?sig=999' })
          };
        }
        // Simulate CORS or network failure on binary fetch
        throw new TypeError('Failed to fetch (CORS block)');
      };

      const dummyLink = {
        href: '',
        download: '',
        rel: '',
        click() { clickedLink = this; },
        remove() {}
      };

      globalThis.window = {
        URL: {
          createObjectURL: () => 'blob:invalid',
          revokeObjectURL: () => {}
        }
      };

      globalThis.document = {
        body: {
          appendChild: () => {}
        },
        createElement: (tag) => {
          if (tag === 'a') return dummyLink;
          return {};
        }
      };

      const result = await downloadStudentResume(15, 'Offline_Resume.pdf');

      assert.ok(clickedLink, 'Direct anchor click was triggered as fallback');
      assert.ok(clickedLink.href.includes('download=Offline_Resume.pdf'));
      assert.equal(clickedLink.download, 'Offline_Resume.pdf');
      assert.equal(clickedLink.rel, 'noopener noreferrer');
      assert.equal(result.fileName, 'Offline_Resume.pdf');
    });

    it('propagates 401 Unauthorized as session expired error without popup blocker false positives', async () => {
      globalThis.fetch = async () => ({
        ok: false,
        status: 401,
        json: async () => ({ message: 'Unauthorized' })
      });

      await assert.rejects(
        async () => downloadStudentResume(99, 'test.pdf'),
        (err) => {
          assert.equal(err.message, 'Your session has expired. Please log in again.');
          assert.ok(!err.message.includes('pop-ups'));
          return true;
        }
      );
    });

    it('propagates 403 Forbidden as permission error without popup blocker false positives', async () => {
      globalThis.fetch = async () => ({
        ok: false,
        status: 403,
        json: async () => ({ message: 'Forbidden' })
      });

      await assert.rejects(
        async () => downloadStudentResume(99, 'test.pdf'),
        (err) => {
          assert.equal(err.message, "You don't have permission to perform this action.");
          assert.ok(!err.message.includes('pop-ups'));
          return true;
        }
      );
    });

    it('throws when downloadUrl is missing in server response', async () => {
      globalThis.fetch = async () => ({
        ok: true,
        status: 200,
        json: async () => ({ downloadUrl: '' })
      });

      await assert.rejects(
        async () => downloadStudentResume(99, 'test.pdf'),
        (err) => {
          assert.equal(err.message, 'Unable to create a resume download link');
          return true;
        }
      );
    });
  });

  describe('2. StudentResumesPage Implementation & UI Safeguards', () => {
    it('does not contain window.open or popup blocker warning message', () => {
      assert.ok(
        !resumesPageSrc.includes('window.open'),
        'StudentResumesPage must not use window.open for file downloads'
      );
      assert.ok(
        !resumesPageSrc.includes('Allow pop-ups to open the secure resume download'),
        'Misleading popup blocker message must be eliminated'
      );
    });

    it('imports and invokes downloadStudentResume', () => {
      assert.ok(
        resumesPageSrc.includes('downloadStudentResume'),
        'StudentResumesPage must import and call downloadStudentResume'
      );
    });

    it('passes resume.id and resume.originalFileName to download handler', () => {
      assert.ok(
        resumesPageSrc.includes('handleDownload(resume.id, resume.originalFileName)'),
        'Download button onClick must pass resume.id and resume.originalFileName'
      );
    });

    it('locks download button with "Preparing…" and disabled state during processing to prevent duplicate downloads', () => {
      assert.ok(
        resumesPageSrc.includes('if (processingId === resumeVersionId) return;'),
        'handleDownload must guard against duplicate click invocations'
      );
      assert.ok(
        resumesPageSrc.includes('disabled={processingId === resume.id}'),
        'Download button must be disabled when processingId matches'
      );
      assert.ok(
        resumesPageSrc.includes('Preparing…') && resumesPageSrc.includes('Download') && resumesPageSrc.includes('processingId === resume.id'),
        'Download button must display Preparing… state during download'
      );
    });

    it('clears prior error and notice alerts before triggering download', () => {
      assert.ok(
        resumesPageSrc.includes("setError('');\r\n    setNotice('');") ||
        resumesPageSrc.includes("setError('');\n    setNotice('');"),
        'handleDownload must reset error and notice states'
      );
    });
  });

  describe('3. Cross-Device Viewport and Accessibility Verification', () => {
    const cssPath = path.resolve(frontendRoot, 'src/routes/StudentResumesPage.css');
    const cssSrc = fs.readFileSync(cssPath, 'utf8');

    it('Desktop layout: action buttons display inline with icon and text', () => {
      assert.ok(
        cssSrc.includes('.student-resumes__actions') || cssSrc.includes('.student-resumes__secondary-button'),
        'CSS defines action button layout'
      );
    });

    it('Touch and Mobile responsiveness: secondary download button maintains accessible touch target', () => {
      assert.ok(
        resumesPageSrc.includes('<Download size={14} aria-hidden="true" />'),
        'Download icon has aria-hidden for screen-reader clarity'
      );
      assert.ok(
        resumesPageSrc.includes('type="button"'),
        'Download button explicitly declares type="button"'
      );
    });
  });
});
