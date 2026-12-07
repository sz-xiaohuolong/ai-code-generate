# 液态玻璃局部 UI 优化设计方案（Liquid Glass UI Optimization）

- **Phase 目录**：`docs/vibe/phase/2026-12-07-liquid-glass-ui/`
- **Requirement Status**：`FROZEN`
- **Design Status**：`APPROVED / IMPLEMENTED`（已完成包括移动端工作区切换 `≥44px` 收尾在内的全部设计实施与子代理自检；父代理最终复验通过，验证状态 `VERIFIED（受控前端范围）`）
- **日期**：2026-12-07
- **技术基线**：Vue 3.5 + TypeScript 5.8 + Ant Design Vue 4.2.6 + Vite 7 + 原生 CSS（零新增运行时依赖）

## 1. 用户授权与需求边界

### 1.1 用户授权来源

用户已明确批准上一轮优化方向并授权文档先行与全部 UI 实施：

- 原话 1：『好，具体UI实现请用 Gemini Hydrogen high 去实现，先沉淀设计文档，再实施UI优化。』
- 原话 2：『我是说，文档和实施都交给Gemini hydrongen high，你只负责最后的测试与更新远程代码』。

本阶段已完成需求冻结，不再次索要需求或编码授权；最终端到端验收与 Git 提交／推送由父代理执行。

### 1.2 冻结范围（In Scope）

沿用现有**蓝白浅色专业工作台**视觉基线，在少量高频、高意图交互控件中引入液态玻璃材质（CSS 近似）与连续反馈，按优先级覆盖：

1. **首页创作输入区（P1）**：多行需求输入框（保留原生 `<textarea>`）、标准/工作流模式切换（连续滑片胶囊）、个人知识库开关与资料入口、开始生成主操作按钮与提交状态反馈。
2. **工作台预览控制与操作分组（P2）**：`预览 / 代码` 模式切换与 `桌面 / 平板 / 手机` 多端视口切换的连续选中底板（以及窄屏下 `对话 / 预览 / 代码` 分区切换）、预览工具栏操作分组与间距收敛。
3. **部署按钮状态闭环（P3）**：等待（防重复请求）、成功（保留线上作品链接入口并支持再次部署）、失败（持续可见失败原因、可一键重试、异常不产生未处理 Promise rejection）。
4. **一致的局部收敛（P4）**：顶栏磨砂与导航/账户触发胶囊（`BasicLayout.vue`、`GlobalHeader.vue`）、作品卡片封面状态标签 `.deploy-state`（`AppCard.vue`）、共享 `--ui-glass-*` 语义变量（`base.css`）。

### 1.3 明确非范围（Out of Scope）

以下区域保持现有稳定、高对比度实体表面与全部既有业务行为，不做重设计或功能扩充：

- 知识库页面（`KnowledgePage.vue`）、三类管理员表格页面、登录/注册/设置/关于页面。
- 聊天消息正文（`.messages`）、工作流步骤卡片、代码查看器主体（`.code-viewer-wrapper`）。
- 后端 REST/SSE 接口、数据库 Schema、安全护栏、权限路由、标准/工作流模式语义、生成记录（`GenerationTracePanel`）、可视化点选协议（`visualEditor`）、源码打包下载及依赖版本（`package.json` / `yarn.lock`）。

## 2. 当前仓库已核验事实（以源码为准）

> 注：仓库历史进度文档曾记载暗色实验，但经核验当前前端源码已统一回固定蓝白浅色工作台，设计以源码现状为准。

| 模块 | 文件位置 | 当前源码事实 | 本次响应 |
|---|---|---|---|
| 色彩与降级基础 | [base.css](../../../../ai-code-frontend/src/assets/base.css)、[App.vue](../../../../ai-code-frontend/src/App.vue) | 已固定 `color-scheme: light`、`--ui-shell: #f8fafd`、`--ui-surface: #ffffff`、`--ui-accent: #2563eb`；`App.vue` 从 CSS 变量读取生成 Ant Design Vue `defaultAlgorithm` 主题 | 新增 `--ui-glass-*` 语义变量与 `@supports not (backdrop-filter: ...)` 实色降级，不改变原有 `--ui-*` 色板 |
| 顶栏与导航 | [BasicLayout.vue](../../../../ai-code-frontend/src/layouts/BasicLayout.vue)、[GlobalHeader.vue](../../../../ai-code-frontend/src/components/GlobalHeader.vue) | `.layout-header` 已有 `--ui-header-glass` 与 `backdrop-filter: blur(16px)`；`.user-entry` 与 `.nav-link` 为朴素底色切换 | 对账户入口、激活导航与菜单表面做轻度玻璃质感与边界收敛，保持 64px/58px 高度 |
| 首页输入与氛围 | [HomePage.vue](../../../../ai-code-frontend/src/pages/HomePage.vue)、[HomeAtmosphere.vue](../../../../ai-code-frontend/src/components/HomeAtmosphere.vue)、[CreationPromptInput.vue](../../../../ai-code-frontend/src/components/CreationPromptInput.vue)、[KnowledgeToggle.vue](../../../../ai-code-frontend/src/components/KnowledgeToggle.vue) | `.prompt-box` 已有 `blur(12px)`；`CreationPromptInput.vue` 已具备 800 字 `<textarea>`、轮播、Canvas 粒子、中文 IME `composing` 保护、减少动画降级；但 `HomePage.vue` 的 `addApp()` 成功后仍 `await animation` 才跳转；`KnowledgeToggle` 为原生无修饰 checkbox | 移除成功跳转前对动画的阻塞等待（零提交/跳转延迟）；强化 `.prompt-box` 镜面高光边与 `a-segmented` 玻璃滑片；`KnowledgeToggle` 收敛为玻璃胶囊开关并保留真实 `<input type="checkbox">` |
| 作品卡片 | [AppCard.vue](../../../../ai-code-frontend/src/components/AppCard.vue) | 已有鼠标指针光晕、`16:10` 封面与右上角 `.deploy-state` 状态标签（纯灰/绿底） | 仅将悬浮在封面上的 `.deploy-state` 收敛为轻磨砂高可读胶囊，卡片主体保持稳定白色平面 |
| 工作台切换与部署 | [AppChatPage.vue](../../../../ai-code-frontend/src/pages/app/AppChatPage.vue) | `.mode-switcher`（`role="tablist"`）、`.viewport-switcher`（`role="radiogroup"`）与 `.mobile-workspace-tabs` 均为静态背景切换；960–1150px 隐藏了 `.viewport-switcher`；`handleDeploy` 缺少重入判断与 `catch` 块，成功仅弹一次性 `Modal.success`，失败仅短暂 toast | 抽离轻量可复用 `GlassSegmented.vue`（测量滑片平移 + 方向键支持）；预览工具栏按操作分组保持 ≥8px 间距；恢复 960–1150px 可达的精简视口切换；实现完整部署状态机与内联持久反馈条 |
| 既有浏览器脚本 | [verify-platform-ui.mjs](../../../../scripts/verify-platform-ui.mjs)、[verify-knowledge-ui.mjs](../../../../scripts/verify-knowledge-ui.mjs) | `verify-platform-ui.mjs` 含历史暗色断言（`data-theme="dark"`、`rgb(9, 13, 22)` 等），与当前浅色源码不匹配 | 不削弱或篡改旧脚本语义；新增本阶段专用受控验收脚本 `scripts/verify-liquid-glass-ui.mjs` 及纯逻辑单元测试，并在文档区分历史不匹配与本次回归 |

## 3. 参考站与外部仓库检索结论

### 3.1 参考站分析（`https://liquidglass.onemorethink.dev/docs`）

重点参考其 `layout`、`tabs`、`input`、`action-button`、`card`、`installation` 文档原则，结合本项目技术栈（Vue 3 + Ant Design Vue + CSS）进行独立适配：

| 参考文档模块 | 参考站核心原则 | 本项目采纳方式 | 明确不采纳原因 |
|---|---|---|---|
| `installation` & 引擎 | 面向 React 19 + Tailwind v4 + WebGL2 + `@ui-sdk/*` | 不引入任何新运行时依赖；使用 CSS `backdrop-filter` + 内高光边框 + `transform` 缓动近似材质 | 避免引入双渲染栈/WebGL2 性能开销与跨框架耦合；**CSS 近似不宣称真实光学折射** |
| `layout` | 玻璃只用于小面积交互控件与悬浮表面；布局骨架使用普通面板；相邻独立玻璃元素间距 ≥8px | 用于首页输入胶囊、模式/视图分段控制器、操作胶囊与状态条；对话/代码/表格保持实体背景，控件组间距 ≥8px | 防止全屏滥用模糊导致对比度下降和 GPU 合成负担 |
| `tabs` (`GlassTabs` / `GlassLens`) | 选中底板在选项间连续平移（Travel），文字与图标保持静止，支持键盘方向键 | 封装轻量 `GlassSegmented.vue`，底层绝对定位高光滑片使用 `translate3d` 与宽度过渡，前景文字/图标稳定居中 | 不引入 WebGL 透镜畸变，确保中文字符在各种 DPI 下锐利可读 |
| `input` (`GlassInput`) | 短单行输入配合尾部清除液滴和下方气泡校验 | 仅借鉴与周边玻璃按钮统一的冷白高光边框与聚焦晕环；保留 `CreationPromptInput.vue` 现有多行 `<textarea>` 与错误诊断卡片 | `GlassInput` 为短文本单行组件，替换多行输入会破坏长需求编辑、中文 IME 和提交粒子 |
| `action-button` (`GlassActionButton`) | 异步按钮在点击、等待、完成态之间做连续形态过渡 | 借鉴单主动作状态连续反馈（`idle → pending → success/error`），但改为**适配可重复部署**：完成后保留线上作品直达入口与“再次部署”操作，失败保留原因与重试 | 原站单次一次性成功锁死模型不适合本项目“修改代码后多次重新部署”的工作流 |
| `card` (`GlassCard`) | 用于浮于动态背景之上的小块摘要容器 | 仅用于封面角标 `.deploy-state` 与首页输入区悬浮在 `HomeAtmosphere` 呼吸光晕上的容器 | 作品卡片正文与后台表单属于高密度阅读区，保持实体白底 |

### 3.2 `my-vault` 参考检索事实

按仓库 `AGENTS.md` 规定执行 `cix config show`、`cix ws`、`cix ws my-vault`，确认 `local` 服务器与 3 个已索引项目（`pai-study`、`zero-code-generate`、`paicli`）。针对关键词 `liquid glass`、`backdrop-filter segmented`、`deploy button vue` 进行单项目钻取并读取真实源文件：

- `pai-study/PaiFlow/console/frontend/src/pages/resource-management/database-detail/components/main-content.module.scss`：仅针对 React Ant Design `.ant-segmented` 做了静态颜色与圆角覆盖，无连续滑片定位、无玻璃降级及键盘模式适配。
- `pai-study/pmhub/pmhub-ui/src/views/workflow/deploy/index.vue`：为 Element UI 工作流部署列表页，不含顶部异步状态按钮逻辑。
- `agent-cli/paicli/docs/website/styles.css`：仅为暗色营销页顶栏应用 `backdrop-filter: blur(16px)`，与本项目已有的 `BasicLayout.vue` 顶栏同类。

结论：**已检索，未采用外部实现**。结合本项目 Vue 3.5 + `--ui-*` 设计系统独立设计与实现。

## 4. 详细交互与视觉设计

### 4.1 玻璃材质语义变量（`src/assets/base.css`）

在 `:root` 中新增（保留原有所有 `--ui-*` 变量名称和数值不变）：

- `--ui-glass-bg`: `rgba(255, 255, 255, 0.74)`
- `--ui-glass-bg-strong`: `rgba(255, 255, 255, 0.88)`
- `--ui-glass-bg-muted`: `rgba(236, 243, 252, 0.76)`
- `--ui-glass-pill`: `rgba(255, 255, 255, 0.96)`
- `--ui-glass-border`: `rgba(255, 255, 255, 0.86)`
- `--ui-glass-border-tint`: `rgba(147, 197, 253, 0.42)`
- `--ui-glass-shadow`: `0 10px 28px -10px rgba(37, 99, 235, 0.14), 0 2px 8px -2px rgba(15, 23, 42, 0.05), inset 0 1px 0 rgba(255, 255, 255, 0.92)`
- `--ui-glass-pill-shadow`: `0 2px 8px -2px rgba(37, 99, 235, 0.14), 0 1px 3px rgba(15, 23, 42, 0.06), inset 0 1px 0 rgba(255, 255, 255, 0.98)`
- `--ui-glass-blur`: `blur(14px) saturate(1.4)`

**降级规则**：

- `@supports not ((backdrop-filter: blur(1px)) or (-webkit-backdrop-filter: blur(1px)))`：自动切换 `--ui-glass-bg`、`--ui-glass-bg-strong`、`--ui-glass-bg-muted`、`--ui-glass-pill` 为高不透明度纯色，保证文本和控件边界清晰可读。
- `@media (prefers-reduced-motion: reduce)`：禁用连续滑片位移动画（0.01ms 即时到位），保留可见状态与对比度。

### 4.2 首页创作输入区（P1：`HomePage.vue`、`CreationPromptInput.vue`、`KnowledgeToggle.vue`）

1. **创作容器（`.prompt-box`）**：
   - 采用柔和纵向高光渐变与 `--ui-glass-blur`、内顶高光边及冷蓝外缘，`focus-within` 强化聚焦光环。
   - **重要业务保护**：`HomePage.vue` 提交 `createApp()` 时，立即发起 `addApp({ initPrompt, generationMode })`；仅在请求尚未结束期间播放粒子消散动画，一旦 `addApp` 成功返回立即 `router.push`，**不再 `await animation` 阻塞跳转**；若接口返回错误或网络异常，立即调用 `cancel()` 恢复完整输入文本并保留需求内容与 `creationDiagnostic` 错误诊断面板。
   - **状态区分**：创建应用成功仅跳转至工作台启动/恢复生成任务，首页按钮提示文案为“开始生成” / “正在创建”，**绝不将创建成功误报为代码生成已完成**。
2. **模式切换（`a-segmented`）**：
   - 轨道应用 `--ui-glass-bg-muted` + `blur(12px)` + 内高光边框；`.ant-segmented-thumb` 与 `.ant-segmented-item-selected` 采用 `--ui-glass-pill` + `--ui-glass-pill-shadow` + `--ui-accent` 高亮文字，并确保 `:focus-visible` 外框完整可见。
3. **个人知识库开关（`KnowledgeToggle.vue`）**：
   - 将原生复选框包裹在紧凑的液态玻璃胶囊标签内（`min-height: 34px`、移动端 `40px`，圆角 `999px`），保持原生 `<input type="checkbox">` 的键盘空格、屏幕阅读器与 Playwright `getByRole('checkbox', { name: '使用个人知识库' })` 完整语义；开启时切换为浅蓝高光胶囊态，提示段落保持实体可读排版。
4. **开始生成主按钮与灵感示例**：
   - 主按钮维持 `开始生成` / `正在创建` 文本与 `aria-label`，增加顶部内高光与微弱悬浮反馈；示例胶囊（`.sample-chip`）采用玻璃胶囊表面，间距 ≥8px（`gap: 10px`），触屏设备上不依赖 hover。

### 4.3 工作台连续选中底板与操作分组（P2：`GlassSegmented.vue`、`AppChatPage.vue`）

抽取通用轻量组件 `ai-code-frontend/src/components/GlassSegmented.vue`（无外部依赖，使用 Vue 模板引用 + `ResizeObserver`）：

1. **连续选中底板机制**：
   - 底层 `<span class="glass-segmented-indicator" aria-hidden="true">` 根据当前激活选项按钮的 `offsetLeft` 与 `offsetWidth` 计算 `transform: translate3d(x, 0, 0)` 与 `width`（容器内边距偏移自然对齐）。
   - 前景按钮文字与图标始终保持 `position: relative; z-index: 1` 且无位移，仅在状态切换时变化文字颜色与字重，避免文字抖动。
   - 通过 `ResizeObserver` 监听容器尺寸变化（含从移动端隐藏面板切回预览时的 `0 → N` 尺寸变化）及 `watch` 监听激活值变化，自动同步滑片位置。
2. **ARIA 与键盘可访问性**：
   - 支持三种语义模式：
     - `tablist`（用于工作台 `预览 / 代码`）：容器 `role="tablist"`，按钮 `role="tab"` + `aria-selected`，支持 `ArrowLeft` / `ArrowRight` / `Home` / `End` 切换并同步焦点。
     - `radiogroup`（用于工作台 `桌面 / 平板 / 手机`）：容器 `role="radiogroup"`，按钮 `role="radio"` + `aria-checked`，支持 `ArrowLeft` / `ArrowRight` / `ArrowUp` / `ArrowDown` / `Home` / `End` 切换并同步焦点。
     - `buttons`（用于移动端工作区 `对话 / 预览 / 代码`）：保留 `<button type="button" :aria-pressed="active">` 语义，兼容移动端既有单测/脚本与读屏习惯。
   - 保留各自原有可识别类名（`mode-switcher`、`viewport-switcher`、`mobile-workspace-tabs`）与 `aria-label` / `title`。
3. **操作分组与间距**：
   - 预览工具栏（`.preview-toolbar`）：左组为 `mode-switcher` 与 `viewport-switcher`（两枚独立玻璃胶囊间保持 `10px` 间距）；右组 `.canvas-action-group`（刷新预览、新窗口打开）收拢为独立紧凑玻璃动作胶囊，与左侧控件组明显区隔。
   - 解除 `@media (min-width: 960px) and (max-width: 1150px)` 对 `.viewport-switcher` 的硬隐藏，在中等桌面宽度仍可切换桌面/平板/手机视图（保证 `gap` 紧凑不溢出）。
   - 在 `GlassSegmented.vue` 中通过 `@media (max-width: 959px), (hover: none), (pointer: coarse)` 将 `.glass-segmented.is-block .glass-segmented-item` 提升为 `height: auto; min-height: 44px;`，保证桌面窄视口（`834/390/320px`）与触控设备下的移动端工作区三分区（`对话 / 预览 / 代码`）实际点击高度均 `≥44px`，同时不影响桌面端紧凑分段控件且不引发横向溢出。

### 4.4 部署按钮状态闭环与反馈（P3：`src/utils/deployState.ts`、`AppChatPage.vue`）

将部署状态迁移收敛为纯函数辅助 `src/utils/deployState.ts`（便于 `node --test` 独立测试）并在 `AppChatPage.vue` 中接入：

1. **状态定义**：
   - `status`: `'idle' | 'deploying' | 'success' | 'error'`
   - `deployedUrl`: 优先取本次 `deployApp` 返回 URL；仅当 `String(appInfo.id ?? '') === appId.value` 时才回退 `buildAppDeployUrl(appInfo.deployKey)`（通过 `resolveDeployedWorkUrl` 统一校验）。
   - `errorMessage`: 记录失败接口 `message` 或网络异常提示；站内 `router.push` 切换 `appId` 时，`hydratePage()` 立即重置 `appInfo.value = {}`、`previewVisible.value = false`、`deployState`、`deployBannerVisible` 等工作台状态，避免加载期间或详情加载失败后残留旧应用标题与线上作品链接。
   - **过期异步请求隔离**：`loadAppInfo`、`loadHistory`、`handleDeploy`、`sendMessage`、`subscribeTask`、`stopGeneration` 与 `handleDelete` 统一绑定调用时的 `hydrationEpoch`（及必要请求序号）并通过 `isActivePageRequest(epoch, requestedAppId)` 校验 `!disposed && !!requestedAppId && epoch === hydrationEpoch && appId.value === requestedAppId`；在 `A → B`、`A → B → A`（同 `appId` 不同 `epoch`）及组件卸载后，旧请求返回不再覆盖当前状态、弹窗提示或产生未处理 rejection。部署成功后调用 `loadAppInfo({ silentError: true })` 刷新详情，`loadAppInfo` 自身捕获网络异常避免未处理 rejection。
2. **完整反馈闭环**：
   - **等待态（`deploying`）**：入口逻辑层 `if (deployState.status === 'deploying') return` 严格防重复请求；按钮进入禁用与忙碌态（`aria-busy="true"`），显示旋转图标与 `正在部署…`。
   - **成功态（`success` 或已有 `deployedUrl`）**：
     - 取消阻塞式 `Modal.success` 强中断，改为在顶栏部署操作组旁提供持久的“打开作品”玻璃链接按钮（`<a :href="deployedUrl" target="_blank" rel="noopener noreferrer">`）与可点击操作反馈，同时主按钮状态清晰呈现为可再次点击的`已部署 · 再次部署`（或首次前为`部署上线`），满足**可重复部署**。
     - 在桌面和移动端（含 `320px` 极限宽度）对部署状态条做响应式收敛，确保 `.primary-action-btn` 与 `.trace-trigger` 绝不被挤出视口，不发生横向溢出。
   - **失败态（`error`）**：
     - 全链路 `try / catch / finally` 兜底，捕获网络中断、非 `0` 业务码及空 URL 响应，**绝不产生未处理 Promise rejection**。
     - 失败原因通过工作台顶栏下方持久可见的语义提示条（`role="alert"`）持续展示具体错误信息，提供“立即重试”与“关闭”按钮；同时部署主按钮变为可点击的`重试部署`提示态。

### 4.5 顶栏、账户菜单与作品卡片局部收敛（P4）

- `GlobalHeader.vue`：激活导航下划线过渡、账户按钮 `.user-entry` 微磨砂悬浮态与可见焦点轮廓，下拉菜单增加轻磨砂表面与高亮边框。
- `AppCard.vue`：封面右上角 `.deploy-state` 标签改为半透明高可读磨砂胶囊（`backdrop-filter: blur(10px)` + 实体降级），避免强反光遮挡封面内容，已部署时清晰呈现在绿底细边胶囊中。

## 5. 移动端与可访问性保障

| 维度 | 规范要求 | 实现检查点 |
|---|---|---|
| 移动端触控 | 不依赖 `:hover` 显示核心操作或状态；目标尺寸充足 | 移动端工作台切换高度 ≥44px；顶栏按钮 ≥40px；KnowledgeToggle 开关 ≥38px；部署失败提示条在小屏换行自适应 |
| 窄屏 320px 保护 | 长应用名称不挤出“生成记录”与“部署”按钮，整页无横向溢出 | 顶栏双行结构保持，`deploy-feedback-bar` 自动换行且文本 `overflow-wrap: anywhere` |
| 键盘与焦点 | 所有新控件支持 Tab 聚焦、Enter/Space 触发、方向键切换分段 | `:focus-visible` 统一 `2px solid var(--ui-accent)` 外轮廓 |
| ARIA 语义 | `tablist`/`tab`/`aria-selected`、`radiogroup`/`radio`/`aria-checked`、`aria-pressed`、`aria-busy`、`role="alert"`、`role="status"` | 完整保留并补充 |
| 环境降级 | 不支持 `backdrop-filter` 与 `prefers-reduced-motion: reduce` 均可用 | `@supports` 实色回退 + `prefers-reduced-motion` 关闭平移动画与呼吸动效 |

## 6. 验收标准与运行方式

### 6.1 验收标准（AC）

- **AC-01**：蓝白浅色基调不变，新增 `--ui-glass-*` 变量与 `@supports` 无模糊降级有效；知识库/管理表格/聊天正文/代码正文保持稳定可读底面。
- **AC-02**：首页输入框保持多行 `<textarea>`，中文 IME 组合期间 `Ctrl/Cmd+Enter` 不误触发提交；`addApp()` 成功后立即路由跳转，无动画阻塞延迟；失败时恢复输入且展示错误诊断，不将创建成功误报为代码生成已完成。
- **AC-03**：首页模式分段控件与工作台 `预览/代码`、`桌面/平板/手机`、`对话/预览/代码` 具备连续平移的高光选中底板，文字与图标本身稳定不位移；键盘 Tab 与方向键可切换，减少动画模式下即时跳转。
- **AC-04**：知识库开关保持 `checkbox` 角色与跳转资料入口，状态切换清晰可读。
- **AC-05**：工作台部署防重复点击、不产生未处理 rejection；成功展示持久“打开作品”入口且允许再次部署；失败持续可见具体原因并可重试；站内 `router.push` 切换应用时立即清理旧应用详情与部署状态（加载中或详情失败后不残留旧标题与线上入口，详情正确加载后保留历史部署入口），且 `A → B`、`A → B → A` 过期异步响应不污染当前页面。
- **AC-06**：桌面（1440px）、中等桌面（1024px）、平板（834px）、手机（390px）与极限窄屏（320px）均无横向溢出，长应用名不挤压关键动作按钮。

### 6.2 验收脚本与证据目录

- **纯逻辑单元测试**：`ai-code-frontend/tests/deployState.test.ts` 与原有 4 个测试文件（在 `ai-code-frontend/` 下执行 `yarn test`，共 22 项）。
- **静态检查与生产构建**：在 `ai-code-frontend/` 下执行 `yarn lint` / 定向 `eslint` 与 `yarn build`（含 `vue-tsc --build` + `vite build`）。
- **受控浏览器验收脚本**：`scripts/verify-liquid-glass-ui.mjs`（全部 `/api/**` 与 `/api/static/**` 请求由 Playwright 拦截，不触达真实后端、数据库、部署或付费生成模型；含站内 `router.push` 延迟/失败详情隔离、`A → B` / `A → B → A` 过期响应隔离与手机 `390px` 三分区按钮 `boundingBox.height >= 44` 断言）。另保留最小复现脚本 `.evidence/liquid-glass-ui-20261207/route-isolation-check.mjs`、知识库当前浅色回归脚本 `.evidence/liquid-glass-ui-20261207/verify-knowledge-current-theme.mjs`、工作台既有行为回归脚本 `.evidence/liquid-glass-ui-20261207/workbench-regression.mjs` 与五宽度补充脚本 `.evidence/liquid-glass-ui-20261207/supplementary-check.mjs` 供父代理复核。
  - 可用 Playwright 运行时路径：`/Users/daiyifei/Documents/code/llms/xiuxian-game/node_modules/playwright/index.mjs`
  - 运行方式（在预览服务 `http://127.0.0.1:4178` 运行且构建刷新 `ai-code-frontend/dist` 后执行）：
    1. 启动构建预览：`yarn --cwd ai-code-frontend preview --host 127.0.0.1 --port 4178 --strictPort`
    2. 运行主验收：`UI_TEST_URL=http://127.0.0.1:4178 UI_EVIDENCE_DIR=.evidence/liquid-glass-ui-20261207/final-browser PLAYWRIGHT_MODULE=/Users/daiyifei/Documents/code/llms/xiuxian-game/node_modules/playwright/index.mjs node scripts/verify-liquid-glass-ui.mjs`
    3. 重跑路由隔离复现脚本：`UI_TEST_URL=http://127.0.0.1:4178 UI_EVIDENCE_DIR=.evidence/liquid-glass-ui-20261207/final-route-isolation PLAYWRIGHT_MODULE=/Users/daiyifei/Documents/code/llms/xiuxian-game/node_modules/playwright/index.mjs node .evidence/liquid-glass-ui-20261207/route-isolation-check.mjs`
    4. 运行五宽度及触控高度补充检查：`UI_TEST_URL=http://127.0.0.1:4178 UI_EVIDENCE_DIR=.evidence/liquid-glass-ui-20261207 PLAYWRIGHT_MODULE=/Users/daiyifei/Documents/code/llms/xiuxian-game/node_modules/playwright/index.mjs node .evidence/liquid-glass-ui-20261207/supplementary-check.mjs`
- **验收记录与证据目录**：验收记录见 [VERIFICATION.md](VERIFICATION.md)，原始日志与截图位于 `.evidence/liquid-glass-ui-20261207/`（gitignored，不提交）。
