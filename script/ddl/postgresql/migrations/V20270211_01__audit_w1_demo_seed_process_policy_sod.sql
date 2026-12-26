-- 20261225-chenweihua：内控审计子系统 W1-06/07 演示种子（流程与制度 / 授权矩阵 / 职责分离 SoD）
-- 约定：演示租户 000000；全部 INSERT ... ON CONFLICT DO NOTHING，两遍执行幂等；
--       流程叙述映射到 audit_risk / audit_control 真实演示记录（rsk-0xx / ctl-xx），不修改既有表数据。
-- 复核：本脚本只写入 audit_org_process / audit_process_narrative / audit_policy_doc / audit_policy_process /
--       audit_authority_matrix / audit_authority_item / audit_sod_rule / audit_sod_role_pair /
--       audit_sod_conflict / audit_sod_scan_log / audit_sod_demo_grant。

-- ============ 一、组织流程库（8 条，覆盖采购/销售/资金/资产/人力/财务报告/IT/合同合规） ============
INSERT INTO audit_org_process (id, org_id, org_name, code, name, business_line, flow_chart_file, flow_chart_url,
    key_nodes, input_desc, output_desc, involved_systems, owner_id, owner_name, version_no, status, remark, created_by, updated_by) VALUES
('proc-01','org-hq','集团总部','PRC-01','采购申请与付款流程','PURCHASE',NULL,NULL,
 '需求申请→部门负责人审批→采购寻源→供应商评审→合同签订→入库验收→三单匹配→付款申请→分级审批→付款',
 '部门采购需求申请单、预算占用凭证、供应商资质材料','采购订单、入库验收单、付款凭证、供应商档案',
 'ERP 采购模块、费用报销系统','u-purch-01','采购中心-何伟',1,'ACTIVE','覆盖采购条线，关联供应商准入与三单匹配控制','demo','demo'),
('proc-02','org-hq','集团总部','PRC-02','销售订单与收款流程','SALES',NULL,NULL,
 '客户接洽→报价与合同评审→信用额度核定→订单录入→发货验收→开票→收入确认→应收账款跟踪→回款核销',
 '客户订单、销售合同、信用申请单、发货通知','销售合同、出库单、发票、收款核销记录',
 'ERP 销售模块、CRM 系统','u-sales-01','营销中心-林静',1,'ACTIVE','覆盖销售与收款条线','demo','demo'),
('proc-03','org-hq','集团总部','PRC-03','资金支付与出纳流程','TREASURY',NULL,NULL,
 '付款申请→制单→复核→分级授权审批→U 盾复核签发→银行付款→日记账登记→月末对账',
 '付款申请单、合同与发票、验收单','付款凭证、银行回单、资金日记账、银行对账单',
 'ERP 资金模块、资金管理系统','u-fin-01','资金管理部-陈涛',1,'ACTIVE','资金条线，强职责分离要求','demo','demo'),
('proc-04','org-hq','集团总部','PRC-04','固定资产采购与盘点流程','ASSET',NULL,NULL,
 '资产需求→立项审批→采购→验收登记→标签入账→日常调拨→年度盘点→盘盈盘亏审批→报废处置',
 '资产需求申请、采购合同、验收单','固定资产卡片、盘点表、调拨与报废审批单',
 'ERP 资产模块','u-ops-01','运营管理部-马超',1,'ACTIVE','资产条线','demo','demo'),
('proc-05','org-hq','集团总部','PRC-05','薪酬核算与发放流程','HR',NULL,NULL,
 '考勤采集→绩效汇总→薪酬核算→复核→工资表审批→银行代发→工资条发放→个税申报',
 '考勤记录、绩效结果、薪酬标准、社保数据','工资表、银行代发清单、个税申报表',
 'HR 系统、薪酬模块','u-hr-01','人力资源部-赵蕾',1,'ACTIVE','人力条线','demo','demo'),
('proc-06','org-hq','集团总部','PRC-06','月结与合并报表编制流程','FINANCE',NULL,NULL,
 '业务结账→凭证复核→计提摊销→单体报表→合并抵销→复核→报表签发→附注披露',
 '总账凭证、明细科目余额、合并范围清单、抵销资料','单体报表、合并报表、抵销分录、报表附注',
 '财务共享系统','u-fin-02','财务管理部-郑云',1,'ACTIVE','财务报告条线','demo','demo'),
('proc-07','org-hq','集团总部','PRC-07','信息系统变更与权限管理流程','IT',NULL,NULL,
 '权限/变更申请→主管审批→变更评审→测试→授权开通/变更上线→回退预案→定期复核→离职回收',
 '权限申请单、变更申请、测试报告、离职交接单','账号权限记录、变更发布单、复核与回收记录',
 '统一身份认证平台、运维管理平台','u-it-01','信息技术部-郭峰',1,'ACTIVE','IT 条线，权限职责分离重点','demo','demo'),
('proc-08','org-hq','集团总部','PRC-08','合同评审与用印流程','COMPLIANCE',NULL,NULL,
 '合同起草→业务条款确认→法务审核→风险条款谈判→签署审批→用印登记→归档→履约跟踪',
 '合同草稿、谈判记录、对方资质与信用材料','审核意见、用印合同、合同档案、履约记录',
 '合同管理系统','u-legal-01','法务合规部-孙宁',1,'ACTIVE','合同合规条线','demo','demo')
ON CONFLICT DO NOTHING;

-- ============ 二、流程叙述（叙述 / 风险点 / 控制点，映射真实风险与控制） ============
INSERT INTO audit_process_narrative (id, tenant_id, org_id, process_id, seq, narrative, risk_points, control_points,
    risk_ids, control_ids, risk_names, control_names, created_by, updated_by) VALUES
('nar-01','000000','org-hq','proc-01',1,'采购部门根据年度预算与业务需要提出申请，经部门负责人审批后进入寻源；大额采购须多方比价并由采购、使用部门、财务三方评审供应商。',
 '供应商资质复核不严、评标专家长期固定、招标文件倾向性设置导致围标串标；采购订单与入库验收单不匹配造成虚假付款空间。',
 '供应商准入须三方评审并签署廉政协议，每半年更新黑名单；系统自动比对采购订单、入库验收单与发票，差异超过 1% 自动拦截。',
 'rsk-010,rsk-011','ctl-09,ctl-10','供应商准入与围标串标风险;采购订单与入库验收单不匹配','供应商准入评审与黑名单管理;采购三单匹配自动稽核','demo','demo'),
('nar-02','000000','org-hq','proc-02',1,'销售部门依据客户需求报价，合同与信用条款经法务及财务评审；客户信用额度在 ERP 中受控，超额度发货须分管领导审批；月末核对收入截止性。',
 '合同评审未覆盖信用条款、超额度发货无审批导致应收坏账；以开票确认收入、验收单回传不及时造成收入跨期。',
 '合同条款经法务评审，客户信用额度在 ERP 中控制，超额度发货需分管领导审批；每月末对前 10 大销售订单核对验收单与签收单日期。',
 'rsk-012,rsk-013','ctl-11,ctl-12','销售合同评审与信用额度管控失效;收入确认截止性错误（跨期确认）','销售合同评审与信用额度系统管控;收入确认截止性测试控制','demo','demo'),
('nar-03','000000','org-hq','proc-03',1,'出纳根据经审批的付款申请单制单，会计复核后按金额区间分级授权审批；U 盾由出纳与财务主管分别保管，付款后登记日记账并月末与银行对账。',
 '审批权限表未及时更新、付款申请未关联合同导致越权付款与拆分付款；同一人制单兼复核造成舞弊风险。',
 'ERP 按金额区间配置审批流硬控制，同一供应商 7 日内累计金额自动合并判定审批层级；制定资金岗位 SoD 矩阵并每年评估、关键岗位轮岗。',
 'rsk-014,rsk-015','ctl-13,ctl-14','付款审批越权与拆分付款规避审批;付款岗位职责分离不足（同一人制单兼复核）','付款分级授权与系统硬控制;资金岗位职责分离矩阵与定期轮岗','demo','demo'),
('nar-04','000000','org-hq','proc-04',1,'固定资产需求经立项审批后采购，验收后登记卡片并贴标签；年度全面盘点结合季度抽盘，盘盈盘亏经财务与运营负责人审批后调账。',
 '盘点计划执行不严、盘盈盘亏审批滞后导致存货账实不符、滞销跌价未计提；竣工结算资料不齐造成转固不及时。',
 '年度全面盘点与季度抽盘结合，盘盈盘亏经财务与运营负责人审批后调账。',
 'rsk-016','ctl-15','存货盘点差异未及时处理','存货年度盘点与差异审批','demo','demo'),
('nar-05','000000','org-hq','proc-05',1,'HR 系统采集考勤与绩效数据，薪酬专员核算工资表，经人力资源负责人与财务复核后银行代发，并完成个税申报。',
 '考勤与绩效数据来源多套、发放表复核缺失造成多发少发争议与人工成本失真。',
 '工资表发放前经人力资源负责人与财务双重复核，薪酬数据以 HR 系统考勤与绩效结果为准。',
 'rsk-018',NULL,'薪酬绩效核算与发放差错',NULL,'demo','demo'),
('nar-06','000000','org-hq','proc-06',1,'月末业务结账后，总账会计完成凭证复核与计提摊销，编制单体报表；合并会计编制抵销分录并经复核，形成合并报表后签发。',
 '会计政策执行不一致、凭证复核不足、期末结账程序缺失导致报表错报；合并抵销分录依赖手工表格造成关联往来抵销错误。',
 '结账前逐项完成结账清单并双人复核签字；合并抵销分录由编制人编制、复核人逐笔复核并留存工作底稿。',
 'rsk-004,rsk-005','ctl-03,ctl-04','财务会计核算错误导致报表错报;月结与合并报表复核程序执行不到位','会计政策与期末结账清单复核;合并报表手工抵销分录复核','demo','demo'),
('nar-07','000000','org-hq','proc-07',1,'员工提交权限或变更申请，经主管与权限管理员审批后开通；生产变更须附测试报告与回退方案，由变更委员会审批后在窗口期上线；离职流程触发权限回收。',
 '离职流程未触发权限回收、特权账号共享使用造成越权与数据泄露；变更评审走过场、回退方案缺失引发业务中断。',
 '每季度对高权限账号复核，HR 离职流程自动触发权限回收工单 24 小时内完成；变更须附测试报告与回退方案并经变更委员会审批。',
 'rsk-023,rsk-024','ctl-18,ctl-19','离职员工账号与高权限账号未及时回收;系统变更未测试即上线引发业务中断','账号权限定期复核与离职联动回收;生产变更评审与回退演练控制','demo','demo'),
('nar-08','000000','org-hq','proc-08',1,'业务部门起草合同并确认商务条款，法务就法律条款与风险进行审核，重大合同经签署审批后用印登记归档。',
 '业务部门绕过法务审核、格式化合同未覆盖风险条款导致合同条款不利与履约争议。',
 '合同用印前须完成法务审核流程并取得审核意见编号。',
 'rsk-019','ctl-16','合同未经法律审核即签署','合同法律审核前置控制','demo','demo')
ON CONFLICT DO NOTHING;

-- ============ 三、制度库（12 条：含 2 条 30 天内到期、2 条已过期） ============
INSERT INTO audit_policy_doc (id, org_id, org_name, code, name, category, version_no, version_label, status,
    effective_date, abolish_date, expire_date, clauses, owner_id, owner_name, remark, created_by, updated_by) VALUES
('pol-01','org-hq','集团总部','POL-01','采购与供应商管理制度','PURCHASE',3,'V3.0','EFFECTIVE','2025-01-01',NULL,'2027-12-31',
 '第一章 总则；第二章 供应商准入与评审；第三章 招标与比价；第四章 合同与验收；第五章 供应商考核与退出。','u-purch-01','采购中心-何伟','现行有效','demo','demo'),
('pol-02','org-hq','集团总部','POL-02','销售与信用管理制度','SALES',2,'V2.0','EFFECTIVE','2025-06-01',NULL,'2027-12-31',
 '第一章 客户信用评估；第二章 合同评审；第三章 额度审批；第四章 应收与回款考核。','u-sales-01','营销中心-林静','现行有效','demo','demo'),
('pol-03','org-hq','集团总部','POL-03','资金与银行账户管理制度','TREASURY',4,'V4.0','EFFECTIVE','2025-01-01',NULL,'2027-06-30',
 '第一章 账户开立与变更；第二章 支付审批权限；第三章 U 盾与印鉴分管；第四章 资金对账与报告。','u-fin-01','资金管理部-陈涛','现行有效','demo','demo'),
('pol-04','org-hq','集团总部','POL-04','固定资产管理制度','ASSET',2,'V2.1','EFFECTIVE','2025-03-01',NULL,'2027-09-30',
 '第一章 资产分类与计价；第二章 采购与验收；第三章 折旧与调拨；第四章 盘点与处置。','u-ops-01','运营管理部-马超','现行有效','demo','demo'),
('pol-05','org-hq','集团总部','POL-05','薪酬绩效管理制度','HR',3,'V3.0','EFFECTIVE','2025-01-01',NULL,'2027-08-31',
 '第一章 薪酬结构；第二章 绩效考核；第三章 核算与发放；第四章 调整与保密。','u-hr-01','人力资源部-赵蕾','现行有效','demo','demo'),
('pol-06','org-hq','集团总部','POL-06','财务报告与会计核算制度','FINANCE',5,'V5.0','EFFECTIVE','2025-01-01',NULL,'2027-12-31',
 '第一章 会计政策；第二章 结账程序；第三章 合并报表；第四章 披露与归档。','u-fin-02','财务管理部-郑云','现行有效','demo','demo'),
('pol-07','org-hq','集团总部','POL-07','信息安全与账号权限管理制度','IT',2,'V2.2','EFFECTIVE','2025-07-01',NULL,'2027-12-31',
 '第一章 账号生命周期；第二章 权限分级；第三章 变更与上线；第四章 离职回收与定期复核。','u-it-01','信息技术部-郭峰','现行有效','demo','demo'),
('pol-08','org-hq','集团总部','POL-08','合同法律审核管理办法','COMPLIANCE',1,'V1.2','EFFECTIVE','2025-01-01',NULL,'2027-03-31',
 '第一章 审核范围；第二章 审核流程；第三章 风险条款；第四章 用印与归档。','u-legal-01','法务合规部-孙宁','现行有效','demo','demo'),
('pol-09','org-hq','集团总部','POL-09','费用报销管理制度','FINANCE',2,'V2.0','EXPIRED','2024-01-01','2026-11-30','2026-11-30',
 '第一章 报销范围；第二章 票据要求；第三章 审批流程；第四章 稽核与监督。','u-fin-03','财务管理部-吴岚','已到期废止，待修订发布新版','demo','demo'),
('pol-10','org-hq','集团总部','POL-10','差旅与招待管理办法','FINANCE',1,'V1.0','EXPIRED','2024-05-01','2026-12-10','2026-12-10',
 '第一章 差旅标准；第二章 招待标准；第三章 事前审批；第四章 票据与台账。','u-fin-03','财务管理部-吴岚','已过期，待 2027 版修订','demo','demo'),
('pol-11','org-hq','集团总部','POL-11','采购招标管理实施细则','PURCHASE',1,'V1.1','EFFECTIVE','2026-01-01',NULL,'2027-01-15',
 '第一章 招标方式；第二章 评标组织；第三章 定标与公示；第四章 异议处理。','u-purch-01','采购中心-何伟','30 天内到期，提醒责任部门启动复审','demo','demo'),
('pol-12','org-hq','集团总部','POL-12','客户信息保护实施细则','COMPLIANCE',1,'V1.0','EFFECTIVE','2026-01-01',NULL,'2027-01-20',
 '第一章 信息分级；第二章 访问授权；第三章 导出与脱敏；第四章 泄露应急。','u-legal-01','法务合规部-孙宁','30 天内到期，待续签复审','demo','demo')
ON CONFLICT DO NOTHING;

-- ============ 四、制度—流程关联 ============
INSERT INTO audit_policy_process (id, tenant_id, policy_id, process_id, process_code, process_name, sort, created_by, updated_by) VALUES
('pp-01','000000','pol-01','proc-01','PRC-01','采购申请与付款流程',1,'demo','demo'),
('pp-02','000000','pol-11','proc-01','PRC-01','采购申请与付款流程',2,'demo','demo'),
('pp-03','000000','pol-02','proc-02','PRC-02','销售订单与收款流程',1,'demo','demo'),
('pp-04','000000','pol-03','proc-03','PRC-03','资金支付与出纳流程',1,'demo','demo'),
('pp-05','000000','pol-09','proc-03','PRC-03','资金支付与出纳流程',2,'demo','demo'),
('pp-06','000000','pol-10','proc-03','PRC-03','资金支付与出纳流程',3,'demo','demo'),
('pp-07','000000','pol-04','proc-04','PRC-04','固定资产采购与盘点流程',1,'demo','demo'),
('pp-08','000000','pol-05','proc-05','PRC-05','薪酬核算与发放流程',1,'demo','demo'),
('pp-09','000000','pol-06','proc-06','PRC-06','月结与合并报表编制流程',1,'demo','demo'),
('pp-10','000000','pol-07','proc-07','PRC-07','信息系统变更与权限管理流程',1,'demo','demo'),
('pp-11','000000','pol-12','proc-07','PRC-07','信息系统变更与权限管理流程',2,'demo','demo'),
('pp-12','000000','pol-08','proc-08','PRC-08','合同评审与用印流程',1,'demo','demo'),
('pp-13','000000','pol-12','proc-08','PRC-08','合同评审与用印流程',2,'demo','demo')
ON CONFLICT DO NOTHING;

-- ============ 五、授权矩阵主档（3 个版本：资金矩阵 V1.0 / V2.0，采购合同矩阵 V1.0） ============
INSERT INTO audit_authority_matrix (id, org_id, org_name, code, name, version_no, effective_date, approval_level,
    status, owner_id, owner_name, remark, created_by, updated_by) VALUES
('am-01','org-hq','集团总部','AM-01','资金付款授权矩阵',1,'2026-01-01','部门负责人→财务经理→财务总监→分管副总→总经理',
 'ACTIVE','u-fin-01','资金管理部-陈涛','旧版付款授权，已被 V2.0 替代但保留留痕','demo','demo'),
('am-02','org-hq','集团总部','AM-02','资金付款授权矩阵',2,'2026-07-01','部门负责人→财务经理→财务总监→分管副总→总经理→董事长',
 'ACTIVE','u-fin-01','资金管理部-陈涛','现行付款分级授权，含会签与审批时限','demo','demo'),
('am-03','org-hq','集团总部','AM-03','采购与合同审批授权矩阵',1,'2026-01-01','采购专员→采购经理→采购总监→分管副总→总经理',
 'ACTIVE','u-purch-01','采购中心-何伟','采购与合同事项分级授权','demo','demo')
ON CONFLICT DO NOTHING;

-- ============ 六、授权矩阵事项（共 18 条：金额区间 / 层级 / 岗位 / 会签 / 审批天数） ============
INSERT INTO audit_authority_item (id, tenant_id, matrix_id, item_name, amount_min, amount_max, org_level,
    approval_post, countersign, countersign_post, approval_days, sort, remark, created_by, updated_by) VALUES
('ami-01','000000','am-01','日常费用付款',0,10000,'部门级','部门负责人',0,NULL,2,1,'5,000 元以下部门负责人审批','demo','demo'),
('ami-02','000000','am-01','日常费用付款',10000,50000,'公司级','财务经理',0,NULL,3,2,'1 万-5 万元财务经理审批','demo','demo'),
('ami-03','000000','am-01','日常费用付款',50000,200000,'公司级','财务总监',0,NULL,3,3,'5 万-20 万元财务总监审批','demo','demo'),
('ami-04','000000','am-01','大额付款',200000,1000000,'集团级','分管副总',1,'财务总监',5,4,'20 万-100 万元分管副总审批、财务总监会签','demo','demo'),
('ami-05','000000','am-01','重大资金支付',1000000,NULL,'集团级','总经理',1,'财务总监',7,5,'100 万元以上总经理审批、财务总监会签','demo','demo'),
('ami-06','000000','am-02','日常费用付款',0,5000,'部门级','部门负责人',0,NULL,2,1,'5,000 元以下部门负责人审批','demo','demo'),
('ami-07','000000','am-02','日常费用付款',5000,30000,'公司级','财务经理',0,NULL,2,2,'5,000-3 万元财务经理审批','demo','demo'),
('ami-08','000000','am-02','日常费用付款',30000,100000,'公司级','财务总监',0,NULL,3,3,'3 万-10 万元财务总监审批','demo','demo'),
('ami-09','000000','am-02','采购与工程付款',100000,500000,'集团级','分管副总',1,'财务总监',4,4,'10 万-500 万元分管副总审批、财务总监会签','demo','demo'),
('ami-10','000000','am-02','重大资金支付',500000,2000000,'集团级','总经理',1,'财务总监',5,5,'50 万-200 万元总经理审批、财务总监会签','demo','demo'),
('ami-11','000000','am-02','重大资金支付',2000000,NULL,'集团级','董事长',1,'总经理',7,6,'200 万元以上董事长审批、总经理会签','demo','demo'),
('ami-12','000000','am-03','常规采购',0,50000,'部门级','采购经理',0,NULL,2,1,'5 万元以下采购经理审批','demo','demo'),
('ami-13','000000','am-03','常规采购',50000,300000,'公司级','采购总监',0,NULL,3,2,'5 万-30 万元采购总监审批','demo','demo'),
('ami-14','000000','am-03','重大采购',300000,1000000,'集团级','分管副总',1,'财务经理',5,3,'30 万-100 万元分管副总审批、财务经理会签','demo','demo'),
('ami-15','000000','am-03','重大采购与框架合同',1000000,NULL,'集团级','总经理',1,'法务合规部',7,4,'100 万元以上总经理审批、法务会签','demo','demo'),
('ami-16','000000','am-03','一般销售合同',0,200000,'公司级','营销中心负责人',0,NULL,2,5,'20 万元以下销售合同营销负责人审批','demo','demo'),
('ami-17','000000','am-03','重大销售合同',200000,1000000,'集团级','分管副总',1,'法务合规部',4,6,'20 万-100 万元分管副总审批、法务会签','demo','demo'),
('ami-18','000000','am-03','特别条款合同',1000000,NULL,'集团级','总经理',1,'法务合规部',6,7,'100 万元以上或含特别条款合同总经理审批、法务会签','demo','demo')
ON CONFLICT DO NOTHING;

-- ============ 七、SoD 规则（6 条） ============
INSERT INTO audit_sod_rule (id, tenant_id, code, name, rule_type, description, risk_level, allow_waive, status, created_by, updated_by) VALUES
('sod-rule-01','000000','R-SOD-001','出纳与会计职责分离','ROLE_GROUP','出纳不得兼任会计复核与账务过账，资金经办与记账必须分离。','HIGH',1,'ENABLE','demo','demo'),
('sod-rule-02','000000','R-SOD-002','采购申请与审批分离','ROLE_GROUP','采购经办人不得同时担任采购审批人，供应商档案维护与审批必须分离。','MEDIUM',1,'ENABLE','demo','demo'),
('sod-rule-03','000000','R-SOD-003','合同编制与法律审核分离','ROLE_GROUP','合同经办人不得兼任本合同的法务审核人，避免自我审核。','MEDIUM',0,'ENABLE','demo','demo'),
('sod-rule-04','000000','R-SOD-004','系统申请与权限审批分离','ROLE_GROUP','权限申请人不得同时担任权限审批人，避免自助开通高权限。','HIGH',1,'ENABLE','demo','demo'),
('sod-rule-05','000000','R-SOD-005','付款制单与复核分离','ROLE_GROUP','付款制单人不得兼任同一笔付款的复核人，制单与复核必须由不同人员完成。','HIGH',1,'ENABLE','demo','demo'),
('sod-rule-06','000000','R-SOD-006','费用报销经办与审批分离','ROLE_GROUP','报销经办人不得审批本人或同事项报销单，经办与审批分离。','LOW',1,'ENABLE','demo','demo')
ON CONFLICT DO NOTHING;

-- ============ 八、互斥岗位 / 权限对（8 组） ============
INSERT INTO audit_sod_role_pair (id, tenant_id, rule_id, pair_type, role_a, role_b, priv_a, priv_b, description, sort, created_by, updated_by) VALUES
('pair-01','000000','sod-rule-01','ROLE','出纳','会计',NULL,NULL,'出纳与会计岗位互斥',1,'demo','demo'),
('pair-02','000000','sod-rule-01','PRIV',NULL,NULL,'资金付款经办','账务复核过账','资金经办与记账过账权限互斥',2,'demo','demo'),
('pair-03','000000','sod-rule-02','ROLE','采购经办人','采购审批人',NULL,NULL,'采购经办与审批岗位互斥',1,'demo','demo'),
('pair-04','000000','sod-rule-02','ROLE','供应商档案维护人','供应商审批人',NULL,NULL,'供应商档案维护与审批岗位互斥',2,'demo','demo'),
('pair-05','000000','sod-rule-03','ROLE','合同经办人','法务审核人',NULL,NULL,'合同经办与法务审核岗位互斥',1,'demo','demo'),
('pair-06','000000','sod-rule-04','ROLE','权限申请人','权限审批人',NULL,NULL,'权限申请与审批岗位互斥',1,'demo','demo'),
('pair-07','000000','sod-rule-05','ROLE','付款制单人','付款复核人',NULL,NULL,'付款制单与复核岗位互斥',1,'demo','demo'),
('pair-08','000000','sod-rule-06','ROLE','报销经办人','报销审批人',NULL,NULL,'报销经办与审批岗位互斥',1,'demo','demo')
ON CONFLICT DO NOTHING;

-- ============ 九、演示授权名册（扫描据此复现冲突；生产可由真实授权同步视图替换） ============
INSERT INTO audit_sod_demo_grant (id, tenant_id, user_id, user_name, role_code, role_name, privilege_code, privilege_name, created_by, updated_by) VALUES
('grant-01','000000','u-01','王出纳','ROLE_CASHIER','出纳','PRIV_PAY_HANDLE','资金付款经办','demo','demo'),
('grant-02','000000','u-02','李会计','ROLE_ACCOUNTANT','会计','PRIV_GL_POST','账务复核过账','demo','demo'),
('grant-03','000000','u-03','张采购','ROLE_BUYER','采购经办人',NULL,NULL,'demo','demo'),
('grant-04','000000','u-04','赵审批','ROLE_PURCHASE_APPROVER','采购审批人',NULL,NULL,'demo','demo'),
('grant-05','000000','u-04','赵审批','ROLE_VENDOR_APPROVER','供应商审批人',NULL,NULL,'demo','demo'),
('grant-06','000000','u-05','孙合同','ROLE_CONTRACT_OWNER','合同经办人',NULL,NULL,'demo','demo'),
('grant-07','000000','u-06','钱法务','ROLE_LEGAL_REVIEWER','法务审核人',NULL,NULL,'demo','demo'),
('grant-08','000000','u-07','周IT','ROLE_ACCESS_APPLICANT','权限申请人',NULL,NULL,'demo','demo'),
('grant-09','000000','u-07','周IT','ROLE_ACCESS_APPROVER','权限审批人',NULL,NULL,'demo','demo'),
('grant-10','000000','u-08','吴报销','ROLE_EXPENSE_OWNER','报销经办人',NULL,NULL,'demo','demo'),
('grant-11','000000','u-08','吴报销','ROLE_EXPENSE_APPROVER','报销审批人',NULL,NULL,'demo','demo'),
('grant-12','000000','u-09','郑出纳兼复核','ROLE_CASHIER','出纳',NULL,NULL,'demo','demo'),
('grant-13','000000','u-09','郑出纳兼复核','ROLE_PAYMENT_REVIEWER','付款复核人',NULL,NULL,'demo','demo'),
('grant-14','000000','u-09','郑出纳兼复核','ROLE_PAYMENT_MAKER','付款制单人',NULL,NULL,'demo','demo'),
('grant-15','000000','u-10','冯经办','ROLE_BUYER','采购经办人',NULL,NULL,'demo','demo'),
('grant-16','000000','u-10','冯经办','ROLE_PURCHASE_APPROVER','采购审批人',NULL,NULL,'demo','demo'),
('grant-17','000000','u-11','冯档案','ROLE_VENDOR_MAINTAINER','供应商档案维护人',NULL,NULL,'demo','demo')
ON CONFLICT DO NOTHING;

-- ============ 十、SoD 冲突记录（9 条：不同等级/状态；1 条豁免待审批、1 条已豁免） ============
INSERT INTO audit_sod_conflict (id, tenant_id, rule_id, rule_code, rule_name, scan_log_id, user_id, user_name,
    role_a, role_b, conflict_desc, risk_level, status, source, handle_measure, handler, handled_at,
    waive_reason, waive_approver, waive_deadline, waived_at, remark, created_by, updated_by) VALUES
('sod-cf-01','000000','sod-rule-01','R-SOD-001','出纳与会计职责分离','scan-log-02','u-09','郑出纳兼复核',
 '出纳','付款复核人','同一人同时持有出纳与付款复核人岗位，资金经办与复核未分离。','HIGH','OPEN','SCAN',
 NULL,NULL,NULL,NULL,NULL,NULL,NULL,'待整改：建议将付款复核岗位划转会计岗，2027Q1 完成轮岗','demo','demo'),
('sod-cf-02','000000','sod-rule-02','R-SOD-002','采购申请与审批分离','scan-log-02','u-10','冯经办',
 '采购经办人','采购审批人','同一人同时经办与审批采购事项，存在采购决策倾斜风险。','MEDIUM','OPEN','SCAN',
 NULL,NULL,NULL,NULL,NULL,NULL,NULL,'待整改：审批权限收归采购总监，经办岗不得审批','demo','demo'),
('sod-cf-03','000000','sod-rule-04','R-SOD-004','系统申请与权限审批分离','scan-log-02','u-07','周IT',
 '权限申请人','权限审批人','同一人可自助申请并审批高权限，存在越权开通风险。','HIGH','OPEN','SCAN',
 NULL,NULL,NULL,NULL,NULL,NULL,NULL,'待整改：权限审批划归信息安全岗，申请人不得审批本人申请','demo','demo'),
('sod-cf-04','000000','sod-rule-06','R-SOD-006','费用报销经办与审批分离','scan-log-02','u-08','吴报销',
 '报销经办人','报销审批人','同一人经办并审批报销，存在费用舞弊风险。','LOW','OPEN','SCAN',
 NULL,NULL,NULL,NULL,NULL,NULL,NULL,'待整改：报销审批改由部门负责人承担','demo','demo'),
('sod-cf-05','000000','sod-rule-05','R-SOD-005','付款制单与复核分离','scan-log-01','u-09','郑出纳兼复核',
 '付款制单人','付款复核人','同一人制单并复核付款，制单与复核未分离。','HIGH','RESOLVED','SCAN',
 '已将复核职责划转会计岗，制单与复核由不同人员完成，并补充月度对账记录。','财务管理部-郑云','2026-12-18 10:20:00',
 NULL,NULL,NULL,NULL,'整改完成，经复核验证通过','demo','demo'),
('sod-cf-06','000000','sod-rule-02','R-SOD-002','采购申请与审批分离','scan-log-01','u-04','赵审批',
 '供应商档案维护人','供应商审批人','供应商档案维护与审批由同一人承担，小规模子公司人员受限。','MEDIUM','WAIVED','SCAN',
 '过渡期内保留兼任，已加双人复核与档案留痕，2027 年人员补充后取消兼任。','审计部-王磊','2026-12-15 14:00:00',
 '子公司采购编制不足，过渡期内双人复核可控风险，申请临时豁免至 2027-06-30。','审计部-王磊','2027-06-30','2026-12-15 14:00:00',
 '已豁免，到期前须重新评估','demo','demo'),
('sod-cf-07','000000','sod-rule-03','R-SOD-003','合同编制与法律审核分离','scan-log-01','u-05','孙合同',
 '合同经办人','法务审核人','业务高峰期合同经办人临时代行法务审核，存在自我审核风险。','MEDIUM','OPEN','MANUAL',
 NULL,NULL,NULL,'因法务人手紧张提交临时豁免申请，待合规与审计负责人审批；规则不允许豁免，审批须驳回或改为增援法务。',NULL,NULL,NULL,
 '豁免申请待处理（规则 R-SOD-003 不允许豁免）','demo','demo'),
('sod-cf-08','000000','sod-rule-05','R-SOD-005','付款制单与复核分离','scan-log-01','u-02','李会计',
 '付款制单人','付款复核人','历史记录显示会计曾临时代制付款单，复核链路存在交叉。','MEDIUM','IGNORED','SCAN',
 '经核实为临时顶岗且留有审批与复核痕迹，风险可接受，标记为观察项不再跟踪。','资金管理部-陈涛','2026-12-10 09:00:00',
 NULL,NULL,NULL,NULL,'观察项，不纳入整改清单','demo','demo'),
('sod-cf-09','000000','sod-rule-01','R-SOD-001','出纳与会计职责分离','scan-log-01','u-01','王出纳',
 '出纳','会计','历史岗位交接记录显示出纳曾暂记现金日记账，记账与经办边界需澄清。','LOW','RESOLVED','SCAN',
 '已明确现金日记账由会计登记，出纳仅保管资金与票据，岗位说明书已更新。','财务管理部-郑云','2026-12-08 16:40:00',
 NULL,NULL,NULL,NULL,'整改完成','demo','demo')
ON CONFLICT DO NOTHING;

-- ============ 十一、扫描日志（2 条） ============
INSERT INTO audit_sod_scan_log (id, tenant_id, scan_type, total_grants, scanned_roles, conflict_count, new_conflict_count,
    status, operator, remark, snapshot_json, started_at, finished_at, created_by, updated_by) VALUES
('scan-log-01','000000','MANUAL',17,12,5,3,'SUCCESS','demo','首轮全量岗位 SoD 扫描，识别历史兼任与观察项。',
 '{"rules":6,"pairs":8,"grants":17,"conflicts":5,"new":3}','2026-12-20 09:30:00','2026-12-20 09:31:12','demo','demo'),
('scan-log-02','000000','MANUAL',17,12,4,2,'SUCCESS','demo','二轮扫描，新增 2 条高风险兼任冲突。',
 '{"rules":6,"pairs":8,"grants":17,"conflicts":4,"new":2}','2026-12-25 08:00:00','2026-12-25 08:00:48','demo','demo')
ON CONFLICT DO NOTHING;
