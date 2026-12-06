# 实施与验收记录

当前状态：PARTIAL（整体范围）；当前授权内的兼容修复和受控工程验证通过，正在完成代码同步。真实供应商耗时和安全隔离迁移尚未执行。

## 最终受控验证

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

代码提交与远程同步已获长期授权。实际任务分支为 `t3/optimize-performance-and-refactor-codebase`，没有 upstream；远端 `origin/main` 核对为开工提交 `8c3e11b932b06abbbf02fafbea8b1ea3a135339d`。本轮按仓库已指定的 `origin/main` 目标正常推送已验证提交，提交和远程回执在完成后补记；不新建远端分支、PR 或 Tag。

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
