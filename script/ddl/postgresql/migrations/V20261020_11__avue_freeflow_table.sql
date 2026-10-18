-- 20261003-chenweihua：自由流独立存储三表（计划 D1，方案 4.6 逐字）
-- 意图：自由流是"邮件式人传人"，与 Flowable 零耦合——不引用 fe_wf_* / act_*，
--       独立实例/任务/抄送三表落 flowengine-avue 域；幂等可重跑。
BEGIN;

CREATE TABLE IF NOT EXISTS fe_avue_freeflow_inst (
  id bigserial PRIMARY KEY,
  config_id bigint NOT NULL,                 -- 来源 Avue 表格配置
  biz_table varchar(64) NOT NULL,            -- 业务物理表
  biz_id varchar(64) NOT NULL,               -- 业务行 id
  title varchar(255), starter varchar(64), starter_name varchar(128),
  status varchar(16) NOT NULL DEFAULT 'open',  -- open|done|cancel
  current_task_id bigint, seq int NOT NULL DEFAULT 1,
  create_time timestamp DEFAULT now(), finish_time timestamp, del_flag smallint DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_ffi_config ON fe_avue_freeflow_inst (config_id) WHERE del_flag=0;
CREATE INDEX IF NOT EXISTS idx_ffi_biz    ON fe_avue_freeflow_inst (biz_table, biz_id) WHERE del_flag=0;

CREATE TABLE IF NOT EXISTS fe_avue_freeflow_task (
  id bigserial PRIMARY KEY, inst_id bigint NOT NULL, seq int NOT NULL,
  handler_id varchar(64) NOT NULL, handler_name varchar(128),
  action varchar(16) DEFAULT 'pending',      -- pending|approved|transferred|rejected|returned
  opinion text, attach_json text,
  read_flag smallint DEFAULT 0,
  create_time timestamp DEFAULT now(), finish_time timestamp
);
CREATE INDEX IF NOT EXISTS idx_fft_inst    ON fe_avue_freeflow_task (inst_id);
CREATE INDEX IF NOT EXISTS idx_fft_handler ON fe_avue_freeflow_task (handler_id, action);

CREATE TABLE IF NOT EXISTS fe_avue_freeflow_cc (
  id bigserial PRIMARY KEY, inst_id bigint NOT NULL, task_id bigint,
  user_id varchar(64) NOT NULL, user_name varchar(128),
  read_flag smallint DEFAULT 0, create_time timestamp DEFAULT now(), del_flag smallint DEFAULT 0
);

COMMIT;
