import { test, expect } from '@playwright/test';

const FEATURES = [
  'Pet profiles',
  'Care logs & reminders',
  'Unified timeline',
  'Pet Passport',
  'Paperless inbox',
  'Care Circle',
  'Sitter Mode',
  'Light & dark themes',
];

test.describe('marketing landing page', () => {
  test('loads with the right title and description', async ({ page }) => {
    await page.goto('/');
    await expect(page).toHaveTitle(/Purrfolio/);
    await expect(page.locator('meta[name="description"]')).toHaveAttribute(
      'content',
      /Android pet-care organizer/
    );
  });

  test('nav shows the wordmark and links to the repo', async ({ page }) => {
    await page.goto('/');
    await expect(page.locator('.nav-wordmark')).toBeVisible();
    const navLink = page.locator('.nav-link');
    await expect(navLink).toHaveAttribute('href', /github\.com/);
    await expect(navLink).toHaveAttribute('target', '_blank');
    await expect(navLink).toHaveAttribute('rel', 'noopener');
  });

  test('hero CTA scrolls down to the feature grid', async ({ page }) => {
    await page.goto('/');
    await page.getByRole('link', { name: "See what's inside" }).click();
    await expect(page).toHaveURL(/#features$/);
    await expect(page.locator('#features')).toBeInViewport();
  });

  test('every advertised feature has a card with an icon and description', async ({ page }) => {
    await page.goto('/');
    const cards = page.locator('.feature-card');
    await expect(cards).toHaveCount(FEATURES.length);
    for (const name of FEATURES) {
      const card = page.locator('.feature-card', { has: page.locator('h3', { hasText: name }) });
      await expect(card).toHaveCount(1);
      await expect(card.locator('.feature-icon')).not.toBeEmpty();
      await expect(card.locator('p')).not.toBeEmpty();
    }
  });

  test('showcase strip has an alt-texted screenshot for each highlighted screen', async ({ page }) => {
    await page.goto('/');
    const figures = page.locator('.showcase-strip figure');
    await expect(figures).toHaveCount(4);
    const images = figures.locator('img');
    const count = await images.count();
    for (let i = 0; i < count; i++) {
      await expect(images.nth(i)).toHaveAttribute('alt', /.+/);
    }
  });

  test('is upfront about which screens use sample data', async ({ page }) => {
    await page.goto('/');
    await expect(page.locator('.honesty')).toContainText('sample data');
  });

  test('footer repeats the repo link alongside the wordmark', async ({ page }) => {
    await page.goto('/');
    const footer = page.locator('.site-footer');
    await expect(footer.locator('.footer-wordmark')).toBeVisible();
    await expect(footer.getByRole('link')).toHaveAttribute('href', /github\.com\/dayview\/ITISMOB-S01-G4/);
  });
});
