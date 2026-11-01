import { defineConfig, devices } from '@playwright/test';
import fs from 'node:fs';

const frontendDir = fs.existsSync('frontend/package.json') ? './frontend' : '.';

export default defineConfig({
  testDir: './e2e',
  timeout: 30000,
  expect: {
    timeout: 5000,
  },
  fullyParallel: false,
  workers: 1,
  reporter: [
    ['list'],
    ['html', { outputFolder: 'playwright-report', open: 'never' }],
  ],
  use: {
    baseURL: 'http://localhost:5173',
    trace: 'on-first-retry',
    screenshot: 'only-on-failure',
    video: 'retain-on-failure',
    channel: 'chrome',
    headless: true,
  },
  projects: [
    {
      name: 'Desktop Chrome',
      use: {
        ...devices['Desktop Chrome'],
        viewport: { width: 1280, height: 720 },
      },
    },
    {
      name: 'Tablet Chrome',
      use: {
        viewport: { width: 768, height: 1024 },
        userAgent:
          'Mozilla/5.0 (iPad; CPU OS 16_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/16.0 Mobile/15E148 Safari/604.1',
      },
    },
  ],
  webServer: {
    command: 'node ./node_modules/vite/bin/vite.js',
    cwd: frontendDir,
    port: 5173,
    reuseExistingServer: !process.env.CI,
    timeout: 60000,
    env: {
      VITE_API_BASE_URL: 'http://localhost:8081',
    },
  },
});

