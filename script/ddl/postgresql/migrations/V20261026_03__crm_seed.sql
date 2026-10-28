-- ============================================================================
-- V20261026_03 CRM 客户关系管理中台业务种子数据（20261026-chenweihua）
--
-- 用途：联调与演示用的真实业务数据。
--   没有种子数据时，后端接口全部返回空数组，前端页面全是空态，
--   无法区分「接口没通」与「本来就没数据」——这是联调时最容易被误判的一类问题。
--
-- 幂等性：全部 INSERT ... SELECT ... WHERE NOT EXISTS（按主键判重），重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。
-- DROP  ：本脚本不含任何 DELETE / DROP。
--
-- 主键分段（固定值，便于反复重放与人工排查）：
--   客户 9001xxx / 线索 9002xxx / 联系人 9003xxx / 跟进 9004xxx / 商机 9005xxx
--   订单 9006xxx / 审批 9007xxx / 回款计划 9008xxx / 回款 9009xxx / 退款 9010xxx
--   发票 9011xxx / 费用 9012xxx / 报销 9013xxx / 工单 9014xxx / 任务 9015xxx
--   日程 9016xxx / 工作报告 9017xxx / 目标 9018xxx / 活动 9019xxx / 竞争对手 9020xxx
--   客户关怀 9021xxx / 短信群发 9022xxx / 邮件群发 9023xxx / 通话 9024xxx / 短信记录 9025xxx
--
-- owner_id 取值：1=超级管理员，100=张三，101=李四，102=王五
-- tenant_id 统一 '000000'（本仓默认租户）
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 客户（10 条，覆盖 4 种状态 + 公海 + 重点客户 + 客户保护）
-- ----------------------------------------------------------------------------
INSERT INTO fe_crm_customer (id, customer_no, customer_name, customer_type, source, level, status, industry, scale, province, city, district, address, website, legal_person, register_capital, establish_date, owner_id, owner_name, dept_id, dept_name, team, is_public, is_key, protect_flag, protect_expire_date, followup_count, deal_count, total_amount, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9001000000000001::bigint,'KH2026010001','华创智能制造有限公司','enterprise','exhibition',5,'active','装备制造','large','江苏省','苏州市','工业园区','苏州工业园区星湖街 218 号','https://huachuang.example.com','周建国',5000000.00,'2015-06-18'::date,100,'张三',101,'华东销售部','[{"userId":"101","name":"李四"}]'::jsonb,'0','1','0',NULL::date,12,3,860000.00,'战略客户，年度框架协议','0','000000',0,1,NOW()),
 (9001000000000002::bigint,'KH2026010002','云启网络科技（深圳）有限公司','enterprise','referral',4,'active','软件服务','medium','广东省','深圳市','南山区','科技园南区高新南七道 12 号','https://yunqi.example.com','陈昊',2000000.00,'2019-03-05'::date,100,'张三',101,'华东销售部','[]'::jsonb,'0','1','1','2026-12-31'::date,8,2,320000.00,'保护期内，禁止转移','0','000000',0,1,NOW()),
 (9001000000000003::bigint,'KH2026010003','恒瑞医药集团股份有限公司','enterprise','visit',5,'following','医药健康','large','江苏省','连云港市','海州区','经济开发区长江路 17 号',NULL,'孙丽',12000000.00,'2000-08-28'::date,101,'李四',101,'华东销售部','[{"userId":"100","name":"张三"}]'::jsonb,'0','1','0',NULL::date,15,1,1500000.00,'新签大型项目，竞品跟进中','0','000000',0,1,NOW()),
 (9001000000000004::bigint,'KH2026010005','明远建材贸易行','individual','phone',2,'potential','建筑材料','small','浙江省','杭州市','余杭区','余杭区仓前街道文一西路 1500 号',NULL,'王明',500000.00,'2021-11-02'::date,102,'王五',102,'华南销售部','[]'::jsonb,'0','0','0',NULL::date,3,0,0.00,NULL,'0','000000',0,1,NOW()),
 (9001000000000005::bigint,'KH2026010006','德胜汽车零部件有限公司','enterprise','online',3,'following','汽车零部件','medium','山东省','青岛市','城阳区','城阳区正阳路 216 号','https://desheng.example.com','李德胜',3000000.00,'2017-09-12',102,'王五',102,'华南销售部','[]'::jsonb,'0','0','0',NULL::date,6,0,0.00,'线上渠道获取','0','000000',0,1,NOW()),
 (9001000000000006::bigint,'KH2026010007','安泰食品进出口有限公司','enterprise','visit',3,'potential','食品饮料','medium','福建省','厦门市','思明区','思明区湖滨南路 88 号',NULL,'林安泰',1800000.00,'2018-04-20'::date,100,'张三',103,'华北销售部','[]'::jsonb,'0','0','0',NULL::date,2,0,0.00,NULL,'0','000000',0,1,NOW()),
 (9001000000000007::bigint,'KH2026010008','新维电子科技有限公司','enterprise','referral',4,'following','电子元件','medium','广东省','东莞市','松山湖','松山湖科技产业园区工业北路 6 号','https://xinwei.example.com','赵新维',4500000.00,'2016-01-15',101,'李四',102,'华南销售部','[]'::jsonb,'0','0','0',NULL::date,9,0,0.00,NULL,'0','000000',0,1,NOW()),
 (9001000000000008::bigint,'KH2026010010','普瑞医疗器械有限公司','enterprise','exhibition',5,'active','医疗器械','large','上海市','上海市','浦东新区','浦东新区张江高科技园区博云路 2 号','https://puruimed.example.com','吴普瑞',8600000.00,'2012-07-30',100,'张三',103,'华北销售部','[]'::jsonb,'0','1','0',NULL::date,18,4,1200000.00,'年度框架 + 增购','0','000000',0,1,NOW()),
 (9001000000000009::bigint,'KH2026010011','宏达物流服务有限公司','enterprise','online',3,'lost','物流运输','large','河南省','郑州市','郑东新区','郑东新区商都路 166 号',NULL,'刘宏达',3000000.00,'2014-05-06',102,'王五',102,'华南销售部','[]'::jsonb,'0','0','0',NULL::date,5,0,0.00,'预算削减，转竞品','0','000000',0,1,NOW()),
 (9001000000000010::bigint,'KH2026010012','待激活的公海客户','enterprise','phone',2,'potential','商贸零售','small','江苏省','南京市','玄武区','玄武区中山路 100 号',NULL,NULL,NULL::numeric,NULL::date,1,'管理员',101,'华东销售部','[]'::jsonb,'1','0','0',NULL::date,0,0,0.00,'公海待领取','0','000000',0,1,NOW())
) AS t(id,customer_no,customer_name,customer_type,source,level,status,industry,scale,province,city,district,address,website,legal_person,register_capital,establish_date,owner_id,owner_name,dept_id,dept_name,team,is_public,is_key,protect_flag,protect_expire_date,followup_count,deal_count,total_amount,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_customer c WHERE c.id = t.id);

-- ----------------------------------------------------------------------------
-- 销售线索（8 条）
-- ----------------------------------------------------------------------------
INSERT INTO fe_crm_lead (id, lead_no, lead_name, customer_name, source, status, level, contact_name, contact_phone, contact_email, industry, city, owner_id, owner_name, dept_id, is_public, converted_customer_id, convert_time, followup_count, last_followup_time, next_followup_time, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9002000000000001::bigint,'XS2026010001','智联机械采购咨询','智联机械有限公司','phone','new',3,'钱经理','13800138001','qian@example.com','装备制造','无锡',100,'张三',101,'0',NULL::bigint,NULL::timestamp,0,NULL::timestamp,NULL::timestamp,NULL,'0','000000',0,1,NOW()),
 (9002000000000002::bigint,'XS2026010002','恒达建材询价','恒达建材','online','following',2,'孙采购','13800138002','sun@example.com','建筑材料','嘉兴',101,'李四',101,'0',NULL::bigint,NULL::timestamp,4,NOW(),NULL::timestamp,'已寄送样品','0','000000',0,1,NOW()),
 (9002000000000003::bigint,'XS2026010003','晟达电子合作意向','晟达电子科技有限公司','exhibition','following',4,'周总','13800138003','zhou@example.com','电子元件','深圳',100,'张三',102,'0',NULL::bigint,NULL::timestamp,7,NOW(),NULL::timestamp,NULL,'0','000000',0,1,NOW()),
 (9002000000000004::bigint,'XS2026010004','已转化线索-云启网络','云启网络科技（深圳）有限公司','referral','converted',4,'陈昊','13800138004','chenhao@example.com','软件服务','深圳',100,'张三',101,'0',9001000000000002::bigint,NOW(),10,NOW(),NULL::timestamp,'已转为客户','0','000000',0,1,NOW()),
 (9002000000000005::bigint,'XS2026010005','凯瑞医疗设备需求','凯瑞医疗设备有限公司','visit','following',5,'吴主任','13800138005','wu@example.com','医疗器械','上海',101,'李四',103,'0',NULL::bigint,NULL::timestamp,11,NOW(),NULL::timestamp,NULL,'0','000000',0,1,NOW()),
 (9002000000000006::bigint,'XS2026010006','无效线索-低价客户','低价采购个人','phone','invalid',1,'无名','13800138006',NULL,'商贸零售','郑州',102,'王五',102,'0',NULL::bigint,NULL::timestamp,1,NOW(),NULL::timestamp,'纯询价无预算','0','000000',0,1,NOW()),
 (9002000000000007::bigint,'XS2026010007','公共线索-海通物流','海通物流集团','online','new',3,'郑总','13800138007','zheng@example.com','物流运输','青岛',1,'管理员',102,'1',NULL::bigint,NULL::timestamp,0,NULL::timestamp,NULL::timestamp,NULL,'0','000000',0,1,NOW()),
 (9002000000000008::bigint,'XS2026010008','博远软件年度采购','博远软件有限公司','phone','following',3,'冯经理','13800138008','feng@example.com','软件服务','成都',100,'张三',101,'0',NULL::bigint,NULL::timestamp,5,NOW(),NULL::timestamp,NULL,'0','000000',0,1,NOW())
) AS t(id,lead_no,lead_name,customer_name,source,status,level,contact_name,contact_phone,contact_email,industry,city,owner_id,owner_name,dept_id,is_public,converted_customer_id,convert_time,followup_count,last_followup_time,next_followup_time,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_lead l WHERE l.id = t.id);

-- ----------------------------------------------------------------------------
-- 联系人（10 条）
-- ----------------------------------------------------------------------------
INSERT INTO fe_crm_contact (id, contact_no, contact_name, gender, birthday, position, phone, wechat, email, customer_id, customer_name, is_key, owner_id, owner_name, dept_id, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9003000000000001::bigint,'LX2026010001','周建国','male','1970-05-12'::date,'董事长','13900139001','zhougj','zhou@example.com',9001000000000001::bigint,'华创智能制造有限公司','1',100,'张三',101,'决策人','0','000000',0,1,NOW()),
 (9003000000000002::bigint,'LX2026010002','刘敏','female','1982-11-03'::date,'采购经理','13900139002','liumin','liumin@example.com',9001000000000001::bigint,'华创智能制造有限公司','1',100,'张三',101,'采购口','0','000000',0,1,NOW()),
 (9003000000000003::bigint,'LX2026010003','陈昊','male','1978-02-20'::date,'CTO','13900139003','chenhao','chenhao@example.com',9001000000000002::bigint,'云启网络科技（深圳）有限公司','1',100,'张三',101,'技术决策人','0','000000',0,1,NOW()),
 (9003000000000004::bigint,'LX2026010004','孙丽','female','1975-07-15'::date,'总经理','13900139004','sunli','sunli@example.com',9001000000000003::bigint,'恒瑞医药集团股份有限公司','1',101,'李四',101,'决策人','0','000000',0,1,NOW()),
 (9003000000000005::bigint,'LX2026010005','王明','male','1990-03-08'::date,'负责人','13900139005','wangming','wangming@example.com',9001000000000004::bigint,'明远建材贸易行','0',102,'王五',102,NULL,'0','000000',0,1,NOW()),
 (9003000000000006::bigint,'LX2026010006','李德胜','male','1972-09-25'::date,'总经理','13900139006','lidesheng','lidesheng@example.com',9001000000000005::bigint,'德胜汽车零部件有限公司','1',102,'王五',102,NULL,'0','000000',0,1,NOW()),
 (9003000000000007::bigint,'LX2026010007','林安泰','male','1985-01-19'::date,'业务经理','13900139007','linat','linat@example.com',9001000000000006::bigint,'安泰食品进出口有限公司','0',100,'张三',103,NULL,'0','000000',0,1,NOW()),
 (9003000000000008::bigint,'LX2026010008','赵新维','male','1979-06-30'::date,'总经理','13900139008','zhaoxinwei','zhaoxinwei@example.com',9001000000000007::bigint,'新维电子科技有限公司','1',101,'李四',102,NULL,'0','000000',0,1,NOW()),
 (9003000000000009::bigint,'LX2026010009','吴普瑞','female','1980-12-05'::date,'采购总监','13900139009','wupurui','wupurui@example.com',9001000000000008::bigint,'普瑞医疗器械有限公司','1',100,'张三',103,NULL,'0','000000',0,1,NOW()),
 (9003000000000010::bigint,'LX2026010010','刘宏达','male','1976-04-14'::date,'董事长','13900139010','liuhongda','liuhongda@example.com',9001000000000009::bigint,'宏达物流服务有限公司','1',102,'王五',102,NULL,'0','000000',0,1,NOW())
) AS t(id,contact_no,contact_name,gender,birthday,position,phone,wechat,email,customer_id,customer_name,is_key,owner_id,owner_name,dept_id,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_contact c WHERE c.id = t.id);

-- ----------------------------------------------------------------------------
-- 跟进记录（12 条，覆盖 4 类业务对象 + 6 种跟进方式）
-- ----------------------------------------------------------------------------
INSERT INTO fe_crm_followup (id, biz_type, biz_id, biz_name, follow_type, content, follow_time, next_followup_time, next_content, attachments, creator_id, creator_name, dept_id, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9004000000000001::bigint,'customer',9001000000000001::bigint,'华创智能制造有限公司','visit','上门拜访，介绍新一代产线设备，现场查看现有产线并记录改造需求。',NOW() - INTERVAL '10 days',NOW() + INTERVAL '5 days','安排技术方案评审','[]'::jsonb,100,'张三',101,'0','000000',0,1,NOW()),
 (9004000000000002::bigint,'customer',9001000000000001::bigint,'华创智能制造有限公司','phone','电话回访，确认方案评审时间与参会人员。',NOW() - INTERVAL '3 days',NOW() + INTERVAL '2 days','准备报价单','[]'::jsonb,100,'张三',101,'0','000000',0,1,NOW()),
 (9004000000000003::bigint,'customer',9001000000000002::bigint,'云启网络科技（深圳）有限公司','wechat','微信沟通采购预算，等待内部审批结果。',NOW() - INTERVAL '6 days',NOW() + INTERVAL '1 day','再次跟进预算','[]'::jsonb,100,'张三',101,'0','000000',0,1,NOW()),
 (9004000000000004::bigint,'customer',9001000000000003::bigint,'恒瑞医药集团股份有限公司','visit','拜访恒瑞采购部，了解新项目时间节点与竞品情况。',NOW() - INTERVAL '15 days',NOW() + INTERVAL '3 days','提交方案','[]'::jsonb,101,'李四',101,'0','000000',0,1,NOW()),
 (9004000000000005::bigint,'customer',9001000000000008::bigint,'普瑞医疗器械有限公司','email','邮件发送年度合作框架与增购计划。',NOW() - INTERVAL '20 days',NULL,NULL,'[{"id":"a1","name":"年度框架协议.pdf","url":"/files/annual.pdf"}]'::jsonb,100,'张三',103,'0','000000',0,1,NOW()),
 (9004000000000006::bigint,'lead',9002000000000001::bigint,'智联机械采购咨询','phone','首次电话沟通，了解采购规模与时间计划。',NOW() - INTERVAL '2 days',NOW() + INTERVAL '1 day','发送产品资料','[]'::jsonb,100,'张三',101,'0','000000',0,1,NOW()),
 (9004000000000007::bigint,'lead',9002000000000003::bigint,'晟达电子合作意向','visit','展会现场深入沟通，记录技术参数需求。',NOW() - INTERVAL '7 days',NOW() + INTERVAL '4 days','出技术方案','[]'::jsonb,100,'张三',102,'0','000000',0,1,NOW()),
 (9004000000000008::bigint,'lead',9002000000000005::bigint,'凯瑞医疗设备需求','visit','到访客户总部，了解设备采购规模与预算周期。',NOW() - INTERVAL '12 days',NOW() + INTERVAL '2 days','出报价','[]'::jsonb,101,'李四',103,'0','000000',0,1,NOW()),
 (9004000000000009::bigint,'opportunity',9005000000000001::bigint,'华创二期产线改造','phone','与决策人沟通报价细节，客户希望分期付款。',NOW() - INTERVAL '5 days',NOW() + INTERVAL '1 day','出合同','[]'::jsonb,100,'张三',101,'0','000000',0,1,NOW()),
 (9004000000000010::bigint,'opportunity',9005000000000003::bigint,'恒瑞自动化产线项目','other','内部评审会，确认资源投入与交付节奏。',NOW() - INTERVAL '9 days',NULL,NULL,'[]'::jsonb,101,'李四',101,'0','000000',0,1,NOW()),
 (9004000000000011::bigint,'order',9006000000000001::bigint,'华创一期设备采购订单','email','发送合同与发票信息，确认回款节点。',NOW() - INTERVAL '25 days',NULL,NULL,'[]'::jsonb,100,'张三',101,'0','000000',0,1,NOW()),
 (9004000000000012::bigint,'order',9006000000000004::bigint,'普瑞增购订单','sms','短信通知客户交付进度与预计到货时间。',NOW() - INTERVAL '4 days',NULL,NULL,'[]'::jsonb,100,'张三',103,'0','000000',0,1,NOW())
) AS t(id,biz_type,biz_id,biz_name,follow_type,content,follow_time,next_followup_time,next_content,attachments,creator_id,creator_name,dept_id,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_followup f WHERE f.id = t.id);

-- ----------------------------------------------------------------------------
-- 商机（8 条，覆盖各销售阶段）
-- ----------------------------------------------------------------------------
INSERT INTO fe_crm_opportunity (id, opp_no, opp_name, customer_id, customer_name, contact_id, contact_name, amount, stage, probability, status, products, expected_close_date, actual_close_date, loss_reason, owner_id, owner_name, dept_id, team, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9005000000000001::bigint,'SJ2026010001','华创二期产线改造','9001000000000001'::bigint,'华创智能制造有限公司',9003000000000002::bigint,'刘敏',860000.00,'communicate',70,'open','[{"productId":"P001","productName":"智能产线设备套件","price":430000.00,"quantity":2,"amount":860000.00}]'::jsonb,CURRENT_DATE + 30,NULL::date,NULL,100,'张三',101,'[]'::jsonb,'分期付款谈判中','0','000000',0,1,NOW()),
 (9005000000000002::bigint,'SJ2026010002','云启二期扩容','9001000000000002'::bigint,'云启网络科技（深圳）有限公司',9003000000000003::bigint,'陈昊',320000.00,'quote',50,'open','[{"productId":"P002","productName":"服务器集群","price":160000.00,"quantity":2,"amount":320000.00}]'::jsonb,CURRENT_DATE + 45,NULL::date,NULL,100,'张三',101,'[]'::jsonb,NULL,'0','000000',0,1,NOW()),
 (9005000000000003::bigint,'SJ2026010003','恒瑞自动化产线项目','9001000000000003'::bigint,'恒瑞医药集团股份有限公司',9003000000000004::bigint,'孙丽',1500000.00,'communicate',30,'open','[]'::jsonb,CURRENT_DATE + 60,NULL::date,NULL,101,'李四',101,'[]'::jsonb,'需求确认阶段','0','000000',0,1,NOW()),
 (9005000000000004::bigint,'SJ2026010004','普瑞增购订单','9001000000000008'::bigint,'普瑞医疗器械有限公司',9003000000000009::bigint,'吴普瑞',600000.00,'won',100,'won','[{"productId":"P003","productName":"检测设备","price":300000.00,"quantity":2,"amount":600000.00}]'::jsonb,CURRENT_DATE - 10,CURRENT_DATE - 12,NULL,100,'张三',103,'[]'::jsonb,'已赢单','0','000000',0,1,NOW()),
 (9005000000000005::bigint,'SJ2026010005','德胜产线设备采购','9001000000000005'::bigint,'德胜汽车零部件有限公司',9003000000000006::bigint,'李德胜',480000.00,'initial',20,'open','[]'::jsonb,CURRENT_DATE + 90,NULL::date,NULL,102,'王五',102,'[]'::jsonb,NULL,'0','000000',0,1,NOW()),
 (9005000000000006::bigint,'SJ2026010006','新维电子年度采购','9001000000000007'::bigint,'新维电子科技有限公司',9003000000000008::bigint,'赵新维',760000.00,'quote',50,'open','[]'::jsonb,CURRENT_DATE + 40,NULL::date,NULL,101,'李四',102,'[]'::jsonb,NULL,'0','000000',0,1,NOW()),
 (9005000000000007::bigint,'SJ2026010007','宏达物流调度系统','9001000000000009'::bigint,'宏达物流服务有限公司',9003000000000010::bigint,'刘宏达',520000.00,'lost',0,'lost','[]'::jsonb,CURRENT_DATE - 5,CURRENT_DATE - 3,'客户预算削减，转向竞品',102,'王五',102,'[]'::jsonb,'输单','0','000000',0,1,NOW()),
 (9005000000000008::bigint,'SJ2026010008','安泰食品进出口系统','9001000000000006'::bigint,'安泰食品进出口有限公司',9003000000000007::bigint,'林安泰',280000.00,'communicate',30,'open','[]'::jsonb,CURRENT_DATE + 75,NULL::date,NULL,100,'张三',103,'[]'::jsonb,NULL,'0','000000',0,1,NOW())
) AS t(id,opp_no,opp_name,customer_id,customer_name,contact_id,contact_name,amount,stage,probability,status,products,expected_close_date,actual_close_date,loss_reason,owner_id,owner_name,dept_id,team,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_opportunity o WHERE o.id = t.id);

-- ----------------------------------------------------------------------------
-- 订单（8 条，覆盖各订单状态）
-- ----------------------------------------------------------------------------
INSERT INTO fe_crm_order (id, order_no, order_name, customer_id, customer_name, opportunity_id, opportunity_name, amount, products, order_status, pay_status, delivery_status, order_date, delivery_date, owner_id, owner_name, dept_id, team, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9006000000000001::bigint,'DD2026010001','华创一期设备采购订单','9001000000000001'::bigint,'华创智能制造有限公司',NULL::bigint,NULL::varchar,860000.00,'[{"productId":"P001","productName":"智能产线设备套件","price":430000.00,"quantity":2,"amount":860000.00}]'::jsonb,'approved','paid','delivered',CURRENT_DATE - 30,CURRENT_DATE - 15,100,'张三',101,'[]'::jsonb,NULL,'0','000000',0,1,NOW()),
 (9006000000000002::bigint,'DD2026010002','云启一期扩容订单','9001000000000002'::bigint,'云启网络科技（深圳）有限公司',9005000000000002::bigint,'云启二期扩容',320000.00,'[]'::jsonb,'approving','unpaid','undelivered',CURRENT_DATE - 5,NULL::date,100,'张三',101,'[]'::jsonb,'审批中','0','000000',0,1,NOW()),
 (9006000000000003::bigint,'DD2026010003','德胜设备采购订单','9001000000000005'::bigint,'德胜汽车零部件有限公司',9005000000000005::bigint,'德胜产线设备采购',480000.00,'[]'::jsonb,'unsubmitted','unpaid','undelivered',CURRENT_DATE - 2,NULL::date,102,'王五',102,'[]'::jsonb,'未提交','0','000000',0,1,NOW()),
 (9006000000000004::bigint,'DD2026010004','普瑞增购订单','9001000000000008'::bigint,'普瑞医疗器械有限公司',9005000000000004::bigint,'普瑞增购订单',600000.00,'[{"productId":"P003","productName":"检测设备","price":300000.00,"quantity":2,"amount":600000.00}]'::jsonb,'approved','partial','delivering',CURRENT_DATE - 8,CURRENT_DATE + 7,100,'张三',103,'[]'::jsonb,'部分回款','0','000000',0,1,NOW()),
 (9006000000000005::bigint,'DD2026010005','新维电子年度订单','9001000000000007'::bigint,'新维电子科技有限公司',9005000000000006::bigint,'新维电子年度采购',760000.00,'[]'::jsonb,'rejected','unpaid','undelivered',CURRENT_DATE - 12,NULL::date,101,'李四',102,'[]'::jsonb,'预算不足被否决','0','000000',0,1,NOW()),
 (9006000000000006::bigint,'DD2026010006','安泰出口系统订单','9001000000000006'::bigint,'安泰食品进出口有限公司',9005000000000008::bigint,'安泰食品进出口系统',280000.00,'[]'::jsonb,'returned','unpaid','undelivered',CURRENT_DATE - 18,NULL::date,100,'张三',103,'[]'::jsonb,'资料不全被驳回','0','000000',0,1,NOW()),
 (9006000000000007::bigint,'DD2026010007','普瑞一期采购订单','9001000000000008'::bigint,'普瑞医疗器械有限公司',NULL::bigint,NULL::varchar,600000.00,'[]'::jsonb,'approved','paid','delivered',CURRENT_DATE - 60,CURRENT_DATE - 45,100,'张三',103,'[]'::jsonb,NULL,'0','000000',0,1,NOW()),
 (9006000000000008::bigint,'DD2026010008','宏达调度系统订单','9001000000000009'::bigint,'宏达物流服务有限公司',9005000000000007::bigint,'宏达物流调度系统',520000.00,'[]'::jsonb,'revoked','unpaid','undelivered',CURRENT_DATE - 25,NULL::date,102,'王五',102,'[]'::jsonb,'客户撤销','0','000000',0,1,NOW())
) AS t(id,order_no,order_name,customer_id,customer_name,opportunity_id,opportunity_name,amount,products,order_status,pay_status,delivery_status,order_date,delivery_date,owner_id,owner_name,dept_id,team,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_order o WHERE o.id = t.id);

-- ----------------------------------------------------------------------------
-- 审批单（4 条）
-- ----------------------------------------------------------------------------
INSERT INTO fe_crm_approval (id, serial_no, biz_type, biz_id, biz_name, biz_amount, applicant_id, applicant_name, dept_id, status, current_approver_id, current_approver_name, apply_time, approve_time, approve_remark, form_data, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9007000000000001::bigint,'SP2026010001','order',9006000000000002::bigint,'云启一期扩容订单',320000.00,100,'张三',101,'approving',1,'管理员',NOW() - INTERVAL '2 days',NULL::timestamp,NULL::varchar,'{}'::jsonb,'0','000000',0,1,NOW()),
 (9007000000000002::bigint,'SP2026010002','reimbursement',NULL::bigint,NULL::varchar,12000.00,101,'李四',101,'approved',1,'管理员',NOW() - INTERVAL '10 days',NOW() - INTERVAL '9 days','同意','{}'::jsonb,'0','000000',0,1,NOW()),
 (9007000000000003::bigint,'SP2026010003','payment',NULL::bigint,NULL::varchar,860000.00,100,'张三',101,'approved',1,'管理员',NOW() - INTERVAL '40 days',NOW() - INTERVAL '38 days','已收讫','{}'::jsonb,'0','000000',0,1,NOW()),
 (9007000000000004::bigint,'SP2026010004','leave',NULL::bigint,NULL::varchar,NULL::numeric,102,'王五',102,'approving',1,'管理员',NOW() - INTERVAL '1 day',NULL::timestamp,NULL::varchar,'{}'::jsonb,'0','000000',0,1,NOW())
) AS t(id,serial_no,biz_type,biz_id,biz_name,biz_amount,applicant_id,applicant_name,dept_id,status,current_approver_id,current_approver_name,apply_time,approve_time,approve_remark,form_data,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_approval a WHERE a.id = t.id);

-- ----------------------------------------------------------------------------
-- 回款计划（6 条）/ 回款单（6 条）
-- ----------------------------------------------------------------------------
INSERT INTO fe_crm_payment_plan (id, plan_no, customer_id, customer_name, order_id, order_no, plan_amount, received_amount, plan_date, status, owner_id, owner_name, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9008000000000001::bigint,'HK2026010001',9001000000000001::bigint,'华创智能制造有限公司',9006000000000001::bigint,'DD2026010001',430000.00,430000.00,CURRENT_DATE - 20,'received',100,'张三',NULL,'0','000000',0,1,NOW()),
 (9008000000000002::bigint,'HK2026010002',9001000000000001::bigint,'华创智能制造有限公司',9006000000000001::bigint,'DD2026010001',430000.00,0.00,CURRENT_DATE + 10,'pending',100,'张三',NULL,'0','000000',0,1,NOW()),
 (9008000000000003::bigint,'HK2026010003',9001000000000008::bigint,'普瑞医疗器械有限公司',9006000000000004::bigint,'DD2026010004',300000.00,200000.00,CURRENT_DATE + 5,'partial',100,'张三',NULL,'0','000000',0,1,NOW()),
 (9008000000000004::bigint,'HK2026010004',9001000000000008::bigint,'普瑞医疗器械有限公司',9006000000000007::bigint,'DD2026010007',600000.00,600000.00,CURRENT_DATE - 40,'received',100,'张三',NULL,'0','000000',0,1,NOW()),
 (9008000000000005::bigint,'HK2026010005',9001000000000002::bigint,'云启网络科技（深圳）有限公司',9006000000000002::bigint,'DD2026010002',320000.00,0.00,CURRENT_DATE - 15,'overdue',100,'张三','已逾期未回款','0','000000',0,1,NOW()),
 (9008000000000006::bigint,'HK2026010006',9001000000000005::bigint,'德胜汽车零部件有限公司',9006000000000003::bigint,'DD2026010003',240000.00,0.00,CURRENT_DATE + 30,'pending',102,'王五',NULL,'0','000000',0,1,NOW())
) AS t(id,plan_no,customer_id,customer_name,order_id,order_no,plan_amount,received_amount,plan_date,status,owner_id,owner_name,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_payment_plan p WHERE p.id = t.id);

INSERT INTO fe_crm_payment (id, payment_no, customer_id, customer_name, order_id, order_no, amount, payment_date, method, status, approval_id, owner_id, owner_name, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9009000000000001::bigint,'HK2026011001',9001000000000001::bigint,'华创智能制造有限公司',9006000000000001::bigint,'DD2026010001',430000.00,CURRENT_DATE - 22,'transfer','approved',9007000000000003::bigint,100,'张三',NULL,'0','000000',0,1,NOW()),
 (9009000000000002::bigint,'HK2026011002',9001000000000008::bigint,'普瑞医疗器械有限公司',9006000000000007::bigint,'DD2026010007',600000.00,CURRENT_DATE - 42,'transfer','approved',NULL::bigint,100,'张三',NULL,'0','000000',0,1,NOW()),
 (9009000000000003::bigint,'HK2026011003',9001000000000008::bigint,'普瑞医疗器械有限公司',9006000000000004::bigint,'DD2026010004',200000.00,CURRENT_DATE - 3,'transfer','approving',NULL::bigint,100,'张三',NULL,'0','000000',0,1,NOW()),
 (9009000000000004::bigint,'HK2026011004',9001000000000003::bigint,'恒瑞医药集团股份有限公司',NULL::bigint,NULL::varchar,500000.00,CURRENT_DATE - 8,'check','approving',NULL::bigint,101,'李四',NULL,'0','000000',0,1,NOW()),
 (9009000000000005::bigint,'HK2026011005',9001000000000002::bigint,'云启网络科技（深圳）有限公司',9006000000000002::bigint,'DD2026010002',160000.00,CURRENT_DATE - 1,'transfer','rejected',NULL::bigint,100,'张三','发票信息有误','0','000000',0,1,NOW()),
 (9009000000000006::bigint,'HK2026011006',9001000000000005::bigint,'德胜汽车零部件有限公司',9006000000000003::bigint,'DD2026010003',120000.00,CURRENT_DATE - 6,'transfer','approved',NULL::bigint,102,'王五',NULL,'0','000000',0,1,NOW())
) AS t(id,payment_no,customer_id,customer_name,order_id,order_no,amount,payment_date,method,status,approval_id,owner_id,owner_name,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_payment p WHERE p.id = t.id);

-- ----------------------------------------------------------------------------
-- 发票（5 条）/ 费用（5 条）/ 报销单（2 条）
-- ----------------------------------------------------------------------------
INSERT INTO fe_crm_invoice (id, invoice_no, invoice_code, customer_id, customer_name, order_id, order_no, amount, tax_amount, invoice_type, invoice_date, status, owner_id, owner_name, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9011000000000001::bigint,'FP2026010001','032002600111','9001000000000001'::bigint,'华创智能制造有限公司',9006000000000001::bigint,'DD2026010001',430000.00,24371.68,'special',CURRENT_DATE - 22,'issued',100,'张三',NULL,'0','000000',0,1,NOW()),
 (9011000000000002::bigint,'FP2026010002','032002600112','9001000000000008'::bigint,'普瑞医疗器械有限公司',9006000000000007::bigint,'DD2026010007',600000.00,33962.26,'special',CURRENT_DATE - 42,'issued',100,'张三',NULL,'0','000000',0,1,NOW()),
 (9011000000000003::bigint,'FP2026010003',NULL,'9001000000000008'::bigint,'普瑞医疗器械有限公司',9006000000000004::bigint,'DD2026010004',200000.00,11320.35,'normal',CURRENT_DATE - 3,'issued',100,'张三',NULL,'0','000000',0,1,NOW()),
 (9011000000000004::bigint,'FP2026010004','032002600114','9001000000000005'::bigint,'德胜汽车零部件有限公司',9006000000000003::bigint,'DD2026010003',120000.00,6792.45,'electronic',CURRENT_DATE - 6,'issued',102,'王五',NULL,'0','000000',0,1,NOW()),
 (9011000000000005::bigint,'FP2026010005',NULL,'9001000000000002'::bigint,'云启网络科技（深圳）有限公司',9006000000000002::bigint,'DD2026010002',160000.00,9056.60,'normal',CURRENT_DATE - 1,'voided',100,'张三','信息有误已作废','0','000000',0,1,NOW())
) AS t(id,invoice_no,invoice_code,customer_id,customer_name,order_id,order_no,amount,tax_amount,invoice_type,invoice_date,status,owner_id,owner_name,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_invoice i WHERE i.id = t.id);

INSERT INTO fe_crm_expense (id, expense_no, customer_id, customer_name, opportunity_id, opportunity_name, order_id, expense_type, amount, expense_date, status, reimbursement_id, owner_id, owner_name, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9012000000000001::bigint,'FY2026010001',9001000000000001::bigint,'华创智能制造有限公司',9005000000000001::bigint,'华创二期产线改造',9006000000000001::bigint,'travel',3800.00,CURRENT_DATE - 12,'reimbursed',9013000000000001::bigint,100,'张三','拜访差旅','0','000000',0,1,NOW()),
 (9012000000000002::bigint,'FY2026010002',9001000000000003::bigint,'恒瑞医药集团股份有限公司',9005000000000003::bigint,'恒瑞自动化产线项目',NULL::bigint,'entertain',2600.00,CURRENT_DATE - 16,'unreimbursed',NULL::bigint,101,'李四','客户招待','0','000000',0,1,NOW()),
 (9012000000000003::bigint,'FY2026010003',9001000000000002::bigint,'云启网络科技（深圳）有限公司',9005000000000002::bigint,'云启二期扩容',9006000000000002::bigint,'transport',980.00,CURRENT_DATE - 4,'unreimbursed',NULL::bigint,100,'张三','市内交通','0','000000',0,1,NOW()),
 (9012000000000004::bigint,'FY2026010004',9001000000000008::bigint,'普瑞医疗器械有限公司',9005000000000004::bigint,'普瑞增购订单',9006000000000004::bigint,'gift',1500.00,CURRENT_DATE - 9,'unreimbursed',NULL::bigint,100,'张三','客户礼品','0','000000',0,1,NOW()),
 (9012000000000005::bigint,'FY2026010005',9001000000000005::bigint,'德胜汽车零部件有限公司',9005000000000005::bigint,'德胜产线设备采购',NULL::bigint,'travel',2200.00,CURRENT_DATE - 20,'unreimbursed',NULL::bigint,102,'王五','展会差旅','0','000000',0,1,NOW())
) AS t(id,expense_no,customer_id,customer_name,opportunity_id,opportunity_name,order_id,expense_type,amount,expense_date,status,reimbursement_id,owner_id,owner_name,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_expense e WHERE e.id = t.id);

INSERT INTO fe_crm_reimbursement (id, reimbursement_no, applicant_id, applicant_name, dept_id, amount, status, apply_time, approve_time, approval_id, expense_ids, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9013000000000001::bigint,'BX2026010001',100,'张三',101,3800.00,'approved',NOW() - INTERVAL '11 days',NOW() - INTERVAL '10 days',9007000000000002::bigint,'[9012000000000001]'::jsonb,'拜访差旅报销','0','000000',0,1,NOW()),
 (9013000000000002::bigint,'BX2026010002',101,'李四',101,2600.00,'approving',NOW() - INTERVAL '1 day',NULL::timestamp,NULL::bigint,'[9012000000000002]'::jsonb,'客户招待报销','0','000000',0,1,NOW())
) AS t(id,reimbursement_no,applicant_id,applicant_name,dept_id,amount,status,apply_time,approve_time,approval_id,expense_ids,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_reimbursement r WHERE r.id = t.id);

-- ----------------------------------------------------------------------------
-- 工单（6 条）/ 任务（8 条）/ 日程（6 条）/ 工作报告（4 条）
-- ----------------------------------------------------------------------------
INSERT INTO fe_crm_work_order (id, order_no, title, order_type, customer_id, customer_name, contact_id, contact_name, status, priority, content, process_result, handler_id, handler_name, creator_id, creator_name, dept_id, finish_time, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9014000000000001::bigint,'GD2026010001','产线设备安装调试','after_sale',9001000000000001::bigint,'华创智能制造有限公司',9003000000000002::bigint,'刘敏','finished','high','设备到货后现场安装与联调','已完成安装，客户验收通过',100,'张三',100,'张三',101,NOW() - INTERVAL '12 days',NULL,'0','000000',0,1,NOW()),
 (9014000000000002::bigint,'GD2026010002','服务器集群扩容实施','normal',9001000000000002::bigint,'云启网络科技（深圳）有限公司',9003000000000003::bigint,'陈昊','pending','normal','新一批服务器上架与配置','NULL',101,'李四',100,'张三',101,NULL::timestamp,NULL,'0','000000',0,1,NOW()),
 (9014000000000003::bigint,'GD2026010003','产线设备故障维修','repair',9001000000000003::bigint,'恒瑞医药集团股份有限公司',9003000000000004::bigint,'孙丽','pending','urgent','设备运行中异常停机，需现场排查','NULL',NULL,NULL,101,'李四',101,NULL::timestamp,NULL,'0','000000',0,1,NOW()),
 (9014000000000004::bigint,'GD2026010004','检测设备校准','normal',9001000000000008::bigint,'普瑞医疗器械有限公司',9003000000000009::bigint,'吴普瑞','returned','normal','设备精度校准申请','NULL',100,'张三',100,'张三',103,NULL::timestamp,'资料不全，需补充检测报告','0','000000',0,1,NOW()),
 (9014000000000005::bigint,'GD2026010005','紧急维修-德胜产线','repair',9001000000000005::bigint,'德胜汽车零部件有限公司',9003000000000006::bigint,'李德胜','finished','high','产线停机紧急维修','已更换损坏部件，恢复生产',102,'王五',102,'王五',102,NOW() - INTERVAL '5 days',NULL,'0','000000',0,1,NOW()),
 (9014000000000006::bigint,'GD2026010006','系统实施咨询','normal',9001000000000007::bigint,'新维电子科技有限公司',9003000000000008::bigint,'赵新维','pending','low','ERP 系统实施咨询','NULL',NULL,NULL,101,'李四',102,NULL::timestamp,NULL,'0','000000',0,1,NOW())
) AS t(id,order_no,title,order_type,customer_id,customer_name,contact_id,contact_name,status,priority,content,process_result,handler_id,handler_name,creator_id,creator_name,dept_id,finish_time,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_work_order w WHERE w.id = t.id);

INSERT INTO fe_crm_task (id, task_no, title, task_type, biz_type, biz_id, biz_name, status, start_time, deadline, finish_time, content, result, creator_id, creator_name, owner_id, owner_name, dept_id, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9015000000000001::bigint,'RW2026010001','跟进华创二期报价','followup','opportunity',9005000000000001::bigint,'华创二期产线改造','doing',NOW() - INTERVAL '3 days',NOW() + INTERVAL '2 days',NULL::timestamp,'出具报价单并跟进客户反馈',NULL,100,'张三',100,'张三',101,NULL,'0','000000',0,1,NOW()),
 (9015000000000002::bigint,'RW2026010002','准备恒瑞技术方案','followup','opportunity',9005000000000003::bigint,'恒瑞自动化产线项目','not_started',NOW(),NOW() + INTERVAL '5 days',NULL::timestamp,'整理自动化产线技术方案',NULL,101,'李四',101,'李四',101,NULL,'0','000000',0,1,NOW()),
 (9015000000000003::bigint,'RW2026010003','普瑞增购交付跟进','followup','order',9006000000000004::bigint,'普瑞增购订单','doing',NOW() - INTERVAL '2 days',NOW() + INTERVAL '7 days',NULL::timestamp,'跟踪交付进度',NULL,100,'张三',100,'张三',103,NULL,'0','000000',0,1,NOW()),
 (9015000000000004::bigint,'RW2026010004','整理季度业绩报告','normal',NULL::varchar,NULL::bigint,NULL::varchar,'finished',NOW() - INTERVAL '10 days',NOW() - INTERVAL '3 days',NOW() - INTERVAL '4 days','汇总本季度销售业绩','已完成，提交至部门',100,'张三',100,'张三',101,NULL,'0','000000',0,1,NOW()),
 (9015000000000005::bigint,'RW2026010005','客户资料整理归档','normal',NULL::varchar,NULL::bigint,NULL::varchar,'not_started',NOW(),NOW() + INTERVAL '14 days',NULL::timestamp,'整理重点客户资料并归档',NULL,101,'李四',101,'李四',101,NULL,'0','000000',0,1,NOW()),
 (9015000000000006::bigint,'RW2026010006','德胜首次回访','followup','customer',9001000000000005::bigint,'德胜汽车零部件有限公司','timeout',NOW() - INTERVAL '20 days',NOW() - INTERVAL '13 days',NULL::timestamp,'交付后首次回访',NULL,102,'王五',102,'王五',102,'已超时','0','000000',0,1,NOW()),
 (9015000000000007::bigint,'RW2026010007','中秋客户礼品采购','normal',NULL::varchar,NULL::bigint,NULL::varchar,'finished',NOW() - INTERVAL '8 days',NOW() - INTERVAL '2 days',NOW() - INTERVAL '3 days','采购并寄送节日礼品','已寄出',100,'张三',100,'张三',103,NULL,'0','000000',0,1,NOW()),
 (9015000000000008::bigint,'RW2026010008','晟达线索二次触达','followup','lead',9002000000000003::bigint,'晟达电子合作意向','cancelled',NOW() - INTERVAL '6 days',NOW() + INTERVAL '1 day',NULL::timestamp,'客户暂缓采购',NULL,100,'张三',100,'张三',102,'客户暂缓','0','000000',0,1,NOW())
) AS t(id,task_no,title,task_type,biz_type,biz_id,biz_name,status,start_time,deadline,finish_time,content,result,creator_id,creator_name,owner_id,owner_name,dept_id,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_task t WHERE t.id = t.id);

INSERT INTO fe_crm_schedule (id, title, schedule_type, start_time, end_time, status, location, content, remind_type, creator_id, creator_name, owner_id, owner_name, dept_id, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9016000000000001::bigint,'华创方案评审会','meeting',NOW() + INTERVAL '1 day',NOW() + INTERVAL '1 day' + INTERVAL '2 hours','not_started','客户现场','与客户技术团队评审改造方案','always',100,'张三',100,'张三',101,NULL,'0','000000',0,1,NOW()),
 (9016000000000002::bigint,'恒瑞项目拜访','visit',NOW() + INTERVAL '3 days',NOW() + INTERVAL '3 days' + INTERVAL '3 hours','not_started','恒瑞医药','推进自动化产线项目','always',101,'李四',101,'李四',101,NULL,'0','000000',0,1,NOW()),
 (9016000000000003::bigint,'内部周会','meeting',NOW() - INTERVAL '2 days',NOW() - INTERVAL '2 days' + INTERVAL '1 hour','finished','公司会议室','销售周会，同步本周进展','none',100,'张三',100,'张三',101,NULL,'0','000000',0,1,NOW()),
 (9016000000000004::bigint,'普瑞交付验收','visit',NOW() + INTERVAL '7 days',NOW() + INTERVAL '7 days' + INTERVAL '2 hours','not_started','普瑞工厂','增购设备交付验收','always',100,'张三',100,'张三',103,NULL,'0','000000',0,1,NOW()),
 (9016000000000005::bigint,'德胜展会行程','visit',NOW() - INTERVAL '6 days',NOW() - INTERVAL '6 days' + INTERVAL '6 hours','timeout','国际会展中心','参加行业展会','always',102,'王五',102,'王五',102,'临时取消','0','000000',0,1,NOW()),
 (9016000000000006::bigint,'季度述职','meeting',NOW() - INTERVAL '9 days',NOW() - INTERVAL '9 days' + INTERVAL '4 hours','cancelled','公司会议室','季度述职','none',100,'张三',100,'张三',101,NULL,'0','000000',0,1,NOW())
) AS t(id,title,schedule_type,start_time,end_time,status,location,content,remind_type,creator_id,creator_name,owner_id,owner_name,dept_id,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_schedule s WHERE s.id = t.id);

INSERT INTO fe_crm_work_report (id, report_no, report_type, title, content, work_summary, work_plan, submitter_id, submitter_name, dept_id, submit_time, period_start, period_end, status, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9017000000000001::bigint,'BG2026010001','daily','1 月 12 日工作日报','今日完成华创二期报价与方案评审准备','拜访华创 2 家，推进报价 1 单','完成报价单并跟进客户反馈',100,'张三',101,NOW() - INTERVAL '3 days',CURRENT_DATE - 3,CURRENT_DATE - 3,'submitted',NULL,'0','000000',0,1,NOW()),
 (9017000000000002::bigint,'BG2026010002','daily','1 月 11 日工作日报','电话回访客户 5 家','云启反馈积极，恒瑞仍在需求确认','推进恒瑞技术方案',100,'张三',101,NOW() - INTERVAL '4 days',CURRENT_DATE - 4,CURRENT_DATE - 4,'read',NULL,'0','000000',0,1,NOW()),
 (9017000000000003::bigint,'BG2026010003','weekly','第 2 周工作周报','本周聚焦华创与普瑞两条线','完成 2 个方案、推进 1 单审批','下周完成合同签订',101,'李四',101,NOW() - INTERVAL '8 days',CURRENT_DATE - 8,CURRENT_DATE - 2,'submitted',NULL,'0','000000',0,1,NOW()),
 (9017000000000004::bigint,'BG2026010004','monthly','1 月工作月报','1 月整体完成 3 单，金额 178 万','达成月度目标 89%','2 月重点突破恒瑞与新维',100,'张三',101,NOW() - INTERVAL '12 days',CURRENT_DATE - 12,CURRENT_DATE + 18,'submitted',NULL,'0','000000',0,1,NOW())
) AS t(id,report_no,report_type,title,content,work_summary,work_plan,submitter_id,submitter_name,dept_id,submit_time,period_start,period_end,status,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_work_report r WHERE r.id = t.id);

-- ----------------------------------------------------------------------------
-- 业绩目标（6 条）/ 营销活动（4 条）/ 竞争对手（3 条）/ 客户关怀（4 条）
-- ----------------------------------------------------------------------------
INSERT INTO fe_crm_target (id, target_no, target_name, scope, metric, target_amount, target_count, achieved_amount, achieved_count, period, year, month, quarter, owner_id, owner_name, dept_id, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9018000000000001::bigint,'MB2026010001','张三 1 月成交金额目标','member','amount',500000.00,0,860000.00,3,'month',2026,1,1,100,'张三',101,NULL,'0','000000',0,1,NOW()),
 (9018000000000002::bigint,'MB2026010002','李四 1 月成交金额目标','member','amount',400000.00,0,150000.00,1,'month',2026,1,1,101,'李四',101,NULL,'0','000000',0,1,NOW()),
 (9018000000000003::bigint,'MB2026010003','王五 1 月成交金额目标','member','amount',350000.00,0,120000.00,1,'month',2026,1,1,102,'王五',102,NULL,'0','000000',0,1,NOW()),
 (9018000000000004::bigint,'MB2026010004','华东销售部 Q1 成交目标','dept','amount',1500000.00,0,860000.00,3,'quarter',2026,0,1,1,'张三',101,NULL,'0','000000',0,1,NOW()),
 (9018000000000005::bigint,'MB2026010005','1 月新增客户目标','company','customer',0.00,20,12,12,'month',2026,1,1,1,'管理员',101,NULL,'0','000000',0,1,NOW()),
 (9018000000000006::bigint,'MB2026010006','1 月跟进次数目标','company','followup',0.00,200,168,168,'month',2026,1,1,1,'管理员',101,NULL,'0','000000',0,1,NOW())
) AS t(id,target_no,target_name,scope,metric,target_amount,target_count,achieved_amount,achieved_count,period,year,month,quarter,owner_id,owner_name,dept_id,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_target g WHERE g.id = t.id);

INSERT INTO fe_crm_campaign (id, campaign_no, campaign_name, campaign_type, start_time, end_time, status, budget, actual_cost, target_count, actual_count, content, summary, owner_id, owner_name, dept_id, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9019000000000001::bigint,'HD2026010001','2026 春季工业展','exhibition',NOW() - INTERVAL '40 days',NOW() - INTERVAL '37 days','finished',300000.00,268000.00,60,54,'春季工业技术展，展位与样机展示','共接待客户 54 家，转化商机 9 个',100,'张三',101,NULL,'0','000000',0,1,NOW()),
 (9019000000000002::bigint,'HD2026010002','老客户回馈月','promotion',NOW() - INTERVAL '10 days',NOW() + INTERVAL '20 days','doing',150000.00,62000.00,80,35,'面向成交客户的专属优惠与回访','进行中，已触达 35 家',100,'张三',101,NULL,'0','000000',0,1,NOW()),
 (9019000000000003::bigint,'HD2026010003','医疗行业客户答谢会','seminar',NOW() + INTERVAL '15 days',NOW() + INTERVAL '16 days','not_started',80000.00,0.00,40,0,'医疗器械行业技术交流会','筹备中',101,'李四',103,NULL,'0','000000',0,1,NOW()),
 (9019000000000004::bigint,'HD2026010004','618 促销活动','promotion',NOW() - INTERVAL '80 days',NOW() - INTERVAL '75 days','locked',200000.00,195000.00,100,96,'618 期间下单优惠','已结束并锁定',100,'张三',101,NULL,'0','000000',0,1,NOW())
) AS t(id,campaign_no,campaign_name,campaign_type,start_time,end_time,status,budget,actual_cost,target_count,actual_count,content,summary,owner_id,owner_name,dept_id,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_campaign c WHERE c.id = t.id);

INSERT INTO fe_crm_competitor (id, competitor_no, competitor_name, website, industry, scale, province, city, company_intro, advantage, disadvantage, strategy, owner_id, owner_name, dept_id, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9020000000000001::bigint,'DS2026010001','恒信自动化设备有限公司','https://hengxin.example.com','装备制造','large','江苏省','苏州市','专注非标自动化产线的同行企业','交付速度快，价格有优势','售后网点少','以方案定制能力差异化竞争',100,'张三',101,NULL,'0','000000',0,1,NOW()),
 (9020000000000002::bigint,'DS2026010002','云启系同业-深智科技','https://shenzhi.example.com','软件服务','medium','广东省','深圳市','面向制造行业的 MES 与数据平台','行业方案成熟','定制化能力弱','用行业案例与交付速度应对',101,'李四',102,NULL,'0','000000',0,1,NOW()),
 (9020000000000003::bigint,'DS2026010003','康泰医疗器械集团','https://kangtai.example.com','医疗器械','large','北京市','北京市','医疗器械整体解决方案供应商','品牌与渠道强','价格偏高','用总拥有成本优势切入',100,'张三',103,NULL,'0','000000',0,1,NOW())
) AS t(id,competitor_no,competitor_name,website,industry,scale,province,city,company_intro,advantage,disadvantage,strategy,owner_id,owner_name,dept_id,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_competitor c WHERE c.id = t.id);

INSERT INTO fe_crm_customer_care (id, customer_id, customer_name, contact_id, contact_name, birthday, care_type, status, handle_time, handle_user_id, handle_user_name, wish_content, send_channel, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9021000000000001::bigint,9001000000000001::bigint,'华创智能制造有限公司',9003000000000001::bigint,'周建国','1970-05-12'::date,'birthday','unhandled',NULL::timestamp,NULL::bigint,NULL::varchar,NULL::varchar,NULL::varchar,NULL,'0','000000',0,1,NOW()),
 (9021000000000002::bigint,9001000000000002::bigint,'云启网络科技（深圳）有限公司',9003000000000003::bigint,'陈昊','1978-02-20'::date,'birthday','handled',NOW() - INTERVAL '2 days',100,'张三','周总生日快乐，附赠年度服务券','sms',NULL,'0','000000',0,1,NOW()),
 (9021000000000003::bigint,9001000000000008::bigint,'普瑞医疗器械有限公司',9003000000000009::bigint,'吴普瑞','1980-12-05'::date,'birthday','ignored',NOW() - INTERVAL '5 days',100,'张三',NULL::varchar,NULL::varchar,'客户表示不需要祝福','0','000000',0,1,NOW()),
 (9021000000000004::bigint,9001000000000003::bigint,'恒瑞医药集团股份有限公司',9003000000000004::bigint,'孙丽','1975-07-15'::date,'birthday','expired',NULL::timestamp,NULL::bigint,NULL::varchar,NULL::varchar,NULL::varchar,'生日已过','0','000000',0,1,NOW())
) AS t(id,customer_id,customer_name,contact_id,contact_name,birthday,care_type,status,handle_time,handle_user_id,handle_user_name,wish_content,send_channel,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_customer_care c WHERE c.id = t.id);

-- ----------------------------------------------------------------------------
-- 通话记录（5 条）/ 短信记录（4 条）/ 群发任务（各 2 条）
-- ----------------------------------------------------------------------------
INSERT INTO fe_crm_call_record (id, call_no, biz_type, biz_id, biz_name, caller_id, caller_name, callee_phone, direction, duration, status, record_url, call_time, dept_id, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9024000000000001::bigint,'DH2026010001','customer',9001000000000001::bigint,'华创智能制造有限公司',100,'张三','13900139001','out',420,'connected',NULL,NOW() - INTERVAL '3 days',101,'回访报价进度','0','000000',0,1,NOW()),
 (9024000000000002::bigint,'DH2026010002','customer',9001000000000003::bigint,'恒瑞医药集团股份有限公司',101,'李四','13900139004','out',180,'no_answer',NULL,NOW() - INTERVAL '6 days',101,'无人接听','0','000000',0,1,NOW()),
 (9024000000000003::bigint,'DH2026010003','lead',9002000000000001::bigint,'智联机械采购咨询',100,'张三','13800138001','out',600,'connected',NULL,NOW() - INTERVAL '2 days',101,'首次电话沟通','0','000000',0,1,NOW()),
 (9024000000000004::bigint,'DH2026010004','customer',9001000000000002::bigint,'云启网络科技（深圳）有限公司',100,'张三','13900139003','in',95,'connected',NULL,NOW() - INTERVAL '1 day',101,'客户来电','0','000000',0,1,NOW()),
 (9024000000000005::bigint,'DH2026010005','customer',9001000000000008::bigint,'普瑞医疗器械有限公司',100,'张三','13900139009','out',265,'connected',NULL,NOW() - INTERVAL '7 days',103,'确认验收时间','0','000000',0,1,NOW())
) AS t(id,call_no,biz_type,biz_id,biz_name,caller_id,caller_name,callee_phone,direction,duration,status,record_url,call_time,dept_id,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_call_record c WHERE c.id = t.id);

INSERT INTO fe_crm_sms_record (id, biz_type, biz_id, biz_name, receiver_phone, content, status, send_time, creator_id, creator_name, dept_id, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9025000000000001::bigint,'order',9006000000000004::bigint,'普瑞增购订单','13900139009','【CRM】您采购的检测设备预计 7 日内送达，请注意查收。','sent',NOW() - INTERVAL '4 days',100,'张三',103,NULL,'0','000000',0,1,NOW()),
 (9025000000000002::bigint,'customer',9001000000000001::bigint,'华创智能制造有限公司','13900139001','【CRM】周总生日快乐，华创智能制造祝您生意兴隆！','sent',NOW() - INTERVAL '30 days',100,'张三',101,NULL,'0','000000',0,1,NOW()),
 (9025000000000003::bigint,'customer',9001000000000003::bigint,'恒瑞医药集团股份有限公司','13900139004','【CRM】方案评审时间已调整为 3 日后，请留意。','sent',NOW() - INTERVAL '5 days',101,'李四',101,NULL,'0','000000',0,1,NOW()),
 (9025000000000004::bigint,'customer',9001000000000002::bigint,'云启网络科技（深圳）有限公司','13900139003','【CRM】发票信息有误，请重新核对后提交。','failed',NOW() - INTERVAL '1 day',100,'张三',101,'号码格式错误','0','000000',0,1,NOW())
) AS t(id,biz_type,biz_id,biz_name,receiver_phone,content,status,send_time,creator_id,creator_name,dept_id,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_sms_record s WHERE s.id = t.id);

INSERT INTO fe_crm_sms_task (id, task_no, task_name, content, target_type, target_ids, target_count, status, audit_user_id, audit_user_name, audit_time, audit_remark, send_time, sent_count, arrive_count, creator_id, creator_name, dept_id, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9022000000000001::bigint,'DX2026010001','1 月客户生日祝福群发','【CRM】尊敬的客户，您的生日即将来临，华创智能制造祝您生日快乐！','customer','[9001000000000001,9001000000000002,9001000000000008]'::jsonb,3,'sent',1,'管理员',NOW() - INTERVAL '2 days','通过',NOW() - INTERVAL '2 days' + INTERVAL '1 hour',3,3,100,'张三',101,NULL,'0','000000',0,1,NOW()),
 (9022000000000002::bigint,'DX2026010002','老客户回访通知','【CRM】我们将于近期安排回访，请留意来电。','customer','[9001000000000001,9001000000000002]'::jsonb,2,'pending_audit',NULL::bigint,NULL::varchar,NULL::timestamp,NULL::varchar,NULL::timestamp,0,0,100,'张三',101,NULL,'0','000000',0,1,NOW())
) AS t(id,task_no,task_name,content,target_type,target_ids,target_count,status,audit_user_id,audit_user_name,audit_time,audit_remark,send_time,sent_count,arrive_count,creator_id,creator_name,dept_id,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_sms_task s WHERE s.id = t.id);

INSERT INTO fe_crm_email_task (id, task_no, task_name, content, target_type, target_ids, target_count, status, audit_user_id, audit_user_name, audit_time, audit_remark, send_time, sent_count, arrive_count, creator_id, creator_name, dept_id, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9023000000000001::bigint,'YJ2026010001','年度合作框架邮件群发','尊敬的客户，附件为新年度合作框架与优惠政策，请查收。','customer','[9001000000000001,9001000000000008]'::jsonb,2,'sent',1,'管理员',NOW() - INTERVAL '20 days','通过',NOW() - INTERVAL '20 days' + INTERVAL '2 hours',2,2,100,'张三',101,NULL,'0','000000',0,1,NOW()),
 (9023000000000002::bigint,'YJ2026010002','行业研讨会邀请','诚邀参加 2026 医疗行业技术交流会，附件为议程。','customer','[9001000000000008]'::jsonb,1,'pending_audit',NULL::bigint,NULL::varchar,NULL::timestamp,NULL::varchar,NULL::timestamp,0,0,101,'李四',103,NULL,'0','000000',0,1,NOW())
) AS t(id,task_no,task_name,content,target_type,target_ids,target_count,status,audit_user_id,audit_user_name,audit_time,audit_remark,send_time,sent_count,arrive_count,creator_id,creator_name,dept_id,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_email_task e WHERE e.id = t.id);
