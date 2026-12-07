# 液态玻璃局部 UI 优化实施计划

- **方案依据**：[PROPOSED_DESIGN.md](PROPOSED_DESIGN.md)（`Requirement Status: FROZEN`）
- **实施主体与状态**：本阶段设计与全部前端代码／测试脚本／文档编写由 Gemini 4 Hydrogen (High) 完成（状态：`IMPLEMENTED`，触控 `44px` 收尾已实施并完成子代理自检）；`触控44px收尾已通过父代理最终复验`，并由父代理负责分支提交与远程推送（目标分支 `t3/liquid-glass-ui-optimization` → `origin/t3/liquid-glass-ui-optimization`）。
- **禁止事项**：本实施子代理不执行 `git commit`、`git push`、建 PR、部署或调用真实付费模型；不修改后端、Schema 或依赖版本；不提交 `node_modules` 或 `.evidence/`。

## 任务拆分与变更清单

| 任务 | 涉及文件 | 实施要点 | 验证入口 |
|---|---|---|---|
| **T1**：玻璃材质基线与全局局部收敛 | `ai-code-frontend/src/assets/base.css`<br>`ai-code-frontend/src/components/GlobalHeader.vue`<br>`ai-code-frontend/src/components/AppCard.vue` | 1. 新增 `--ui-glass-*` 语义变量与 `@supports not (backdrop-filter: ...)` 实色回退。<br>2. 收敛顶栏导航激活指示、账户入口玻璃悬浮态与下拉菜单材质。<br>3. 收敛作品卡封面 `.deploy-state` 为轻磨砂胶囊。 | `yarn build`、`eslint`、对比度与降级检查 |
| **T2**：首页创作输入区、模式滑片与知识库开关 | `ai-code-frontend/src/pages/HomePage.vue`<br>`ai-code-frontend/src/components/KnowledgeToggle.vue` | 1. 强化 `.prompt-box` 镜面高光边与 `a-segmented` 玻璃滑片质感。<br>2. 解除 `addApp()` 成功后 `await animation` 阻塞，确保零额外提交/跳转延迟，失败立即还原输入。<br>3. 优化 `KnowledgeToggle.vue` 为玻璃胶囊开关，保留原生 checkbox 语义与“管理资料”链接。 | 首页 IME/快捷键/失败恢复/知识库联动测试 |
| **T3**：工作台连续选中底板、操作分组与部署状态闭环 | `ai-code-frontend/src/components/GlassSegmented.vue`（新增）<br>`ai-code-frontend/src/utils/deployState.ts`（新增）<br>`ai-code-frontend/src/pages/app/AppChatPage.vue` | 1. 抽取轻量 `GlassSegmented.vue`，以 `offsetLeft/offsetWidth` + `ResizeObserver` 驱动连续平移高光底板，支持 `tablist`/`radiogroup`/`buttons` 与方向键导航、减少动画降级；在 `@media (max-width: 959px), (hover: none), (pointer: coarse)` 下将 `.is-block .glass-segmented-item` 设为 `height: auto; min-height: 44px;`，满足窄视口与触控设备 `≥44px` 目标尺寸而不影响桌面紧凑控件。<br>2. 在 `AppChatPage.vue` 接入 `预览/代码`、`桌面/平板/手机`、`对话/预览/代码` 连续底板与操作分组（间距 ≥8px），保持 960–1150px 视口切换可用。<br>3. 以 `deployState.ts` 封装部署状态流转与 `resolveDeployedWorkUrl`：`hydratePage()` 切路由时立即清空 `appInfo` 与旧工作台状态；所有异步请求（详情、历史、部署、任务流、停止、删除）按 `hydrationEpoch`（及请求序号）与 `disposed` 隔离，防止延迟/失败详情及 `A→B`、`A→B→A` 过期请求回写；部署成功静默刷新 `loadAppInfo({ silentError: true })` 且捕获异常，320px 窄屏不挤压动作按钮。 | `yarn test`、工作台切换（含 `boundingBox.height >= 44`）、部署状态与 `router.push` 隔离浏览器回归 |
| **T4**：验证准备与阶段文档同步 | `ai-code-frontend/tests/deployState.test.ts`（新增）<br>`scripts/verify-liquid-glass-ui.mjs`（新增）<br>`docs/vibe/phase/2026-12-07-liquid-glass-ui/VERIFICATION.md`（新增）<br>`DOCUMENT_MAP.md`<br>`docs/vibe/PROGRESS.md` | 1. 编写 `deployState.test.ts` 覆盖等待、成功、可重复部署、失败重试、切换应用与 `resolveDeployedWorkUrl` 隔离。<br>2. 编写受控 Playwright 验收脚本 `scripts/verify-liquid-glass-ui.mjs`（不篡改旧 `verify-platform-ui.mjs`），覆盖 `router.push` 延迟/失败详情、`A→B`/`A→B→A` 过期响应用例与手机 `390px` 三分区按钮 `boundingBox.height >= 44` 断言。<br>3. 执行 `yarn test`、`yarn build`、改动文件 `eslint`/`prettier` 与浏览器/补充脚本自检，在 `VERIFICATION.md` 清楚区分父代理此前已确认的 22/12/18/8 实测、子代理 44px 收尾自检与`触控44px收尾已通过父代理最终复验`。<br>4. 在 `DOCUMENT_MAP.md` 与 `PROGRESS.md` 真实登记实施状态、验证边界与目标交付分支（不预填 `VERIFIED` 或已同步）。 | `yarn test`、`yarn build`、`eslint`、`route-isolation-check.mjs`、`verify-liquid-glass-ui.mjs`、`supplementary-check.mjs` |

## 实施顺序

1. 已完成：读取 Impeccable 质量底线与规范要求，按 T1 → T2 → T3 → T4 完成设计、实施与路由隔离修复。
2. 已完成：根据五宽度补充实测定位 `.mobile-workspace-tabs .glass-segmented-item` 原为 `36px`，补齐 `GlassSegmented.vue` 窄屏与触控 `min-height: 44px` 及 `scripts/verify-liquid-glass-ui.mjs` 真实高度断言，并完成子代理自检与文档归档。
3. 父代理最终检查已完成：`触控44px收尾已通过父代理最终复验`；单测、类型/构建与受控浏览器检查通过，继续执行 `t3/liquid-glass-ui-optimization` → `origin/t3/liquid-glass-ui-optimization` 提交与远程推送（不新建 PR、不部署、不合并覆盖 `origin/main` 提交 `f6063d6eed28b2c1e7c7415f5c5be01fcd54133b`）。
