import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import App from './App.jsx'

// T53 / T56: Auto-attach CSRF token and include credentials for PlacementDesk API requests
if (typeof window !== 'undefined' && window.fetch) {
  const originalFetch = window.fetch;
  const getXsrfCookie = () => {
    const match = document.cookie.match(/(^|;)\s*XSRF-TOKEN\s*=\s*([^;]+)/);
    return match ? decodeURIComponent(match[2]) : null;
  };

  const isApiRequest = (url) => {
    if (!url) return false;
    const urlString = typeof url === 'string' ? url : (url.url || '');
    if (urlString.startsWith('/api/') || urlString === '/api') {
      return true;
    }
    const apiBase = import.meta.env.VITE_API_BASE_URL?.replace(/\/$/, '');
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
      if (['POST', 'PUT', 'DELETE', 'PATCH'].includes(method)) {
        const token = getXsrfCookie();
        if (token) {
          const headers = new Headers(init.headers || (input instanceof Request ? input.headers : {}));
          if (!headers.has('X-XSRF-TOKEN')) {
            headers.set('X-XSRF-TOKEN', token);
          }
          init.headers = headers;
        }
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
