-- ============================================
-- 用户管理扩展字段数据库迁移脚本
-- 数据库: PostgreSQL
-- 作者: System
-- 日期: 2026-08-11
-- ============================================

-- 为 sys_user 表添加扩展字段
-- 使用事务确保原子性
BEGIN;

-- 1. 工号（单行文本）
ALTER TABLE sys_user ADD COLUMN IF NOT EXISTS employee_no VARCHAR(50);
COMMENT ON COLUMN sys_user.employee_no IS '工号';

-- 2. 电话（复用现有的 phonenumber 字段，不再重复添加）

-- 3. 用户级别（1-10级）
ALTER TABLE sys_user ADD COLUMN IF NOT EXISTS user_level INTEGER;
COMMENT ON COLUMN sys_user.user_level IS '用户级别（1-10级）';

-- 4. 学历
ALTER TABLE sys_user ADD COLUMN IF NOT EXISTS education VARCHAR(50);
COMMENT ON COLUMN sys_user.education IS '学历';

-- 5. 地址
ALTER TABLE sys_user ADD COLUMN IF NOT EXISTS address VARCHAR(500);
COMMENT ON COLUMN sys_user.address IS '地址';

-- 6. 身份证
ALTER TABLE sys_user ADD COLUMN IF NOT EXISTS id_card VARCHAR(18);
COMMENT ON COLUMN sys_user.id_card IS '身份证号';

-- 7. 用户签名
ALTER TABLE sys_user ADD COLUMN IF NOT EXISTS user_signature VARCHAR(1000);
COMMENT ON COLUMN sys_user.user_signature IS '用户签名';

-- 8. 微信
ALTER TABLE sys_user ADD COLUMN IF NOT EXISTS wechat VARCHAR(100);
COMMENT ON COLUMN sys_user.wechat IS '微信';

-- 9. 入职日期
ALTER TABLE sys_user ADD COLUMN IF NOT EXISTS entry_date DATE;
COMMENT ON COLUMN sys_user.entry_date IS '入职日期';

-- 10. 转正日期
ALTER TABLE sys_user ADD COLUMN IF NOT EXISTS formal_date DATE;
COMMENT ON COLUMN sys_user.formal_date IS '转正日期';

-- 11. 身份证正面（存储 OSS 对象 ID）
ALTER TABLE sys_user ADD COLUMN IF NOT EXISTS id_card_front BIGINT;
COMMENT ON COLUMN sys_user.id_card_front IS '身份证正面（OSS对象ID）';

-- 12. 身份证反面（存储 OSS 对象 ID）
ALTER TABLE sys_user ADD COLUMN IF NOT EXISTS id_card_back BIGINT;
COMMENT ON COLUMN sys_user.id_card_back IS '身份证反面（OSS对象ID）';

-- 13. 用户类型（普通用户/部门经理/分管领导/部门负责人/公司负责人）
ALTER TABLE sys_user ADD COLUMN IF NOT EXISTS ext_user_type VARCHAR(50);
COMMENT ON COLUMN sys_user.ext_user_type IS '用户类型';

-- 14. 主岗位公司部门ID
ALTER TABLE sys_user ADD COLUMN IF NOT EXISTS main_post_dept_id BIGINT;
COMMENT ON COLUMN sys_user.main_post_dept_id IS '主岗位公司部门ID';

-- 15. 兼任岗位公司部门ID（多个用逗号分隔）
ALTER TABLE sys_user ADD COLUMN IF NOT EXISTS other_post_dept_ids VARCHAR(500);
COMMENT ON COLUMN sys_user.other_post_dept_ids IS '兼任岗位公司部门ID（多个用逗号分隔）';

-- 添加外键约束（如果需要）
-- 主岗位公司部门外键
ALTER TABLE sys_user
  ADD CONSTRAINT fk_sys_user_main_post_dept
  FOREIGN KEY (main_post_dept_id)
  REFERENCES sys_dept(dept_id)
  ON DELETE SET NULL
  DEFERRABLE INITIALLY DEFERRED;

-- 身份证正面外键
ALTER TABLE sys_user
  ADD CONSTRAINT fk_sys_user_id_card_front
  FOREIGN KEY (id_card_front)
  REFERENCES sys_oss(id)
  ON DELETE SET NULL
  DEFERRABLE INITIALLY DEFERRED;

-- 身份证反面外键
ALTER TABLE sys_user
  ADD CONSTRAINT fk_sys_user_id_card_back
  FOREIGN KEY (id_card_back)
  REFERENCES sys_oss(id)
  ON DELETE SET NULL
  DEFERRABLE INITIALLY DEFERRED;

-- 创建索引以提高查询性能
CREATE INDEX IF NOT EXISTS idx_sys_user_employee_no ON sys_user(employee_no);
CREATE INDEX IF NOT EXISTS idx_sys_user_user_level ON sys_user(user_level);
CREATE INDEX IF NOT EXISTS idx_sys_user_ext_user_type ON sys_user(ext_user_type);
CREATE INDEX IF NOT EXISTS idx_sys_user_entry_date ON sys_user(entry_date);
CREATE INDEX IF NOT EXISTS idx_sys_user_main_post_dept_id ON sys_user(main_post_dept_id);

-- 提交事务
COMMIT;

-- ============================================
-- 回滚脚本（如需回滚，执行以下 SQL）
-- ============================================
-- BEGIN;
-- ALTER TABLE sys_user DROP COLUMN IF EXISTS employee_no;
-- ALTER TABLE sys_user DROP COLUMN IF EXISTS user_level;
-- ALTER TABLE sys_user DROP COLUMN IF EXISTS education;
-- ALTER TABLE sys_user DROP COLUMN IF EXISTS address;
-- ALTER TABLE sys_user DROP COLUMN IF EXISTS id_card;
-- ALTER TABLE sys_user DROP COLUMN IF EXISTS user_signature;
-- ALTER TABLE sys_user DROP COLUMN IF EXISTS wechat;
-- ALTER TABLE sys_user DROP COLUMN IF EXISTS entry_date;
-- ALTER TABLE sys_user DROP COLUMN IF EXISTS formal_date;
-- ALTER TABLE sys_user DROP COLUMN IF EXISTS id_card_front;
-- ALTER TABLE sys_user DROP COLUMN IF EXISTS id_card_back;
-- ALTER TABLE sys_user DROP COLUMN IF EXISTS ext_user_type;
-- ALTER TABLE sys_user DROP COLUMN IF EXISTS main_post_dept_id;
-- ALTER TABLE sys_user DROP COLUMN IF EXISTS other_post_dept_ids;
-- DROP INDEX IF EXISTS idx_sys_user_employee_no;
-- DROP INDEX IF EXISTS idx_sys_user_user_level;
-- DROP INDEX IF EXISTS idx_sys_user_ext_user_type;
-- DROP INDEX IF EXISTS idx_sys_user_entry_date;
-- DROP INDEX IF EXISTS idx_sys_user_main_post_dept_id;
-- COMMIT;
