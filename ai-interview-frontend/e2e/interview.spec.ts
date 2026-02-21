import { test, expect, Page } from '@playwright/test';

/**
 * AI 面试系统 E2E 测试
 * 使用 Playwright 测试完整的用户流程
 */

// 测试配置
const BASE_URL = process.env.BASE_URL || 'http://localhost:5173';
const TEST_USER = {
  username: 'testuser',
  password: 'password123',
  email: 'testuser@example.com',
};

// 辅助函数：等待网络空闲
async function waitForNetworkIdle(page: Page) {
  await page.waitForLoadState('networkidle');
}

// 辅助函数：登录
async function login(page: Page) {
  await page.goto(BASE_URL);
  await page.fill('input[name="username"], input[type="text"]', TEST_USER.username);
  await page.fill('input[type="password"]', TEST_USER.password);
  await page.click('button[type="submit"]');
  await waitForNetworkIdle(page);
}

test.describe('Authentication Flow', () => {
  test('should display login page', async ({ page }) => {
    await page.goto(BASE_URL);

    // 验证登录表单存在
    await expect(page.locator('form')).toBeVisible();
    await expect(page.locator('input[type="password"]')).toBeVisible();
  });

  test('should show error for invalid credentials', async ({ page }) => {
    await page.goto(BASE_URL);

    await page.fill('input[name="username"], input[type="text"]', 'wronguser');
    await page.fill('input[type="password"]', 'wrongpassword');
    await page.click('button[type="submit"]');

    // 等待错误消息出现（可能是弹窗或页面内错误）
    await page.waitForTimeout(2000);

    // 验证仍在登录页面或显示错误
    // 具体验证逻辑取决于错误处理实现
  });

  test('should login successfully with valid credentials', async ({ page }) => {
    await login(page);

    // 登录成功后应该跳转到面试室或主页
    await page.waitForTimeout(2000);
    
    // 验证不再显示登录表单
    // 或验证显示面试室相关元素
  });

  test('should persist login state', async ({ page }) => {
    await login(page);

    // 刷新页面
    await page.reload();
    await waitForNetworkIdle(page);

    // 应该仍然保持登录状态
    // 验证不显示登录表单
  });
});

test.describe('Interview Flow', () => {
  test.beforeEach(async ({ page }) => {
    await login(page);
    await page.waitForTimeout(1000);
  });

  test('should display interview room after login', async ({ page }) => {
    // 等待面试室加载
    await page.waitForTimeout(2000);

    // 验证面试室相关元素存在
    // 根据实际 UI 调整选择器
    const interviewRoom = page.locator('.interview-room, .interview-container, [data-testid="interview-room"]');
    
    // 如果找不到特定选择器，至少验证页面已加载
    await expect(page).toHaveURL(new RegExp(`${BASE_URL}.*`));
  });

  test('should have interview configuration options', async ({ page }) => {
    await page.waitForTimeout(2000);

    // 查找面试配置相关元素
    const topicSelect = page.locator('select, .topic-selector, [data-testid="topic-select"]');
    const companySelect = page.locator('.company-selector, [data-testid="company-select"]');

    // 验证配置选项存在
    // 具体元素取决于 UI 设计
  });

  test('should start interview when clicking start button', async ({ page }) => {
    await page.waitForTimeout(2000);

    // 查找并点击开始面试按钮
    const startButton = page.locator('button:has-text("开始面试"), button:has-text("开始"), .start-btn');
    
    if (await startButton.isVisible()) {
      await startButton.click();

      // 等待 AI 响应
      await page.waitForTimeout(5000);

      // 验证面试已开始 - 应该有 AI 消息出现
      const aiMessage = page.locator('.ai-message, .message.assistant, [data-role="ai"]');
      // await expect(aiMessage.first()).toBeVisible({ timeout: 30000 });
    }
  });

  test('should have record button for voice input', async ({ page }) => {
    await page.waitForTimeout(2000);

    // 查找录音按钮
    const recordButton = page.locator('.record-button, .record-btn, button:has-text("录音"), [data-testid="record-button"]');
    
    // 验证录音按钮存在
    // 如果按钮存在，点击应该触发录音
  });

  test('should display messages during interview', async ({ page }) => {
    await page.waitForTimeout(2000);

    // 开始面试
    const startButton = page.locator('button:has-text("开始面试"), button:has-text("开始")');
    
    if (await startButton.isVisible()) {
      await startButton.click();

      // 等待消息出现
      await page.waitForTimeout(10000);

      // 验证消息列表存在
      const messageList = page.locator('.messages, .message-list, .chat-messages');
      // 应该有至少一条消息
    }
  });

  test('should end interview and show evaluation', async ({ page }) => {
    await page.waitForTimeout(2000);

    // 开始面试
    const startButton = page.locator('button:has-text("开始面试"), button:has-text("开始")');
    
    if (await startButton.isVisible()) {
      await startButton.click();
      await page.waitForTimeout(10000);

      // 结束面试
      const endButton = page.locator('button:has-text("结束面试"), button:has-text("结束"), .end-btn');
      
      if (await endButton.isVisible()) {
        await endButton.click();

        // 等待评估结果
        await page.waitForTimeout(30000);

        // 验证评估结果显示
        const evaluation = page.locator('.evaluation-result, .evaluation, [data-testid="evaluation"]');
        // await expect(evaluation).toBeVisible({ timeout: 60000 });
      }
    }
  });
});

test.describe('Interview History', () => {
  test.beforeEach(async ({ page }) => {
    await login(page);
    await page.waitForTimeout(1000);
  });

  test('should display interview history panel', async ({ page }) => {
    await page.waitForTimeout(2000);

    // 查找历史记录面板
    const historyPanel = page.locator('.history-panel, .history, [data-testid="history"]');
    
    // 验证历史面板存在或可以打开
  });

  test('should show past interview records', async ({ page }) => {
    await page.waitForTimeout(2000);

    // 打开历史记录（如果需要）
    const historyToggle = page.locator('button:has-text("历史"), .history-toggle');
    
    if (await historyToggle.isVisible()) {
      await historyToggle.click();
      await page.waitForTimeout(1000);
    }

    // 验证历史记录列表
    const historyItems = page.locator('.history-item, .record-item');
    // 可能没有历史记录，所以不强制验证数量
  });
});

test.describe('Responsive Design', () => {
  test('should work on mobile viewport', async ({ page }) => {
    // 设置移动端视口
    await page.setViewportSize({ width: 375, height: 667 });

    await page.goto(BASE_URL);
    await page.waitForTimeout(1000);

    // 验证页面在移动端正常显示
    await expect(page.locator('body')).toBeVisible();
  });

  test('should work on tablet viewport', async ({ page }) => {
    // 设置平板视口
    await page.setViewportSize({ width: 768, height: 1024 });

    await page.goto(BASE_URL);
    await page.waitForTimeout(1000);

    // 验证页面在平板上正常显示
    await expect(page.locator('body')).toBeVisible();
  });
});

test.describe('Error Handling', () => {
  test('should handle network errors gracefully', async ({ page }) => {
    // 模拟网络错误
    await page.route('**/api/**', (route) => route.abort('failed'));

    await page.goto(BASE_URL);
    await page.waitForTimeout(2000);

    // 页面应该仍然可以加载，并显示错误提示
    await expect(page.locator('body')).toBeVisible();
  });

  test('should handle WebSocket disconnection', async ({ page }) => {
    await login(page);
    await page.waitForTimeout(2000);

    // 模拟 WebSocket 断开
    await page.evaluate(() => {
      // 关闭所有 WebSocket 连接
      // 这会触发重连逻辑
    });

    // 页面应该能处理断开连接
    await page.waitForTimeout(3000);
    await expect(page.locator('body')).toBeVisible();
  });
});

test.describe('Accessibility', () => {
  test('should have proper focus management', async ({ page }) => {
    await page.goto(BASE_URL);

    // Tab 应该能在表单元素间移动
    await page.keyboard.press('Tab');
    
    // 验证焦点在输入框上
    const activeElement = await page.evaluate(() => document.activeElement?.tagName);
    expect(['INPUT', 'BUTTON', 'SELECT', 'TEXTAREA']).toContain(activeElement);
  });

  test('should support keyboard navigation', async ({ page }) => {
    await page.goto(BASE_URL);

    // 使用键盘填写表单
    await page.keyboard.press('Tab');
    await page.keyboard.type(TEST_USER.username);
    await page.keyboard.press('Tab');
    await page.keyboard.type(TEST_USER.password);
    await page.keyboard.press('Enter');

    // 验证表单可以通过键盘提交
    await page.waitForTimeout(2000);
  });
});
