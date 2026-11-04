import { describe, it, afterEach } from 'node:test';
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

// Compile real authApi.js module with mock VITE_API_BASE_URL
const apiPath = path.resolve(frontendRoot, 'src/api/authApi.js');
let apiSrc = fs.readFileSync(apiPath, 'utf8');
apiSrc = apiSrc.replace('import.meta.env.VITE_API_BASE_URL', '"https://api.placementdesk.local"');

const transformed = await transformWithOxc(apiSrc, 'authApiErrorHandling.js');
const compiledApiPath = path.join(tempDir, 'authApiErrorHandling.mjs');
fs.writeFileSync(compiledApiPath, transformed.code, 'utf8');
const { readResponse, uploadStudentResume, fetchCsrfToken } = await import('file:///' + compiledApiPath.replace(/\\/g, '/'));

describe('Resume Upload & Comprehensive Error Handling Verification', () => {

  describe('PART 3 & 4: HTTP Status Code & Error Mapping Standards in readResponse', () => {

    it('400 Bad Request: Returns backend validation message when specific', async () => {
      const response = new Response(JSON.stringify({
        status: 400,
        message: 'Password must be at least 8 characters',
      }), { status: 400 });

      await assert.rejects(
        async () => readResponse(response, 'Fallback error'),
        (err) => {
          assert.equal(err.message, 'Password must be at least 8 characters');
          assert.equal(err.status, 400);
          return true;
        }
      );
    });

    it('400 Bad Request: Replaces generic "Bad Request" phrase with user-friendly fallback', async () => {
      const response = new Response(JSON.stringify({
        status: 400,
        error: 'Bad Request',
      }), { status: 400 });

      await assert.rejects(
        async () => readResponse(response, 'Please review your registration details.'),
        (err) => {
          assert.equal(err.message, 'Please review your registration details.');
          assert.equal(err.status, 400);
          return true;
        }
      );
    });

    it('401 Unauthorized: Always maps to "Your session has expired. Please log in again."', async () => {
      const response = new Response(JSON.stringify({
        status: 401,
        error: 'Unauthorized',
      }), { status: 401 });

      await assert.rejects(
        async () => readResponse(response, 'Any fallback'),
        (err) => {
          assert.equal(err.message, 'Your session has expired. Please log in again.');
          assert.equal(err.status, 401);
          return true;
        }
      );
    });

    it('403 Forbidden: Replaces generic "Forbidden" / "Access Denied" with standard permission message', async () => {
      const response = new Response(JSON.stringify({
        status: 403,
        error: 'Forbidden',
        message: 'Access Denied',
      }), { status: 403 });

      await assert.rejects(
        async () => readResponse(response),
        (err) => {
          assert.equal(err.message, "You don't have permission to perform this action.");
          assert.equal(err.status, 403);
          return true;
        }
      );
    });

    it('403 Forbidden: Preserves specific authorization explanation if provided', async () => {
      const response = new Response(JSON.stringify({
        status: 403,
        message: 'Only verified students can submit applications to this drive.',
      }), { status: 403 });

      await assert.rejects(
        async () => readResponse(response),
        (err) => {
          assert.equal(err.message, 'Only verified students can submit applications to this drive.');
          assert.equal(err.status, 403);
          return true;
        }
      );
    });

    it('404 Not Found: Replaces generic "Not Found" with human-readable message', async () => {
      const response = new Response(JSON.stringify({
        status: 404,
        error: 'Not Found',
      }), { status: 404 });

      await assert.rejects(
        async () => readResponse(response),
        (err) => {
          assert.equal(err.message, 'The requested information could not be found.');
          assert.equal(err.status, 404);
          return true;
        }
      );
    });

    it('404 Not Found: Preserves specific resource message if provided', async () => {
      const response = new Response(JSON.stringify({
        status: 404,
        message: 'Selected company drive could not be found.',
      }), { status: 404 });

      await assert.rejects(
        async () => readResponse(response),
        (err) => {
          assert.equal(err.message, 'Selected company drive could not be found.');
          return true;
        }
      );
    });

    it('409 Conflict: Preserves contextual domain conflict message', async () => {
      const response = new Response(JSON.stringify({
        status: 409,
        message: 'You have already applied to this drive',
      }), { status: 409 });

      await assert.rejects(
        async () => readResponse(response),
        (err) => {
          assert.equal(err.message, 'You have already applied to this drive');
          assert.equal(err.status, 409);
          return true;
        }
      );
    });

    it('413 Payload Too Large: Returns "Your resume exceeds the maximum allowed file size."', async () => {
      const response = new Response(JSON.stringify({
        status: 413,
        error: 'Payload Too Large',
      }), { status: 413 });

      await assert.rejects(
        async () => readResponse(response),
        (err) => {
          assert.equal(err.message, 'Your resume exceeds the maximum allowed file size.');
          assert.equal(err.status, 413);
          return true;
        }
      );
    });

    it('415 Unsupported Media Type: Returns "This file format is not supported. Please upload a PDF file."', async () => {
      const response = new Response(JSON.stringify({
        status: 415,
        error: 'Unsupported Media Type',
      }), { status: 415 });

      await assert.rejects(
        async () => readResponse(response),
        (err) => {
          assert.equal(err.message, 'This file format is not supported. Please upload a PDF file.');
          assert.equal(err.status, 415);
          return true;
        }
      );
    });

    it('422 Unprocessable Entity: Returns contextual message or fallback', async () => {
      const response = new Response(JSON.stringify({
        status: 422,
        message: 'The academic year cannot be earlier than 2020.',
      }), { status: 422 });

      await assert.rejects(
        async () => readResponse(response),
        (err) => {
          assert.equal(err.message, 'The academic year cannot be earlier than 2020.');
          assert.equal(err.status, 422);
          return true;
        }
      );
    });

    it('500 Internal Server Error: Never exposes raw SQL, Hibernate, or Spring exception traces', async () => {
      const leaks = [
        'org.springframework.dao.DataIntegrityViolationException: could not execute statement',
        'java.lang.NullPointerException at com.placementdesk.service.StudentService.save',
        'SyntaxError in SQL query near select * from users',
        'HibernateException: Session is closed',
      ];

      for (const leak of leaks) {
        const response = new Response(JSON.stringify({
          status: 500,
          error: 'Internal Server Error',
          message: leak,
        }), { status: 500 });

        await assert.rejects(
          async () => readResponse(response),
          (err) => {
            assert.equal(err.message, 'Something went wrong on our side. Please try again later.');
            assert.ok(!err.message.includes('Exception'));
            assert.ok(!err.message.includes('SQL'));
            assert.ok(!err.message.includes('Hibernate'));
            assert.ok(!err.message.includes('com.placementdesk'));
            return true;
          }
        );
      }
    });

    it('500 Internal Server Error: Preserves safe human-readable server message if present', async () => {
      const response = new Response(JSON.stringify({
        status: 500,
        message: "We couldn't upload your resume right now. Please try again.",
      }), { status: 500 });

      await assert.rejects(
        async () => readResponse(response),
        (err) => {
          assert.equal(err.message, "We couldn't upload your resume right now. Please try again.");
          return true;
        }
      );
    });
  });

  describe('PART 1 & 4: Resume Upload Request & Error Handling Flow', () => {
    const originalFetch = globalThis.fetch;

    afterEach(() => {
      globalThis.fetch = originalFetch;
    });

    it('uploadStudentResume sends multipart form data with credentials: "include"', async () => {
      let capturedUrl = null;
      let capturedInit = null;

      globalThis.fetch = async (url, init) => {
        capturedUrl = url;
        capturedInit = init;
        return new Response(JSON.stringify({
          id: 42,
          versionNumber: 2,
          originalFileName: 'resume.pdf',
          active: true,
        }), { status: 200, headers: { 'Content-Type': 'application/json' } });
      };

      const mockFile = new Blob(['%PDF-1.4 sample resume'], { type: 'application/pdf' });
      mockFile.name = 'resume.pdf';

      const result = await uploadStudentResume(mockFile);

      assert.ok(capturedUrl.endsWith('/api/student/resumes'));
      assert.equal(capturedInit.method, 'POST');
      assert.equal(capturedInit.credentials, 'include');
      assert.ok(capturedInit.body instanceof FormData);
      assert.equal(result.id, 42);
      assert.equal(result.versionNumber, 2);
    });

    it('uploadStudentResume maps 413 Payload Too Large to "Your resume exceeds the maximum allowed file size."', async () => {
      globalThis.fetch = async () => {
        return new Response(JSON.stringify({
          status: 413,
          error: 'Payload Too Large',
        }), { status: 413 });
      };

      const mockFile = new Blob(['oversized'], { type: 'application/pdf' });

      await assert.rejects(
        async () => uploadStudentResume(mockFile),
        (err) => {
          assert.equal(err.message, 'Your resume exceeds the maximum allowed file size.');
          return true;
        }
      );
    });

    it('uploadStudentResume maps 403 Forbidden to "You don\'t have permission to perform this action."', async () => {
      globalThis.fetch = async () => {
        return new Response(JSON.stringify({
          status: 403,
          error: 'Forbidden',
        }), { status: 403 });
      };

      const mockFile = new Blob(['content'], { type: 'application/pdf' });

      await assert.rejects(
        async () => uploadStudentResume(mockFile),
        (err) => {
          assert.equal(err.message, "You don't have permission to perform this action.");
          return true;
        }
      );
    });

    it('uploadStudentResume maps 500 storage failure to "We couldn\'t upload your resume right now. Please try again."', async () => {
      globalThis.fetch = async () => {
        return new Response(JSON.stringify({
          status: 500,
          error: 'Internal Server Error',
        }), { status: 500 });
      };

      const mockFile = new Blob(['content'], { type: 'application/pdf' });

      await assert.rejects(
        async () => uploadStudentResume(mockFile),
        (err) => {
          assert.equal(err.message, "We couldn't upload your resume right now. Please try again.");
          return true;
        }
      );
    });
  });

  describe('PART 1: Cross-Origin CSRF Helper', () => {
    const originalFetch = globalThis.fetch;

    afterEach(() => {
      globalThis.fetch = originalFetch;
    });

    it('fetchCsrfToken requests /api/auth/csrf with credentials: "include"', async () => {
      let requestedUrl = null;
      let requestedInit = null;

      globalThis.fetch = async (url, init) => {
        requestedUrl = url;
        requestedInit = init;
        return new Response(JSON.stringify({
          token: 'csrf-secret-12345',
          headerName: 'X-XSRF-TOKEN',
          parameterName: '_csrf',
        }), { status: 200, headers: { 'Content-Type': 'application/json' } });
      };

      const tokenData = await fetchCsrfToken();

      assert.ok(requestedUrl.endsWith('/api/auth/csrf'));
      assert.equal(requestedInit.credentials, 'include');
      assert.equal(tokenData.token, 'csrf-secret-12345');
      assert.equal(tokenData.headerName, 'X-XSRF-TOKEN');
    });
  });
});
