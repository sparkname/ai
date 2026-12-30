import { test, expect } from '@playwright/test';

const BASE_URL = process.env.BASE_URL || 'http://localhost:5173';

test.describe('最小可用路径', () => {
  test('打开登录页', async ({ page }) => {
    await page.goto(BASE_URL);
    await expect(page.getByRole('heading', { name: '欢迎回来' })).toBeVisible();
    await expect(page.locator('input[name="username"]')).toBeVisible();
    await expect(page.locator('input[type="password"]')).toBeVisible();
  });

  test('错误密码会显示中文提示', async ({ page }) => {
    await page.goto(BASE_URL);
    await page.fill('input[name="username"]', 'nobody');
    await page.fill('input[type="password"]', 'badpassword');
    await page.click('button[type="submit"]');
    await expect(page.getByRole('alert')).toContainText('用户名或密码错误');
  });

  test('注册后进入面试配置页', async ({ page }) => {
    const username = `e2e${Date.now()}`;
    await page.goto(BASE_URL);
    await page.getByText('还没有账号？去注册').click();
    await page.fill('input[name="username"]', username);
    await page.fill('input[type="password"]', 'password123');
    await page.click('button[type="submit"]');

    await expect(page.getByRole('heading', { name: '开始你的模拟面试' })).toBeVisible();
    await expect(page.getByText('面试方向', { exact: true })).toBeVisible();
    await expect(page.getByText('目标公司', { exact: true })).toBeVisible();
    await expect(page.getByText('目标职位', { exact: true })).toBeVisible();
    await expect(page.getByText('面试难度', { exact: true })).toBeVisible();
    await expect(page.getByRole('button', { name: '连接面试官' })).toBeVisible();
  });
});
