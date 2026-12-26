-- D2-07-01 公告/制度发布与版本
--
-- 表名说明（2026-12-25 修正）：本迁移原先建的是 `sys_notice`，而 `sys_notice` 已被经典 OA 通知公告表占用
-- （列形状为 notice_id / notice_title / notice_type / notice_content / status / remark / create_dept …）。
-- 原写法 `CREATE TABLE IF NOT EXISTS sys_notice (...)` 在表已存在时会静默跳过，随后
-- `CREATE UNIQUE INDEX ... ON sys_notice(tenant_id, request_key)` 因经典表没有 request_key 列而失败，
-- Flyway 以 out-of-order 补跑时直接让应用启动失败（ERROR: column "request_key" does not exist）。
-- 同时 Java 侧 `SysD2NoticePolicy` 与经典 `SysNotice` 两个实体都标了 @TableName("sys_notice")，
-- 属于同一张表被两套不兼容字段映射，即使迁移能过，运行期也必然错乱。
-- 因此本表改用独立表名 sys_d2_notice_policy，与既有 fe_oa_notice（"独立于 RuoYi sys_notice，避免冲突"）同一思路。
CREATE TABLE IF NOT EXISTS sys_d2_notice_policy (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    owner_id bigint NOT NULL,
    biz_key varchar(128) NOT NULL DEFAULT '',
    status varchar(24) NOT NULL DEFAULT 'ACTIVE',
    payload_json text NOT NULL DEFAULT '{}',
    cards_json text NOT NULL DEFAULT '{}',
    request_key varchar(128),
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_notice_req
    ON sys_d2_notice_policy(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_notice_owner
    ON sys_d2_notice_policy(tenant_id, owner_id, status);
CREATE INDEX IF NOT EXISTS idx_notice_biz
    ON sys_d2_notice_policy(tenant_id, biz_key, status);
