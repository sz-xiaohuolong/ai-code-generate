# 实施与验收记录

当前状态：PARTIAL（整体范围）；当前授权内的兼容修复与受控工程验证通过，实现提交已同步。真实供应商耗时和安全隔离迁移尚未执行。

## 创建边界、生成矩阵与首次启动的追加验证

本轮补齐逐组合证据，修复创建时超限需求和应用名截断补充字符的问题；首页应用创建成功后立即提交首次任务，与原消失动画并行，工作台接续服务器或首页结果。独立审查发现的往返导航丢失明确拒绝、跨标签页内存覆盖新意图均已复现并修复，见 [REVIEW.md](REVIEW.md)。

| 检查 | 当前结果 | 原始证据 |
|---|---|---|
| 默认 Maven 全套 | 348 通过、50 按条件跳过、0 失败／错误，总计 398 | `default-tests-followup.log` |
| 隔离数据库／工作台浏览器 | 35 通过、0 失败／错误／跳过 | `explicit-database-followup.log`、`trace-browser-followup/` |
| 页面主指标 | 旧、新前端各 12 业务路径通过；新版另有 4 项恢复检查通过 | `ui-{baseline,candidate}-final.log`、对应目录 `report.json` 与 `recovery-*/result.json` |
| 前端全套 | 27 通过；类型／生产构建和修改文件 lint 通过 | `handoff-review-green.log`、`handoff-review-build.log`、`handoff-review-lint.log` |
| 性能比较脚本 | 3 项通过 | `performance-comparison-followup.log` |
| 生产 JAR | 离线完整打包通过 | `backend-package-followup.log` |

默认测试仍不调用真实供应商或连接业务库；新增页面类默认 5 项跳过，已经按独立参数实际运行，不能同时将跳过计为通过。知识开启矩阵新增已有源码的六个参数场景，当前 12 组合均覆盖固定来源、需求和旧源码保持；构建、浏览器和知识检索仍为受控边界，详见 [GENERATION_MATRIX.md](GENERATION_MATRIX.md)。

前后页面测量的后端源码／编译摘要、数据集、业务断言、环境与产物摘要一致，前端构建摘要不同。首次请求起点从 861.5～878.1 毫秒提前至 21.1～23.9 毫秒，六条新建路径总耗时的单次样本为 1.21～2.21 倍；修改场景有升有降，不归因于提前启动。完整逐场景记录和源码归档见 [UI_MEASUREMENT.md](UI_MEASUREMENT.md)。这仍不是稳定倍率、真实供应商或 100 倍验收。

失败证据保留：`ui-latency-candidate.log` 中的拒绝场景曾失败，诊断证明测试 filter 提前返回而缺少 CORS 响应头；只修测试夹具后单跑及最终完整运行通过。`ui-navigation-red.log` 复现往返导航后错误自动重试，`ui-navigation-green.log` 及最终完整运行证明修复；`handoff-review-red.log` 保留内存旧值复现。未修改生产 CORS 或 S1 安全边界。

本轮独立 MySQL 端口为 56085，全部检查后已核对 PID 的数据目录并关闭该实例，测试端口 56085／56086 已释放；数据和证据保留，详见 `cleanup-followup.json`。原业务服务和数据库未停止或修改。

增量实现提交 `bb2511a4cc77542bd75d42affd84f0b1429cf849` 已正常推送 `origin/main` 并核对完整远端哈希一致，回执为 `code-push-followup.log`、`code-sync-followup.json`；未部署。该提交后的文档回执另行提交同步，不修改受测实现。S1 隔离安排与 S2 真实调用预算的问题仍未获得用户答复，整体保持 PARTIAL，100 倍主目标尚未验收。

## 上一轮受控验证

| 检查 | 当前结果 | 原始证据 |
|---|---|---|
| 普通 Maven 测试 | 339 通过、45 按条件跳过、0 失败／错误 | `default-tests-final.log`；总计 384，跳过不计为通过 |
| 显式隔离数据库／浏览器 | 35 通过、0 失败／错误／跳过 | `explicit-database-tests.log`、`trace-browser-final/` |
| 新质检输入与生成交付回归 | 27 通过，涵盖两模式、Vue 真实构建／挂载、知识固定上下文、字面提示词与源码收集 | `quality-payload-green.log` |
| 前端 | 22 单测通过；类型／生产构建、所有修改源文件专项 lint 通过 | `frontend-final-tests.log`、`frontend-production-final-build.log`、`frontend-final-lint.log` |
| 性能比较脚本 | 3 项通过 | `performance-comparison-tests.log` |
| 生产 JAR | 完整打包通过 | `backend-package-final.log` |
| 完整受控评测 CLI | 24 条符合预期：12 业务、12 工程；78 次受控协议调用；退出 0 | `cli-fixture-all.log`、`cli-runs/3a4c77de-cf0c-454d-8814-ab89a5ddc31e/` |

CLI 的实际生成终态为 18 成功、2 失败、2 取消、2 超时；工程 PASS 表示故障符合预期，不表示全部生成成功。两条预期追踪缺口与四条用量不完整的取消／失败样本继续保留在分母中。未调用付费供应商，未执行部署或业务库迁移。

最终局部任务基准各 2 次预热、7 次有效样本：基线中位数 790.883167 毫秒，候选 432.994875 毫秒，约 1.83 倍；完整输出 SHA-256 相同。最终候选范围 374.67～500.41 毫秒，基线 731.87～851.92 毫秒。质检正文的独立字符量比较见 `quality-payload-comparison.json`：46281 → 1904，减少 95.886%。以上均不支持宣称真实供应商端到端提速或达到 100 倍。

## 交付状态

实现提交 `5fe4f26fa3f8ce1841dc98b0282476f4e1b89e49` 已从当前任务分支正常推送 `origin/main`，远端完整哈希与本地提交一致（`code-sync.json`、`code-push.log`）。推送前确认远端仍为开工提交，未强推、创建远端分支、PR、Tag 或部署；当前任务分支保留。

随后从干净的已提交源码重跑完整 CLI：`20e45452-a027-4d77-bfae-b3a67f206282`，24 条继续符合预期、78 次受控调用、退出 0。报告记录 `gitRevision=5fe4f26...`、`dirty=false`、`recoverable=true`，受测源码和编译摘要可核对；源码另存 `candidate-source.tar`。以 `cli-committed.log` 及 `cli-committed-runs/<运行编号>/` 为最终 CLI 证据，早期未提交运行的恢复限制不被改写。

临时 MySQL 使用独立目录、随机端口 62103，全部验证后仅关闭该实例；原业务服务未停止或替换。原始日志、报告、截图和测试实例数据保留在忽略目录中。该记录只补充交付事实，不改动实现或扩展 S1／S2 授权。

## 基线

- 源码：`8c3e11b932b06abbbf02fafbea8b1ea3a135339d`。
- 证据：`.evidence/engineering-hardening-20261207/baseline-source.tar`、`baseline-environment.json`、`baseline-test-selection.json`。
- 测试选择：显式排除启动完整业务应用、真实模型／图片服务及需要指定隔离 MySQL 的测试；隔离 Redis 使用随机端口和临时进程。

## 检查过程与早期结果

- 前端基线 17 项通过及生产构建通过；首次修改后 21 项通过，继续补充快照乱序检查。
- 后端基线 324 项，322 通过、2 项因已安装两个 HTTP 客户端而初始化失败。显式复用已有 SpringRestClient 后，首批 24 项通过。
- 扩大至真实独立 MySQL／Redis、Vue 构建和 Chrome 的 368 项集成回归：367 通过，浏览器工作台夹具 1 项错误。原始结果保存于 `integration-regression.log`，不得记为全部通过。
- 同秒跨页消息已通过真实 MySQL 执行生成 SQL 验证，共 13 条、每页 10 条，无遗漏且不包含另一应用。
- 任务局部基准：固定 10000 片段、290000 字符，双方输出摘要相同，各 2 次预热、7 次有效样本。中位数 790.883167 → 431.7855 毫秒，约 1.83 倍。只包含真实任务服务及隔离 Redis，不包含模型、构建和浏览器。
- 新比较入口：`python3 scripts/compare_task_performance.py <基线报告> <候选报告> --output <比较报告>`。检查输入规模、输出摘要、Java 版本及样本有效性，原始结果在 `task-{baseline,candidate,comparison}.json`。
- 依赖安装实验见 `dependency-probe.json`；暖 npm 缓存后独立复制约节省 0.16 秒，未引入复杂跨任务缓存。
- 默认 `./mvnw -o test`：338 项通过、45 项按条件跳过，0 失败／错误（`default-tests.log`）。随后显式开启隔离数据库与浏览器的 35 项全部通过（`explicit-database-tests.log`）；外部模型／图片、真实索引及性能基准继续单列。真实环境测试不是被删除，而是保留显式开启参数。
- 后端完整打包通过（`backend-package-online.log`）。首次离线打包因本机缺少锁定版本的 Maven JAR 插件失败，正常解析依赖后通过，没有改依赖版本。
- 质检正文将源码错误当模板的问题已由失败用例复现；修复覆盖生成、路由、质检、图片规划与收集，真实本地 SSE 工具续调验证通过。文件收集提前跳过产物树和符号链接，依赖锁文件由真实安装／构建处理。仓库 Vue 夹具的质检输入由 46281 降至 1904 字符，减少约 95.9%；相关 27 项回归通过，原始日志 `quality-payload-{red,green}.log`。这是实际字符量，不是 Token、供应商质量或耗时测量。

## 浏览器验证的重新规划记录

连续页面等待失败后停止重复试改，按工作流记录重新规划：旧测试绑定 localhost:8123／23317 和过时文案。诊断页面及控制台显示登录进入本机已有 IPv6 服务，夹具端点返回 404；改用随机 IPv4 端口后又确认 `request.ts` 写死 API 地址，单独提供 Vite 环境变量不会生效。

新的源码证据已明确根因：API 地址没有配置入口。修复方案为保留原默认地址并增加 `VITE_API_BASE_URL`，浏览器夹具单独构建到当前证据目录，并向 Java 测试传入相同的临时端点；显式限制夹具为本机 IPv4。后续验证按此新方案恢复，禁止停止或替换用户正在运行的业务服务。失败的页面、控制台与原始日志保留，未修改业务数据。
