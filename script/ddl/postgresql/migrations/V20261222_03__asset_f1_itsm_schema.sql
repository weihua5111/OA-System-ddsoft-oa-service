-- ============================================================================
-- 设备资产管理系统 F1 · ITSM 赛道业务表（V20261222_03）
-- 为什么沿用 M1/M2/F0 列约定：雪花 ID / 显式 del_flag / 显式 revision / tenant_id /
-- 四审计列 / 无外键 / 部分索引带 WHERE del_flag='0' / 金额 numeric / 枚举 varchar。
-- Flyway 自管事务，脚本内不写 BEGIN/COMMIT；DDL 全部 IF NOT EXISTS 保证幂等。
-- ============================================================================

-- SLA 策略；响应/解决/升级时限按优先级与站点匹配
CREATE TABLE IF NOT EXISTS fe_asset_sla_policy (
  id bigint NOT NULL,
  policy_name varchar(128) NOT NULL,
  priority varchar(16),
  site varchar(64),
  biz_line varchar(64),
  response_min int,
  resolve_min int,
  escalate_min int,
  escalate_to varchar(128),
  status varchar(16) DEFAULT 'ACTIVE',
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_sla_policy IS 'SLA 策略；响应/解决/升级时限按优先级与站点匹配';
COMMENT ON COLUMN fe_asset_sla_policy.policy_name IS '策略名称';
COMMENT ON COLUMN fe_asset_sla_policy.priority IS '优先级 P1/P2/P3/P4';
COMMENT ON COLUMN fe_asset_sla_policy.site IS '站点';
COMMENT ON COLUMN fe_asset_sla_policy.biz_line IS '业务线';
COMMENT ON COLUMN fe_asset_sla_policy.response_min IS '响应时限分钟';
COMMENT ON COLUMN fe_asset_sla_policy.resolve_min IS '解决时限分钟';
COMMENT ON COLUMN fe_asset_sla_policy.escalate_min IS '升级阈值分钟';
COMMENT ON COLUMN fe_asset_sla_policy.escalate_to IS '升级对象';
COMMENT ON COLUMN fe_asset_sla_policy.status IS '状态 ACTIVE/DISABLED';
CREATE UNIQUE INDEX IF NOT EXISTS uk_itsm_sla_policy_1 ON fe_asset_sla_policy (tenant_id, policy_name) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_itsm_sla_policy_1 ON fe_asset_sla_policy (tenant_id, priority) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_itsm_sla_policy_2 ON fe_asset_sla_policy (tenant_id, status) WHERE del_flag = '0';

-- SLA 计时；截止=开始+时限，超时置 breach_flag 并升级
CREATE TABLE IF NOT EXISTS fe_asset_sla_record (
  id bigint NOT NULL,
  biz_type varchar(32),
  biz_id varchar(64),
  policy_id bigint,
  start_time timestamp,
  response_due timestamp,
  resolve_due timestamp,
  responded_at timestamp,
  resolved_at timestamp,
  breach_flag int DEFAULT 0,
  escalate_level int DEFAULT 0,
  status varchar(16) DEFAULT 'RUNNING',
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_sla_record IS 'SLA 计时；截止=开始+时限，超时置 breach_flag 并升级';
COMMENT ON COLUMN fe_asset_sla_record.biz_type IS '业务类型';
COMMENT ON COLUMN fe_asset_sla_record.biz_id IS '业务单据ID';
COMMENT ON COLUMN fe_asset_sla_record.policy_id IS '策略ID';
COMMENT ON COLUMN fe_asset_sla_record.start_time IS '开始时间';
COMMENT ON COLUMN fe_asset_sla_record.response_due IS '响应截止';
COMMENT ON COLUMN fe_asset_sla_record.resolve_due IS '解决截止';
COMMENT ON COLUMN fe_asset_sla_record.responded_at IS '实际响应时间';
COMMENT ON COLUMN fe_asset_sla_record.resolved_at IS '实际解决时间';
COMMENT ON COLUMN fe_asset_sla_record.breach_flag IS '是否超时 1/0';
COMMENT ON COLUMN fe_asset_sla_record.escalate_level IS '升级级别';
COMMENT ON COLUMN fe_asset_sla_record.status IS '状态 RUNNING/RESPONDED/RESOLVED/BREACHED';
CREATE INDEX IF NOT EXISTS idx_itsm_sla_record_1 ON fe_asset_sla_record (tenant_id, biz_type, biz_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_itsm_sla_record_2 ON fe_asset_sla_record (tenant_id, policy_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_itsm_sla_record_3 ON fe_asset_sla_record (tenant_id, status) WHERE del_flag = '0';

-- CMDB 依赖；影响分析正向遍历 DEPEND_ON 边并防环
CREATE TABLE IF NOT EXISTS fe_asset_ci_relation (
  id bigint NOT NULL,
  from_asset_id bigint,
  to_asset_id bigint,
  relation_type varchar(16),
  status varchar(16) DEFAULT 'ACTIVE',
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_ci_relation IS 'CMDB 依赖；影响分析正向遍历 DEPEND_ON 边并防环';
COMMENT ON COLUMN fe_asset_ci_relation.from_asset_id IS '起点资产ID';
COMMENT ON COLUMN fe_asset_ci_relation.to_asset_id IS '终点资产ID';
COMMENT ON COLUMN fe_asset_ci_relation.relation_type IS '关系类型 DEPEND/DEPEND_ON/HOSTED_ON';
COMMENT ON COLUMN fe_asset_ci_relation.status IS '状态 ACTIVE/DISABLED';
CREATE INDEX IF NOT EXISTS idx_itsm_ci_relation_1 ON fe_asset_ci_relation (tenant_id, from_asset_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_itsm_ci_relation_2 ON fe_asset_ci_relation (tenant_id, to_asset_id) WHERE del_flag = '0';

-- 变更影响；登记变更同时分析受影响资产并留痕
CREATE TABLE IF NOT EXISTS fe_asset_change_impact (
  id bigint NOT NULL,
  asset_id bigint,
  change_desc varchar(500),
  impact_level varchar(16),
  affected_asset_ids text,
  status varchar(16) DEFAULT 'DONE',
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_change_impact IS '变更影响；登记变更同时分析受影响资产并留痕';
COMMENT ON COLUMN fe_asset_change_impact.asset_id IS '变更资产ID';
COMMENT ON COLUMN fe_asset_change_impact.change_desc IS '变更描述';
COMMENT ON COLUMN fe_asset_change_impact.impact_level IS '影响级别 HIGH/MEDIUM/LOW';
COMMENT ON COLUMN fe_asset_change_impact.affected_asset_ids IS '受影响资产ID集合JSON';
COMMENT ON COLUMN fe_asset_change_impact.status IS '状态 DONE';
CREATE INDEX IF NOT EXISTS idx_itsm_change_1 ON fe_asset_change_impact (tenant_id, asset_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_itsm_change_2 ON fe_asset_change_impact (tenant_id, impact_level) WHERE del_flag = '0';
