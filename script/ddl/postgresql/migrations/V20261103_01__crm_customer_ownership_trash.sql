-- =============================================================================
-- CMR 模块 · 迁移：客户归属变更流水 + 垃圾客户池
-- 20261103-chenweihua（BP-10）
--
-- 背景（BP-10）：
--   客户详情页的「归属记录」「操作日志」两个页签此前是**空的** ——
--   原型《客户详情》的「归属记录」页签有 10 列
--   （目前归属 / 原来归属 / 客户类型 / 客户状态 / 所属行业 / 保护起始 / 保护截止 /
--     操作方式 / 操作人 / 操作时间），而 fe_crm_customer 只有**当前**的
--   owner / protect_expire_date，没有任何历史表；
--   「操作日志」页签同理，BP-09 建的 fe_crm_biz_change_log 里 biz_type='customer'
--   一条流水都没有 —— 客户域从来没往那张表写过。
--
--   垃圾客户页（/crms/customer/trash）此前取的是**全量客户**，
--   因为库里根本没有「垃圾客户」这个标记（只有 is_public / is_key / protect_flag）。
--
-- 处理方式（只增不改）：
--   1) fe_crm_customer 加 is_trash：垃圾客户池标记。
--      原型《业务规则》5「公海中超过 N 天未跟进客户定时转垃圾客户」、
--      《客户流转与保护核心模型》「领取垃圾客户」「删除（删除至垃圾客户池）」
--      都要求垃圾客户是一个**独立的池**，而不是「状态=已流失」的另一说法 ——
--      已流失是一个业务状态，垃圾池是一个归属状态，两者会同时存在
--      （一个已流失的客户仍然可能在垃圾池里被别人领取）。
--   2) fe_crm_customer 加 protect_start_date：保护期起始日。
--      归属记录页签要同时展示「保护起始 / 保护截止」，
--      而库里只有截止日 —— 起始日用「归属变更时间」冒充是不诚实的，
--      保护期是客户自己的属性，该有自己的列。
--   3) 新建 fe_crm_customer_ownership：客户归属变更流水。
--
--   ⚠️ 为什么不复用 BP-09 的 fe_crm_biz_change_log？
--      两张表不是同义表，形状不同：
--        · fe_crm_biz_change_log 是**字段级差异**流水：
--          (biz_type, biz_id, change_type, change_field, old_value, new_value, ...)，
--          一个字段一条，服务「操作日志」页签（字段名 / 旧值 / 新值）。
--        · fe_crm_customer_ownership 是**归属变更快照**流水：
--          一次归属变更一条，且必须带上变更当时客户的
--          类型 / 状态 / 行业 / 保护期快照 —— 这些是**独立列**，
--          change_log 的 old_value/new_value 两个文本列装不下，
--          硬塞进去就得在文本里拼「类型=企业;状态=潜在」，查询与排序全都做不了。
--      若强行合并成一张表，结果就是一张既不是差异日志也不是快照日志的四不像表。
--
-- 幂等：ADD COLUMN IF NOT EXISTS / CREATE TABLE IF NOT EXISTS，重复执行结果一致。
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1) 客户加「垃圾客户池」标记
-- -----------------------------------------------------------------------------
ALTER TABLE fe_crm_customer ADD COLUMN IF NOT EXISTS is_trash character(1) NOT NULL DEFAULT '0';

COMMENT ON COLUMN fe_crm_customer.is_trash IS '1 垃圾客户池成员（已作废，可被领取或移回公海）';

-- 垃圾客户页按这个标记过滤，列表查询还要按归属收敛，必须有索引
CREATE INDEX IF NOT EXISTS idx_crm_customer_is_trash ON fe_crm_customer (is_trash);

-- -----------------------------------------------------------------------------
-- 2) 客户加「保护期起始日」
-- -----------------------------------------------------------------------------
ALTER TABLE fe_crm_customer ADD COLUMN IF NOT EXISTS protect_start_date date;

COMMENT ON COLUMN fe_crm_customer.protect_start_date IS '保护期起始日（开启保护时写入，关闭保护时清空）';

-- -----------------------------------------------------------------------------
-- 3) 客户归属变更流水
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_crm_customer_ownership (
    id                   bigint        NOT NULL,
    customer_id          bigint        NOT NULL,
    customer_name        varchar(200),
    customer_type        varchar(32),
    customer_status      varchar(32),
    industry             varchar(64),
    owner_id             bigint,
    owner_name           varchar(64),
    previous_owner_id    bigint,
    previous_owner_name  varchar(64),
    is_public            character(1)  NOT NULL DEFAULT '0',
    protect_start        date,
    protect_end          date,
    action_type          varchar(32)   NOT NULL,
    reason               varchar(500),
    operator_id          bigint,
    operator_name        varchar(64),
    dept_id              bigint,
    operate_time         timestamp     NOT NULL DEFAULT now(),
    del_flag             character(1)  NOT NULL DEFAULT '0',
    tenant_id            varchar(20),
    create_time          timestamp     NOT NULL DEFAULT now(),
    update_time          timestamp,
    CONSTRAINT pk_fe_crm_customer_ownership PRIMARY KEY (id)
);

COMMENT ON TABLE fe_crm_customer_ownership IS 'CRM 客户归属变更流水：一次归属变更一条，含变更当时的客户属性快照';
COMMENT ON COLUMN fe_crm_customer_ownership.action_type IS '操作方式：create 新增 / claim 领取 / transfer 转移 / to_public 移入公海 / trash 移入垃圾池 / restore 移出垃圾池 / merge 被合并';
COMMENT ON COLUMN fe_crm_customer_ownership.owner_name IS '目前归属人（变更后的归属人）';
COMMENT ON COLUMN fe_crm_customer_ownership.previous_owner_name IS '原来归属人（变更前的归属人）';
COMMENT ON COLUMN fe_crm_customer_ownership.customer_type IS '变更当时的客户类型快照';
COMMENT ON COLUMN fe_crm_customer_ownership.customer_status IS '变更当时的客户状态快照';
COMMENT ON COLUMN fe_crm_customer_ownership.industry IS '变更当时的所属行业快照';
COMMENT ON COLUMN fe_crm_customer_ownership.protect_start IS '变更当时的保护期起始日';
COMMENT ON COLUMN fe_crm_customer_ownership.protect_end IS '变更当时的保护期截止日';
COMMENT ON COLUMN fe_crm_customer_ownership.operate_time IS '操作时间';

-- 客户详情「归属记录」页签：按客户 + 时间倒序翻页
CREATE INDEX IF NOT EXISTS idx_crm_cust_ownership_customer ON fe_crm_customer_ownership (customer_id, operate_time DESC);

-- 按租户 + 时间倒序翻页
CREATE INDEX IF NOT EXISTS idx_crm_cust_ownership_tenant_time ON fe_crm_customer_ownership (tenant_id, operate_time DESC);

-- -----------------------------------------------------------------------------
-- 4) 历史客户的「新增」归属流水回填
-- -----------------------------------------------------------------------------
-- 20261103-chenweihua：归属记录页签如果对存量客户一条记录都没有，
--   打开就是一片空白，看起来像功能没做完 —— 而实际上「客户是在这个时间建档、
--   归到这个人名下」这件事有可靠来源（create_time / owner_id），可以回填。
--
--   ⚠️ 回填口径：
--     · 操作时间 = create_time（可靠来源）；
--     · 操作人 = create_by 对应的 sys_user.nick_name（拿不到就留空）；
--     · 客户类型 / 状态 / 行业 / 保护期取**回填时刻**的客户属性 ——
--       建档当时这些值是什么样没有记录，不拿当前值冒充历史值，
--       这一列的语义是「这条归属记录对应的客户属性快照」。
--
--   ⚠️ 不回填 protect_start_date：历史客户的保护期起始日没有可靠来源，
--   拿 create_time 冒充等于编数据，页面上显示「—」才是对的。
--
--   主键取 9002000000000000 + row_number()：与种子数据用的 9001000000000xxx 段
--   同源（同一批显式主键，避免与雪花号混用），且每个客户只回填一条。
INSERT INTO fe_crm_customer_ownership (
    id, customer_id, customer_name, customer_type, customer_status, industry,
    owner_id, owner_name, previous_owner_id, previous_owner_name, is_public,
    protect_start, protect_end, action_type, reason,
    operator_id, operator_name, dept_id, operate_time,
    del_flag, tenant_id, create_time)
SELECT 9002000000000000 + ROW_NUMBER() OVER (ORDER BY c.id),
       c.id,
       c.customer_name,
       c.customer_type,
       c.status,
       c.industry,
       c.owner_id,
       c.owner_name,
       NULL,
       NULL,
       c.is_public,
       c.protect_start_date,
       c.protect_expire_date,
       'create',
       '客户建档（历史数据回填）',
       c.create_by,
       u.nick_name,
       c.dept_id,
       COALESCE(c.create_time, NOW()),
       '0',
       c.tenant_id,
       COALESCE(c.create_time, NOW())
FROM fe_crm_customer c
LEFT JOIN sys_user u ON u.user_id = c.create_by
WHERE c.del_flag = '0'
  AND NOT EXISTS (SELECT 1 FROM fe_crm_customer_ownership o WHERE o.customer_id = c.id);
