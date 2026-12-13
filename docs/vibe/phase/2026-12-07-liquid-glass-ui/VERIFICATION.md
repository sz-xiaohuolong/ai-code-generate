# 液态玻璃局部 UI 优化验收与复现记录

- **Phase 目录**：`docs/vibe/phase/2026-12-07-liquid-glass-ui/`
- **当前状态**：`VERIFIED（受控前端范围）`（父代理已完成最终代码、44px触控规格与38项浏览器检查复验）
- **验证边界**：全部浏览器检查使用真实 Chrome + Playwright（运行时 `/Users/daiyifei/Documents/code/llms/xiuxian-game/node_modules/playwright/index.mjs`）拦截 `/api/**` 与 `/api/static/**`，不连接真实后端、数据库、部署目录或付费生成模型；不宣称做过真实供应商、真实后端或真实部署测试。

## 1. 路由隔离缺陷复现（父代理历史复现，保留原失败证据）

- **缺陷现象**：在 `AppChatPage.vue` 同一组件实例内通过 Vue Router `router.push` 从应用 A 切换至应用 B 时，`hydratePage()` 仅重置 `deployState`，未清理 `appInfo`；同时 `deployedWorkUrl` 回退 `buildAppDeployUrl(appInfo.value.deployKey)`，且异步请求仅判断 `appId.value !== requestedAppId`。当 B 详情加载延迟或失败时，界面持续残留 A 的应用名称与线上作品入口；若在 `A → B → A` 切回同一 `appId` 后旧异步请求返回，仅比对 `appId` 也会回写覆盖当前页面状态。
- **最小失败复现脚本**：`.evidence/liquid-glass-ui-20261207/route-isolation-check.mjs`（先访问已部署应用 `469694549116215311` / `deployKey: existing-work`，再通过 `$router.push('/app/chat/469694549116215310')` 站内切换，对新应用详情注入 `1200ms` 延迟并返回业务失败 `应用详情暂不可用`）。
- **修复前历史失败证据**（保留未覆盖）：
  - `.evidence/liquid-glass-ui-20261207/route-isolation.log`
  - `.evidence/liquid-glass-ui-20261207/route-isolation-result.json`（`newRoute` 已变为 `/app/chat/469694549116215310`，但 `linkWhileLoading` 与 `linkAfterFailedLoad` 均为 `http://localhost/existing-work/`，`applicationName` 仍为 `极简读书笔记`）
  - `.evidence/liquid-glass-ui-20261207/route-isolation-failure.png`

## 2. 父代理已确认实测基线（路由隔离修复后、触控 44px 收尾前）

> 注：本节 1–7 项均为路由隔离修复后、触控 `44px` 样式微调前，父代理亲自在 `http://127.0.0.1:4178` 实测并归档的真实结果；对应独立证据目录与日志均完整保留，未被覆盖。

| 实测项 | 执行命令 / 脚本 | 实测结果 | 证据与边界 |
|---|---|---|---|
| 前端纯逻辑单测 | `yarn --cwd ai-code-frontend test` | `22/22` 通过 | `.evidence/liquid-glass-ui-20261207/final-unit.log` |
| 类型检查与生产构建 | `yarn --cwd ai-code-frontend build` | `vue-tsc --build` 与 `vite build` 通过 | `.evidence/liquid-glass-ui-20261207/final-build.log` |
| 改动/新增文件 ESLint | 针对全部新增与修改前端文件运行 `eslint` | `0` 错误 `0` 警告 | `.evidence/liquid-glass-ui-20261207/final-eslint.log` |
| 主受控浏览器验收 | `scripts/verify-liquid-glass-ui.mjs` | `12/12` 通过，`0` 脚本异常 / 未处理拒绝；覆盖站内延迟/失败详情隔离、`A→B` 及 `A→B→A` 旧详情与部署成功/失败回写隔离 | `.evidence/liquid-glass-ui-20261207/final-browser.log`<br>`.evidence/liquid-glass-ui-20261207/final-browser/browser-results.json` 及同目录截图 |
| 最小路由隔离复现重跑 | `.evidence/liquid-glass-ui-20261207/route-isolation-check.mjs` | 原样重跑通过：`linkWhileLoading: null`、`linkAfterFailedLoad: null`、`applicationName: "应用工作台"` | `.evidence/liquid-glass-ui-20261207/final-route-isolation.log`<br>`.evidence/liquid-glass-ui-20261207/final-route-isolation/route-isolation-result.json` |
| 知识库受控回归 | `.evidence/liquid-glass-ui-20261207/verify-knowledge-current-theme.mjs` | `18/18` 通过 | `.evidence/liquid-glass-ui-20261207/final-knowledge-current-theme.log`<br>`.evidence/liquid-glass-ui-20261207/knowledge-regression/browser-summary.json`<br>**适配边界**：原 `scripts/verify-knowledge-ui.mjs` 包含与当前固定浅色不符的 `data-theme="dark"` 历史等待，已保留原脚本未改；仅在上述验证副本中替换为验证 `computed colorScheme === 'light'`，不宣称为未修改的原暗色脚本全过 |
| 工作台既有行为回归 | `.evidence/liquid-glass-ui-20261207/workbench-regression.mjs` | `8/8` 通过（从旧平台脚本提取的 6 项工作台行为 + 指针拖拽 + 异常检查）：覆盖生成记录抽屉草稿/焦点、键盘分栏折叠、手机分区草稿、手机记录抽屉、`RUNNING` 任务 SSE 恢复与停止并保留成功预览、320px 长标题动作不挤出、真实 `pointer` 拖拽释放覆盖层、无脚本异常 | `.evidence/liquid-glass-ui-20261207/final-workbench-regression.log`<br>`.evidence/liquid-glass-ui-20261207/workbench-regression/workbench-regression.json` |
| 五宽度与触控补充检查 | `.evidence/liquid-glass-ui-20261207/supplementary-check.mjs` | `1440 / 1024 / 834 / 390 / 320` 五宽度均无横向溢出，首页生成按钮均在视口内，桌面/平板/手机选中底板几何误差均为 `0px`；同时实测发现 `.mobile-workspace-tabs .glass-segmented-item` 在 `834 / 390 / 320px` 为 `36px`，低于设计第 5 节 `≥44px` | `.evidence/liquid-glass-ui-20261207/supplementary.log`<br>`.evidence/liquid-glass-ui-20261207/supplementary-result.json` |

- **视觉人工核验（父代理）**：已实际查看 `home-desktop`、`workbench-desktop`、`workbench-mobile`、`workbench-320px` 与部署成功等截图，布局清晰、层次与对比度符合预期。

## 3. 移动端工作台切换 `≥44px` 收尾实施与子代理自检（2026-12-07）

### 3.1 变更内容

- `ai-code-frontend/src/components/GlassSegmented.vue`：新增 `@media (max-width: 959px), (hover: none), (pointer: coarse)` 规则，将 `.glass-segmented.is-block .glass-segmented-item` 设置为 `height: auto; min-height: 44px;`，确保桌面浏览器窄视口（`< 960px`）与触控设备下移动端工作区三分区（`对话 / 预览 / 代码`）按钮高度至少 `44px`，同时不影响桌面端紧凑控件（`.mode-switcher`、`.viewport-switcher`）且不导致页面溢出。
- `scripts/verify-liquid-glass-ui.mjs`：在手机 `390px` 用例中补充 `.mobile-workspace-tabs .glass-segmented-item` 共 `3` 个按钮的真实 `boundingBox().height >= 44` 行为断言。

### 3.2 子代理收尾自检实测（本次小样式与断言修改后）

| 检查项 | 执行命令 | 实测结果 | 证据 / 输出路径 |
|---|---|---|---|
| 前端纯逻辑单测 | `yarn --cwd ai-code-frontend test` | `22/22` 通过 | 子代理命令行实测输出 |
| ESLint（`GlassSegmented.vue` 及全部变更 TS/Vue） | `(cd ai-code-frontend && ./node_modules/.bin/eslint src/components/AppCard.vue src/components/CreationPromptInput.vue src/components/GlassSegmented.vue src/components/GlobalHeader.vue src/components/KnowledgeToggle.vue src/pages/HomePage.vue src/pages/app/AppChatPage.vue src/utils/deployState.ts tests/deployState.test.ts)` | `0` 错误 `0` 警告 | 子代理命令行实测输出 |
| Prettier 格式检查 | `(cd ai-code-frontend && ./node_modules/.bin/prettier --check src/components/GlassSegmented.vue ../scripts/verify-liquid-glass-ui.mjs)` | 通过 | 子代理命令行实测输出 |
| 类型检查与生产构建 | `yarn --cwd ai-code-frontend build` | `vue-tsc --build` 与 `vite build` 通过，已刷新 `ai-code-frontend/dist/` | 子代理命令行实测输出 |
| 主受控浏览器验收（含 `>=44px` 断言） | `UI_TEST_URL=http://127.0.0.1:4178 UI_EVIDENCE_DIR=.evidence/liquid-glass-ui-20261207/subagent-touch-browser PLAYWRIGHT_MODULE=/Users/daiyifei/Documents/code/llms/xiuxian-game/node_modules/playwright/index.mjs node scripts/verify-liquid-glass-ui.mjs` | `12/12` 通过，无脚本异常 | `.evidence/liquid-glass-ui-20261207/subagent-touch-browser/browser-results.json` |
| 五宽度与触控高度补充自检 | `UI_TEST_URL=http://127.0.0.1:4178 UI_EVIDENCE_DIR=.evidence/liquid-glass-ui-20261207/subagent-touch-supplementary PLAYWRIGHT_MODULE=/Users/daiyifei/Documents/code/llms/xiuxian-game/node_modules/playwright/index.mjs node .evidence/liquid-glass-ui-20261207/supplementary-check.mjs` | 五宽度无横向溢出；三选中底板几何误差 `0px`；`touchTargets` 在 `834 / 390 / 320px` 均由 `36px` 提升至 `44px` | `.evidence/liquid-glass-ui-20261207/subagent-touch-supplementary/supplementary-result.json` |

## 4. 触控 44px 收尾复验命令与交付信息

- **父代理最终复验已完成**：**触控44px收尾已通过父代理最终复验**。本次仅调整 `GlassSegmented.vue` 窄屏/触控高度与 `scripts/verify-liquid-glass-ui.mjs` 手机高度断言；父代理已亲自执行以下对应检查并确认通过（可用 Playwright 运行时：`/Users/daiyifei/Documents/code/llms/xiuxian-game/node_modules/playwright/index.mjs`，预览服务：`http://127.0.0.1:4178`）：
  1. `yarn --cwd ai-code-frontend test` 与 `yarn --cwd ai-code-frontend build`
  2. 改动文件 `eslint` 检查
  3. `UI_TEST_URL=http://127.0.0.1:4178 UI_EVIDENCE_DIR=.evidence/liquid-glass-ui-20261207/final-browser PLAYWRIGHT_MODULE=/Users/daiyifei/Documents/code/llms/xiuxian-game/node_modules/playwright/index.mjs node scripts/verify-liquid-glass-ui.mjs`
  4. `UI_TEST_URL=http://127.0.0.1:4178 UI_EVIDENCE_DIR=.evidence/liquid-glass-ui-20261207 PLAYWRIGHT_MODULE=/Users/daiyifei/Documents/code/llms/xiuxian-game/node_modules/playwright/index.mjs node .evidence/liquid-glass-ui-20261207/supplementary-check.mjs`
- **Git 交付分支与约束**：
  - 当前本地分支：`t3/liquid-glass-ui-optimization`（交付时由父代理设置同名远程 upstream）。
  - 远端基线注意：`origin/main` 已有其他任务的提交 `f6063d6eed28b2c1e7c7415f5c5be01fcd54133b`，不得合并或覆盖。
  - 本次交付目标：父代理按用户长期授权将当前分支提交并推送至 `origin/t3/liquid-glass-ui-optimization`、设置 upstream 并核对完整远程提交哈希（不新建 PR，不执行部署）；本文档不预填已经推送或提交哈希，实际同步结果以父代理最终回复及 Git 历史为准。

## 5. 父代理最终验收结果回填

最终代码已亲自复验：单测 `22/22`、本阶段浏览器 `12/12`、知识库当前浅色回归 `18/18`、工作台行为回归 `8/8`，共 `38` 项受控浏览器检查通过；类型与生产构建、改动文件 ESLint、Prettier 和 `git diff --check` 均通过。知识库回归使用第 2 节说明的当前主题适配副本；其历史暗色脚本未改动。

首页与工作台在 `1440 / 1024 / 834 / 390 / 320px` 下无横向溢出；`834 / 390 / 320px` 工作区三个按钮高度均为 `44px`，三种设备选中底板与按钮几何误差均为 `0px`。最终摘要为 `.evidence/liquid-glass-ui-20261207/final-verification-summary.json`，主日志为 `final-unit.log`、`final-build.log`、`final-eslint.log`、`final-format.log`、`final-browser.log`、`final-workbench-regression.log`、`final-knowledge-current-theme.log`、`final-supplementary.log`；最终 UI 截图及结果位于 `final-browser/`，五宽度结果位于 `final-supplementary/`。

以上为桌面 Chrome 与窄视口的受控验证，未单独实测真机触屏，未调用真实后端、供应商模型或执行部署。Git 同步目标为 `origin/t3/liquid-glass-ui-optimization`；完整提交与远程一致性由父代理在推送后核对并报告。

## 6. 合并 main 的回归（2026-12-13）

用户批准将 UI 提交 `442bf9f` 与远程 main `128425e` 合并。首页保留首次任务提前启动和无动画阻塞跳转；工作台同时保留消息组件、分页游标、SSE 实例检查、请求代次与部署状态隔离。四个冲突文件已逐处处理。

合并结果验证：前端单测 32 项通过，类型/生产构建和改动文件 ESLint 通过；UI 12 项、工作台 8 项及知识库当前浅色适配 18 项通过；补充浏览器确认任务在详情前启动且仅一次、知识开关和稳定请求 ID 保留、成功预览与待处理记录清理正确。后端最终全量 402 项：350 通过、52 条件跳过、零错误/失败。首轮 Redis 临时连接错误保留原日志，相关单类 6 项及全量复跑均通过，未改变测试或后端源码来消除该错误。

原始日志在 `.evidence/main-merge-20261213/`；工作树清理前归档至主目录 `.evidence/worktree-cleanup-20261213/`。知识库回归继续使用前文说明的浅色适配副本，未宣称历史暗色脚本原样通过；无真实供应商、业务库或部署验收。本次同步目标为 `origin/main`，分支清理不删除尚未跟踪的历史验收日志。
