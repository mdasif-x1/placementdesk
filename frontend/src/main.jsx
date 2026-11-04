import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import App from './App.jsx'

// T53 / T56: Auto-attach CSRF token and include credentials for PlacementDesk API requests
if (typeof window !== 'undefined' && window.fetch) {
  const originalFetch = window.fetch;
  let cachedCsrfToken = null;
  let csrfInFlightPromise = null;

  const getXsrfCookie = () => {
    const match = document.cookie.match(/(^|;)\s*XSRF-TOKEN\s*=\s*([^;]+)/);
    return match ? decodeURIComponent(match[2]) : null;
  };

  const getApiBase = () => {
    return (import.meta.env.VITE_API_BASE_URL || '').replace(/\/$/, '');
  };

  const fetchCsrfTokenFromServer = async () => {
    if (cachedCsrfToken) return cachedCsrfToken;
    if (csrfInFlightPromise) return csrfInFlightPromise;

    csrfInFlightPromise = (async () => {
      try {
        const apiBase = getApiBase();
        const res = await originalFetch(`${apiBase}/api/auth/csrf`, {
          credentials: 'include',
        });
        if (res.ok) {
          const body = await res.json().catch(() => ({}));
          if (body && body.token) {
            cachedCsrfToken = body.token;
            return cachedCsrfToken;
          }
        }
      } catch {
        // Fall back gracefully
      } finally {
        csrfInFlightPromise = null;
      }
      return null;
    })();

    return csrfInFlightPromise;
  };

  const isApiRequest = (url) => {
    if (!url) return false;
    const urlString = typeof url === 'string' ? url : (url.url || '');
    if (urlString.startsWith('/api/') || urlString === '/api') {
      return true;
    }
    const apiBase = getApiBase();
    if (apiBase && urlString.startsWith(apiBase)) {
      return true;
    }
    return false;
  };

  window.fetch = async (input, init = {}) => {
    const url = typeof input === 'string' ? input : (input && input.url ? input.url : '');

    if (isApiRequest(url)) {
      // Ensure cross-origin credentials (cookies) are sent for hosted environment
      if (!init.credentials) {
        init.credentials = 'include';
      }

      const method = (init.method || (input instanceof Request ? input.method : 'GET')).toUpperCase();
      const isMutation = ['POST', 'PUT', 'DELETE', 'PATCH'].includes(method);
      const isCsrfEndpoint = typeof url === 'string' && url.includes('/api/auth/csrf');

      if (isMutation && !isCsrfEndpoint) {
        let token = getXsrfCookie();
        if (!token) {
          token = cachedCsrfToken || await fetchCsrfTokenFromServer();
        }
        if (token) {
          const headers = new Headers(init.headers || (input instanceof Request ? input.headers : {}));
          if (!headers.has('X-XSRF-TOKEN')) {
            headers.set('X-XSRF-TOKEN', token);
          }
          init.headers = headers;
        }
      }

      try {
        const response = await originalFetch(input, init);
        if (response.status === 403 && isMutation) {
          cachedCsrfToken = null;
        }
        return response;
      } catch (networkError) {
        // Standardize network failure error for user-facing display
        const friendlyError = new Error('Unable to connect to the server. Please check your internet connection and try again.');
        friendlyError.cause = networkError;
        throw friendlyError;
      }
    }

    return originalFetch(input, init);
  };
}

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
