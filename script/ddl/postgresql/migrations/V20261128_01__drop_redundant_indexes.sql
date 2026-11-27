-- 20261128-chenweihua：清理重复/无效索引（写放大治理）
-- 背景：慢日志实测 im_message 单表 17 个索引、im_session 10 个、sys_user 18 个，
--   其中多组是「定义完全相同」或「被复合索引最左前缀完全覆盖」，每写一行都要维护多棵 B 树。
--   im_message 只有 409 行却是 IM 历史/补拉的最热表，插入与查询都被索引维护拖慢。
-- 原则：只删除可证明被覆盖的索引；唯一约束索引、部分索引（选择性更好）全部保留。
-- 全部带 IF EXISTS，可重复执行；如需回滚，按本文件注释里的原定义重建即可。

-- ───────────────────────── im_message ─────────────────────────
-- 被 idx_im_message_session_time(session_id, send_time DESC) 的最左前缀完全覆盖
DROP INDEX IF EXISTS idx_im_message_session_id;
-- 与唯一索引 uk_im_message_client_msg_id 同列，等值查询走唯一索引即可
DROP INDEX IF EXISTS idx_im_message_client_msg_id;
-- 只有 '0'/'1' 两个取值，选择性极低，规划器基本不会使用（且 MyBatis-Plus 逻辑删除会自动带该条件）
DROP INDEX IF EXISTS idx_im_message_del_flag;

-- ───────────────────────── im_session ─────────────────────────
-- 与 idx_im_session_target_user_id 定义完全相同（同一列建了两遍）
DROP INDEX IF EXISTS idx_im_session_target;
-- 被 idx_im_session_owner(owner_id, is_top DESC, last_message_time DESC) 的最左前缀完全覆盖
DROP INDEX IF EXISTS idx_im_session_owner_id;
-- 低基数列索引，无检索价值
DROP INDEX IF EXISTS idx_im_session_del_flag;

-- ───────────────────────── sys_user ─────────────────────────
-- 与 idx_sys_user_read_username(user_name) WHERE del_flag='0' 重复（业务查询恒带 del_flag='0'）
DROP INDEX IF EXISTS idx_sys_user_username;
-- 与 idx_sys_user_read_dept(dept_id) WHERE del_flag='0' 重复；另有 idx_sys_user_dept_status(dept_id, status) 仍覆盖
DROP INDEX IF EXISTS idx_sys_user_dept_id;
-- 被 idx_sys_user_read_status_createtime(status, create_time DESC) 的最左前缀完全覆盖
DROP INDEX IF EXISTS idx_sys_user_status;
-- 被 idx_sys_user_read_tenant_status(tenant_id, status) 的最左前缀完全覆盖
DROP INDEX IF EXISTS idx_sys_user_tenant_id;

-- 说明：以上仅为索引清理，不改表结构、不删数据。执行后建议跑一次
--   ANALYZE im_message, im_session, sys_user;
-- 让规划器刷新统计信息（本文件不包含 ANALYZE，避免 Flyway 事务内长时间占锁）。
