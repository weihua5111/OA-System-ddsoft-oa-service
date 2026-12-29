-- =============================================================================
-- 流程超级智能化 · 治理收口（T-01 系统直通审计绑定 / T-07 状态命名与默认值 / T-09 索引与注释）
-- 版本：V20270218_01（紧接 V20270217_02，flyway_schema_history 当前最高 20270217.02，无撞号）
-- 纪律：纯新增对象（ADD COLUMN IF NOT EXISTS / CREATE INDEX IF NOT EXISTS / COMMENT ON）
--       与列默认值变更（SET DEFAULT，只影响后续 INSERT，不重写/不 UPDATE 既有业务行）；
--       不删除、不修改任何存量业务数据；本迁移不由开发机本地执行，由 F 包起服务时 Flyway 应用。
-- =============================================================================

-- -----------------------------------------------------------------------------
-- T-07(a) 直通记录状态默认值对齐实现：
--   能力层始终“先插 PENDING，审批成功且二次核验任务已办后才 markApproved=AUTO_APPROVED”，
--   原列默认值 'AUTO_APPROVED' 与该语义相反（裸 INSERT 会产生假成功记录），改为 'PENDING'。
--   注意：SET DEFAULT 不影响已存在行的 status 值；旧 ROLLED_BACK 字面量由应用层兼容读识别。
-- -----------------------------------------------------------------------------
ALTER TABLE fe_wf_auto_approve_record ALTER COLUMN status SET DEFAULT 'PENDING';

-- -----------------------------------------------------------------------------
-- T-01 受审计系统直通：一次性 nonce 绑定线程令牌 + HITL 确认人留痕。
--   created_by 对系统旁路台账写 '0'（系统账号标记，网关守卫据此识别）；
--   confirmed_by 保留实际发起 HITL 确认的管理员 userId，避免人工授权链丢失。
-- -----------------------------------------------------------------------------
ALTER TABLE fe_wf_auto_approve_record ADD COLUMN IF NOT EXISTS bypass_nonce varchar(64);
ALTER TABLE fe_wf_auto_approve_record ADD COLUMN IF NOT EXISTS confirmed_by varchar(64);

-- -----------------------------------------------------------------------------
-- T-07(b) 三张新表中文注释（V20270217_01 策略/记录、V20270217_02 审批后动作账本）
-- -----------------------------------------------------------------------------
COMMENT ON TABLE fe_wf_auto_approve_policy IS '流程低风险自动直通策略表（按租户+表单键配置阈值/抽样率/回滚窗口/版本，缺省由应用层兜底）';
COMMENT ON COLUMN fe_wf_auto_approve_policy.id IS '主键';
COMMENT ON COLUMN fe_wf_auto_approve_policy.tenant_id IS '租户ID（fe_wf_* 为 bigint 口径，0=平台默认）';
COMMENT ON COLUMN fe_wf_auto_approve_policy.form_key IS '表单/流程定义键；* 表示租户级通配策略，精确键优先';
COMMENT ON COLUMN fe_wf_auto_approve_policy.enabled IS '是否启用；网关系统直通守卫要求当前租户存在 enabled=true 的策略，缺表/无行/停用均 fail-closed';
COMMENT ON COLUMN fe_wf_auto_approve_policy.amount_threshold IS '直通金额阈值（元），超过则不允许自动直通';
COMMENT ON COLUMN fe_wf_auto_approve_policy.sampling_rate IS '审批后抽样审计比例（0~1）';
COMMENT ON COLUMN fe_wf_auto_approve_policy.rollback_window_hours IS '直通记录允许登记回滚的窗口（小时）';
COMMENT ON COLUMN fe_wf_auto_approve_policy.policy_version IS '策略版本号，写入直通记录与审批意见，便于审计追溯';
COMMENT ON COLUMN fe_wf_auto_approve_policy.create_time IS '创建时间';
COMMENT ON COLUMN fe_wf_auto_approve_policy.update_time IS '更新时间';

COMMENT ON TABLE fe_wf_auto_approve_record IS '低风险自动直通审批记录表（先 PENDING 落库，审批成功且任务二次核验已办后才置 AUTO_APPROVED；回滚登记为 ROLLED_BACK_RECORDED，旧值 ROLLED_BACK 兼容读）';
COMMENT ON COLUMN fe_wf_auto_approve_record.id IS '主键';
COMMENT ON COLUMN fe_wf_auto_approve_record.record_id IS '直通记录业务ID（UUID），审批意见与审计日志引用';
COMMENT ON COLUMN fe_wf_auto_approve_record.tenant_id IS '租户ID（bigint 口径）';
COMMENT ON COLUMN fe_wf_auto_approve_record.task_id IS '流程任务ID（fe_wf_task.task_id），(tenant_id,task_id) 唯一保证幂等';
COMMENT ON COLUMN fe_wf_auto_approve_record.instance_id IS '流程实例ID';
COMMENT ON COLUMN fe_wf_auto_approve_record.form_key IS '表单/流程定义键，用于匹配策略';
COMMENT ON COLUMN fe_wf_auto_approve_record.applicant_id IS '申请人/发起人ID';
COMMENT ON COLUMN fe_wf_auto_approve_record.amount IS '申请金额（元）';
COMMENT ON COLUMN fe_wf_auto_approve_record.risk_level IS '风险等级（LOW/MEDIUM/HIGH）；系统直通守卫仅放行 LOW';
COMMENT ON COLUMN fe_wf_auto_approve_record.risk_score IS '规则引擎风险评分';
COMMENT ON COLUMN fe_wf_auto_approve_record.decision IS '决策结果（PENDING/AUTO_APPROVED/BLOCKED 等；历史行可能为字面量 PENDING）';
COMMENT ON COLUMN fe_wf_auto_approve_record.policy_version IS '命中的策略版本号';
COMMENT ON COLUMN fe_wf_auto_approve_record.sampled IS '是否被抽样审计';
COMMENT ON COLUMN fe_wf_auto_approve_record.block_reasons IS '拦截原因列表（分号分隔）';
COMMENT ON COLUMN fe_wf_auto_approve_record.status IS '记录状态：PENDING=已落库待审批；AUTO_APPROVED=审批成功且二次核验已办；ROLLED_BACK_RECORDED=已登记回滚（旧值 ROLLED_BACK 仍兼容识别）';
COMMENT ON COLUMN fe_wf_auto_approve_record.reason IS '申请原因/回滚原因（截断 500 字，回滚以后缀追加）';
COMMENT ON COLUMN fe_wf_auto_approve_record.created_by IS '创建人；系统直通台账写 0（系统账号标记），HITL 确认管理员见 confirmed_by';
COMMENT ON COLUMN fe_wf_auto_approve_record.confirmed_by IS 'T-01 新增：本次 HITL 人工确认的管理员用户ID（系统旁路时 created_by=0，确认人留痕于此）';
COMMENT ON COLUMN fe_wf_auto_approve_record.bypass_nonce IS 'T-01 新增：系统直通一次性随机串，与线程内令牌绑定；审批成功后记录翻转即失效，崩溃重试会重新签发';
COMMENT ON COLUMN fe_wf_auto_approve_record.create_time IS '创建时间';
COMMENT ON COLUMN fe_wf_auto_approve_record.update_time IS '更新时间';

COMMENT ON TABLE fe_wf_post_action IS '审批后动作消费者账本（幂等键 tenant_id+idempotency_key，记录 PENDING/成功/失败与重试次数，不直接改流程状态）';
COMMENT ON COLUMN fe_wf_post_action.id IS '主键';
COMMENT ON COLUMN fe_wf_post_action.tenant_id IS '租户ID（bigint 口径）';
COMMENT ON COLUMN fe_wf_post_action.instance_id IS '流程实例ID';
COMMENT ON COLUMN fe_wf_post_action.task_id IS '关联流程任务ID（可空）';
COMMENT ON COLUMN fe_wf_post_action.action_type IS '后置动作类型（如通知/归档/同步等）';
COMMENT ON COLUMN fe_wf_post_action.idempotency_key IS '幂等键（租户内唯一）';
COMMENT ON COLUMN fe_wf_post_action.status IS '消费状态：PENDING/SUCCESS/FAILED 等';
COMMENT ON COLUMN fe_wf_post_action.retries IS '已重试次数';
COMMENT ON COLUMN fe_wf_post_action.detail IS '最近一次执行详情/失败原因';
COMMENT ON COLUMN fe_wf_post_action.payload IS '动作载荷 JSON 文本';
COMMENT ON COLUMN fe_wf_post_action.create_time IS '创建时间';
COMMENT ON COLUMN fe_wf_post_action.update_time IS '更新时间';

-- -----------------------------------------------------------------------------
-- T-09 性能索引（按实际查询谓词；均 IF NOT EXISTS，可重复执行）
--
-- 已评估无需新增的索引：
--   * fe_wf_auto_approve_record 守卫按 (tenant_id, task_id, record_id) 点查，
--     现有 UNIQUE uk_wf_auto_approve_task(tenant_id, task_id) 已覆盖前两列，
--     record_id 为该行附加过滤，无需再建 (tenant_id, task_id) 重复索引；
--   * 台账列表/状态扫描由 idx_wf_auto_approve_record_tenant_status(tenant_id, status) 覆盖；
--   * 策略加载按 (tenant_id, form_key IN ('*',?)) ORDER BY id DESC LIMIT 1，
--     UNIQUE uk_wf_auto_approve_policy(tenant_id, form_key) 已覆盖。
-- 新增：
--   * 守卫严格复核策略时带 enabled=true 过滤，补 (tenant_id, enabled) 部分前导索引
--     （策略表数据量小，索引主要为口径完整与后续多表单扩展预留）；
--   * 审批后动作账本列表按 tenant_id 过滤并 ORDER BY update_time DESC，
--     现有 (tenant_id, instance_id) 仅覆盖实例维度，补租户+更新时间索引。
-- -----------------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_wf_auto_approve_policy_tenant_enabled
    ON fe_wf_auto_approve_policy (tenant_id, enabled);

CREATE INDEX IF NOT EXISTS idx_wf_post_action_tenant_update
    ON fe_wf_post_action (tenant_id, update_time DESC);
