# 验证入口与复现方法

## 普通测试

```bash
./mvnw test
cd ai-code-frontend
npm test
npm run build
```

后端普通测试不启动完整业务应用、不访问真实模型或图片供应商。需要隔离 MySQL 的测试，仅在显式传入相应地址时执行；真实 Chroma／Ollama 和固定输出性能实验也保留各自的开启参数。跳过的外部用例必须与通过数量分开报告。

前端 `npm run build` 同时检查类型。ESLint 验证使用 `node_modules/.bin/eslint <本次文件>`，不运行全仓带 `--fix` 的命令覆盖其他改动。

## 隔离数据库与浏览器

数据库测试仍使用原有参数：

| 参数 | 专用库 |
|---|---|
| `trace.test.mysql.url` | `generation_trace_test` |
| `knowledge.test.mysql.url` | `knowledge_mvp_test` |
| `evaluation.test.mysql.url` | `generation_evaluation` 或其专用随机后缀库 |
| `engineering.test.mysql.url` | `engineering_hardening_test` |

示例 URL 为 `jdbc:mysql://127.0.0.1:<临时端口>/generation_trace_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC`。测试会建表或清理夹具，必须使用独立测试实例，不能指向业务数据库。本轮使用新建的独立 MySQL 数据目录、随机端口和随机端口 Redis 进程，没有读取业务数据或修改业务库。

工作台浏览器测试需要专门编译的前端和独立后端端口，避免 `localhost` 的 IPv4／IPv6 解析或已有服务影响结果。先选择空闲的 `<后端端口>`，例如：

```bash
cd ai-code-frontend
VITE_API_BASE_URL=http://127.0.0.1:<后端端口>/api npm run build-only -- --outDir ../.evidence/engineering-hardening-20261207/frontend-fixture
cd ..
./mvnw -Dtest=TraceWorkbenchBrowserTest \
  -Dtrace.test.mysql.url='<隔离测试库 JDBC URL>' \
  -Dtrace.test.api-base=http://127.0.0.1:<后端端口>/api \
  -Dtrace.test.frontend.root=.evidence/engineering-hardening-20261207/frontend-fixture \
  -Dtrace.test.evidence=.evidence/engineering-hardening-20261207/trace-browser test
```

浏览器夹具前端自动选择空闲端口，保留 Cookie／CORS、分页、手机尺寸、旧查询迟到、删除和创建诊断的检查；失败时保存页面与控制台，退出时关闭自己的服务。不要停止或替换本机已有业务服务来让测试通过。

`VITE_API_BASE_URL` 是构建时的公开地址配置，默认仍为 `http://localhost:8123/api`。修改后需要重新构建；其中不能放密钥。

## 页面提交到可用预览

使用同一独立实例与匹配 API 地址的前端生产构建。`GenerationLatencyBrowserTest` 复用固定评测集、真实生成／构建和浏览器业务断言；不加载业务应用配置，不调用真实供应商。

```bash
./mvnw -Dtest=GenerationLatencyBrowserTest \
  -Dgeneration.browser.measure=true \
  -Dgeneration.browser.api-base=http://127.0.0.1:<后端端口>/api \
  -Dgeneration.browser.frontend.root=<前端夹具绝对目录> \
  -Dgeneration.browser.output=<证据绝对目录> \
  -Dgeneration.browser.require-overlap=true \
  -Devaluation.test.mysql.url='<隔离评测库 JDBC URL>' test
```

完整运行包括 12 条业务测量和 6 项恢复检查，其中旧详情／历史迟到使用同一参数化方法展开为两个场景。`generation.browser.cases=B01` 只限制业务测量，不排除恢复检查；只运行单个方法时使用 `-Dtest=GenerationLatencyBrowserTest#方法名`。对旧前端采集基线时，仅选择 `measuresBrowserSubmissionToVerifiedInteractivePreview` 方法，并去掉 `require-overlap`，避免用新行为要求阻止旧版测量。比较方法和结果见 [UI_MEASUREMENT.md](UI_MEASUREMENT.md)。

知识开启的 12 条业务路径使用同一方法，额外传入 `-Dgeneration.browser.knowledge=true`，并将 JDBC 指向**新建空库** `generation_evaluation_kbui_<随机后缀>`。原 `EvaluationDatabase` 的五表白名单、用途标记和排他租约保持不变；取得租约后，测试才在这个一次性库执行已有的六张知识表建表语句。增加知识表后，该库会被原白名单拒绝再次打开，因此每次试跑都需新空库，不能复用普通评测库或指向业务库。

此模式从受控已发布资料开始，真实执行知识存储、可用性／版本核对、检索结果选择、请求投影、来源 Controller、任务、构建、浏览器业务断言及来源界面；查询模型和向量服务返回受控，不访问本机 Ollama／Chroma 或真实供应商。`KnowledgeBrowserFixture` 核对代码生成、质检和工具续调收到固定 V1，图片规划未收到私有片段，正式历史未保存该片段，任务来源为 `SUBMITTED` 且能在界面展开。文档上传处理由已有专用测试覆盖，本组不把预置 READY 资料当作真实入库证明。

推荐只选择上述业务方法，保留全部 12 用例、不传 `generation.browser.cases`。若知识模式下运行完整类，原知识关闭的 6 项恢复检查会明确跳过；这些检查应使用知识关闭模式另行运行，跳过不能计为通过。知识开启的耗时单列，不与此前关闭模式的前后样本混成提速结论。

## 固定输出任务性能

```bash
./mvnw -Dtest=GenerationPerformanceTest \
  -Dgeneration.benchmark=true \
  -Dgeneration.benchmark.report=.evidence/engineering-hardening-20261207/task-candidate.json test

python3 scripts/compare_task_performance.py \
  .evidence/engineering-hardening-20261207/task-baseline.json \
  .evidence/engineering-hardening-20261207/task-candidate.json \
  --output .evidence/engineering-hardening-20261207/task-comparison.json

PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover -s scripts -p test_compare_task_performance.py -v
```

基准使用固定 10000 个片段、290000 字符，通过真实任务服务和独立 Redis 执行，断言结果、输出摘要和成功指针。每组 2 次预热、7 次有效样本；比较器检查输入规模、输出及 Java 版本，并拒绝缺失、非正数、无效或不足的样本。不能将这些数字当作模型或用户端到端耗时。

基线源码和环境保存在当前证据目录的 `baseline-source.tar`、`baseline-environment.json`。跨代码版本复测应分别使用基线与候选源码，在相同环境运行同一基准；保留每轮原始报告，不挑选最快一轮作为最终结果。

## 真实外部调用

真实模型／图片和完整业务应用测试需要同时显式选择单个测试类及开启参数，例如：

```bash
./mvnw -Dtest=AiCodeGeneratorServiceTest -Dintegration.live=true test
```

这会使用本机业务配置并可能产生费用；该命令仅作维护者操作入口，本轮未执行。需要真实质量或端到端耗时验收时，优先按架构复核 S2 使用带实际出站预算的独立评测入口，不能开启整套真实测试冒充小额预算。

## S2 真实页面批次与离线补查

本轮已经使用完批准的 24 次真实模型请求。以下为入口说明，不能重置原批次后自动再次执行；新真实批次需要相应的新预算和独立证据目录。普通 `mvn test` 默认跳过页面测量与离线产物复查，不会因此隐式调用真实供应商。

真实页面模式显式增加 `generation.browser.live=true`、`generation.browser.max-model-calls`（1～24）及 `generation.browser.deadline-seconds`（1～600），只选择 `GenerationLatencyBrowserTest#measuresBrowserSubmissionToVerifiedInteractivePreview`。默认固定六个开发样本 B01、B03、B05、B08、B10、B12，拒绝静默改成小子集；失败与预算未执行的记录持续保留在六样本分母中。

`LiveBrowserModels` 从子进程环境读取四个槽位 `S2_PRIMARY_*`、`S2_ROUTING_*`、`S2_STANDARD_*`、`S2_REASONING_*`，各槽位必须显式提供 `BASE_URL`、`API_KEY`、`NAME`、`MAX_OUTPUT_TOKENS`，输出上限限定为 1～4096；可选 `THINKING=enabled|disabled`。各供应商使用原 `EvaluationLiveModels` HTTP 客户端、共享同一预算，失败请求、回退、工具续调均计数，SDK 重试与重定向关闭。凭据通过内存解析本机配置并只传给子进程，不能填入命令或报告。

独立 CLI 的 `EvaluationLiveModels` 也支持可选 `EVAL_MODEL_THINKING=enabled|disabled`；不设置时保留供应商默认值。该参数已用真实本地 HTTP／SSE 请求正文验证，没有为此访问付费供应商。

已保存的 S2 产物可离线复查，下面的命令不会调用生成模型或修改原报告：

```bash
./mvnw -o -Dtest=S2SavedArtifactReplayTest \
  -Dgeneration.s2.replay=true \
  -Dgeneration.s2.root=<本轮 s2-live 证据绝对目录> test
```

该测试针对本轮 B05／B08／B10 的具体产物与原摘要，不是通用新验收标准。结果写入独立的 `offline-diagnostics.json`，原固定断言和原始判定保留。再次复查时使用新的离线证据副本，避免覆盖旧截图。实际输入、用量和限制见 [S2_REAL_MEASUREMENT.md](S2_REAL_MEASUREMENT.md)。
