-- 20261225-chenweihua：内控审计子系统 W1 演示数据（缺陷认定 / 评价报告 / 外部审计协同，BE-W01-10/11）
-- 口径：缺陷等级按 R-DEF-001 三维定级（金额档×3 + 性质 + 可能性），重大 >=14 / 重要 9~13 / 一般 <9；
--       整改时限按 R-DEF-002（一般 90 / 重要 180 / 重大 360 天）；评价结论按 R-EVL-001（存在重大缺陷 => 无效）。
--       全部 INSERT 带 ON CONFLICT DO NOTHING，可重复执行；演示租户取默认 000000。

-- ============ 缺陷主档 audit_deficiency ============
INSERT INTO audit_deficiency (id, org_id, org_name, code, title, level, source, source_ref_id, source_ref_type, control_id, control_name, risk_id, risk_name, period, cause, consequence, basis, impact_amount, nature_score, likelihood_score, grade_score, grade_evidence_json, status, review_status, owner_id, owner_name, owner_dept, deadline, is_overdue, is_escalated, report_id, certified_at, certified_by, closed_at, remark, created_by, created_at, updated_by, updated_at, version, is_deleted) VALUES
('def-01','0','总部机关','DEF-2026-001','资金付款审批越权：关键控制失效导致大额付款缺乏复核','MAJOR','TEST','ct-001','TEST','ctl-001','付款双人复核与授权审批控制','rsk-001','资金管理与流动性风险','2026H1','付款复核岗长期缺位，双人复核记录缺失，超权限付款未被拦截','存在大额资金误付、舞弊与合规处罚风险','控制测试结论为无效且属关键控制，结合影响金额与可能性认定为重大缺陷',1200000.00,5,4,18,'{"amountBand":3,"amountScore":9,"nature":5,"likelihood":4,"totalScore":18,"rule":"R-DEF-001"}','CERTIFIED','APPROVED','u-01','王建国','财务部','2027-12-20',0,0,'evr-01','2026-11-08 10:20:00','cae-01',NULL,'重大缺陷，纳入年度内控评价报告','demo','2026-11-01 09:00:00','demo','2026-11-08 10:20:00',1,0),
('def-02','0','制造一部','DEF-2026-002','存货盘点流程未按周期执行，账实差异未及时处理','IMPORTANT','CSA','csa-002','CSA','ctl-002','存货定期盘点与差异处理控制','rsk-002','存货与成本核算风险','2026H1','CSA 自评中盘点流程执行率偏低，部分差异挂账未跟进','存货跌价与成本失真风险','CSA 评分低于阈值且问题持续，认定为重要缺陷',320000.00,3,3,12,'{"amountBand":2,"amountScore":6,"nature":3,"likelihood":3,"totalScore":12,"rule":"R-DEF-001"}','RECTIFYING','APPROVED','u-02','李秀英','制造一部','2027-06-01',0,0,NULL,'2026-11-10 14:05:00','manager-01',NULL,'已转入整改跟踪','demo','2026-11-02 09:30:00','demo','2026-11-10 14:05:00',1,0),
('def-03','0','总部机关','DEF-2026-003','合同归档资料不完整，缺少审批附件','GENERAL','MANUAL',NULL,'MANUAL','ctl-003','合同评审与归档控制','rsk-003','合同与法务合规风险','2026H1','历史合同归档时附件扫描不全','检索与举证效率偏低','属一般管理缺陷，影响金额有限',50000.00,2,2,7,'{"amountBand":1,"amountScore":3,"nature":2,"likelihood":2,"totalScore":7,"rule":"R-DEF-001"}','CLOSED','APPROVED','u-03','张伟','法务部','2027-01-15',0,0,NULL,'2026-10-20 11:00:00','manager-01','2026-12-05 16:30:00','整改已验证关闭','demo','2026-10-15 10:00:00','demo','2026-12-05 16:30:00',1,0),
('def-04','0','销售中心','DEF-2026-004','销售返利核算依据不足，返利政策落地口径不一致','GENERAL','TEST','ct-004','TEST','ctl-004','销售返利计提与复核控制','rsk-004','收入与应收款风险','2026H1','返利政策细则与系统计提口径存在偏差','收入确认与应收款回收风险','控制测试部分有效，问题影响可控，认定一般缺陷',80000.00,3,2,8,'{"amountBand":1,"amountScore":3,"nature":3,"likelihood":2,"totalScore":8,"rule":"R-DEF-001"}','RECTIFYING','APPROVED','u-04','陈强','销售中心','2027-03-31',0,0,NULL,'2026-11-12 09:40:00','manager-01',NULL,'整改措施制定中','demo','2026-11-05 09:15:00','demo','2026-11-12 09:40:00',1,0),
('def-05','0','采购中心','DEF-2026-005','供应商准入审批流于形式，资质材料过期未复核','IMPORTANT','EXTERNAL','fnd-005','EXTERNAL','ctl-005','供应商准入与资质复核控制','rsk-005','采购与供应商管理风险','2026H1','外审发现供应商资质年审未完成，准入审批材料过期','采购质量与合规风险，整改已超期','外审发现且影响较大，认定重要缺陷，期限届满未整改已升级',480000.00,4,4,14,'{"amountBand":2,"amountScore":6,"nature":4,"likelihood":4,"totalScore":14,"rule":"R-DEF-001"}','ESCALATED','APPROVED','u-05','刘敏','采购中心','2026-11-30',1,1,NULL,'2026-10-28 15:10:00','manager-01',NULL,'超期升级，需督办整改','demo','2026-10-25 09:00:00','demo','2026-12-25 08:00:00',1,0),
('def-06','0','研发中心','DEF-2026-006','研发费用归集口径不清，项目费用跨期分摊','GENERAL','CSA','csa-006','CSA','ctl-006','研发项目费用归集控制','rsk-006','研发投入与项目管理风险','2026H2','CSA 自评反映费用归集边界模糊','项目核算准确性风险','草稿状态，待补充认定依据',20000.00,2,2,7,'{"amountBand":1,"amountScore":3,"nature":2,"likelihood":2,"totalScore":7,"rule":"R-DEF-001"}','DRAFT','PENDING',NULL,NULL,'研发中心',NULL,0,0,NULL,NULL,NULL,NULL,'草稿，待复核认定','demo','2026-12-18 10:00:00','demo','2026-12-18 10:00:00',1,0),
('def-07','0','人力资源部','DEF-2026-007','考勤异常与加班审批记录不完整','GENERAL','TEST','ct-007','TEST','ctl-007','考勤与加班审批控制','rsk-007','人事与用工合规风险','2026H1','控制测试中发现部分加班审批缺失','用工合规与人工成本风险','问题影响有限，认定一般缺陷',15000.00,2,2,7,'{"amountBand":1,"amountScore":3,"nature":2,"likelihood":2,"totalScore":7,"rule":"R-DEF-001"}','RECTIFYING','APPROVED','u-07','赵芳','人力资源部','2027-03-01',0,0,NULL,'2026-11-15 11:30:00','manager-01',NULL,'整改中','demo','2026-11-08 09:00:00','demo','2026-11-15 11:30:00',1,0),
('def-08','0','信息中心','DEF-2026-008','账号权限定期复核未执行，离职人员权限未及时回收','IMPORTANT','MANUAL',NULL,'MANUAL','ctl-008','账号权限定期复核与离职联动回收控制','rsk-008','信息系统与数据安全风险','2026H1','权限复核周期超期，离职账号回收存在滞后','越权访问与数据泄露风险','手动登记发现，认定重要缺陷',260000.00,3,3,12,'{"amountBand":2,"amountScore":6,"nature":3,"likelihood":3,"totalScore":12,"rule":"R-DEF-001"}','CERTIFIED','APPROVED','u-08','周涛','信息中心','2027-05-20',0,0,NULL,'2026-11-18 16:00:00','manager-01',NULL,'已认定，待整改立项','demo','2026-11-12 10:00:00','demo','2026-11-18 16:00:00',1,0),
('def-09','0','财务部','DEF-2026-009','银行对账调节表编制不及时，未达账项长期挂账','GENERAL','EXTERNAL','fnd-009','EXTERNAL','ctl-009','银行对账与未达账项跟踪控制','rsk-009','资金管理与流动性风险','2026H1','外审发现部分未达账项超过一个季度未清理','资金核对准确性风险','认定一般缺陷',90000.00,2,2,7,'{"amountBand":1,"amountScore":3,"nature":2,"likelihood":2,"totalScore":7,"rule":"R-DEF-001"}','RECTIFYING','APPROVED','u-09','吴静','财务部','2027-02-28',0,0,NULL,'2026-11-20 09:20:00','manager-01',NULL,'整改中','demo','2026-11-15 09:00:00','demo','2026-11-20 09:20:00',1,0),
('def-10','0','制造二部','DEF-2026-010','设备点检记录缺失，预防性维护台账不完整','GENERAL','CSA','csa-010','CSA','ctl-010','设备预防性维护与点检控制','rsk-010','生产运营与设备管理风险','2026H1','CSA 自评反映点检记录归档不全','设备停机与安全隐患风险','已整改关闭',30000.00,2,2,7,'{"amountBand":1,"amountScore":3,"nature":2,"likelihood":2,"totalScore":7,"rule":"R-DEF-001"}','CLOSED','APPROVED','u-10','孙强','制造二部','2027-01-30',0,0,NULL,'2026-10-25 10:40:00','manager-01','2026-12-10 15:00:00','整改已验证关闭','demo','2026-10-20 09:00:00','demo','2026-12-10 15:00:00',1,0),
('def-11','0','财务部','DEF-2026-011','费用报销审批标准执行不一，超标准报销未被拦截','IMPORTANT','TEST','ct-011','TEST','ctl-011','费用报销标准与审批控制','rsk-011','成本费用管控风险','2026H1','控制测试发现部分超标准报销经事后补批','费用管控与合规风险','测试发现问题较集中，认定重要缺陷',210000.00,4,3,13,'{"amountBand":2,"amountScore":6,"nature":4,"likelihood":3,"totalScore":13,"rule":"R-DEF-001"}','CERTIFIED','APPROVED','u-11','郑丽','财务部','2027-05-30',0,0,NULL,'2026-11-22 14:30:00','manager-01',NULL,'已认定','demo','2026-11-18 09:00:00','demo','2026-11-22 14:30:00',1,0),
('def-12','0','综合管理部','DEF-2026-012','印章使用登记不规范，外出用印审批留痕不足','GENERAL','MANUAL',NULL,'MANUAL','ctl-012','印章使用登记与审批控制','rsk-012','综合行政与合规风险','2026H2','手工梳理发现用印登记要素不全','行政合规风险','草稿状态，待补充依据',10000.00,1,2,6,'{"amountBand":1,"amountScore":3,"nature":1,"likelihood":2,"totalScore":6,"rule":"R-DEF-001"}','DRAFT','PENDING',NULL,NULL,'综合管理部',NULL,0,0,NULL,NULL,NULL,NULL,'草稿，待复核认定','demo','2026-12-20 11:00:00','demo','2026-12-20 11:00:00',1,0)
ON CONFLICT DO NOTHING;

-- ============ 整改措施 audit_deficiency_action ============
INSERT INTO audit_deficiency_action (id, org_id, deficiency_id, measure, owner_id, owner_name, owner_dept, deadline, status, progress, evidence, verified_by, verified_at, verify_conclusion, verify_note, sort, created_by, created_at, updated_by, updated_at, version, is_deleted) VALUES
('def-act-01','0','def-01','修订付款审批制度，明确双人复核与分级授权阈值，上线系统强校验拦截超权限付款','u-01','王建国','财务部','2027-06-20','IN_PROGRESS',40,'制度修订稿已评审；系统校验规则配置中','',NULL,NULL,NULL,1,'demo','2026-11-08 10:30:00','demo','2026-12-10 09:00:00',1,0),
('def-act-02','0','def-01','补充缺失的历史付款复核记录，复核岗到岗并完成轮岗培训','u-01','王建国','财务部','2027-03-20','IN_PROGRESS',25,'历史记录补录中','',NULL,NULL,NULL,2,'demo','2026-11-08 10:30:00','demo','2026-12-10 09:00:00',1,0),
('def-act-03','0','def-02','建立月度存货盘点台账，差异超阈值升级处理，跟踪差异挂账闭环','u-02','李秀英','制造一部','2027-03-01','IN_PROGRESS',60,'盘点模板已下发，11 月盘点已完成','',NULL,NULL,NULL,1,'demo','2026-11-10 14:10:00','demo','2026-12-08 10:00:00',1,0),
('def-act-04','0','def-02','对超期挂账差异逐笔核实并完成账务调整','u-02','李秀英','制造一部','2027-05-01','PENDING',0,'','',NULL,NULL,NULL,2,'demo','2026-11-10 14:10:00','demo','2026-11-10 14:10:00',1,0),
('def-act-05','0','def-03','补齐历史合同审批附件，规范归档扫描清单','u-03','张伟','法务部','2026-12-20','VERIFIED',100,'附件已补齐，归档清单已复核','manager-01','2026-12-05 16:30:00','PASS','佐证充分，措施有效',1,'demo','2026-10-15 10:10:00','demo','2026-12-05 16:30:00',1,0),
('def-act-06','0','def-04','统一返利政策计提口径，在系统中配置返利参数并加强月度复核','u-04','陈强','销售中心','2027-03-31','IN_PROGRESS',30,'口径说明已发布','',NULL,NULL,NULL,1,'demo','2026-11-12 09:45:00','demo','2026-12-05 10:00:00',1,0),
('def-act-07','0','def-05','重新核验全部供应商资质，建立资质到期预警与准入审批留痕','u-05','刘敏','采购中心','2027-01-20','IN_PROGRESS',15,'资质核验清单梳理中','',NULL,NULL,NULL,1,'demo','2026-10-28 15:20:00','demo','2026-12-15 09:00:00',1,0),
('def-act-08','0','def-05','对过期资质供应商暂停新订单，待资质更新后恢复','u-05','刘敏','采购中心','2026-12-31','PENDING',0,'','',NULL,NULL,NULL,2,'demo','2026-10-28 15:20:00','demo','2026-10-28 15:20:00',1,0),
('def-act-09','0','def-07','补全加班审批流程，考勤异常周报推送部门负责人','u-07','赵芳','人力资源部','2027-03-01','IN_PROGRESS',50,'审批流已配置','',NULL,NULL,NULL,1,'demo','2026-11-15 11:35:00','demo','2026-12-02 10:00:00',1,0),
('def-act-10','0','def-08','完成全量账号权限复核，离职账号 24 小时内回收，季度复核制度化','u-08','周涛','信息中心','2027-05-20','PENDING',10,'权限复核方案待评审','',NULL,NULL,NULL,1,'demo','2026-11-18 16:05:00','demo','2026-11-18 16:05:00',1,0),
('def-act-11','0','def-09','按月编制银行对账调节表，超过 30 天未达账项逐项跟进清理','u-09','吴静','财务部','2027-02-28','IN_PROGRESS',35,'11 月调节表已编制','',NULL,NULL,NULL,1,'demo','2026-11-20 09:25:00','demo','2026-12-06 10:00:00',1,0),
('def-act-12','0','def-10','完善设备点检与预防性维护台账，点检记录纳入班组交接班检查','u-10','孙强','制造二部','2027-01-20','VERIFIED',100,'台账已补全，抽查记录完整','manager-01','2026-12-10 15:00:00','PASS','佐证充分，措施有效',1,'demo','2026-10-20 09:10:00','demo','2026-12-10 15:00:00',1,0),
('def-act-13','0','def-11','在报销系统中配置费用标准强校验，超标准报销强制升级审批','u-11','郑丽','财务部','2027-05-30','PENDING',0,'','',NULL,NULL,NULL,1,'demo','2026-11-22 14:35:00','demo','2026-11-22 14:35:00',1,0),
('def-act-14','0','def-06','明确研发费用归集口径与项目分摊规则，补充费用分摊审批附件','u-06','待定','研发中心','2027-04-30','PENDING',0,'','',NULL,NULL,NULL,1,'demo','2026-12-18 10:05:00','demo','2026-12-18 10:05:00',1,0)
ON CONFLICT DO NOTHING;

-- ============ 认证 audit_certification ============
INSERT INTO audit_certification (id, org_id, org_name, cert_code, cert_name, standard, cert_no, cert_body, scope_text, valid_from, valid_to, issue_date, status, remark, created_by, created_at, updated_by, updated_at, version, is_deleted) VALUES
('cert-01','0','总部机关','CERT-2026-001','信息安全管理体系认证','ISO27001','ISMS-2026-0188','方圆标志认证集团','总部及主要分支机构信息安全管理体系覆盖范围','2025-03-01','2028-02-29','2025-03-01','ACTIVE','三年有效期内，年度监督审核中','demo','2025-03-01 09:00:00','demo','2026-12-10 09:00:00',1,0),
('cert-02','0','总部机关','CERT-2026-002','合规管理体系认证','ISO37301','CMS-2026-0007','中规认证中心','集团合规管理体系建设与运行覆盖范围','2027-01-01','2029-12-31',NULL,'PLANNED','计划 2027 年一季度启动认证审核','demo','2026-12-15 09:00:00','demo','2026-12-15 09:00:00',1,0)
ON CONFLICT DO NOTHING;

-- ============ 认证-控制映射 audit_cert_control ============
INSERT INTO audit_cert_control (id, org_id, cert_id, control_id, control_name, assessment, remark, sort, created_by, created_at, updated_by, updated_at, version, is_deleted) VALUES
('cert-ctl-01','0','cert-01','ctl-008','账号权限定期复核与离职联动回收控制','COMPLIANT','权限复核记录完整，符合 ISMS 访问控制要求',1,'demo','2026-11-01 09:00:00','demo','2026-11-01 09:00:00',1,0),
('cert-ctl-02','0','cert-01','ctl-009','银行对账与未达账项跟踪控制','PARTIAL','部分未达账项清理滞后，需跟踪改进',2,'demo','2026-11-01 09:00:00','demo','2026-11-01 09:00:00',1,0),
('cert-ctl-03','0','cert-01','ctl-012','印章使用登记与审批控制','COMPLIANT','用印登记要素齐全，审批留痕完整',3,'demo','2026-11-01 09:00:00','demo','2026-11-01 09:00:00',1,0),
('cert-ctl-04','0','cert-01','ctl-006','研发项目费用归集控制','NON_COMPLIANT','费用归集口径不清，不符合文件控制要求',4,'demo','2026-11-01 09:00:00','demo','2026-11-01 09:00:00',1,0),
('cert-ctl-05','0','cert-02','ctl-003','合同评审与归档控制','NA','待认证审核阶段逐项评价',1,'demo','2026-12-15 09:00:00','demo','2026-12-15 09:00:00',1,0),
('cert-ctl-06','0','cert-02','ctl-005','供应商准入与资质复核控制','NA','待认证审核阶段逐项评价',2,'demo','2026-12-15 09:00:00','demo','2026-12-15 09:00:00',1,0)
ON CONFLICT DO NOTHING;

-- ============ 评价报告 audit_evaluation_report ============
INSERT INTO audit_evaluation_report (id, org_id, org_name, report_code, report_name, eval_year, period, scope_text, conclusion, conclusion_reason, major_deficiency_count, total_deficiency_count, control_test_count, csa_item_count, status, review_stage, reviewer, version_no, issued_at, issued_by, summary_json, remark, created_by, created_at, updated_by, updated_at, version, is_deleted) VALUES
('evr-01','0','总部机关','EVR-2026-001','2026 年度内部控制有效性评价报告','2026','2026H1','集团总部及制造一部、制造二部、销售中心、采购中心、财务部、信息中心等主要业务循环','INVALID','R-EVL-001：存在 1 项重大缺陷（DEF-2026-001 资金付款审批越权关键控制失效），内部控制整体有效性结论为无效',1,12,11,10,'ISSUED',3,'quality-01',1,'2026-12-22 15:00:00','cae-01','{"majorCount":1,"importantCount":4,"generalCount":7,"bySource":{"TEST":4,"CSA":3,"EXTERNAL":2,"MANUAL":3}}','已签发，含重大缺陷，结论为无效','demo','2026-11-25 09:00:00','demo','2026-12-22 15:00:00',1,0),
('evr-02','0','总部机关','EVR-2026-002','2026 年度内部控制有效性评价报告（复核中草稿）','2026','2026H2','研发中心、人力资源部、综合管理部等后线职能循环','NA','草稿，待缺陷汇总与三级复核完成后自动生成结论',0,0,0,0,'DRAFT',1,'quality-01',1,NULL,NULL,'{"majorCount":0,"importantCount":0,"generalCount":0}','复核中草稿，章节可编辑','demo','2026-12-20 10:00:00','demo','2026-12-24 09:00:00',1,0)
ON CONFLICT DO NOTHING;

-- ============ 评价章节 audit_evaluation_section ============
INSERT INTO audit_evaluation_section (id, org_id, report_id, section_no, title, content, data_block_json, sort, created_by, created_at, updated_by, updated_at, version, is_deleted) VALUES
('evr-sec-01','0','evr-01',1,'一、评价范围与依据','本次评价覆盖集团 2026 年度主要业务循环，依据公司内部控制制度、RCM 风险控制矩阵及控制测试结果开展。','{"type":"scope","orgs":["总部机关","制造一部","制造二部","销售中心","采购中心","财务部","信息中心"]}',1,'demo','2026-11-25 09:10:00','demo','2026-11-25 09:10:00',1,0),
('evr-sec-02','0','evr-01',2,'二、缺陷认定汇总','本期共认定缺陷 12 项，其中重大 1 项、重要 4 项、一般 7 项；按来源分为控制测试 4、CSA 自评 3、外审发现 2、手工登记 3。','{"type":"deficiency_summary","major":1,"important":4,"general":7,"bySource":{"TEST":4,"CSA":3,"EXTERNAL":2,"MANUAL":3}}',2,'demo','2026-11-25 09:10:00','demo','2026-12-20 10:00:00',1,0),
('evr-sec-03','0','evr-01',3,'三、控制测试结论','本期完成关键控制测试 11 项，其中有效 6 项、部分有效 3 项、无效 2 项；无效关键控制对应重大缺陷 1 项。','{"type":"control_test","total":11,"effective":6,"partial":3,"ineffective":2}',3,'demo','2026-11-25 09:10:00','demo','2026-12-20 10:00:00',1,0),
('evr-sec-04','0','evr-01',4,'四、CSA 自评结论','本期 CSA 自评覆盖 10 个流程任务，评分低于阈值的问题已转入缺陷台账跟踪整改。','{"type":"csa","items":10,"belowThreshold":3}',4,'demo','2026-11-25 09:10:00','demo','2026-12-20 10:00:00',1,0),
('evr-sec-05','0','evr-01',5,'五、评价结论','根据 R-EVL-001，本期存在重大缺陷 1 项，故 2026 年度内部控制整体有效性评价结论为「无效」，需对重大缺陷制定专项整改方案并跟踪闭环。','{"type":"conclusion","conclusion":"INVALID","majorDeficiencyCount":1,"rule":"R-EVL-001"}',5,'demo','2026-11-25 09:10:00','demo','2026-12-22 15:00:00',1,0),
('evr-sec-06','0','evr-02',1,'一、评价范围与依据','本次评价覆盖研发中心、人力资源部、综合管理部等后线职能循环，章节为草稿，待汇总数据填充。','{"type":"scope"}',1,'demo','2026-12-20 10:10:00','demo','2026-12-20 10:10:00',1,0),
('evr-sec-07','0','evr-02',2,'二、缺陷认定汇总','待缺陷台账汇总后自动生成缺陷分布与等级统计。','{"type":"deficiency_summary"}',2,'demo','2026-12-20 10:10:00','demo','2026-12-20 10:10:00',1,0),
('evr-sec-08','0','evr-02',3,'三、控制测试结论','待控制测试结果汇总后生成测试有效性分布。','{"type":"control_test"}',3,'demo','2026-12-20 10:10:00','demo','2026-12-20 10:10:00',1,0),
('evr-sec-09','0','evr-02',4,'四、CSA 自评结论','待 CSA 自评结果汇总后生成自评结论。','{"type":"csa"}',4,'demo','2026-12-20 10:10:00','demo','2026-12-20 10:10:00',1,0),
('evr-sec-10','0','evr-02',5,'五、评价结论','草稿，结论由 R-EVL-001 在缺陷汇总完成后自动判定。','{"type":"conclusion"}',5,'demo','2026-12-20 10:10:00','demo','2026-12-20 10:10:00',1,0)
ON CONFLICT DO NOTHING;

-- ============ 外审授权 audit_external_access ============
INSERT INTO audit_external_access (id, org_id, applicant_name, agency_name, account_name, purpose, resource_scope, scope_text, readonly, download_limit, watermark_text, expires_at, revoked_at, last_access_at, status, remark, created_by, created_at, updated_by, updated_at, version, is_deleted) VALUES
('ext-acc-01','0','张伟','华信会计师事务所','ext-zhangwei','2026 年度内控评价外审资料查阅','["finance","procurement","sales"]','财务部、采购中心、销售中心相关底稿与台账',1,20,'外审-张伟-华信所','2027-06-30 18:00:00',NULL,'2026-12-24 10:15:00','ACTIVE','授权期内，只读、下载限量、带水印','demo','2026-11-01 09:00:00','demo','2026-12-24 10:15:00',1,0),
('ext-acc-02','0','李娜','华信会计师事务所','ext-lina','2026 年度财务报表审计资料查阅','["finance"]','财务部凭证、对账与报表资料',1,10,'外审-李娜-华信所','2027-03-31 18:00:00',NULL,'2026-12-22 14:00:00','ACTIVE','授权期内，只读','demo','2026-11-05 09:00:00','demo','2026-12-22 14:00:00',1,0),
('ext-acc-03','0','王强','中信合规咨询','ext-wangqiang','2026 上半年合规专项检查资料查阅','["hr","admin"]','人力资源部、综合管理部检查资料',1,5,'外审-王强-中信合规','2026-11-30 18:00:00',NULL,'2026-11-28 16:00:00','EXPIRED','有效期届满，已自动回收','demo','2026-09-01 09:00:00','demo','2026-12-25 08:00:00',1,0),
('ext-acc-04','0','赵敏','正德审计咨询','ext-zhaomin','专项采购流程审计资料查阅','["procurement"]','采购中心供应商与采购订单资料',1,10,'外审-赵敏-正德咨询','2027-01-31 18:00:00','2026-12-10 17:30:00','2026-12-08 11:00:00','REVOKED','项目提前结束，已人工撤销','demo','2026-10-10 09:00:00','demo','2026-12-10 17:30:00',1,0),
('ext-acc-05','0','孙磊','天成风控评估','ext-sunlei','信息安全认证现场审核资料查阅','["it","finance"]','信息中心、财务部与 ISMS 相关资料',1,15,'外审-孙磊-天成风控','2027-01-31 18:00:00',NULL,'2026-12-20 09:30:00','ACTIVE','授权期内，只读、带水印','demo','2026-12-01 09:00:00','demo','2026-12-20 09:30:00',1,0),
('ext-acc-06','0','周洋','华信会计师事务所','ext-zhouyang','2027 年度审计计划前置资料查阅','["sales","finance"]','销售中心、财务部基础台账',1,10,'外审-周洋-华信所','2027-12-31 18:00:00',NULL,NULL,'ACTIVE','长期授权，到期自动回收','demo','2026-12-15 09:00:00','demo','2026-12-15 09:00:00',1,0)
ON CONFLICT DO NOTHING;

-- ============ PBC 需求 audit_external_request ============
INSERT INTO audit_external_request (id, org_id, request_code, title, category, period, deadline, status, requester, provider, uploaded_at, received_at, confirmed_at, is_overdue, remark, created_by, created_at, updated_by, updated_at, version, is_deleted) VALUES
('ext-req-01','0','PBC-2026-001','2026 年 1-11 月银行对账单及余额调节表','资金资料','2026H1','2026-12-30','UPLOADING','张伟','财务部',NULL,NULL,NULL,0,'待被审计单位上传','demo','2026-12-10 09:00:00','demo','2026-12-10 09:00:00',1,0),
('ext-req-02','0','PBC-2026-002','供应商资质档案与准入审批记录','采购资料','2026H1','2026-12-28','UPLOADING','赵敏','采购中心',NULL,NULL,NULL,0,'待上传','demo','2026-12-10 09:05:00','demo','2026-12-10 09:05:00',1,0),
('ext-req-03','0','PBC-2026-003','存货盘点表与差异处理台账','存货资料','2026H1','2026-12-20','UPLOADED','张伟','制造一部','2026-12-18 10:00:00',NULL,NULL,0,'已上传，待外审核签收','demo','2026-12-05 09:00:00','demo','2026-12-18 10:00:00',1,0),
('ext-req-04','0','PBC-2026-004','销售返利政策与计提明细表','销售资料','2026H1','2026-12-22','UPLOADED','李娜','销售中心','2026-12-19 15:00:00',NULL,NULL,0,'已上传，待签收','demo','2026-12-05 09:10:00','demo','2026-12-19 15:00:00',1,0),
('ext-req-05','0','PBC-2026-005','费用报销标准文件与超标准报销清单','费用资料','2026H1','2026-12-15','RECEIVED','张伟','财务部','2026-12-12 11:00:00','2026-12-14 09:00:00',NULL,0,'外审已签收，待确认完整性','demo','2026-12-01 09:00:00','demo','2026-12-14 09:00:00',1,0),
('ext-req-06','0','PBC-2026-006','账号权限复核记录与离职回收清单','IT 资料','2026H1','2026-12-18','RECEIVED','孙磊','信息中心','2026-12-15 10:30:00','2026-12-17 14:00:00',NULL,0,'已签收，待确认','demo','2026-12-01 09:10:00','demo','2026-12-17 14:00:00',1,0),
('ext-req-07','0','PBC-2026-007','合同台账及审批附件归档清单','合同资料','2026H1','2026-12-10','CONFIRMED','张伟','法务部','2026-12-06 14:00:00','2026-12-08 10:00:00','2026-12-10 11:00:00',0,'资料完整，已确认','demo','2026-11-25 09:00:00','demo','2026-12-10 11:00:00',1,0),
('ext-req-08','0','PBC-2026-008','设备点检与预防性维护台账','设备资料','2026H1','2026-12-12','CONFIRMED','李娜','制造二部','2026-12-08 09:30:00','2026-12-09 16:00:00','2026-12-12 10:00:00',0,'资料完整，已确认','demo','2026-11-25 09:10:00','demo','2026-12-12 10:00:00',1,0)
ON CONFLICT DO NOTHING;

-- ============ 外审发现 audit_external_finding ============
INSERT INTO audit_external_finding (id, org_id, finding_code, title, source_type, period_start, period_end, amount, amount_type, description, owner_dept, owner_name, status, to_issue_status, issue_id, closed_at, remark, created_by, created_at, updated_by, updated_at, version, is_deleted) VALUES
('ext-fnd-01','0','FND-EXT-2026-001','大额采购合同缺少法务与财务双签记录','EXTERNAL_AUDIT','2026-01-01','2026-06-30',320000.00,'POTENTIAL','采购合同审批留痕不完整，部分合同事后补签','采购中心','刘敏','OPEN','PENDING',NULL,NULL,'待转 W5 问题台账','demo','2026-11-10 09:00:00','demo','2026-11-10 09:00:00',1,0),
('ext-fnd-02','0','FND-EXT-2026-002','存货跌价准备计提依据不足','EXTERNAL_AUDIT','2026-01-01','2026-06-30',180000.00,'LOSS','滞销存货未充分识别，跌价准备计提偏低','制造一部','李秀英','RECTIFYING','NONE',NULL,NULL,'整改中','demo','2026-11-10 09:10:00','demo','2026-12-10 09:00:00',1,0),
('ext-fnd-03','0','FND-EXT-2026-003','研发费用跨期分摊口径不一致','REGULATOR','2026-01-01','2026-06-30',56000.00,'POTENTIAL','研发项目费用分摊边界不清，存在跨期','研发中心','待定','RESOLVED','NONE',NULL,'2026-12-08 15:00:00','已整改并复核','demo','2026-10-20 09:00:00','demo','2026-12-08 15:00:00',1,0),
('ext-fnd-04','0','FND-EXT-2026-004','考勤异常加班审批记录缺失','EXTERNAL_AUDIT','2026-01-01','2026-06-30',24000.00,'POTENTIAL','部分加班审批事后补录，留痕不足','人力资源部','赵芳','CLOSED','NONE',NULL,'2026-12-05 16:00:00','已关闭','demo','2026-10-20 09:10:00','demo','2026-12-05 16:00:00',1,0),
('ext-fnd-05','0','FND-EXT-2026-005','未达账项超 30 天未清理','EXTERNAL_AUDIT','2026-01-01','2026-06-30',95000.00,'POTENTIAL','银行对账调节表编制不及时，未达账项挂账','财务部','吴静','OPEN','NONE',NULL,NULL,'待跟进','demo','2026-11-15 09:00:00','demo','2026-11-15 09:00:00',1,0),
('ext-fnd-06','0','FND-EXT-2026-006','供应商资质过期未完成年审','EXTERNAL_AUDIT','2026-01-01','2026-06-30',410000.00,'POTENTIAL','部分供应商资质证书过期，准入复核失效','采购中心','刘敏','RECTIFYING','PENDING',NULL,NULL,'整改中，待转台账','demo','2026-11-15 09:10:00','demo','2026-12-12 09:00:00',1,0),
('ext-fnd-07','0','FND-EXT-2026-007','印章外出用印审批留痕不足','EXTERNAL_AUDIT','2026-01-01','2026-06-30',12000.00,'POTENTIAL','用印登记要素不全，外出用印审批缺失','综合管理部','待定','RESOLVED','NONE',NULL,'2026-12-11 10:00:00','已整改','demo','2026-10-25 09:00:00','demo','2026-12-11 10:00:00',1,0),
('ext-fnd-08','0','FND-EXT-2026-008','报销超标准事项未强制升级审批','REGULATOR','2026-01-01','2026-06-30',68000.00,'LOSS','超标准报销经事后补批，审批标准执行不一','财务部','郑丽','OPEN','PENDING',NULL,NULL,'待转 W5 问题台账','demo','2026-11-20 09:00:00','demo','2026-11-20 09:00:00',1,0)
ON CONFLICT DO NOTHING;

-- ============ 编码序列种子 ============
INSERT INTO audit_code_seq (tenant_id, code_prefix, period, current_val) VALUES ('000000','DEF','2026',12) ON CONFLICT (tenant_id, code_prefix, period) DO NOTHING;
INSERT INTO audit_code_seq (tenant_id, code_prefix, period, current_val) VALUES ('000000','EVR','2026',2) ON CONFLICT (tenant_id, code_prefix, period) DO NOTHING;
INSERT INTO audit_code_seq (tenant_id, code_prefix, period, current_val) VALUES ('000000','CERT','2026',2) ON CONFLICT (tenant_id, code_prefix, period) DO NOTHING;
INSERT INTO audit_code_seq (tenant_id, code_prefix, period, current_val) VALUES ('000000','EXT-ACC','2026',6) ON CONFLICT (tenant_id, code_prefix, period) DO NOTHING;
INSERT INTO audit_code_seq (tenant_id, code_prefix, period, current_val) VALUES ('000000','EXT-REQ','2026',8) ON CONFLICT (tenant_id, code_prefix, period) DO NOTHING;
INSERT INTO audit_code_seq (tenant_id, code_prefix, period, current_val) VALUES ('000000','EXT-FND','2026',8) ON CONFLICT (tenant_id, code_prefix, period) DO NOTHING;
