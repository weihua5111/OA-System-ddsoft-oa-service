-- ============================================================
-- 会议中心模块建表迁移：一次性创建 mt_* 十张表及其索引。
--
-- 【为什么这样设计】
-- 列映射对齐前端 demo/types.ts（驼峰转下划线）；时间用 date +
-- start_time/end_time(TIME) 而非 timestamp，避免前端 HH:mm 与数据库
-- 时间戳口径打架；所有表统一带 tenant_id/del_flag 与审计列，
-- 便于复用全局搜索的租户隔离与逻辑删除过滤。
--
-- 【幂等约定】
-- 所有建表、建索引都带 IF NOT EXISTS；排除约束用 DO $$ 守卫
-- （PostgreSQL 的 ADD CONSTRAINT 没有 IF NOT EXISTS 语法）。
-- 事务由 Flyway 统一管理，脚本内不写 BEGIN/COMMIT，重复执行安全。
-- ============================================================

-- 会议室时段冲突依赖 GiST 排除约束兜底，先确保扩展已安装，否则约束建不上。
CREATE EXTENSION IF NOT EXISTS btree_gist;

-- 会议室主表：devices/services/images/open_days 用 JSONB 存值对象，避免拆多张子表。
CREATE TABLE IF NOT EXISTS mt_room (
  id BIGINT NOT NULL, name VARCHAR(100) NOT NULL, building VARCHAR(100), floor VARCHAR(50),
  capacity INT NOT NULL, devices JSONB NOT NULL DEFAULT '[]'::jsonb,
  services JSONB NOT NULL DEFAULT '[]'::jsonb, images JSONB NOT NULL DEFAULT '[]'::jsonb,
  photos INT NOT NULL DEFAULT 0, open_days JSONB NOT NULL DEFAULT '[]'::jsonb,
  open_begin VARCHAR(5), open_end VARCHAR(5), status VARCHAR(16) NOT NULL DEFAULT 'enabled',
  sort INT NOT NULL DEFAULT 0, remark VARCHAR(500),
  tenant_id VARCHAR(32) NOT NULL, del_flag CHAR(1) NOT NULL DEFAULT '0',
  create_by VARCHAR(64), create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(64), update_time TIMESTAMP, PRIMARY KEY (id));
CREATE INDEX IF NOT EXISTS idx_mt_room_tenant_status ON mt_room (tenant_id, del_flag, status);
CREATE INDEX IF NOT EXISTS idx_mt_room_building_floor ON mt_room (tenant_id, building, floor);

-- 预定表是占用唯一真相源；会议只存软引用，不另存时段。
CREATE TABLE IF NOT EXISTS mt_reservation (
  id BIGINT NOT NULL, room_id BIGINT NOT NULL, use_date DATE NOT NULL,
  start_time TIME NOT NULL, end_time TIME NOT NULL, title VARCHAR(200),
  owner VARCHAR(64), owner_id BIGINT, dept VARCHAR(100), services JSONB NOT NULL DEFAULT '[]'::jsonb,
  source VARCHAR(16) NOT NULL, meeting_id BIGINT, status VARCHAR(16) NOT NULL,
  request_id VARCHAR(64),
  tenant_id VARCHAR(32) NOT NULL, del_flag CHAR(1) NOT NULL DEFAULT '0',
  create_by VARCHAR(64), create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(64), update_time TIMESTAMP, PRIMARY KEY (id));
CREATE INDEX IF NOT EXISTS idx_mt_res_room_date ON mt_reservation (tenant_id, room_id, use_date, status);
-- 防御性幂等键：防止同一预定重复提交（并发正确性加固，非前端功能点）。
CREATE UNIQUE INDEX IF NOT EXISTS uk_mt_res_request ON mt_reservation (tenant_id, request_id) WHERE request_id IS NOT NULL;
-- 应用层会议室行锁 + 锁内复查之外，再用 GiST 排除约束兜底并发重叠写入；
-- 半开区间 '[)' 让首尾相接不算冲突；只约束未删除且生效中的占用。
DO $$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname='ex_mt_res_no_overlap' AND conrelid='mt_reservation'::regclass) THEN
    ALTER TABLE mt_reservation ADD CONSTRAINT ex_mt_res_no_overlap EXCLUDE USING gist (
      room_id WITH =, tsrange((use_date + start_time), (use_date + end_time), '[)') WITH &&
    ) WHERE (del_flag = '0' AND status IN ('confirmed','checked_in'));
  END IF;
END $$;

-- 会议主表：不设 minutes 列，纪要正文唯一存 mt_minutes，由应用层聚合。
CREATE TABLE IF NOT EXISTS mt_meeting (
  id BIGINT NOT NULL, code VARCHAR(32) NOT NULL, title VARCHAR(200), type VARCHAR(50),
  status VARCHAR(16) NOT NULL DEFAULT 'draft', room_id BIGINT,
  use_date DATE, start_time TIME, end_time TIME, deadline DATE,
  host VARCHAR(64), recorder VARCHAR(64), content TEXT, notice_channels JSONB NOT NULL DEFAULT '[]'::jsonb,
  remind_minutes INT NOT NULL DEFAULT 15, signin_code VARCHAR(6), archived_at TIMESTAMP,
  tenant_id VARCHAR(32) NOT NULL, del_flag CHAR(1) NOT NULL DEFAULT '0',
  create_by VARCHAR(64), create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(64), update_time TIMESTAMP, PRIMARY KEY (id));
CREATE UNIQUE INDEX IF NOT EXISTS uk_mt_meeting_code ON mt_meeting (tenant_id, code);
CREATE INDEX IF NOT EXISTS idx_mt_meeting_status_date ON mt_meeting (tenant_id, del_flag, status, use_date);

-- 议程表：minutes 列是时长分钟（非纪要正文），结论/完成标记/附件都在议程上。
CREATE TABLE IF NOT EXISTS mt_agenda (
  id BIGINT NOT NULL, meeting_id BIGINT NOT NULL, sort INT NOT NULL, title VARCHAR(200),
  speaker VARCHAR(64), dept VARCHAR(100), minutes INT NOT NULL DEFAULT 15, conclusion TEXT,
  done BOOLEAN NOT NULL DEFAULT false, files JSONB NOT NULL DEFAULT '[]'::jsonb,
  tenant_id VARCHAR(32) NOT NULL, del_flag CHAR(1) NOT NULL DEFAULT '0',
  create_by VARCHAR(64), create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(64), update_time TIMESTAMP, PRIMARY KEY (id));
CREATE INDEX IF NOT EXISTS idx_mt_agenda_meeting_sort ON mt_agenda (meeting_id, sort);

-- 参与人表：reply 为只读字段；按 (meeting_id,name) 在有效行内去重。
CREATE TABLE IF NOT EXISTS mt_participant (
  id BIGINT NOT NULL, meeting_id BIGINT NOT NULL, name VARCHAR(64) NOT NULL, dept VARCHAR(100),
  role VARCHAR(16) NOT NULL DEFAULT 'member', reply VARCHAR(16) NOT NULL DEFAULT 'pending',
  signin BOOLEAN NOT NULL DEFAULT false,
  user_id BIGINT, dept_id BIGINT,
  tenant_id VARCHAR(32) NOT NULL, del_flag CHAR(1) NOT NULL DEFAULT '0',
  create_by VARCHAR(64), create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(64), update_time TIMESTAMP, PRIMARY KEY (id));
CREATE UNIQUE INDEX IF NOT EXISTS uk_mt_part ON mt_participant (meeting_id, name) WHERE del_flag='0';
-- 全局搜索的 EXISTS 参与人可见性判定按 (tenant_id,user_id) 过滤，用部分索引支撑避免全表扫。
CREATE INDEX IF NOT EXISTS idx_mt_part_user ON mt_participant (tenant_id, user_id) WHERE del_flag='0';

-- 签到表：按 name 去重，signin_time 存 HH:mm 时刻。
CREATE TABLE IF NOT EXISTS mt_signin (
  id BIGINT NOT NULL, meeting_id BIGINT NOT NULL, name VARCHAR(64) NOT NULL, dept VARCHAR(100),
  signin_time TIME NOT NULL, type VARCHAR(8) NOT NULL,
  tenant_id VARCHAR(32) NOT NULL, del_flag CHAR(1) NOT NULL DEFAULT '0',
  create_by VARCHAR(64), create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id));
CREATE UNIQUE INDEX IF NOT EXISTS uk_mt_signin ON mt_signin (meeting_id, name) WHERE del_flag='0';

-- 纪要表：content 是正文唯一存储；纪要附件存 attachments JSONB；一场会议一条有效纪要。
CREATE TABLE IF NOT EXISTS mt_minutes (
  id BIGINT NOT NULL, meeting_id BIGINT NOT NULL, content TEXT,
  attachments JSONB NOT NULL DEFAULT '[]'::jsonb,
  tenant_id VARCHAR(32) NOT NULL, del_flag CHAR(1) NOT NULL DEFAULT '0',
  create_by VARCHAR(64), create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(64), update_time TIMESTAMP, PRIMARY KEY (id));
CREATE UNIQUE INDEX IF NOT EXISTS uk_mt_minutes_meeting ON mt_minutes (meeting_id) WHERE del_flag='0';

-- 任务表：会议任务唯一真相源，external_task_id 仅作与 collab-task 的弱关联。
CREATE TABLE IF NOT EXISTS mt_task (
  id BIGINT NOT NULL, meeting_id BIGINT NOT NULL, title VARCHAR(200) NOT NULL,
  assignee VARCHAR(64), dept VARCHAR(100), due_date DATE, status VARCHAR(16) NOT NULL DEFAULT 'todo',
  priority VARCHAR(8) NOT NULL DEFAULT 'medium', source VARCHAR(100), description TEXT,
  done_time TIMESTAMP, external_task_id VARCHAR(64),
  tenant_id VARCHAR(32) NOT NULL, del_flag CHAR(1) NOT NULL DEFAULT '0',
  create_by VARCHAR(64), create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(64), update_time TIMESTAMP, PRIMARY KEY (id));
CREATE INDEX IF NOT EXISTS idx_mt_task_meeting_status ON mt_task (meeting_id, status);
-- 逾期任务统计只看未完成行，用部分索引缩小体积。
CREATE INDEX IF NOT EXISTS idx_mt_task_due ON mt_task (tenant_id, due_date) WHERE status <> 'done';

-- 操作日志表：全模块唯一日志表，按会议 + 时间查询。
CREATE TABLE IF NOT EXISTS mt_log (
  id BIGINT NOT NULL, meeting_id BIGINT NOT NULL, action VARCHAR(100), operator VARCHAR(64), detail TEXT,
  tenant_id VARCHAR(32) NOT NULL, del_flag CHAR(1) NOT NULL DEFAULT '0',
  create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (id));
CREATE INDEX IF NOT EXISTS idx_mt_log_meeting_time ON mt_log (meeting_id, create_time);

-- 会议材料表：url 存统一附件 fileHref，按上传时间倒序展示。
CREATE TABLE IF NOT EXISTS mt_material (
  id BIGINT NOT NULL, meeting_id BIGINT NOT NULL, name VARCHAR(200) NOT NULL, category VARCHAR(16) NOT NULL,
  role VARCHAR(16) NOT NULL, uploader VARCHAR(64), size BIGINT NOT NULL, uploaded_at TIMESTAMP NOT NULL,
  url VARCHAR(500), file_type VARCHAR(32),
  tenant_id VARCHAR(32) NOT NULL, del_flag CHAR(1) NOT NULL DEFAULT '0',
  create_by VARCHAR(64), create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id));
CREATE INDEX IF NOT EXISTS idx_mt_material_meeting_time ON mt_material (meeting_id, uploaded_at DESC);
