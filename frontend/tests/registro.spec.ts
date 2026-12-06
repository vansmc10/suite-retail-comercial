import { expect, Page, test } from '@playwright/test';

/**
 * Registro de una empresa cliente desde la consola del superadministrador:
 * alta del negocio con su administrador inicial y primer ingreso de ese
 * administrador. Corre contra el backend real, así que cada ejecución crea
 * una empresa nueva con datos únicos.
 */

const SUPERADMIN = {
  email: process.env['E2E_EMAIL'] ?? 'superadmin@suiteretail.pe',
  clave: process.env['E2E_CLAVE'] ?? 'admin123',
};

async function ingresar(page: Page, email: string, clave: string) {
  await page.goto('/login');
  await page.getByLabel('Correo').fill(email);
  // exact: el botón «Mostrar contraseña» también contiene la palabra.
  await page.getByLabel('Contraseña', { exact: true }).fill(clave);
  await page.getByRole('button', { name: 'Ingresar' }).click();
}

async function abrirAlta(page: Page) {
  await page.getByRole('link', { name: 'Empresas cliente' }).click();
  await page.getByRole('link', { name: 'Nueva empresa' }).first().click();
  await expect(page).toHaveURL(/\/admin\/empresas\/nueva$/);
  await expect(page.getByRole('heading', { name: 'Nueva empresa' })).toBeVisible();
}

test.describe('Registro de una empresa cliente', () => {
  test.beforeEach(async ({ page }) => {
    await ingresar(page, SUPERADMIN.email, SUPERADMIN.clave);
    await expect(page).toHaveURL(/\/admin\/dashboard$/);
  });

  test('el formulario vacío no se envía y señala lo obligatorio', async ({ page }) => {
    await abrirAlta(page);

    await page.getByRole('button', { name: 'Crear empresa' }).click();

    await expect(page).toHaveURL(/\/admin\/empresas\/nueva$/);
    await expect(page.getByText('Escribe el nombre legal de la empresa.')).toBeVisible();
    await expect(page.getByText('Elige el rubro.')).toBeVisible();
    await expect(page.getByText('Elige el plan.')).toBeVisible();
    await expect(page.getByText('Escribe el nombre de la persona.')).toBeVisible();
    await expect(page.getByText('Entre 8 y 72 caracteres.')).toBeVisible();
  });

  test('crea la empresa y su administrador puede ingresar', async ({ page }) => {
    const sello = Date.now().toString(36);
    const empresa = {
      razonSocial: `Bodega Prueba ${sello} S.A.C.`,
      nombreComercial: `Bodega ${sello}`,
    };
    const admin = {
      nombre: 'Rosa Quispe',
      email: `admin.${sello}@prueba.pe`,
      clave: 'Clave-segura-1',
    };

    await abrirAlta(page);

    await page.getByLabel('Razón social').fill(empresa.razonSocial);
    await page.getByLabel('Nombre comercial').fill(empresa.nombreComercial);
    await page.getByLabel('Rubro').selectOption({ label: 'Bodega' });
    await page.getByLabel('Dirección').fill('Jr. de la Unión 456');
    await page.getByLabel('Ciudad').fill('Lima');
    await page.getByLabel('Teléfono').fill('987654321');
    await page.getByLabel('Correo de la empresa').fill(`contacto.${sello}@prueba.pe`);
    // El plan se elige por posición: el nombre lleva el precio, que cambia.
    await page.getByRole('combobox', { name: /^Plan/ }).selectOption({ index: 1 });

    await page.getByLabel('Nombre', { exact: true }).fill(admin.nombre);
    await page.getByLabel('Correo', { exact: true }).fill(admin.email);
    await page.getByLabel('Contraseña inicial').fill(admin.clave);

    await page.getByRole('button', { name: 'Crear empresa' }).click();

    // Aterriza en la ficha de la empresa recién creada.
    await expect(page).toHaveURL(/\/admin\/empresas\/\d+$/);
    await expect(page.getByRole('heading', { level: 1, name: empresa.nombreComercial })).toBeVisible();
    await expect(page.getByRole('status')).toContainText(`Se creó «${empresa.nombreComercial}»`);
    await expect(page.getByText('Activa', { exact: true })).toBeVisible();

    // El administrador nuevo entra a SU negocio, no a la consola.
    await page.getByRole('button', { name: 'Cerrar sesión' }).click();
    await ingresar(page, admin.email, admin.clave);

    await expect(page).toHaveURL(/\/dashboard$/);
    await expect(page).not.toHaveURL(/\/admin\//);
    await expect(page.getByRole('heading', { level: 1 })).toContainText('Rosa');
    await expect(page.getByText(`Así está ${empresa.nombreComercial} ahora mismo.`)).toBeVisible();
    await expect(page.getByRole('link', { name: 'Empresas cliente' })).toHaveCount(0);
  });
});
