import { defineConfig, devices } from '@playwright/test';

export default defineConfig({
  testDir: './e2e/tests',
  fullyParallel: true,
  reporter: 'list',
  use: { trace: 'retain-on-failure' },
  webServer: [
    {
      command: 'node e2e/servers/static-server.mjs site 4310',
      url: 'http://127.0.0.1:4310',
      reuseExistingServer: !process.env.CI,
    },
    {
      command: 'node e2e/servers/static-server.mjs sitter-web 4311',
      url: 'http://127.0.0.1:4311',
      reuseExistingServer: !process.env.CI,
    },
  ],
  projects: [
    {
      name: 'marketing-site',
      testMatch: /site\.spec\.ts/,
      use: { ...devices['Desktop Chrome'], baseURL: 'http://127.0.0.1:4310' },
    },
    {
      name: 'sitter-link',
      testMatch: /sitter\.spec\.ts/,
      use: { ...devices['Desktop Chrome'], baseURL: 'http://127.0.0.1:4311' },
    },
  ],
});
