# ADR-009 轮播图删除补偿 Runbook

- 状态：Accepted
- 日期：2026-12-28
- 适用功能：PORTAL-CAROUSEL（门户轮播图管理）
- 适用动作：`carousel.delete`（L4）、`carousel.image.delete`（L4）

## 背景

`carousel.delete` 与 `carousel.image.delete` 均为 L4 不可逆逻辑删除动作，
`requires_confirmation=true`、`requires_human_approval=true`、`agent_allowed=false`。
领域实现将 `sys_carousel.del_flag` / `sys_carousel_image.del_flag` 置为 `'1'`（MyBatis-Plus `@TableLogic(value="0", delval="1")`），
同时写 `ai_outbox_event` 事件 `CarouselDeleted` / `CarouselImageDeleted`（保留 180 天，含 tenantId/aggregateId/body）。
由于 L4 不允许 Agent 自动执行，补偿以人工 Runbook 形式登记，恢复必须经人工审批并留存审计。

## carousel.delete

- 补偿目标：将误删的 `sys_carousel` 主记录及其子表 `sys_carousel_image` 恢复为逻辑可见（`del_flag='0'`）。
- 证据来源：
  1. `ai_outbox_event` 中 `event_type='CarouselDeleted'`、`aggregate_id=<id>` 的 payload（含 id/logicalDelete）；
  2. 审计日志（操作者、审批人、requestKey、时间）；
  3. 数据库备份/PITR 中 `sys_carousel` 与 `sys_carousel_image` 的历史行（恢复字段完整值）。
- 恢复步骤（仅人工在审批后执行，禁止 Agent 自动调用）：
  1. 冻结对应轮播图写入（暂停管理操作），确认误删范围与审批单号；
  2. 按 `aggregate_id` 查询 `ai_outbox_event` 与备份，核对 `id/name/style_id/status/tenant_id`；
  3. 在事务内对 `sys_carousel` 执行 `UPDATE ... SET del_flag='0' WHERE id=:id AND tenant_id=:tenantId`；
  4. 对需恢复的子图片执行 `sys_carousel_image` 的 `del_flag='0'` 恢复（仅恢复备份中存在的图片行）；
  5. 校验列表/详情接口与租户隔离，记录恢复审计与补偿结果；
  6. 若同 id 已被新数据占用，停止恢复并转人工数据修复。
- 回滚：恢复后如仍异常，重新将 `del_flag` 置 `'1'` 并保留审计记录。

## carousel.image.delete

- 补偿目标：恢复被逻辑删除的单张 `sys_carousel_image` 记录。
- 证据来源：`ai_outbox_event` 中 `event_type='CarouselImageDeleted'`、`aggregate_id=<imageId>` 的 payload；
  审计日志；备份中的图片行（含 `carousel_id/image_url/description/link_url/open_mode/sort_order/status`）。
- 恢复步骤（仅人工在审批后执行）：
  1. 核对事件 payload 与审批单，确认图片所属 `carousel_id` 与租户；
  2. 确认父轮播图 `del_flag='0'` 且未被删除；
  3. 在事务内执行 `UPDATE sys_carousel_image SET del_flag='0' WHERE id=:imageId AND tenant_id=:tenantId`；
  4. 需要时按原 `sort_order` 重排（调用经典 `/carousel/image/sort` 并留审计）；
  5. 校验详情接口图片列表与文件引用有效，记录恢复审计。
- 回滚：恢复异常时重新置 `del_flag='1'` 并保留审计记录。

## 审批与演练要求

- L4 动作执行前必须完成双人复核（Action Gateway 强制 `requires_human_approval=true` 且 Agent 调用返回 `ACTION_AGENT_FORBIDDEN`）。
- 本 Runbook 的演练需要数据库备份/PITR 环境，本轮未执行实际补偿演练（见 `evidence/BE-CAROUSEL/REPORT.md` 未完成项）。
- 恢复动作不得通过 AI Agent 自动执行，必须由具备 `carousel:manage` 与审批权限的人工操作并留痕。
