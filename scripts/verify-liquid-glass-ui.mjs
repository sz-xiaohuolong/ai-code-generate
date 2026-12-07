/** 液态玻璃局部 UI 验收：真实浏览器、受控 API，不连接真实后端或模型。 */
import assert from "node:assert/strict";
import { mkdir, writeFile } from "node:fs/promises";
import { resolve } from "node:path";

const { chromium } = await import(
  process.env.PLAYWRIGHT_MODULE || "playwright"
);
const origin = process.env.UI_TEST_URL || "http://127.0.0.1:4178";
const evidence = resolve(
  process.env.UI_EVIDENCE_DIR || ".evidence/liquid-glass-ui-20261207",
);
await mkdir(evidence, { recursive: true });

const browser = await chromium.launch({ channel: "chrome", headless: true });
const context = await browser.newContext({
  viewport: { width: 1440, height: 1000 },
  colorScheme: "light",
  locale: "zh-CN",
});
const page = await context.newPage();
page.setDefaultTimeout(12000);

const errors = [];
const unhandledRejections = [];
page.on("pageerror", (error) => errors.push(`pageerror: ${error.message}`));
await page.exposeFunction("__reportUnhandledRejection", (reason) =>
  unhandledRejections.push(reason),
);
await page.addInitScript(() => {
  window.__unhandledRejections = [];
  window.addEventListener("unhandledrejection", (event) => {
    window.__unhandledRejections.push(String(event.reason));
    window.__reportUnhandledRejection(String(event.reason));
  });
});

const requests = [];
const checks = [];
const state = {
  role: "admin",
  createDelay: 0,
  createFailure: false,
  deployDelay: 0,
  deployErrorMode: "none", // 'none' | 'business' | 'network'
  deploySeq: 0,
  longName: false,
  appInfoDelay: 0,
  failAppId: "",
  nextVoOverride: null,
  nextDeployOverride: null,
};

const avatar =
  "data:image/svg+xml," +
  encodeURIComponent(
    '<svg xmlns="http://www.w3.org/2000/svg" width="40" height="40"><rect width="40" height="40" rx="20" fill="#e4ecfb"/><text x="20" y="26" text-anchor="middle" font-size="18" fill="#2563eb">林</text></svg>',
  );
const person = {
  id: "1001",
  userName: "林舟",
  userAccount: "linzhou",
  userRole: "admin",
  userAvatar: avatar,
};
const apps = [
  {
    id: "469694549116215310",
    appName: "城市漫游指南",
    initPrompt: "创建一个布局清晰的城市漫游指南网站。",
    userId: "1001",
    user: person,
    codeGenType: "html",
    priority: 99,
    cover: "",
    createTime: "2026-12-06T10:24:00",
    updateTime: "2026-12-07T10:30:00",
    generationMode: "standard",
    deployKey: "",
  },
  {
    id: "469694549116215311",
    appName: "极简读书笔记",
    initPrompt: "创建一个简洁的读书笔记应用。",
    userId: "1001",
    user: person,
    codeGenType: "multi_file",
    priority: 0,
    cover: "",
    createTime: "2026-12-06T11:24:00",
    updateTime: "2026-12-07T11:30:00",
    generationMode: "workflow",
    deployKey: "existing-work",
  },
];
const draftApp = {
  id: "469694549116215312",
  appName: "未部署草稿应用",
  initPrompt: "创建一个未部署的草稿应用。",
  userId: "1001",
  user: person,
  codeGenType: "html",
  priority: 0,
  cover: "",
  createTime: "2026-12-06T12:24:00",
  updateTime: "2026-12-07T12:00:00",
  generationMode: "standard",
  deployKey: "",
};
const chats = [
  {
    id: "469694549116215340",
    appId: apps[0].id,
    userId: "1001",
    messageType: "user",
    message: "创建一个布局清晰的城市漫游指南网站。",
    createTime: "2026-12-07T10:25:00",
  },
  {
    id: "469694549116215341",
    appId: apps[0].id,
    userId: "1001",
    messageType: "ai",
    message: "页面已完成。\n\n```html\n<main>城市漫游指南</main>\n```",
    createTime: "2026-12-07T10:26:00",
  },
];
const previewHtml =
  '<!doctype html><html lang="zh-CN"><meta charset="utf-8"><body style="margin:0;padding:32px;font-family:system-ui;background:#f8fafd;color:#111827"><h1>城市漫游指南</h1><p>受控预览页面</p></body></html>';

const envelope = (data, code = 0, message = "") =>
  JSON.stringify({ code, data, message });

await context.route("**/*", async (route) => {
  const request = route.request();
  const url = new URL(request.url());
  if (url.pathname.startsWith("/api/static/")) {
    return route.fulfill({ contentType: "text/html", body: previewHtml });
  }
  if (!url.pathname.startsWith("/api/")) {
    if (url.origin === origin || url.protocol === "data:")
      return route.continue();
    return route.fulfill({ status: 204, body: "" });
  }
  const path = url.pathname.slice(4);
  const body = request.postDataJSON() || {};
  requests.push({ path, method: request.method(), body });
  const reply = (data, code = 0, message = "") =>
    route.fulfill({
      contentType: "application/json",
      headers: {
        "access-control-allow-origin": origin,
        "access-control-allow-credentials": "true",
        "x-request-id": "liquid-glass-ui-req",
      },
      body: envelope(data, code, message),
    });

  if (request.method() === "OPTIONS") {
    return route.fulfill({
      status: 204,
      headers: {
        "access-control-allow-origin": origin,
        "access-control-allow-credentials": "true",
        "access-control-allow-methods": "GET,POST,OPTIONS",
        "access-control-allow-headers": "content-type",
      },
      body: "",
    });
  }
  if (path === "/user/get/login") return reply(person);
  if (path === "/app/add") {
    if (state.createDelay)
      await new Promise((r) => setTimeout(r, state.createDelay));
    return state.createFailure
      ? reply(null, 50000, "创建暂不可用")
      : reply(apps[0].id);
  }
  if (path === "/app/get/vo") {
    const id = url.searchParams.get("id");
    if (state.nextVoOverride && state.nextVoOverride.id === id) {
      const override = state.nextVoOverride;
      state.nextVoOverride = null;
      if (override.delay)
        await new Promise((r) => setTimeout(r, override.delay));
      try {
        return override.data
          ? reply(override.data)
          : reply(null, 50000, override.message || "应用详情暂不可用");
      } finally {
        override.onDone?.();
      }
    }
    if (state.appInfoDelay)
      await new Promise((r) => setTimeout(r, state.appInfoDelay));
    if (state.failAppId === id) {
      return reply(null, 50000, "应用详情暂不可用");
    }
    const found = [...apps, draftApp].find((a) => a.id === id) || apps[0];
    return reply({
      ...found,
      appName: state.longName
        ? "这是一个用于验证极限窄屏下的超长应用标题名称展示效果".repeat(2)
        : found.appName,
    });
  }
  if (path === "/app/deploy") {
    const targetId = String(body.appId || "");
    if (
      state.nextDeployOverride &&
      (!state.nextDeployOverride.appId ||
        state.nextDeployOverride.appId === targetId)
    ) {
      const override = state.nextDeployOverride;
      state.nextDeployOverride = null;
      if (override.delay)
        await new Promise((r) => setTimeout(r, override.delay));
      try {
        if (override.mode === "network") return route.abort("failed");
        if (override.mode === "business")
          return reply(null, 50000, override.message || "部署目录不可写入");
        return reply(override.data || "http://localhost/stale-work/");
      } finally {
        override.onDone?.();
      }
    }
    if (state.deployDelay)
      await new Promise((r) => setTimeout(r, state.deployDelay));
    if (state.deployErrorMode === "network") return route.abort("failed");
    if (state.deployErrorMode === "business")
      return reply(null, 50000, "部署目录不可写入");
    state.deploySeq += 1;
    apps[0].deployKey = `work-${state.deploySeq}`;
    return reply(`http://localhost/work-${state.deploySeq}/`);
  }
  if (path === "/app/generation/tasks/current")
    return reply({ task: null, previewAvailable: true });
  if (path === "/app/traces") return reply({ records: [], nextCursor: null });
  if (path === "/app/knowledge/references") return reply([]);
  if (path === "/chatHistory/app/list/page/vo")
    return reply({ records: chats, totalRow: 2 });
  if (path.includes("/list/page")) {
    return reply({ records: apps, totalRow: apps.length });
  }
  return reply(null, 50000, "未声明的验收接口");
});

async function check(name, fn) {
  await fn();
  checks.push(name);
  console.log(`通过：${name}`);
}

async function shot(name, fullPage = false) {
  await page.evaluate(async () => {
    await new Promise((r) =>
      requestAnimationFrame(() => requestAnimationFrame(r)),
    );
  });
  await page.screenshot({
    path: resolve(evidence, `${name}.png`),
    fullPage,
    animations: "disabled",
  });
}

async function noOverflow() {
  assert.ok(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= innerWidth + 1,
    ),
    "页面不应出现横向溢出",
  );
}

async function pushRoute(path) {
  await page.evaluate(async (target) => {
    const router =
      document.getElementById("app").__vue_app__.config.globalProperties
        .$router;
    await router.push(target);
  }, path);
}

try {
  // 1. 首页蓝白浅色基线 + 玻璃变量 + 输入区与知识库开关
  await page.goto(origin);
  await page.locator(".prompt-box").waitFor();

  await check("蓝白浅色工作台与液态玻璃变量就绪", async () => {
    const tokens = await page.evaluate(() => {
      const css = getComputedStyle(document.documentElement);
      return {
        scheme: css.colorScheme,
        shell: css.getPropertyValue("--ui-shell").trim(),
        glassBg: css.getPropertyValue("--ui-glass-bg").trim(),
        glassPill: css.getPropertyValue("--ui-glass-pill").trim(),
      };
    });
    assert.equal(tokens.scheme, "light");
    assert.equal(tokens.shell, "#f8fafd");
    assert.ok(tokens.glassBg.length > 0 && tokens.glassPill.length > 0);
    await noOverflow();
  });

  await check("首页保留多行输入框、中文 IME 保护与知识库开关", async () => {
    const textarea = page.getByRole("textbox", { name: "描述你想创建的应用" });
    assert.equal(await textarea.evaluate((el) => el.tagName), "TEXTAREA");
    const before = requests.filter((r) => r.path === "/app/add").length;
    await textarea.fill("组合中的中文需求");
    await textarea.dispatchEvent("keydown", {
      key: "Enter",
      ctrlKey: true,
      isComposing: true,
    });
    await page.waitForTimeout(80);
    assert.equal(requests.filter((r) => r.path === "/app/add").length, before);

    const kb = page.getByRole("checkbox", { name: "使用个人知识库" });
    await kb.check();
    assert.equal(await kb.isChecked(), true);
    await page.getByText("检索全部可用资料").waitFor();
    await shot("home-desktop", true);
  });

  await check(
    "首页创建失败保留输入并展示诊断，成功无动画阻塞跳转",
    async () => {
      const textarea = page.getByRole("textbox", {
        name: "描述你想创建的应用",
      });
      await textarea.fill("创建一个高对比蓝白应用");
      await page
        .locator(".prompt-options")
        .getByText("工作流模式", { exact: true })
        .click();

      state.createFailure = true;
      state.createDelay = 120;
      await page.getByRole("button", { name: "开始生成", exact: true }).click();
      await page.locator(".creation-diagnostic").waitFor();
      assert.equal(await textarea.inputValue(), "创建一个高对比蓝白应用");

      state.createFailure = false;
      state.createDelay = 0;
      const start = Date.now();
      await page.getByRole("button", { name: "开始生成", exact: true }).click();
      await page.waitForURL(`${origin}/app/chat/${apps[0].id}`);
      const elapsed = Date.now() - start;
      assert.ok(
        elapsed < 700,
        `创建成功跳转不应被粒子动画阻塞（实际 ${elapsed}ms）`,
      );
    },
  );

  // 2. 工作台连续选中底板与操作分组
  await page.locator(".preview-frame").waitFor();
  await shot("workbench-desktop");

  await check(
    "工作台预览/代码与视口切换具备连续移动底板及键盘导航",
    async () => {
      const modeIndicator = page.locator(
        ".mode-switcher .glass-segmented-indicator",
      );
      const vpIndicator = page.locator(
        ".viewport-switcher .glass-segmented-indicator",
      );
      const initialModeTransform = await modeIndicator.evaluate(
        (el) => el.style.transform,
      );
      const initialVpTransform = await vpIndicator.evaluate(
        (el) => el.style.transform,
      );

      const previewTab = page.getByRole("tab", { name: "预览" });
      const codeTab = page.getByRole("tab", { name: "代码" });
      await previewTab.focus();
      await page.keyboard.press("ArrowRight");
      assert.equal(await codeTab.getAttribute("aria-selected"), "true");
      const nextModeTransform = await modeIndicator.evaluate(
        (el) => el.style.transform,
      );
      assert.notEqual(nextModeTransform, initialModeTransform);

      await page.keyboard.press("ArrowLeft");
      assert.equal(await previewTab.getAttribute("aria-selected"), "true");

      const desktopRadio = page.getByRole("radio", { name: "桌面端自适应" });
      const tabletRadio = page.getByRole("radio", { name: "平板端 (768px)" });
      await desktopRadio.focus();
      await page.keyboard.press("ArrowRight");
      assert.equal(await tabletRadio.getAttribute("aria-checked"), "true");
      assert.ok(
        await page.locator(".viewport-wrapper.mode-tablet").isVisible(),
      );
      const nextVpTransform = await vpIndicator.evaluate(
        (el) => el.style.transform,
      );
      assert.notEqual(nextVpTransform, initialVpTransform);

      // 操作组与切换组间距 >= 8px
      const gap = await page.evaluate(() => {
        const a = document
          .querySelector(".mode-switcher")
          .getBoundingClientRect();
        const b = document
          .querySelector(".viewport-switcher")
          .getBoundingClientRect();
        return b.left - a.right;
      });
      assert.ok(gap >= 8, `独立玻璃控件组间距应 >= 8px，实际 ${gap}`);
    },
  );

  await check("中等桌面宽度 1024px 保留多端视口切换且无横向溢出", async () => {
    await page.setViewportSize({ width: 1024, height: 800 });
    assert.equal(await page.locator(".viewport-switcher").isVisible(), true);
    await noOverflow();
    await page.setViewportSize({ width: 1440, height: 1000 });
  });

  // 3. 部署等待 / 失败重试 / 成功与再次部署 / 切应用清理
  await check(
    "部署失败展示持续原因且无未处理 rejection，重试成功后支持再次部署",
    async () => {
      state.deployErrorMode = "network";
      await page.getByRole("button", { name: "部署上线" }).click();
      await page.locator(".deploy-feedback-bar.is-error").waitFor();
      assert.match(
        await page.locator(".deploy-feedback-bar.is-error").innerText(),
        /部署失败/,
      );

      state.deployErrorMode = "business";
      await page.getByRole("button", { name: "重试部署" }).first().click();
      await page.waitForFunction(() =>
        document
          .querySelector(".deploy-feedback-bar.is-error")
          ?.textContent?.includes("部署目录不可写入"),
      );

      state.deployErrorMode = "none";
      state.deployDelay = 500;
      const beforeDeploy = requests.filter(
        (r) => r.path === "/app/deploy",
      ).length;
      const deployBtn = page.locator(".primary-action-btn");
      await deployBtn.click();
      // 禁用期间再次触发不应发出第二个请求
      await deployBtn.click({ force: true });
      await page.locator(".deploy-feedback-bar.is-success").waitFor();
      assert.equal(
        requests.filter((r) => r.path === "/app/deploy").length,
        beforeDeploy + 1,
      );
      state.deployDelay = 0;

      // 保留线上作品链接与再次部署入口
      const workLink = page.locator(".deploy-work-link");
      assert.equal(await workLink.isVisible(), true);
      assert.match((await workLink.getAttribute("href")) || "", /work-1/);
      assert.match(await deployBtn.innerText(), /再次部署/);
      await shot("workbench-deploy-success");

      // 再次部署产出 work-2
      await deployBtn.click();
      await page.waitForFunction(() =>
        document
          .querySelector(".deploy-work-link")
          ?.getAttribute("href")
          ?.includes("work-2"),
      );
    },
  );

  await check("切换应用后不串用旧应用的部署反馈横幅", async () => {
    await page.goto(`${origin}/app/chat/${apps[1].id}`);
    await page.locator(".preview-frame").waitFor();
    assert.equal(await page.locator(".deploy-feedback-bar").count(), 0);
    assert.match(
      (await page.locator(".deploy-work-link").getAttribute("href")) || "",
      /existing-work/,
    );
  });

  await check(
    "站内 router.push 切换至延迟或失败应用时不残留旧应用名称与线上链接",
    async () => {
      await page.locator(".deploy-work-link").waitFor();
      assert.equal(
        await page.locator(".app-name").innerText(),
        apps[1].appName,
      );

      state.appInfoDelay = 450;
      state.failAppId = draftApp.id;
      await pushRoute(`/app/chat/${draftApp.id}`);
      assert.equal(new URL(page.url()).pathname, `/app/chat/${draftApp.id}`);
      assert.equal(await page.locator(".deploy-work-link").count(), 0);
      assert.equal(await page.locator(".app-name").innerText(), "应用工作台");

      await page.getByText("应用详情暂不可用", { exact: true }).waitFor();
      assert.equal(await page.locator(".deploy-work-link").count(), 0);
      assert.equal(await page.locator(".app-name").innerText(), "应用工作台");

      state.appInfoDelay = 0;
      state.failAppId = "";
      await pushRoute(`/app/chat/${apps[1].id}`);
      await page.locator(".deploy-work-link").waitFor();
      assert.equal(
        await page.locator(".app-name").innerText(),
        apps[1].appName,
      );
      assert.match(
        (await page.locator(".deploy-work-link").getAttribute("href")) || "",
        /existing-work/,
      );
    },
  );

  await check(
    "站内 A→B 与 A→B→A 异步部署及过期详情响应不污染当前页面",
    async () => {
      await pushRoute(`/app/chat/${draftApp.id}`);
      await page.waitForFunction(
        (name) =>
          document.querySelector(".app-name")?.textContent?.trim() === name,
        draftApp.appName,
      );

      let resolveStaleAB;
      const staleABDone = new Promise((r) => {
        resolveStaleAB = r;
      });
      state.nextDeployOverride = {
        appId: draftApp.id,
        delay: 450,
        mode: "business",
        message: "过期A->B部署错误",
        onDone: resolveStaleAB,
      };
      await page.locator(".primary-action-btn").click();
      await page.waitForTimeout(40);
      await pushRoute(`/app/chat/${apps[1].id}`);
      await page.waitForFunction(
        (name) =>
          document.querySelector(".app-name")?.textContent?.trim() === name,
        apps[1].appName,
      );
      await staleABDone;
      await page.waitForTimeout(80);
      assert.equal(await page.locator(".deploy-feedback-bar").count(), 0);
      assert.equal(await page.getByText("过期A->B部署错误").count(), 0);
      assert.match(
        (await page.locator(".deploy-work-link").getAttribute("href")) || "",
        /existing-work/,
      );

      // A -> B -> A 同 appId 过期部署失败
      await pushRoute(`/app/chat/${draftApp.id}`);
      await page.waitForFunction(
        (name) =>
          document.querySelector(".app-name")?.textContent?.trim() === name,
        draftApp.appName,
      );
      let resolveStaleError;
      const staleErrorDone = new Promise((r) => {
        resolveStaleError = r;
      });
      state.nextDeployOverride = {
        appId: draftApp.id,
        delay: 500,
        mode: "business",
        message: "旧epoch部署失败提示",
        onDone: resolveStaleError,
      };
      await page.locator(".primary-action-btn").click();
      await page.waitForTimeout(40);
      await pushRoute(`/app/chat/${apps[1].id}`);
      await page.waitForTimeout(40);
      await pushRoute(`/app/chat/${draftApp.id}`);
      await page.waitForFunction(
        (name) =>
          document.querySelector(".app-name")?.textContent?.trim() === name,
        draftApp.appName,
      );
      await staleErrorDone;
      await page.waitForTimeout(80);
      assert.equal(await page.locator(".deploy-feedback-bar").count(), 0);
      assert.equal(await page.getByText("旧epoch部署失败提示").count(), 0);
      assert.match(
        await page.locator(".primary-action-btn").innerText(),
        /部署上线/,
      );

      // A -> B -> A 同 appId 过期部署成功
      let resolveStaleSuccess;
      const staleSuccessDone = new Promise((r) => {
        resolveStaleSuccess = r;
      });
      state.nextDeployOverride = {
        appId: draftApp.id,
        delay: 500,
        mode: "success",
        data: "http://localhost/stale-epoch-work/",
        onDone: resolveStaleSuccess,
      };
      await page.locator(".primary-action-btn").click();
      await page.waitForTimeout(40);
      await pushRoute(`/app/chat/${apps[1].id}`);
      await page.waitForTimeout(40);
      await pushRoute(`/app/chat/${draftApp.id}`);
      await page.waitForFunction(
        (name) =>
          document.querySelector(".app-name")?.textContent?.trim() === name,
        draftApp.appName,
      );
      await staleSuccessDone;
      await page.waitForTimeout(80);
      assert.equal(await page.locator(".deploy-feedback-bar").count(), 0);
      assert.equal(await page.locator(".deploy-work-link").count(), 0);
      assert.match(
        await page.locator(".primary-action-btn").innerText(),
        /部署上线/,
      );

      // A -> B -> A 同 appId 过期应用详情回写隔离
      await pushRoute(`/app/chat/${apps[1].id}`);
      await page.waitForFunction(
        (name) =>
          document.querySelector(".app-name")?.textContent?.trim() === name,
        apps[1].appName,
      );
      let resolveStaleVo;
      const staleVoDone = new Promise((r) => {
        resolveStaleVo = r;
      });
      state.nextVoOverride = {
        id: draftApp.id,
        delay: 500,
        data: {
          ...draftApp,
          appName: "过期旧应用详情",
          deployKey: "stale-vo-key",
        },
        onDone: resolveStaleVo,
      };
      await pushRoute(`/app/chat/${draftApp.id}`);
      await page.waitForTimeout(40);
      await pushRoute(`/app/chat/${apps[1].id}`);
      await page.waitForTimeout(40);
      await pushRoute(`/app/chat/${draftApp.id}`);
      await page.waitForFunction(
        (name) =>
          document.querySelector(".app-name")?.textContent?.trim() === name,
        draftApp.appName,
      );
      await staleVoDone;
      await page.waitForTimeout(80);
      assert.equal(
        await page.locator(".app-name").innerText(),
        draftApp.appName,
      );
      assert.equal(await page.locator(".deploy-work-link").count(), 0);
    },
  );

  // 4. 手机 390px 与极限窄屏 320px
  await check("手机 390px 分区切换具备连续底板并保留输入", async () => {
    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto(`${origin}/app/chat/${apps[0].id}`);
    await page
      .locator(".mobile-workspace-tabs .glass-segmented-indicator")
      .waitFor();
    const mobileTabItems = page.locator(
      ".mobile-workspace-tabs .glass-segmented-item",
    );
    assert.equal(await mobileTabItems.count(), 3);
    for (let i = 0; i < 3; i += 1) {
      const box = await mobileTabItems.nth(i).boundingBox();
      assert.ok(
        box && box.height >= 44,
        `移动端工作台切换按钮 ${i} 高度应 >= 44px，实际 ${box?.height}`,
      );
    }
    const input = page.getByRole("textbox", { name: "向 AI 描述修改或新需求" });
    await input.fill("保留草稿检查");
    await page.getByRole("button", { name: "预览", exact: true }).click();
    assert.equal(await page.locator(".preview-frame").isVisible(), true);
    await page.getByRole("button", { name: "对话", exact: true }).click();
    assert.equal(await input.inputValue(), "保留草稿检查");
    await noOverflow();
    await shot("workbench-mobile");
  });

  await check("320px 极限窄屏长应用名与已部署状态不挤出动作按钮", async () => {
    state.longName = true;
    await page.setViewportSize({ width: 320, height: 720 });
    await page.goto(`${origin}/app/chat/${apps[0].id}`);
    await page.locator(".primary-action-btn").waitFor();
    await noOverflow();
    for (const selector of [".primary-action-btn", ".trace-trigger"]) {
      const box = await page.locator(selector).boundingBox();
      assert.ok(
        box && box.x >= 0 && box.x + box.width <= 320,
        `${selector} 超出 320px 视口`,
      );
    }
    state.longName = false;
    await shot("workbench-320px");
  });

  // 5. 减少动画与零未捕获错误
  await check("减少动画偏好下切换即时到位且全流程无未捕获异常", async () => {
    await page.emulateMedia({ reducedMotion: "reduce" });
    await page.setViewportSize({ width: 1440, height: 1000 });
    await page.goto(`${origin}/app/chat/${apps[0].id}`);
    const transition = await page
      .locator(".mode-switcher .glass-segmented-indicator")
      .evaluate((el) => getComputedStyle(el).transitionDuration);
    const durations = transition.split(",").map((value) => {
      const duration = value.trim();
      return parseFloat(duration) / (duration.endsWith("ms") ? 1000 : 1);
    });
    assert.ok(
      durations.every((duration) => duration <= 0.05),
      `减少动画时长超过 50ms：${transition}`,
    );

    const rejections = await page.evaluate(() => window.__unhandledRejections);
    assert.deepEqual(rejections, []);
    assert.deepEqual(unhandledRejections, []);
    assert.deepEqual(errors, []);
  });
} catch (error) {
  await shot("failure", true);
  throw error;
} finally {
  await writeFile(
    resolve(evidence, "browser-results.json"),
    JSON.stringify(
      {
        checks,
        errors,
        requestCount: requests.length,
        scope: "真实 Chrome + 受控 API；未连接真实后端或生成模型",
      },
      null,
      2,
    ),
  );
  await browser.close();
}
