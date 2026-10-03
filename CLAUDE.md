# oa-service 项目规则（Claude Code）

本项目遵循《TDD 开发执行规范（Vue3 + SpringBoot）》。完整规范见单一主文件，请直接阅读：

@D:/dev/.ai-rules/tdd-standard.md

## 要点速记

- 核心循环：红 → 绿 → 重构；Bug 修复必须附带可复现的单元测试。
- 后端：Service 业务逻辑必须单测，使用 JUnit5 + Mockito，不连真实数据库。
- 前端：工具函数 / hooks / 表单校验必须 Vitest 单测，组件测试用语义化查询而非 class/id 选择器。
- 禁止无效假断言、禁止 `@Disabled` 积压失败测试。
- 测试与实现同 MR 提交。

> 主文件修改后无需改本文件；本文件仅做引用指针。
