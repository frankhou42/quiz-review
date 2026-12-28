import { defineConfig } from '@playwright/test'

export default defineConfig({
  testDir: 'tests',
  workers: 1, // the tests share one database
  forbidOnly: !!process.env.CI,
  timeout: 60_000,
  use: {
    baseURL: 'http://127.0.0.1:8072',
    viewport: { width: 1280, height: 900 },
    // The installed Chrome on a laptop, Playwright's own Chromium in CI.
    channel: process.env.CI ? undefined : 'chrome',
    trace: 'retain-on-failure',
  },
})
