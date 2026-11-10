-- ============================================================================
-- 20261110-chenweihua：OKR 通用关联表 fe_okr_relation
--
-- 背景：
--   产品要求目标(objective)与关键结果(key_result)都能关联项目、日程、流程实例、合同、客户，
--   以及其它 KR / 目标。现有 fe_okr_task_link 只有 key_result_id + task_id 两根定死的外键列，
--   link_type 也只有 support / milestone 两档，它的语义是「某个 KR 的任务清单」并参与进度上卷：
--     ① 目标侧根本无处可挂 —— 表只有 KR 维度，没有 objective 入口；
--     ② 非任务对象塞进 task_id 会让该列变成语义混装的 id，老表上按任务口径写的查询、
--        统计与进度上卷规则都得跟着加类型判断，改哪边都可能崩另一边；
--     ③ 逐类加 project_id / contract_id / customer_id 列会把表退化成大片空值的稀疏表，
--        唯一约束与索引也无法统一。
--   故新增一张 (源类型, 源ID) —— (目标类型, 目标ID) 的通用关联表，老表保持原样不动。
--
-- 设计取舍：
--   1. 关联用「类型 + id」两列表达，而不是每类业务对象一张关联表：
--      八种目标类型 = 八套结构相同的 CRUD，且每新增一类可关联对象都要发一次迁移脚本；
--      代价是 target_id 无法用外键约束保证有效，改由应用层在写入时校验
--      （OKR 侧两型查库确认存在，跨域对象无读网关、不做存在性校验，见 RelationApplicationService）。
--   2. 只建 source 维度的索引，不建 target 反查索引：
--      当前唯一查询场景是「某目标/某 KR 挂了哪些对象」；反向（按客户/合同反查 OKR）无入口，
--      先不为不存在的查询付写放大，将来有需求再加一条 CREATE INDEX，不必改表结构。
--   3. 唯一索引带 WHERE del_flag = '0'：软删后同一对关联要能重新建立，
--      否则「删了再加」会被约束永久拦住，用户只能看到一条已消失的记录。
--   4. 成环不做库层防护：只拦「直接互指」和「对齐树直接父子」，长环（A→B→C→A）由应用层放行，
--      判长环需要递归闭包，而本表本就是自由多对多，收益不抵复杂度。
--
-- 约定（与 V20261010_01__okr_schema.sql、V20261107_01__okr_objective_collaborator_reply.sql 同风格）：
--   id 用雪花 bigint（非自增）；主键约束显式命名；索引 IF NOT EXISTS 幂等；表与业务列带中文 COMMENT。
-- ============================================================================

BEGIN;

CREATE TABLE IF NOT EXISTS fe_okr_relation (
    id          bigint      NOT NULL,
    source_type varchar(32) NOT NULL,
    source_id   bigint      NOT NULL,
    target_type varchar(32) NOT NULL,
    target_id   bigint      NOT NULL,
    del_flag    char(1)     NOT NULL DEFAULT '0',
    tenant_id   varchar(20) NOT NULL DEFAULT '000000',
    version     integer     NOT NULL DEFAULT 0,
    create_by   bigint,
    create_time timestamp,
    update_by   bigint,
    update_time timestamp,
    CONSTRAINT pk_fe_okr_relation PRIMARY KEY (id)
);

COMMENT ON TABLE fe_okr_relation IS 'OKR 通用关联：目标/关键结果 ↔ 任务、项目、日程、流程实例、合同、客户、其它目标/KR';
COMMENT ON COLUMN fe_okr_relation.id IS '主键，雪花 ID（非自增）';
COMMENT ON COLUMN fe_okr_relation.source_type IS '源类型：objective 目标 / key_result 关键结果（源侧限定 OKR 内两类）';
COMMENT ON COLUMN fe_okr_relation.source_id IS '源对象 id，对齐 fe_okr_objective.id 或 fe_okr_key_result.id';
COMMENT ON COLUMN fe_okr_relation.target_type IS '目标类型：task / project / schedule / flow_instance / contract / customer / objective / key_result';
COMMENT ON COLUMN fe_okr_relation.target_id IS '被关联对象 id，含义由 target_type 决定（跨域主键，无外键约束）';
COMMENT ON COLUMN fe_okr_relation.del_flag IS '删除标志：0 代表存在，1 代表删除';
COMMENT ON COLUMN fe_okr_relation.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_okr_relation.version IS '乐观锁版本号（沿用 OKR 表清单约定，当前代码未启用 @Version）';
COMMENT ON COLUMN fe_okr_relation.create_by IS '创建人，即建立该关联的操作人，对齐 sys_user.user_id';
COMMENT ON COLUMN fe_okr_relation.create_time IS '创建时间';
COMMENT ON COLUMN fe_okr_relation.update_by IS '更新人';
COMMENT ON COLUMN fe_okr_relation.update_time IS '更新时间';

-- 源对象 → 其关联列表（目标/KR 详情页与编辑页拉取已挂对象）
CREATE INDEX IF NOT EXISTS idx_okr_relation_source ON fe_okr_relation (source_type, source_id);

-- 同一对关联只允许存在一条；del_flag 参与条件保证软删后可重新添加
CREATE UNIQUE INDEX IF NOT EXISTS uk_okr_relation_pair
    ON fe_okr_relation (source_type, source_id, target_type, target_id) WHERE del_flag = '0';

COMMIT;
