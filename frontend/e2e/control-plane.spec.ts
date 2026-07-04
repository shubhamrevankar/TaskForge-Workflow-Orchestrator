import { expect, test } from "@playwright/test";

test("creates a project and exposes the authenticated control plane", async ({ page }) => {
  const key = `e2e_${Date.now()}`;
  await page.goto("/");
  await expect(page.getByRole("heading", { name: /operate durable workflows/i })).toBeVisible();
  await page.getByRole("button", { name: "New project" }).click();
  await page.getByLabel("Project name").fill("Playwright project");
  await page.getByLabel("Project key").fill(key);
  await page.getByRole("button", { name: "Create and connect" }).click();

  await expect(page.getByRole("heading", { name: /see every transition/i })).toBeVisible();
  await expect(page.getByRole("navigation", { name: "Primary navigation" })).toBeVisible();
  await page.getByRole("link", { name: "Workflows" }).click();
  await expect(page).toHaveURL(/\/workflows$/);
  await expect(page.locator("main h1")).toBeVisible();

  // Lightweight accessibility smoke: landmarks and named controls remain discoverable.
  await expect(page.getByRole("navigation", { name: "Primary navigation" })).toHaveCount(1);
  await expect(page.getByRole("button", { name: "Disconnect" })).toBeEnabled();
  await page.getByRole("button", { name: "Disconnect" }).click();
  await expect(page.getByRole("button", { name: "Open control plane" })).toBeVisible();
});
