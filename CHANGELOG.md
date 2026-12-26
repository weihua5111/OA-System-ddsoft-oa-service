# Changelog

本文件记录 FlowEngine OA Service 的版本变更。版本口径遵循 SemVer，当前版本以根 `pom.xml` 为准（`6.0.0`，发布 tag 形如 `v6.0.0`）；Flyway 迁移只追加，回滚脚本位于 `script/ddl/postgresql/rollbacks/`。

## [6.0.0] - 2026-12-25

### Fixed

- **D2-07-01 公告/制度发布链路错接**：`D2NoticeActionService` 现在通过 `SysD2NoticePolicyMapper` 真正读写 `sys_d2_notice_policy`，按 `docCode`（`biz_key`）+ `tenant_id` 维度保存受控记录，以 `request_key` 和唯一索引 `uk_notice_req` 做幂等（含并发冲突回读），状态流转支持 `DRAFT` / `PENDING_REVIEW` / `ACTIVE` / `ARCHIVED`，发布新版本时自动归档同 `docCode` 旧 `ACTIVE` 记录，跨租户访问拒绝。
- **`notice.publish` 语义纠正**：`D2ActionDelegateImpl` 的 `notice.publish` 不再调用 `InfoArticleService.publish` 写资讯文章，改为委派公告策略链路 `D2NoticeActionPort.applyPolicy`；资讯文章发布保留为独立动作码 `info.article.publish`；移除未使用的 `SysNoticeApplicationService` 注入。

### Added

- 新增 `script/ddl/postgresql/rollbacks/V20270131_01..16__down.sql` 共 16 份回滚脚本，覆盖同期建表迁移（`V20270131_01..13`、`15`）、列与索引变更（`V20270131_14`）以及 jsonb→text 对齐与唯一键调整（`V20270131_16`）。

### Tests

- `D2NoticeActionServiceTest` 保留双轨六项行为不变量并补充真实断言：正常保存落库（`DRAFT`）、`request_key` 重复提交幂等、唯一键并发冲突回读、发布新版本归档旧生效版本、状态流转与非法流转拦截、跨租户流转拒绝、非法 JSON 载荷拦截。
