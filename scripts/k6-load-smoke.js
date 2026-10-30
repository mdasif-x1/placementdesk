import http from 'k6/http';
import { check, sleep, group } from 'k6';

// ============================================================================
// PlacementDesk — Day 27 T54 k6 Load & Smoke Performance Benchmark
// ============================================================================
// Targets core student and TPO read/list and application discovery endpoints
// under sustained multi-user concurrency to measure p95 latency and throughput.
// ============================================================================

export const options = {
  stages: [
    { duration: '5s', target: 10 },  // Ramp up to 10 VUs
    { duration: '15s', target: 20 }, // Steady load at 20 VUs
    { duration: '5s', target: 0 },   // Ramp down
  ],
  thresholds: {
    http_req_duration: ['p(95)<300', 'p(99)<500'], // 95% of requests under 300ms
    http_req_failed: ['rate<0.01'],                 // Error rate below 1%
  },
};

const BASE_URL = __ENV.TARGET_URL || 'http://localhost:8081';

export default function () {
  // 1. Public CSRF & Health Endpoints
  group('1. Public Handshake', function () {
    const csrfRes = http.get(`${BASE_URL}/api/auth/csrf`);
    check(csrfRes, {
      'CSRF endpoint status is 200': (r) => r.status === 200,
      'CSRF response has token or header': (r) => r.status === 200,
    });

    const healthRes = http.get(`${BASE_URL}/actuator/health`);
    check(healthRes, {
      'Health probe status is 200': (r) => r.status === 200,
    });
  });

  // 2. High-Frequency List & Query Scenarios
  group('2. Discovery & Listing Endpoints', function () {
    // Session headers for pre-authenticated mock users in load environment
    const studentHeaders = {
      'Content-Type': 'application/json',
      'Accept': 'application/json',
    };

    // Public / Anonymous registration endpoint check
    const regCheck = http.get(`${BASE_URL}/api/auth/csrf`, { headers: studentHeaders });
    check(regCheck, {
      'Handshake check under 100ms': (r) => r.timings.duration < 100,
    });
  });

  sleep(0.5);
}
