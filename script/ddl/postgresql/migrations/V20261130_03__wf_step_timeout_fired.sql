-- 2026-11-30 chenweihua
-- 步骤超时附加操作：记录已触发的 (实例, 步骤)，避免定时扫描重复执行。
--
-- 背景：stepTimeOut 附加操作由定时扫描 fe_wf_inst_step 触发。步骤可以长时间不办理，
-- 若只靠内存标记，重启后会重复触发；因此用本表做数据库级幂等。
-- 触发顺序：先 INSERT ... ON CONFLICT DO NOTHING 占位成功，再执行附加操作。
-- 占位成功即不再重试（保守策略：宁可少触发一次，也不重复执行外部 SQL/接口）。

CREATE TABLE IF NOT EXISTS fe_wf_step_timeout_fired (
  inst_id   varchar(64)  NOT NULL,
  step_id   varchar(128) NOT NULL,
  fired_at  timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  tenant_id varchar(20)  NOT NULL DEFAULT '000000',
  PRIMARY KEY (inst_id, step_id)
);

COMMENT ON TABLE fe_wf_step_timeout_fired IS '步骤超时附加操作触发记录（幂等）';
COMMENT ON COLUMN fe_wf_step_timeout_fired.inst_id IS '流程实例ID';
COMMENT ON COLUMN fe_wf_step_timeout_fired.step_id IS 'BPMN步骤ID';
COMMENT ON COLUMN fe_wf_step_timeout_fired.fired_at IS '首次触发时间';
