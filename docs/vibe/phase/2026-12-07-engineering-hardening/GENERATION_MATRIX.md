# 24 种生成组合与证据

每行包含知识关闭／开启两种情况，共 2 模式 × 3 类型 × 2 操作 × 2 知识选择 = 24 组合。对应测试和证据的范围必须分别理解：

- **A：受控模型、真实交付。** CLI 的模型与素材受控，实际应用、任务、工具、构建和 Chrome 断言执行；没有真实供应商质量结论。
- **B：生成机制与上下文。** 真实工厂、图、文件工具、修复与草稿准备；模型、构建结果、预览结果和知识存储／检索受控。覆盖资料固定和上下文／源码保留，不证明真实浏览器交付或模型功能等价。

| 模式 | 类型 | 操作 | 知识关闭 | 知识开启 |
|---|---|---|---|---|
| standard | html | 首次 | B01，A | `KnowledgePipelineIntegrationTest`：standard/html/false，B |
| workflow | html | 首次 | B02，A | 同上：workflow/html/false，B |
| standard | multi_file | 首次 | B03，A | 同上：standard/multi_file/false，B |
| workflow | multi_file | 首次 | B04，A | 同上：workflow/multi_file/false，B |
| standard | vue_project | 首次 | B05，A | 同上：standard/vue_project/false，B |
| workflow | vue_project | 首次 | B06，A | 同上：workflow/vue_project/false，B |
| standard | html | 修改 | B07，A | 同上：standard/html/true，B |
| workflow | html | 修改 | B08，A | 同上：workflow/html/true，B |
| standard | multi_file | 修改 | B09，A | 同上：standard/multi_file/true，B |
| workflow | multi_file | 修改 | B10，A | 同上：workflow/multi_file/true，B |
| standard | vue_project | 修改 | B11，A | 同上：standard/vue_project/true，B |
| workflow | vue_project | 修改 | B12，A | 同上：workflow/vue_project/true，B |

知识修改的六个 B 场景从此前源码准备新草稿，同时保留已有用户要求。断言旧版本和未修改源码文件保持原文、初始／此前／本轮需求正确传递、每次实际生成或修复请求持续携带固定 V1 来源、删除原资料后不重新选择来源、正式历史不被内部过程污染。它不能证明受控模型之外的实际界面功能完整保留。

## 证据定位

- A：`.evidence/engineering-hardening-20261207/cli-committed-runs/20e45452-a027-4d77-bfae-b3a67f206282/`，以各用例 `result.json` 与截图／断言为准。
- B：`.evidence/engineering-hardening-20261207/knowledge-modification-matrix.log`，12 个参数场景；另有 6 个检索前置选择场景及 1 个知识选择幂等场景，合计 19 项通过。

## 明确未证明的范围

1. 知识开启的 12 组合目前没有逐组真实供应商与真实浏览器交付证明，仍需相应环境和预算；B 不能替代 A。
2. 私有知识的真实向量检索质量、真实供应商语义保持和复杂多轮修改质量，不能由固定返回值证明。
3. 当前 CLI 的用例耗时含环境准备与独立验收，不是浏览器点击到预览可用的主指标；局部任务基准也不是该主指标。
4. 手机、断线、停止、失败和旧版本保留由已有专项测试覆盖，但没有对全部 24 组合逐个排列所有故障条件。
