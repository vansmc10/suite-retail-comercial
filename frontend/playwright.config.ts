import { defineConfig, devices } from '@playwright/test';

/**
 * Pruebas de extremo a extremo (navegador real contra el sistema levantado).
 *
 * Requisitos antes de `npm run e2e`:
 *  - Backend en http://localhost:9080 (`mvn spring-boot:run` en backend/).
 *  - Frontend en http://localhost:4200 (`npm start`). Si no está levantado,
 *    Playwright lo arranca solo con `webServer`.
 *
 * Las credenciales del superadministrador salen de E2E_EMAIL y E2E_CLAVE;
 * por defecto, las de la semilla de desarrollo (V2__datos_iniciales.sql).
 */
export default defineConfig({
  testDir: './tests',
  fullyParallel: false,
  forbidOnly: !!process.env['CI'],
  retries: process.env['CI'] ? 1 : 0,
  reporter: [['list'], ['html', { open: 'never' }]],
  use: {
    baseURL: process.env['E2E_URL'] ?? 'http://localhost:4200',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
    locale: 'es-PE',
    timezoneId: 'America/Lima',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: {
    command: 'npm start',
    url: 'http://localhost:4200',
    reuseExistingServer: true,
    timeout: 120_000,
  },
});
