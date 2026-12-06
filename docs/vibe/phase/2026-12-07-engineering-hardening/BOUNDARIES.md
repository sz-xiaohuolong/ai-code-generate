# 边界与验证覆盖

“已覆盖”表示对应受控检查通过，不表示证明不存在未知漏洞。实际运行结果与命令以 VERIFICATION.md 为准；历史测试只在本轮重跑或明确复用时计入。

| 条件 | 处理与证据入口 | 本轮结论 |
|---|---|---|
| 相同请求并发提交／重复订阅 | `GenerationTaskServiceTest`、`RedisTaskStoreTest` | 保留一次执行和稳定请求 ID |
| 同请求 ID 偷换输入／同应用另起任务 | 同上，含清理未完成时继续拒绝新任务 | 已覆盖 |
| 停止、租约丢失与成功发布竞争 | Redis Lua 与执行上下文检查；新增原子所有权＋停止检查 | 已覆盖；未缓存或放宽所有权 |
| 失败、取消、超时覆盖已有成功版本 | `GenerationWorkspaceTest`、任务／Redis／兼容性测试 | 已覆盖 |
| 模型包装异常保留中断标记 | `wrappedInterruptionStillRecordsUserCancellation` | 已覆盖 |
| npm 父进程退出但子进程残留 | `GenerationExecutionTest` 实际启动、结束本地 Node 子进程 | 已覆盖 |
| 资源尚未清理就释放应用 | `cleanupFailureKeepsApplicationBusyUntilResourcesAreGone` | 已覆盖 |
| 服务关闭时历史补记调度器拒绝任务 | 新增 `shutdownLeavesHistoryPendingWithoutUncaughtSchedulingError` | 已修复；Redis 待记记录保留 |
| 聚合输出达到上限／重生成清空旧输出 | 新增任务测试，100 万字符上限及 1000 片段重生成 | 已覆盖，完整终态内容一致 |
| 旧快照、字符串版本号、旧连接恢复响应迟到 | 前端快照单测与连接实例检查 | 已修复，避免终态回退和旧连接修改新任务 |
| 相同秒消息超过一页 | 双字段游标及真实隔离 MySQL，13 条分两页 | 已修复，无遗漏／重复或跨应用记录 |
| 工具消息展示重排影响分页游标 | `chatHistoryCursor.test.ts`，包含超过 JS 安全整数的主键 | 已修复，使用最早时间与主键 |
| 分页条数为零／负数，主键游标缺少时间 | 请求校验与 `ChatHistoryCursorTest` | 拒绝无效输入；旧时间游标兼容 |
| 列表先批量查用户仍逐项再查 | `AppViewTest` 验证查询次数与返回字段 | 已修复，单条查询仍保留 |
| 同时存在 JDK 与 Spring HTTP 客户端 | 路由／推理模型配置及本地 SSE 协议测试 | 显式复用已有 SpringRestClient，已修复 |
| 源码和需求包含 Vue 双花括号 | `PromptLiteralTest`、真实本地工具续调协议测试 | 已修复所有同类声明式接口，不再把正文当模板 |
| 质检遍历依赖目录或读取符号链接 | `CodeQualityCheckNodeTest` | 提前跳过产物目录，不跟随链接；普通源码保留 |
| 依赖锁文件挤占质检上下文 | `qualityPayloadKeepsProjectConfigurationWithoutDependencyLockTree` 及 Vue 真实交付 | 保留业务源码／工程配置，锁文件仍参与真实 npm 安装及构建，不进入模型质检正文 |
| ZIP 打包跟随项目外链接 | `ProjectDownloadServiceTest` | 已修复，保留源码及原依赖／本地配置过滤 |
| 预览服务一次读完整资源 | `PreviewVerifier` 改为流式复制，真实 Chrome 回归 | 避免整文件字节数组；挂载与资源检查保留 |
| 创建／生成／修复的需求上下文丢失 | `VueReliabilityIntegrationTest`、原生完整性与记忆测试 | 两模式、已有／空源码、有限修复受控回归 |
| 私有资料的固定版本、删除／替换竞争 | `KnowledgeStoreTest`、`KnowledgePipelineIntegrationTest` 等 | 真实隔离数据库与受控模型；真实向量质量单列 |
| 追踪故障、缺失用量、异步迟到与越权 | 追踪存储／恢复／工作台浏览器回归 | 保留缺口和完整分母；仅所有者可查 |
| 评测输入、输出或运行环境不一致 | 原评测比较器；新增任务性能比较脚本及 3 项自检 | 拒绝不满足条件的严格比较 |
| 测试 localhost 指向本机业务服务 | 夹具使用 IPv4、独立端口和单独前端构建；浏览器控制台和页面证据 | 已修复，不停止或替换业务服务 |

## 需要继续决定或验证的事项

1. CORS 任意来源携带 Cookie、聊天正文 HTML、同源预览及宿主构建／浏览器隔离：具体方案与决定见 ARCHITECTURE_REVIEW.md 的 S1。当前保持用户待决定的边界。
2. 真实供应商的生成质量、完整用户端到端耗时、成本与高并发容量：需要 S2 预算及对应环境，局部 1.83 倍不代表这些指标。
3. 知识库中文保留集的历史误匹配、真实索引环境及模型版本：本轮不降低阈值或冒充质量问题已全部解决。
4. 多实例下本地成功文件与 Redis 指针的一致性、成功版本磁盘增长、长时间数据库故障后的历史积压：需容量与故障演练，不能仅凭单机回归宣称完备。
5. 删除应用是否同时停止任务、下架已部署站点和清理历史产物：现有软删除语义与长期公开站点的取舍需要明确产品决定，本轮不静默扩大删除范围。
6. 遗留应用在视图转换时补写缺失代码类型可能触发模型路由；输出护栏按关键词判断也可能拒绝正常登录表单源码。改变补写和护栏策略须明确兼容与安全范围，当前仅记录，未取消现有保护。
