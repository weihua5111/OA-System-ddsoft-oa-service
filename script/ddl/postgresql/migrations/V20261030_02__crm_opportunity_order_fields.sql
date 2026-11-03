-- =============================================================================
-- CMR 模块 · 迁移 12：商机字段补齐 + 业务变更流水
-- 20261030-chenweihua
--
-- 背景（BP-09）：
--   原型《全部商机》的主筛选行是
--   「搜索关键词 / 商机来源 / 商机阶段 / 成交机率 / 预计签单日期」，
--   高级搜索面板是「商机来源 / 商机分类 / 商机类型 / 获取日期 / 下次跟进 / 所属部门」，
--   默认列里有「最后跟进 / 未跟进天数」——
--   而 fe_crm_opportunity 里这五列（source / category / opp_type /
--   last_followup_time / next_followup_time）全都不存在，
--   页面上只能画一排「—」，用户按原型找列找不到。
--
-- 处理方式：
--   只增不改 —— 五处都是加列，不动任何已有行的原有字段值。
--   1) source：商机来源，口径与线索 / 客户来源一致（拜访获取 / 电话获取 / 线上获取…）；
--   2) category：商机分类（新客户商机 / 老客户商机 / 渠道合作 / 主动咨询）；
--   3) opp_type：商机类型（产品销售 / 服务合同 / 续约）；
--   4) last_followup_time：最后跟进时间（由写跟进回写，不做统计回填）；
--   5) next_followup_time：下次跟进时间。
--
--   ⚠️ 本表**不做统计回填**：历史商机没有跟进流水，拿创建时间冒充「最后跟进时间」
--   等于谎报业务事实；没有值就显示「—」，这与「跟进过但时间未知」是两件事。
--
-- 另外建 fe_crm_biz_change_log（业务变更流水）：
--   订单转移（BP-09）要写操作日志，客户归属变更 / 资料变更动态（BP-10）要写同一张表 ——
--   两个包各建一张同义表，之后必然出现「查变更记录要查两张表」的口径分裂，
--   所以这里一次建好，BP-10 直接复用。
--
-- 幂等：ADD COLUMN IF NOT EXISTS / CREATE TABLE IF NOT EXISTS，重复执行结果一致。
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1) 商机补来源 / 分类 / 类型
-- -----------------------------------------------------------------------------
ALTER TABLE fe_crm_opportunity ADD COLUMN IF NOT EXISTS source varchar(32);

COMMENT ON COLUMN fe_crm_opportunity.source IS '商机来源：visit / phone / online / referral / exhibition / other（口径同线索与客户来源）';

ALTER TABLE fe_crm_opportunity ADD COLUMN IF NOT EXISTS category varchar(64);

COMMENT ON COLUMN fe_crm_opportunity.category IS '商机分类：new_customer 新客户商机 / old_customer 老客户商机 / channel 渠道合作 / inquiry 主动咨询';

ALTER TABLE fe_crm_opportunity ADD COLUMN IF NOT EXISTS opp_type varchar(32);

COMMENT ON COLUMN fe_crm_opportunity.opp_type IS '商机类型：product 产品销售 / service 服务合同 / renew 续约';

-- -----------------------------------------------------------------------------
-- 2) 商机补最后跟进 / 下次跟进
-- -----------------------------------------------------------------------------
ALTER TABLE fe_crm_opportunity ADD COLUMN IF NOT EXISTS last_followup_time timestamp without time zone;

COMMENT ON COLUMN fe_crm_opportunity.last_followup_time IS '最后跟进时间（由写跟进回写，不做统计回填）';

ALTER TABLE fe_crm_opportunity ADD COLUMN IF NOT EXISTS next_followup_time timestamp without time zone;

COMMENT ON COLUMN fe_crm_opportunity.next_followup_time IS '下次跟进时间';

-- -----------------------------------------------------------------------------
-- 3) 索引
-- -----------------------------------------------------------------------------
-- 20261030-chenweihua：新增查询条件必有索引。
--   · last_followup_time：默认列「最后跟进」既是展示列又是排序项，还要按区间筛；
--   · next_followup_time：高级搜索面板的「下次跟进」是区间筛；
--   · source：主筛选行与高级搜索面板都按来源筛，且要参与列表排序。
CREATE INDEX IF NOT EXISTS idx_fe_crm_opportunity_last_followup_time ON fe_crm_opportunity (last_followup_time);

CREATE INDEX IF NOT EXISTS idx_fe_crm_opportunity_next_followup_time ON fe_crm_opportunity (next_followup_time);

CREATE INDEX IF NOT EXISTS idx_crm_opp_source ON fe_crm_opportunity (source);

-- -----------------------------------------------------------------------------
-- 4) 业务变更流水
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_crm_biz_change_log (
    id             bigint        NOT NULL,
    biz_type       varchar(32)   NOT NULL,
    biz_id         bigint        NOT NULL,
    biz_name       varchar(255),
    change_type    varchar(32)   NOT NULL,
    change_field   varchar(64),
    old_value      varchar(1000),
    new_value      varchar(1000),
    reason         varchar(500),
    operator_id    bigint,
    operator_name  varchar(64),
    dept_id        bigint,
    del_flag       varchar(1)    NOT NULL DEFAULT '0',
    tenant_id      varchar(20),
    create_time    timestamp     NOT NULL DEFAULT now(),
    update_time    timestamp,
    CONSTRAINT pk_fe_crm_biz_change_log PRIMARY KEY (id)
);

COMMENT ON TABLE fe_crm_biz_change_log IS 'CRM 业务变更流水：归属变更 / 转移 / 资料修改等，按 biz_type + biz_id 归集';
COMMENT ON COLUMN fe_crm_biz_change_log.biz_type IS '业务对象类型：customer / lead / contact / opportunity / order';
COMMENT ON COLUMN fe_crm_biz_change_log.change_type IS '变更类型：transfer 转移 / owner_change 归属变更 / field_change 资料变更 / followup 跟进';
COMMENT ON COLUMN fe_crm_biz_change_log.old_value IS '变更前的值（文本化；非文本列由应用层转字符串）';
COMMENT ON COLUMN fe_crm_biz_change_log.new_value IS '变更后的值（文本化）';

-- 按业务对象查历史（客户详情的「归属记录」「操作日志」页签都是这个口径）
CREATE INDEX IF NOT EXISTS idx_crm_change_log_biz ON fe_crm_biz_change_log (biz_type, biz_id, create_time);

-- 按租户 + 时间倒序翻页（动态流按时间倒序取）
CREATE INDEX IF NOT EXISTS idx_crm_change_log_tenant_time ON fe_crm_biz_change_log (tenant_id, create_time);

-- -----------------------------------------------------------------------------
-- 5) 新增权限码：订单转移
-- -----------------------------------------------------------------------------
-- 20261030-chenweihua：订单转移是独立动作（改归属 + 留痕 + 连带转移关联记录），
-- 权限上要与「订单修改」分开 —— 能改订单资料的人不一定有权把单子转给同事。
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10206, '订单转移', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:order:transfer', '#', 1, NOW(), 'CRM 订单 转移', 444, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:order:transfer');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.perms = 'crm:order:transfer'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);
