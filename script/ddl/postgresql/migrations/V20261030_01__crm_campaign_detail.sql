-- ----------------------------------------------------------------------------
-- CRM 营销活动：《活动详情》页所需字段 + 活动日志表
--
-- 20261030-chenweihua：原型《活动详情》的「概况信息」要求活动地址 / 预计收入 / 参与人员，
-- 「总结信息」要求实际收入与总结人、总结时间；这些列原表都没有，
-- 页面上只能显示「—」。补列而不是在页面里折算（金额折算会让复盘口径失真），
-- 活动日志原型是一张可发布、可删除的流水，单独建表而不是塞进 remark。
--
-- 迁移纪律：已应用迁移不可改，只增不改 —— 本次为新文件。
-- ----------------------------------------------------------------------------

ALTER TABLE fe_crm_campaign ADD COLUMN IF NOT EXISTS address           varchar(255);
ALTER TABLE fe_crm_campaign ADD COLUMN IF NOT EXISTS expected_income   numeric(18,2) NOT NULL DEFAULT 0;
ALTER TABLE fe_crm_campaign ADD COLUMN IF NOT EXISTS actual_income     numeric(18,2) NOT NULL DEFAULT 0;
ALTER TABLE fe_crm_campaign ADD COLUMN IF NOT EXISTS participants      varchar(500);
ALTER TABLE fe_crm_campaign ADD COLUMN IF NOT EXISTS summary_by        bigint;
ALTER TABLE fe_crm_campaign ADD COLUMN IF NOT EXISTS summary_by_name   varchar(64);
ALTER TABLE fe_crm_campaign ADD COLUMN IF NOT EXISTS summary_time      timestamp;

COMMENT ON COLUMN fe_crm_campaign.address         IS '活动地址';
COMMENT ON COLUMN fe_crm_campaign.expected_income IS '预计收入；实际成本率/实际回报率的分母指标之一';
COMMENT ON COLUMN fe_crm_campaign.actual_income   IS '实际收入；总结时由负责人填写，未总结时为 0';
COMMENT ON COLUMN fe_crm_campaign.participants    IS '参与人员姓名，多人用逗号分隔（原型是展示列，不参与筛选）';
COMMENT ON COLUMN fe_crm_campaign.summary_by      IS '总结人 id';
COMMENT ON COLUMN fe_crm_campaign.summary_by_name IS '总结人姓名（冗余列，详情页直接读）';
COMMENT ON COLUMN fe_crm_campaign.summary_time    IS '总结时间；为空表示尚未总结';

CREATE TABLE IF NOT EXISTS fe_crm_campaign_log (
    id                  bigint        NOT NULL,
    campaign_id         bigint        NOT NULL,
    content             varchar(2000) NOT NULL,
    creator_id          bigint,
    creator_name        varchar(64),
    dept_id             bigint,
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_campaign_log PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_campaign_log IS 'CRM 营销活动日志（详情页可发布的流水，不是操作审计）';
COMMENT ON COLUMN fe_crm_campaign_log.campaign_id IS '所属活动 id';

-- 详情页按活动倒序翻页，索引带上 create_time 可以直接走索引排序
CREATE INDEX IF NOT EXISTS idx_crm_campaign_log_campaign ON fe_crm_campaign_log (campaign_id, create_time DESC);

-- 跟进记录与任务挂在业务对象上，业务类型此前只枚举到 order。
-- 活动详情要做「任务记录」页签，任务需要能以 campaign 作为关联业务类型；
-- 列本身是 varchar(32)，这里只把注释补全，不动数据。
COMMENT ON COLUMN fe_crm_followup.biz_type IS 'lead 线索 / customer 客户 / opportunity 商机 / order 订单 / campaign 营销活动';
COMMENT ON COLUMN fe_crm_task.biz_type     IS 'lead 线索 / customer 客户 / opportunity 商机 / order 订单 / campaign 营销活动';
