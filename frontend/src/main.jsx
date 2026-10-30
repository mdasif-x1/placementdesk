import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import App from './App.jsx'

// T53: Auto-attach CSRF token to mutating requests for SPA session security
if (typeof window !== 'undefined' && window.fetch) {
  const originalFetch = window.fetch;
  const getXsrfCookie = () => {
    const match = document.cookie.match(/(^|;)\s*XSRF-TOKEN\s*=\s*([^;]+)/);
    return match ? decodeURIComponent(match[2]) : null;
  };

  window.fetch = async (input, init = {}) => {
    const method = (init.method || 'GET').toUpperCase();
    if (['POST', 'PUT', 'DELETE', 'PATCH'].includes(method)) {
      const token = getXsrfCookie();
      if (token) {
        const headers = new Headers(init.headers || {});
        if (!headers.has('X-XSRF-TOKEN')) {
          headers.set('X-XSRF-TOKEN', token);
        }
        init.headers = headers;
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
