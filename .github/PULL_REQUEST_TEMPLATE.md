## 变更说明

<!-- 说明本次变更解决了什么问题、影响范围、验证方式 -->

## 风险分层标注（v5.2 §2.2 / §8.1）

FeatureRecord 的 `risk_tier` 必须与本栏一致；变更分层需走 ADR（Owner 申请、架构评审确认）。

- [ ] `high` 高风险：L3/L4 写；涉金额、权限、跨人、不可逆 → N-01～N-16 全套
- [ ] `medium` 中风险：L1/L2 写；可逆 → N-01～N-16 全套（N-11 ≥50、N-14 压测冒烟；Parity 裁剪需 ADR）
- [ ] `low` 低风险：只读查询/解释/检索 → N-01、N-02、N-03（仅 QUERY）、N-05、N-06、N-07（简化）、N-08（抽样）、N-11（≥20）、N-12、N-13、N-15、N-16；N-04/N-09 可选，N-10 不适用
- [ ] `unclassified` 仅限尚未判定：必须由 Owner 申请、架构评审确认后改为 `high|medium|low`，不得直接合并

> 任何层级都不得省略：权限与数据范围（N-05）、安全评审（N-12）、可观测（N-13）、语义登记（N-16）与兜底路径。

## 新功能 16 项机器门禁（N-01～N-16，§8.1）

与本 PR 相关的 FeatureRecord 已写入 `risk_tier` 与 `gates.N-01～N-16`，逐项勾选（不适用项在 PR 说明原因）：

- [ ] N-01 功能归属/Owner/优先级/任务编号已登记到 `spec/features/registry.json`
- [ ] N-02 ObjectType 已注册（属性/状态机/关系/敏感级）
- [ ] N-03 Action Manifest 已注册（Schema/业务口径/前置条件/状态影响/风险/权限/幂等/补偿/DRY-RUN/SLO）
- [ ] N-04 Event Envelope 已定义并写 Outbox
- [ ] N-05 Policy-as-Code 规则 + 允许/拒绝/边界测试
- [ ] N-06 ContextProvider + 权限裁剪 + 敏感字段脱敏
- [ ] N-07 Memory/Knowledge 范围、TTL、隔离、删除策略明确
- [ ] N-08 传统工作台页面/路由/表单/按钮/快捷键/导出/打印兼容，并建立 UI Parity
- [ ] N-09 AI 原生入口（意图/Copilot/Agent 至少一个）与确定性确认/回退页；低置信度可转人工
- [ ] N-10 Agent Manifest（如涉及）：权限上限、预算、KPI、评测、人工升级
- [ ] N-11 Golden Set ≥50 条（核心 ≥200 条）与阈值
- [ ] N-12 安全评审：越权/PII/注入/XSS/重放/审计
- [ ] N-13 Trace/指标/告警/成本可归集
- [ ] N-14 性能预算与降级方案，且通过压测冒烟
- [ ] N-15 SPDX/依赖许可证/SBOM/API/ADR/升级回滚/CHANGELOG/用户文档齐全
- [ ] N-16 语义登记（v5.0）：涉及的指标、术语、规则、状态机已登记，口径唯一，测试样例通过

## 自检清单

- [ ] 我能逐行解释本次提交的所有代码
- [ ] 动手前已搜索过仓库中是否已有同类实现（避免复制粘贴）
- [ ] 新增抽象有明确理由（复用点 ≥2 或消除了实质重复）
- [ ] 注释解释的是"为什么"，不是复述代码在做什么
- [ ] 新增/修改的行为有对应测试，且测试包含真实断言
- [ ] 按"人工编写"标准审查了格式：缩进、空行、import 顺序、语句不挤行
- [ ] 未引入新的 `@Disabled` 架构规则；若引入已同步更新 `scripts/arch/arch-debt.json`
- [ ] 新增 Controller 已声明 `@SaCheck*` 或 `@SaIgnore`（后者需登记 `ANONYMOUS-ENDPOINTS.md`）
- [ ] 生产配置未引入公开密钥兜底值

## 变更规模

<!-- 单 PR 建议 ≤500 行。超过请在下方说明拆分理由。禁止一个 PR 同时引入新模块与完整实现。 -->

- [ ] 本 PR ≤500 行，或已在下方说明无法拆分的理由

## 门禁

- [ ] `./mvnw -B -ntp verify -Pci` 通过
- [ ] CI 全部守卫通过（stdout / 鉴权 / 类大小 / 架构债务 / 测试质量 / 密钥默认值）
- [ ] `python scripts/ai-native/spec_lint.py` 通过（含 N-01～N-16 风险分层门禁；可用 `--strict-gates` 检查 pending 项）
