import { test, expect, type Page } from '@playwright/test';

const TOKEN = 'A'.repeat(43);
const FIRESTORE = '**/firestore.googleapis.com/**/sitterLinks/**';

function firestoreField(value: string) {
  return { stringValue: value };
}

async function mockFirestore(page: Page, body: unknown, status = 200) {
  let requested = false;
  await page.route(FIRESTORE, (route) => {
    requested = true;
    route.fulfill({ status, contentType: 'application/json', body: JSON.stringify(body) });
  });
  return () => requested;
}

function activeDoc(overrides: Record<string, unknown> = {}) {
  return {
    fields: {
      active: { booleanValue: true },
      expiresAt: { integerValue: String(Date.now() + 60_000) },
      pet: {
        mapValue: {
          fields: {
            name: firestoreField('Mochi'),
            species: firestoreField('Cat'),
            breed: firestoreField('Tabby'),
            notes: firestoreField('Feed twice daily'),
            medicalInfo: firestoreField('No known allergies'),
            emergencyContactName: firestoreField('Sam Reyes'),
            emergencyContactPhone: firestoreField('+1 555 0100'),
            vetClinic: firestoreField('Harbor Vet'),
            vetPhone: firestoreField('+1 555 0199'),
            ...overrides,
          },
        },
      },
    },
  };
}

test.describe('sitter care-notes link', () => {
  test('a path with no token shows unavailable without calling Firestore', async ({ page }) => {
    const wasRequested = await mockFirestore(page, activeDoc());
    await page.goto('/');
    await expect(page.locator('#unavailable')).toBeVisible();
    await expect(page.locator('#loading')).toBeHidden();
    await expect(page.locator('#care')).toBeHidden();
    expect(wasRequested()).toBe(false);
  });

  test('a malformed token shows unavailable without calling Firestore', async ({ page }) => {
    const wasRequested = await mockFirestore(page, activeDoc());
    await page.goto('/s/too-short');
    await expect(page.locator('#unavailable')).toBeVisible();
    expect(wasRequested()).toBe(false);
  });

  test('an active, unexpired link renders the pet care notes', async ({ page }) => {
    await mockFirestore(page, activeDoc());
    await page.goto('/s/' + TOKEN);
    await expect(page.locator('#care')).toBeVisible();
    await expect(page.locator('#unavailable')).toBeHidden();
    await expect(page.locator('#loading')).toBeHidden();
    await expect(page.locator('#pet-name')).toHaveText('Mochi');
    await expect(page.locator('#pet-kind')).toHaveText('Cat · Tabby');
    await expect(page.locator('#notes')).toHaveText('Feed twice daily');
    await expect(page.locator('#medical')).toHaveText('No known allergies');
    await expect(page.locator('#contact')).toHaveText('Sam Reyes');
    await expect(page.locator('#contact-phone')).toHaveText('+1 555 0100');
    await expect(page.locator('#vet')).toHaveText('Harbor Vet');
    await expect(page.locator('#vet-phone')).toHaveText('+1 555 0199');
    await expect(page.locator('#expiry')).toContainText('Link expires');
  });

  test('an expired link shows unavailable', async ({ page }) => {
    await mockFirestore(page, {
      fields: { active: { booleanValue: true }, expiresAt: { integerValue: String(Date.now() - 1000) } },
    });
    await page.goto('/s/' + TOKEN);
    await expect(page.locator('#unavailable')).toBeVisible();
    await expect(page.locator('#care')).toBeHidden();
  });

  test('a revoked (turned off) link shows unavailable', async ({ page }) => {
    await mockFirestore(page, {
      fields: { active: { booleanValue: false }, expiresAt: { integerValue: String(Date.now() + 60_000) } },
    });
    await page.goto('/s/' + TOKEN);
    await expect(page.locator('#unavailable')).toBeVisible();
  });

  test('a missing or denied document shows unavailable', async ({ page }) => {
    await mockFirestore(page, { error: { code: 404 } }, 404);
    await page.goto('/s/' + TOKEN);
    await expect(page.locator('#unavailable')).toBeVisible();
  });

  test('missing optional fields fall back to "Not provided"', async ({ page }) => {
    await mockFirestore(page, {
      fields: {
        active: { booleanValue: true },
        expiresAt: { integerValue: String(Date.now() + 60_000) },
        pet: { mapValue: { fields: { name: firestoreField('Mochi') } } },
      },
    });
    await page.goto('/s/' + TOKEN);
    await expect(page.locator('#care')).toBeVisible();
    await expect(page.locator('#notes')).toHaveText('Not provided');
    await expect(page.locator('#medical')).toHaveText('Not provided');
    await expect(page.locator('#contact')).toHaveText('Not provided');
  });

  test('a malicious pet name is rendered as literal text, never as HTML', async ({ page }) => {
    const dialogs: string[] = [];
    page.on('dialog', (dialog) => dialogs.push(dialog.message()));
    await mockFirestore(page, activeDoc({ name: firestoreField('<script>alert(1)</script>') }));
    await page.goto('/s/' + TOKEN);
    await expect(page.locator('#pet-name')).toHaveText('<script>alert(1)</script>');
    expect(await page.locator('#pet-name script').count()).toBe(0);
    expect(dialogs).toEqual([]);
  });
});
