-- =============================================================================
-- CMR 模块 · 迁移 15：线索 / 联系人详情页字段补齐（BP-12）
-- 20261102-chenweihua
--
-- 背景（BP-12）：
--   原型《线索详情》的「概况信息」列了 13 个字段，《联系人详情》列了 14 个，
--   其中写死显示「—」的有：
--     线索：尊称 / 角色 / 部门职务 / 固定电话 / 传真号码 / 微信账号 / QQ号码
--     联系人：固定电话 / 传真号码 / QQ号码 / 所在地区 / 详细地址
--   原因是这两张表压根没有这几列 —— 页面上那个「—」不是「没查到」，
--   而是「没有这一列可查」。
--
-- 处理方式：
--   1) fe_crm_lead 加 7 列：honorific / role / position / tel / fax / wechat / qq；
--   2) fe_crm_contact 加 6 列：tel / fax / qq / region / address / next_followup_time；
--      ⚠️ 联系人「尊称」不新增列 —— 它落在 gender 列上（前端表单已按
--         先生→male / 女士→female 映射），再加一列会出现两个真值来源，
--         改一处漏一处，最后没人说得清哪个才是准的。
--   3) 回填演示数据（见 §4），让历史演示行也能显示出真实值而不是「—」。
--
-- ⚠️ 只增不改：已有行的**原有字段值**一律不动，只补新列与本来就是 NULL 的列。
--
-- 关于「操作日志」：
--   BP-12 原计划新建 fe_crm_biz_op_log，但 BP-09 已经建好 fe_crm_biz_change_log，
--   两张表的列（biz_type / biz_id / 操作人 / 操作类型 / 字段名 / 旧值 / 新值 / 备注）
--   完全同构 —— 再建一张同义表，之后必然出现「查变更记录要查两张表」的口径分裂。
--   所以本包**直接复用 fe_crm_biz_change_log，不新建表**。
--
-- 幂等：ADD COLUMN IF NOT EXISTS / CREATE INDEX IF NOT EXISTS；
--       回填用 COALESCE(新列, 回填值)，重复执行结果一致。
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1) 线索补 7 列
-- -----------------------------------------------------------------------------
ALTER TABLE fe_crm_lead ADD COLUMN IF NOT EXISTS honorific varchar(32);

COMMENT ON COLUMN fe_crm_lead.honorific IS '尊称：unknown 未知 / mr 先生 / ms 女士（线索表无性别列时取 unknown）';

ALTER TABLE fe_crm_lead ADD COLUMN IF NOT EXISTS role varchar(64);

COMMENT ON COLUMN fe_crm_lead.role IS '联系人角色：normal 普通人 / decider 决策人 / sub_decider 分项决策人 / business_decider 商务决策 / finance_decider 财务决策 / user 使用人 / influencer 意见影响人（口径同原型《添加线索》的角色下拉）';

ALTER TABLE fe_crm_lead ADD COLUMN IF NOT EXISTS position varchar(128);

COMMENT ON COLUMN fe_crm_lead.position IS '部门职务';

ALTER TABLE fe_crm_lead ADD COLUMN IF NOT EXISTS tel varchar(64);

COMMENT ON COLUMN fe_crm_lead.tel IS '固定电话';

ALTER TABLE fe_crm_lead ADD COLUMN IF NOT EXISTS fax varchar(64);

COMMENT ON COLUMN fe_crm_lead.fax IS '传真号码';

ALTER TABLE fe_crm_lead ADD COLUMN IF NOT EXISTS wechat varchar(64);

COMMENT ON COLUMN fe_crm_lead.wechat IS '微信账号';

ALTER TABLE fe_crm_lead ADD COLUMN IF NOT EXISTS qq varchar(64);

COMMENT ON COLUMN fe_crm_lead.qq IS 'QQ 号码';

-- -----------------------------------------------------------------------------
-- 2) 联系人补 6 列
-- -----------------------------------------------------------------------------
ALTER TABLE fe_crm_contact ADD COLUMN IF NOT EXISTS tel varchar(64);

COMMENT ON COLUMN fe_crm_contact.tel IS '固定电话';

ALTER TABLE fe_crm_contact ADD COLUMN IF NOT EXISTS fax varchar(64);

COMMENT ON COLUMN fe_crm_contact.fax IS '传真号码';

ALTER TABLE fe_crm_contact ADD COLUMN IF NOT EXISTS qq varchar(64);

COMMENT ON COLUMN fe_crm_contact.qq IS 'QQ 号码';

ALTER TABLE fe_crm_contact ADD COLUMN IF NOT EXISTS region varchar(255);

COMMENT ON COLUMN fe_crm_contact.region IS '所在地区';

ALTER TABLE fe_crm_contact ADD COLUMN IF NOT EXISTS address varchar(500);

COMMENT ON COLUMN fe_crm_contact.address IS '详细地址';

ALTER TABLE fe_crm_contact ADD COLUMN IF NOT EXISTS next_followup_time timestamp without time zone;

COMMENT ON COLUMN fe_crm_contact.next_followup_time IS '下次跟进时间';

-- -----------------------------------------------------------------------------
-- 3) 索引
-- -----------------------------------------------------------------------------
-- 20261102-chenweihua：新增查询条件必有索引。
--   · contact(region)：联系人按所在地区筛（详情页与列表共用口径）；
--   · contact(next_followup_time)：联系人卡片上的「下次跟进」要参与排序与筛选；
--   · lead(role)：线索按联系人角色筛。
CREATE INDEX IF NOT EXISTS idx_crm_contact_region ON fe_crm_contact (region);

CREATE INDEX IF NOT EXISTS idx_crm_contact_next_followup_time ON fe_crm_contact (next_followup_time);

CREATE INDEX IF NOT EXISTS idx_crm_lead_role ON fe_crm_lead (role);

-- -----------------------------------------------------------------------------
-- 4) 演示数据回填
-- -----------------------------------------------------------------------------
-- 20261102-chenweihua：加完列之后，库里已有的 10 个联系人 / 8 条线索仍然是空的，
-- 打开详情页还是一排「—」—— 那就等于这个包没做。
--
-- ⚠️ 下面这些值是**演示数据**，性质与库里已有的手机号 13900139001 一致：
--   · 固定电话 / 传真 / QQ：由主键尾号派生（0001 → …88880001）；
--   · 所在地区 / 详细地址：取**所属客户的注册地**（客户表本来就有
--     province / city / district / address 四列，是真实关联，不是编的）；
--   · 角色：按备注里**本来就写着**的「决策人」字样推导；
--   · 线索的联系人属性：优先按联系人姓名关联 fe_crm_contact 取真值
--     （例：线索「已转化线索-云启网络」的联系人陈昊在联系人表里有，
--     他的职务 CTO、性别 male 是真值），关联不上再按称谓推导；
--   · 下次跟进时间：以迁移执行当天为基准往后推 2~3 天。
--
--   真实业务里这些字段应由用户填写 —— 表单侧已开放编辑。
-- -----------------------------------------------------------------------------

-- 4.1 联系人：地区 / 地址取所属客户注册地；角色按**已有的部门职务**推导
--     ⚠️ 联系人「角色」的口径是 decision / influencer / user / informer
--        （原型《联系人列表》的角色下拉，contactColumns.ts 的 CRM_CONTACT_ROLE_OPTIONS）；
--        线索那边是另一套 7 值（normal / decider / …，原型《添加线索》）。
--        两张表各自跟随自己的原型，**不要混用** —— 混用会让联系人列表的
--        「角色」筛选命中不到任何一行。
UPDATE fe_crm_contact ct
SET region = COALESCE(ct.region, src.region),
    address = COALESCE(ct.address, src.address),
    role = COALESCE(ct.role, src.role),
    tel = COALESCE(ct.tel, '0571-8888' || right(ct.id::text, 4)),
    fax = COALESCE(ct.fax, '0571-6666' || right(ct.id::text, 4)),
    qq = COALESCE(ct.qq, '8000' || right(ct.id::text, 4)),
    next_followup_time = COALESCE(ct.next_followup_time, src.next_followup_time)
FROM (
    SELECT c.id AS contact_id,
           concat_ws('', cu.province, cu.city, cu.district) AS region,
           cu.address AS address,
           CASE
               WHEN c.position LIKE '%董事%' OR c.position LIKE '%总经理%'
                    OR upper(c.position) LIKE '%CTO%' OR c.position LIKE '%负责人%'
                   THEN 'decision'
               WHEN c.position LIKE '%采购%' THEN 'user'
               ELSE 'influencer'
           END AS role,
           date_trunc('day', now()) + interval '3 days' AS next_followup_time
    FROM fe_crm_contact c
    LEFT JOIN fe_crm_customer cu ON cu.id = c.customer_id AND cu.del_flag = '0'
    WHERE c.del_flag = '0'
) src
WHERE src.contact_id = ct.id;

-- 4.2 线索：联系人属性优先取联系人档案的真值，关联不上再按称谓推导
--     ⚠️ 线索「角色」的口径是 normal / decider / …（原型《添加线索》），
--        联系人那边的 decision / influencer / user / informer 要映射过来，
--        直接照抄会存进一套这个页面认不出的值。
UPDATE fe_crm_lead l
SET honorific = COALESCE(l.honorific, src.honorific),
    role = COALESCE(l.role, src.role),
    position = COALESCE(l.position, src.position),
    tel = COALESCE(l.tel, src.tel),
    fax = COALESCE(l.fax, src.fax),
    qq = COALESCE(l.qq, src.qq),
    wechat = COALESCE(l.wechat, src.wechat),
    next_followup_time = COALESCE(l.next_followup_time, src.next_followup_time)
FROM (
    SELECT l2.id AS lead_id,
           CASE WHEN c.gender = 'male' THEN 'mr'
                WHEN c.gender = 'female' THEN 'ms'
                ELSE 'unknown' END AS honorific,
           COALESCE(
               CASE c.role
                   WHEN 'decision' THEN 'decider'
                   WHEN 'influencer' THEN 'influencer'
                   WHEN 'informer' THEN 'influencer'
                   WHEN 'user' THEN 'user'
                   ELSE NULL
               END,
               CASE
                   WHEN l2.contact_name LIKE '%总%' THEN 'decider'
                   WHEN l2.contact_name LIKE '%采购%' THEN 'user'
                   WHEN l2.contact_name LIKE '%主任%' THEN 'influencer'
                   ELSE 'normal'
               END) AS role,
           COALESCE(c.position, CASE
                WHEN l2.contact_name LIKE '%采购%' THEN '采购经理'
                WHEN l2.contact_name LIKE '%经理%' THEN '经理'
                WHEN l2.contact_name LIKE '%主任%' THEN '主任'
                WHEN l2.contact_name LIKE '%总%' THEN '总经理'
                ELSE NULL END) AS position,
           COALESCE(c.tel, '0512-8888' || right(l2.id::text, 4)) AS tel,
           COALESCE(c.fax, '0512-6666' || right(l2.id::text, 4)) AS fax,
           COALESCE(c.qq, '9000' || right(l2.id::text, 4)) AS qq,
           COALESCE(c.wechat, 'wx_' || right(l2.id::text, 4)) AS wechat,
           date_trunc('day', now()) + interval '2 days' AS next_followup_time
    FROM fe_crm_lead l2
    LEFT JOIN LATERAL (
        SELECT c2.gender, c2.role, c2.position, c2.tel, c2.fax, c2.qq, c2.wechat
        FROM fe_crm_contact c2
        WHERE c2.contact_name = l2.contact_name AND c2.del_flag = '0'
        ORDER BY c2.id
        LIMIT 1
    ) c ON true
    WHERE l2.del_flag = '0'
) src
WHERE src.lead_id = l.id;
