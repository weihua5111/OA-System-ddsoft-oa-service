-- =============================================================================
-- 伙伴关系管理系统 · 06 卷 · 采购门户域 F5 演示种子（20261117-chenweihua）
-- 契约：06-采购门户域.md §6.5/§6.8；demo procurement.ts / procurement-home.ts
-- 裁决：
--   1) 代表性种子覆盖每个状态（契约「每个状态都有样本」），非复刻 demo 伪随机逐值；
--      首页静态内容（资讯/制度/帮助/联系/投诉）逐字照 demo procurement-home.ts。
--   2) id 固定 bigint 段：projects 95001–95018 / lots 95101+ / notices 95201+ /
--      suppliers 95301–95312 / experts 95401–95412 / registrations 95501+ / deposits 95601+ /
--      bids 95701+ / openings 95801+ / evaluations 95901+ / awards 96001+ / audit 96101+ /
--      news 96201+ / documents 96301+ / help 96401+ / feedback 96501+ / contact 96601。
--   3) 金额万元 numeric(18,2)；比率/权重 numeric(9,6)（0–1）；利息 numeric(18,4)；信用分 integer。
--   4) 内嵌数组 text 列存 JSON；weights 四 numeric 列；handover 对象 text。
--   5) 幂等：INSERT ... ON CONFLICT (id) DO NOTHING；create_by 'system' / create_time CURRENT_TIMESTAMP。
-- =============================================================================

-- ---------------------------------------------------------------------------
-- 投标供应商（12，等级 A/B/C/D 循环，95312 黑名单）
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_supplier (id, name, short_name, categories, qualifications, grade, credit_score, blacklisted, contact, org_type, create_by, create_time) VALUES
(95301, '恒信机电设备有限公司', '恒信机电', '["goods_operating","goods_engineering"]', '[{"name":"营业执照","validTo":"2028-12-31"},{"name":"ISO9001 质量体系认证","validTo":"2027-06-30"}]', 'A', 92, false, '张经理 13800000001', '制造商', 'system', CURRENT_TIMESTAMP),
(95302, '中远工业物资有限公司', '中远物资', '["goods_operating"]', '[{"name":"营业执照","validTo":"2029-03-31"}]', 'B', 85, false, '李经理 13800000002', '贸易商', 'system', CURRENT_TIMESTAMP),
(95303, '华创智能装备有限公司', '华创智能', '["goods_operating","goods_engineering"]', '[{"name":"营业执照","validTo":"2028-09-30"},{"name":"高新技术企业证书","validTo":"2027-12-31"}]', 'A', 90, false, '王经理 13800000003', '制造商', 'system', CURRENT_TIMESTAMP),
(95304, '东方工程材料有限公司', '东方工程', '["goods_engineering","construction_engineering"]', '[{"name":"营业执照","validTo":"2028-05-31"}]', 'B', 82, false, '赵经理 13800000004', '贸易商', 'system', CURRENT_TIMESTAMP),
(95305, '天工精密制造有限公司', '天工精密', '["goods_operating","goods_engineering"]', '[{"name":"营业执照","validTo":"2029-01-31"},{"name":"ISO14001 环境体系认证","validTo":"2027-08-31"}]', 'A', 95, false, '刘经理 13800000005', '制造商', 'system', CURRENT_TIMESTAMP),
(95306, '博远能源设备有限公司', '博远能源', '["goods_engineering","service_engineering"]', '[{"name":"营业执照","validTo":"2028-11-30"}]', 'B', 80, false, '陈经理 13800000006', '制造商', 'system', CURRENT_TIMESTAMP),
(95307, '瑞达物流服务有限公司', '瑞达物流', '["service_operating"]', '[{"name":"营业执照","validTo":"2029-06-30"},{"name":"道路运输经营许可证","validTo":"2027-09-30"}]', 'C', 75, false, '杨经理 13800000007', '服务商', 'system', CURRENT_TIMESTAMP),
(95308, '金鼎检测技术有限公司', '金鼎检测', '["service_engineering","service_operating"]', '[{"name":"营业执照","validTo":"2028-08-31"},{"name":"CMA 检验检测资质","validTo":"2027-05-31"}]', 'B', 88, false, '黄经理 13800000008', '服务商', 'system', CURRENT_TIMESTAMP),
(95309, '联信工业控制有限公司', '联信工控', '["goods_operating","goods_engineering"]', '[{"name":"营业执照","validTo":"2028-04-30"}]', 'C', 72, false, '周经理 13800000009', '制造商', 'system', CURRENT_TIMESTAMP),
(95310, '海纳环保科技有限公司', '海纳环保', '["goods_engineering","service_engineering"]', '[{"name":"营业执照","validTo":"2029-02-28"},{"name":"环保工程专业承包资质","validTo":"2027-11-30"}]', 'B', 84, false, '吴经理 13800000010', '服务商', 'system', CURRENT_TIMESTAMP),
(95311, '正方机电工程有限公司', '正方机电', '["construction_engineering","service_engineering"]', '[{"name":"营业执照","validTo":"2028-07-31"}]', 'C', 70, false, '郑经理 13800000011', '服务商', 'system', CURRENT_TIMESTAMP),
(95312, '兴华劳保用品有限公司', '兴华劳保', '["goods_operating"]', '[{"name":"营业执照","validTo":"2026-01-31"}]', 'D', 45, true, '孙经理 13800000012', '贸易商', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 评标专家（12，95412 停用不参与抽取）
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_expert (id, name, org, major, title, status, draw_count, avoid_history, create_by, create_time) VALUES
(95401, '陈守拙', '演示机械研究院', '机械制造', '教授级高工', 'active', 8, '[]', 'system', CURRENT_TIMESTAMP),
(95402, '林慕华', '演示电气设计院', '电气工程', '高级工程师', 'active', 6, '[]', 'system', CURRENT_TIMESTAMP),
(95403, '赵文轩', '演示材料研究所', '材料科学', '高级工程师', 'active', 5, '[{"supplierId":"95304","reason":"曾担任该企业技术顾问"}]', 'system', CURRENT_TIMESTAMP),
(95404, '黄柏川', '演示自动化中心', '自动化控制', '教授级高工', 'active', 7, '[]', 'system', CURRENT_TIMESTAMP),
(95405, '周敬亭', '演示工程管理院', '工程管理', '高级工程师', 'active', 4, '[]', 'system', CURRENT_TIMESTAMP),
(95406, '吴敬之', '演示环境科学院', '环境工程', '高级工程师', 'idle', 3, '[]', 'system', CURRENT_TIMESTAMP),
(95407, '郑允中', '演示信息技术院', '信息技术', '教授级高工', 'active', 6, '[]', 'system', CURRENT_TIMESTAMP),
(95408, '孙怀远', '演示机械研究院', '机械制造', '工程师', 'active', 2, '[]', 'system', CURRENT_TIMESTAMP),
(95409, '李慕安', '演示电气设计院', '电气工程', '高级工程师', 'idle', 3, '[{"supplierId":"95302","reason":"近亲属在该企业任职"}]', 'system', CURRENT_TIMESTAMP),
(95410, '何宗翰', '演示材料研究所', '材料科学', '工程师', 'active', 1, '[]', 'system', CURRENT_TIMESTAMP),
(95411, '马思齐', '演示自动化中心', '自动化控制', '高级工程师', 'active', 4, '[]', 'system', CURRENT_TIMESTAMP),
(95412, '高文远', '演示工程管理院', '工程管理', '工程师', 'disabled', 0, '[]', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 门户资讯（8，逐字照 demo procurement-home.ts portalNews）
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_news (id, title, tag, publish_at, summary, create_by, create_time) VALUES
(96201, '招标投标领域公平竞争审查规则落地，平台同步更新资格审查要点', 'policy', '2026-11-12', '新版审查规则明确不得以注册地、所有制形式等设置不合理门槛。平台已同步更新注册准入与资格审查要点，供应商可按新口径自查资质材料。', 'system', CURRENT_TIMESTAMP),
(96202, '采购门户新版上线：比价与竞价出售公告纳入统一发布渠道', 'platform', '2026-11-10', '首页新增比价公告、竞价出售公告与询比价公告分类，公告列表支持按类型直达；报名截止时间在列表与详情统一展示。', 'system', CURRENT_TIMESTAMP),
(96203, '观察：集中采购目录扩容，通用办公耗材进入比价快车道', 'industry', '2026-11-06', '多地集中采购目录将通用办公耗材、劳保用品纳入小额快速采购范围，比价与询比价成为主流方式，供应商响应时效成为成交关键。', 'system', CURRENT_TIMESTAMP),
(96204, '保证金形式再放宽：电子保函与保险保单接入核验通道', 'policy', '2026-11-02', '投标保证金支持现金、转账、电子保函与保险保单四种形式，平台核验通道已接入保函真伪查询，缴纳上限仍按估算价 2% 执行。', 'system', CURRENT_TIMESTAMP),
(96205, '统一注册中心升级：一次提交覆盖四类身份', 'platform', '2026-10-28', '供应商、渠道商、生态伙伴与评审专家共用一套注册资料，审核通过后按身份开通对应工作台，减少重复填报。', 'system', CURRENT_TIMESTAMP),
(96206, '绿色采购占比持续上升，评审办法新增节能环保加分项', 'industry', '2026-10-22', '综合评分法项目中，节能环保认证、绿色包装与回收方案逐步纳入技术评分项，建议投标人在技术标中单独成章响应。', 'system', CURRENT_TIMESTAMP),
(96207, '中标候选人公示口径统一：公示期不少于 3 日，异议在线受理', 'policy', '2026-10-16', '公示期内异议通过平台在线提交并全程留痕，采购人须在规定时限内答复；公示期满无异议方可发出中标通知书。', 'system', CURRENT_TIMESTAMP),
(96208, '评标专家库完成年度复核，随机抽取与回避声明全程留痕', 'platform', '2026-10-10', '专家库年度复核完成，抽取过程按品类回避规则执行，评审打分与偏离说明自动归档，支持事后审计追溯。', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 制度文件（5，逐字照 demo PORTAL_DOCUMENTS）
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_document (id, no, name, scope, effective, create_by, create_time) VALUES
(96301, 'CG-2026-001', '采购管理办法', '采购组织、方式选择与审批权限', '2026-01-01', 'system', CURRENT_TIMESTAMP),
(96302, 'CG-2026-002', '招标投标实施细则', '公告、报名、开标、评标与定标流程', '2026-01-01', 'system', CURRENT_TIMESTAMP),
(96303, 'CG-2026-003', '供应商管理办法', '注册准入、品类准入、分级与黑名单', '2026-02-01', 'system', CURRENT_TIMESTAMP),
(96304, 'CG-2026-004', '评标专家管理办法', '专家入库、随机抽取、回避与考核', '2026-02-01', 'system', CURRENT_TIMESTAMP),
(96305, 'CG-2026-005', '保证金管理细则', '缴纳上限、核验、退还与利息', '2026-03-01', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 帮助中心（5，逐字照 demo portalHelp；desc 列名 description）
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_help (id, label, description, link, create_by, create_time) VALUES
(96401, '供应商注册与审核', '注册流程、资料清单与审核进度查询', '/procurement/register', 'system', CURRENT_TIMESTAMP),
(96402, '报名与投标指引', '报名、保证金、投标文件递交与撤回', '/procurement/rules', 'system', CURRENT_TIMESTAMP),
(96403, '结果公示与异议', '公示期口径与异议受理渠道', '/procurement/results', 'system', CURRENT_TIMESTAMP),
(96404, '模板下载', '投标文件封面、授权书与澄清函模板', '/procurement/rules', 'system', CURRENT_TIMESTAMP),
(96405, '投诉建议', '对平台服务与采购活动的意见建议', '/procurement/feedback', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 门户联系信息（单行，逐字照 demo portalContact）
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_contact (id, hotline, email, address, hours, note, create_by, create_time) VALUES
(96601, '400-000-0000', 'procurement@example.com', '演示市演示区采购大厦 12 层', '工作日 9:00–18:00', '以上为演示占位信息，不构成真实联系方式', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 投诉建议（2，逐字照 demo feedbackDb；at 规范化为 yyyy-MM-dd HH:mm:ss）
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_feedback (id, kind, title, content, contact, project_code, at, status, reply, create_by, create_time) VALUES
(96501, 'suggestion', '建议公告列表增加报名截止倒计时', '公告列表目前只展示报名截止日期，建议对临近截止的公告增加倒计时标记，避免错过报名。', 'supplier-demo@example.com', '', '2026-11-08 10:20:00', 'replied', '感谢建议。首页公告表格已展示报名截至时间，倒计时标记纳入下一迭代评估。', 'system', CURRENT_TIMESTAMP),
(96502, 'consult', '咨询电子保函核验时效', '缴纳投标保证金采用电子保函形式，想确认平台核验一般需要多长时间，是否影响报名资格。', '', 'ZB20260003', '2026-11-11 03:40:00', 'processing', NULL, 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 招标项目（18，状态排布照 demo PROJECT_STATUS_PLAN，覆盖 13 态；estimate=budget×1.05、cap=budget×1.02）
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_project (id, code, name, category, method, budget, estimate, cap, status, org_id, org_name, plan_year, owner, created_at, description, milestones, lot_ids, create_by, create_time) VALUES
(95001, 'ZB20260001', '年度备品备件集中采购（1）', 'goods_operating', 'public_tender', 860.00, 903.00, 877.20, 'published', 'org01', '演示采购人01', 2026, '采购员甲', '2026-09-01', '年度备品备件集中采购，涵盖轴承组件、伺服电机等通用备件。', '[{"key":"plan","label":"立项审批","at":"2026-09-01","done":true},{"key":"notice","label":"发布公告","at":"2026-11-11","done":true},{"key":"register","label":"报名截止","at":"2026-11-25","done":false}]', '["95101"]', 'system', CURRENT_TIMESTAMP),
(95002, 'ZB20260002', '厂区智能照明改造（2）', 'goods_engineering', 'invited_tender', 320.00, 336.00, 326.40, 'registering', 'org02', '演示采购人02', 2026, '采购员乙', '2026-09-05', '厂区智能照明改造，含防爆灯具与智能控制系统。', '[{"key":"plan","label":"立项审批","at":"2026-09-05","done":true},{"key":"notice","label":"发布公告","at":"2026-11-08","done":true},{"key":"register","label":"报名截止","at":"2026-11-25","done":false}]', '["95102"]', 'system', CURRENT_TIMESTAMP),
(95003, 'ZB20260003', '生产线自动化设备更新（3）', 'goods_operating', 'public_tender', 1500.00, 1575.00, 1530.00, 'bidding', 'org03', '演示采购人03', 2026, '采购员丙', '2026-08-20', '生产线自动化设备更新，含 PLC 控制模块与变频器。', '[{"key":"plan","label":"立项审批","at":"2026-08-20","done":true},{"key":"notice","label":"发布公告","at":"2026-10-25","done":true},{"key":"register","label":"报名截止","at":"2026-11-10","done":true},{"key":"bid","label":"投标截止","at":"2026-11-28","done":false}]', '["95103"]', 'system', CURRENT_TIMESTAMP),
(95004, 'ZB20260004', '数据中心机房扩容（4）', 'goods_engineering', 'public_tender', 2200.00, 2310.00, 2244.00, 'opening', 'org04', '演示采购人04', 2026, '采购员丁', '2026-08-01', '数据中心机房扩容，含精密空调与 UPS 配电。', '[{"key":"plan","label":"立项审批","at":"2026-08-01","done":true},{"key":"notice","label":"发布公告","at":"2026-10-10","done":true},{"key":"register","label":"报名截止","at":"2026-10-20","done":true},{"key":"bid","label":"投标截止","at":"2026-11-01","done":true},{"key":"open","label":"开标","at":"2026-11-02","done":true}]', '["95104"]', 'system', CURRENT_TIMESTAMP),
(95005, 'ZB20260005', '厂区管网防腐工程（5）', 'construction_engineering', 'public_tender', 680.00, 714.00, 693.60, 'evaluating', 'org05', '演示采购人05', 2026, '采购员戊', '2026-07-15', '厂区管网防腐工程，含环氧树脂涂料与不锈钢管件。', '[{"key":"plan","label":"立项审批","at":"2026-07-15","done":true},{"key":"notice","label":"发布公告","at":"2026-09-20","done":true},{"key":"bid","label":"投标截止","at":"2026-10-25","done":true},{"key":"open","label":"开标","at":"2026-10-26","done":true},{"key":"evaluate","label":"评标","at":"2026-11-05","done":false}]', '["95105"]', 'system', CURRENT_TIMESTAMP),
(95006, 'ZB20260006', '年度原辅料框架招标（6）', 'goods_operating', 'invited_tender', 950.00, 997.50, 969.00, 'awarding', 'org06', '演示采购人06', 2026, '采购员己', '2026-07-01', '年度原辅料框架招标，定向邀请合格供应商。', '[{"key":"plan","label":"立项审批","at":"2026-07-01","done":true},{"key":"notice","label":"发布公告","at":"2026-09-10","done":true},{"key":"bid","label":"投标截止","at":"2026-10-15","done":true},{"key":"open","label":"开标","at":"2026-10-16","done":true},{"key":"evaluate","label":"评标","at":"2026-10-28","done":true},{"key":"award","label":"定标","at":"2026-11-10","done":false}]', '["95106"]', 'system', CURRENT_TIMESTAMP),
(95007, 'ZB20260007', '厂区安全环保设施升级（7）', 'service_engineering', 'public_tender', 420.00, 441.00, 428.40, 'publicity', 'org01', '演示采购人01', 2026, '采购员甲', '2026-06-20', '厂区安全环保设施升级，含在线监测与治理设备。', '[{"key":"plan","label":"立项审批","at":"2026-06-20","done":true},{"key":"notice","label":"发布公告","at":"2026-08-25","done":true},{"key":"bid","label":"投标截止","at":"2026-09-30","done":true},{"key":"open","label":"开标","at":"2026-10-01","done":true},{"key":"evaluate","label":"评标","at":"2026-10-12","done":true},{"key":"award","label":"定标","at":"2026-10-20","done":true},{"key":"publicity","label":"公示结束","at":"2026-11-18","done":false}]', '["95107"]', 'system', CURRENT_TIMESTAMP),
(95008, 'ZB20260008', '物流仓储设备采购（8）', 'goods_operating', 'public_tender', 1280.00, 1344.00, 1305.60, 'awarded', 'org02', '演示采购人02', 2026, '采购员乙', '2026-06-01', '物流仓储设备采购，含货架与搬运设备。', '[{"key":"plan","label":"立项审批","at":"2026-06-01","done":true},{"key":"notice","label":"发布公告","at":"2026-08-10","done":true},{"key":"bid","label":"投标截止","at":"2026-09-15","done":true},{"key":"open","label":"开标","at":"2026-09-16","done":true},{"key":"evaluate","label":"评标","at":"2026-09-28","done":true},{"key":"award","label":"定标","at":"2026-10-08","done":true},{"key":"publicity","label":"公示结束","at":"2026-10-12","done":true}]', '["95108"]', 'system', CURRENT_TIMESTAMP),
(95009, 'ZB20260009', '办公终端集中采购（9）', 'goods_operating', 'inquiry', 150.00, 157.50, 153.00, 'closed', 'org03', '演示采购人03', 2026, '采购员丙', '2026-05-10', '办公终端集中采购，询比价方式。', '[{"key":"plan","label":"立项审批","at":"2026-05-10","done":true},{"key":"notice","label":"发布公告","at":"2026-07-01","done":true},{"key":"award","label":"定标","at":"2026-08-01","done":true},{"key":"publicity","label":"公示结束","at":"2026-08-05","done":true}]', '["95109"]', 'system', CURRENT_TIMESTAMP),
(95010, 'ZB20260010', '能源计量器具采购（10）', 'goods_operating', 'competitive_negotiation', 260.00, 273.00, 265.20, 'draft', 'org04', '演示采购人04', 2026, '采购员丁', '2026-11-01', '能源计量器具采购，竞争性谈判方式（草稿）。', '[{"key":"plan","label":"立项审批","at":"2026-11-01","done":false}]', '["95110"]', 'system', CURRENT_TIMESTAMP),
(95011, 'ZB20260011', '备品备件紧急采购（11）', 'goods_operating', 'single_source', 120.00, 126.00, 122.40, 'planning', 'org05', '演示采购人05', 2026, '采购员戊', '2026-11-05', '备品备件紧急采购，单一来源方式（立项待审）。', '[{"key":"plan","label":"立项审批","at":"2026-11-05","done":false}]', '["95111"]', 'system', CURRENT_TIMESTAMP),
(95012, 'ZB20260012', '智能仓储系统建设（12）', 'service_engineering', 'public_tender', 1800.00, 1890.00, 1836.00, 'failed', 'org06', '演示采购人06', 2026, '采购员己', '2026-05-01', '智能仓储系统建设，因有效投标不足流标。', '[{"key":"plan","label":"立项审批","at":"2026-05-01","done":true},{"key":"notice","label":"发布公告","at":"2026-07-10","done":true},{"key":"bid","label":"投标截止","at":"2026-08-15","done":true}]', '["95112"]', 'system', CURRENT_TIMESTAMP),
(95013, 'ZB20260013', '厂区道路硬化施工（13）', 'construction_engineering', 'public_tender', 560.00, 588.00, 571.20, 'cancelled', 'org01', '演示采购人01', 2026, '采购员甲', '2026-04-15', '厂区道路硬化施工，因计划调整取消。', '[{"key":"plan","label":"立项审批","at":"2026-04-15","done":true},{"key":"notice","label":"发布公告","at":"2026-06-20","done":true}]', '["95113"]', 'system', CURRENT_TIMESTAMP),
(95014, 'ZB20260014', '公用工程蒸汽管网改造（14）', 'construction_engineering', 'invited_tender', 720.00, 756.00, 734.40, 'published', 'org02', '演示采购人02', 2026, '采购员乙', '2026-09-10', '公用工程蒸汽管网改造，定向邀请。', '[{"key":"plan","label":"立项审批","at":"2026-09-10","done":true},{"key":"notice","label":"发布公告","at":"2026-11-12","done":true},{"key":"register","label":"报名截止","at":"2026-11-26","done":false}]', '["95114"]', 'system', CURRENT_TIMESTAMP),
(95015, 'ZB20260015', '研发试验设备采购（15）', 'goods_engineering', 'public_tender', 980.00, 1029.00, 999.60, 'registering', 'org03', '演示采购人03', 2026, '采购员丙', '2026-09-15', '研发试验设备采购，含压力变送器与试验台。', '[{"key":"plan","label":"立项审批","at":"2026-09-15","done":true},{"key":"notice","label":"发布公告","at":"2026-11-09","done":true},{"key":"register","label":"报名截止","at":"2026-11-27","done":false}]', '["95115"]', 'system', CURRENT_TIMESTAMP),
(95016, 'ZB20260016', '年度运维服务外包（16）', 'service_operating', 'competitive_negotiation', 300.00, 315.00, 306.00, 'draft', 'org04', '演示采购人04', 2026, '采购员丁', '2026-11-08', '年度运维服务外包，竞争性谈判（草稿）。', '[{"key":"plan","label":"立项审批","at":"2026-11-08","done":false}]', '["95116"]', 'system', CURRENT_TIMESTAMP),
(95017, 'ZB20260017', '特种设备检验检测服务（17）', 'service_operating', 'inquiry', 180.00, 189.00, 183.60, 'planning', 'org05', '演示采购人05', 2026, '采购员戊', '2026-11-10', '特种设备检验检测服务，询比价（立项待审）。', '[{"key":"plan","label":"立项审批","at":"2026-11-10","done":false}]', '["95117"]', 'system', CURRENT_TIMESTAMP),
(95018, 'ZB20260018', '员工职业健康体检服务（18）', 'service_operating', 'public_tender', 130.00, 136.50, 132.60, 'bidding', 'org06', '演示采购人06', 2026, '采购员己', '2026-09-20', '员工职业健康体检服务。', '[{"key":"plan","label":"立项审批","at":"2026-09-20","done":true},{"key":"notice","label":"发布公告","at":"2026-10-28","done":true},{"key":"register","label":"报名截止","at":"2026-11-12","done":true},{"key":"bid","label":"投标截止","at":"2026-11-30","done":false}]', '["95118"]', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 标段（18，一项目一标段；weights 按评标办法；winner/award 仅定标后项目）
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_lot (id, project_id, lot_no, title, item_count, budget, cap, eval_method, weight_price, weight_tech, weight_commercial, weight_delivery, register_deadline, bid_deadline, status, winner_id, award_amount, create_by, create_time) VALUES
(95101, 95001, '01', '轴承组件采购标段', 12, 860.00, 877.20, 'comprehensive', 0.400000, 0.350000, 0.150000, 0.100000, '2026-11-25 17:00:00', '2026-12-05 17:00:00', 'published', NULL, NULL, 'system', CURRENT_TIMESTAMP),
(95102, 95002, '01', '防爆灯具采购标段', 8, 320.00, 326.40, 'evaluated_lowest', 0.600000, 0.200000, 0.100000, 0.100000, '2026-11-25 17:00:00', '2026-12-05 17:00:00', 'registering', NULL, NULL, 'system', CURRENT_TIMESTAMP),
(95103, 95003, '01', 'PLC 控制模块采购标段', 15, 1500.00, 1530.00, 'comprehensive', 0.400000, 0.350000, 0.150000, 0.100000, '2026-11-10 17:00:00', '2026-11-28 17:00:00', 'bidding', NULL, NULL, 'system', CURRENT_TIMESTAMP),
(95104, 95004, '01', '机房配电设备标段', 10, 2200.00, 2244.00, 'comprehensive', 0.400000, 0.350000, 0.150000, 0.100000, '2026-10-20 17:00:00', '2026-11-01 17:00:00', 'opening', NULL, NULL, 'system', CURRENT_TIMESTAMP),
(95105, 95005, '01', '防腐涂料施工标段', 6, 680.00, 693.60, 'evaluated_lowest', 0.600000, 0.200000, 0.100000, 0.100000, '2026-10-10 17:00:00', '2026-10-25 17:00:00', 'evaluating', NULL, NULL, 'system', CURRENT_TIMESTAMP),
(95106, 95006, '01', '原辅料框架标段', 20, 950.00, 969.00, 'comprehensive', 0.400000, 0.350000, 0.150000, 0.100000, '2026-09-25 17:00:00', '2026-10-15 17:00:00', 'awarding', NULL, NULL, 'system', CURRENT_TIMESTAMP),
(95107, 95007, '01', '环保治理设备标段', 5, 420.00, 428.40, 'comprehensive', 0.400000, 0.350000, 0.150000, 0.100000, '2026-09-15 17:00:00', '2026-09-30 17:00:00', 'publicity', 95310, 405.00, 'system', CURRENT_TIMESTAMP),
(95108, 95008, '01', '仓储货架设备标段', 9, 1280.00, 1305.60, 'lowest_price', 1.000000, 0.000000, 0.000000, 0.000000, '2026-08-30 17:00:00', '2026-09-15 17:00:00', 'awarded', 95307, 1210.00, 'system', CURRENT_TIMESTAMP),
(95109, 95009, '01', '办公终端标段', 30, 150.00, 153.00, 'lowest_price', 1.000000, 0.000000, 0.000000, 0.000000, '2026-07-15 17:00:00', '2026-07-25 17:00:00', 'closed', 95302, 142.00, 'system', CURRENT_TIMESTAMP),
(95110, 95010, '01', '计量器具标段', 7, 260.00, 265.20, 'comprehensive', 0.400000, 0.350000, 0.150000, 0.100000, NULL, NULL, 'draft', NULL, NULL, 'system', CURRENT_TIMESTAMP),
(95111, 95011, '01', '紧急备件标段', 4, 120.00, 122.40, 'lowest_price', 1.000000, 0.000000, 0.000000, 0.000000, NULL, NULL, 'planning', NULL, NULL, 'system', CURRENT_TIMESTAMP),
(95112, 95012, '01', '智能仓储系统标段', 11, 1800.00, 1836.00, 'comprehensive', 0.400000, 0.350000, 0.150000, 0.100000, '2026-07-30 17:00:00', '2026-08-15 17:00:00', 'failed', NULL, NULL, 'system', CURRENT_TIMESTAMP),
(95113, 95013, '01', '道路硬化施工标段', 3, 560.00, 571.20, 'evaluated_lowest', 0.600000, 0.200000, 0.100000, 0.100000, '2026-07-05 17:00:00', '2026-07-20 17:00:00', 'cancelled', NULL, NULL, 'system', CURRENT_TIMESTAMP),
(95114, 95014, '01', '蒸汽管网改造标段', 6, 720.00, 734.40, 'evaluated_lowest', 0.600000, 0.200000, 0.100000, 0.100000, '2026-11-26 17:00:00', '2026-12-08 17:00:00', 'published', NULL, NULL, 'system', CURRENT_TIMESTAMP),
(95115, 95015, '01', '试验设备标段', 8, 980.00, 999.60, 'comprehensive', 0.400000, 0.350000, 0.150000, 0.100000, '2026-11-27 17:00:00', '2026-12-10 17:00:00', 'registering', NULL, NULL, 'system', CURRENT_TIMESTAMP),
(95116, 95016, '01', '运维服务标段', 2, 300.00, 306.00, 'comprehensive', 0.400000, 0.350000, 0.150000, 0.100000, NULL, NULL, 'draft', NULL, NULL, 'system', CURRENT_TIMESTAMP),
(95117, 95017, '01', '检验检测服务标段', 5, 180.00, 183.60, 'lowest_price', 1.000000, 0.000000, 0.000000, 0.000000, NULL, NULL, 'planning', NULL, NULL, 'system', CURRENT_TIMESTAMP),
(95118, 95018, '01', '体检服务标段', 1, 130.00, 132.60, 'comprehensive', 0.400000, 0.350000, 0.150000, 0.100000, '2026-11-12 17:00:00', '2026-11-30 17:00:00', 'bidding', NULL, NULL, 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 公告（招标/变更/澄清/候选人/结果/废标 + 比价/竞价出售/询比价/出售中标四类信息型）
-- 正文模板照 demo buildNoticesForLot；早期阶段留草稿态供「公告发布」动作演示
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_notice (id, project_id, lot_id, type, title, body, publish_at, publicity_until, register_deadline, status, scope, attachments, related_notice_id, create_by, create_time) VALUES
(95201, 95001, 95101, 'tender', '年度备品备件集中采购（1） 轴承组件采购标段 招标公告', '本项目已立项，标段预算 860 万元，最高限价 877.20 万元，现邀请合格供应商参与投标。', '2026-11-11 09:00:00', NULL, '2026-11-25 17:00:00', 'published', 'public', '[{"name":"招标文件.pdf","size":"1.8 MB"},{"name":"技术需求书.docx","size":"420 KB"}]', NULL, 'system', CURRENT_TIMESTAMP),
(95202, 95002, 95102, 'tender', '厂区智能照明改造（2） 防爆灯具采购标段 招标公告', '本项目已立项，标段预算 320 万元，最高限价 326.40 万元，现邀请合格供应商参与投标。', '2026-11-08 09:00:00', NULL, '2026-11-25 17:00:00', 'published', 'invited', '[{"name":"招标文件.pdf","size":"1.8 MB"},{"name":"技术需求书.docx","size":"420 KB"}]', NULL, 'system', CURRENT_TIMESTAMP),
(95203, 95003, 95103, 'tender', '生产线自动化设备更新（3） PLC 控制模块采购标段 招标公告', '本项目已立项，标段预算 1500 万元，最高限价 1530 万元，现邀请合格供应商参与投标。', '2026-10-25 09:00:00', NULL, '2026-11-10 17:00:00', 'published', 'public', '[{"name":"招标文件.pdf","size":"1.8 MB"},{"name":"技术需求书.docx","size":"420 KB"}]', NULL, 'system', CURRENT_TIMESTAMP),
(95204, 95004, 95104, 'tender', '数据中心机房扩容（4） 机房配电设备标段 招标公告', '本项目已立项，标段预算 2200 万元，最高限价 2244 万元，现邀请合格供应商参与投标。', '2026-10-10 09:00:00', NULL, '2026-10-20 17:00:00', 'published', 'public', '[{"name":"招标文件.pdf","size":"1.8 MB"},{"name":"技术需求书.docx","size":"420 KB"}]', NULL, 'system', CURRENT_TIMESTAMP),
(95205, 95005, 95105, 'tender', '厂区管网防腐工程（5） 防腐涂料施工标段 招标公告', '本项目已立项，标段预算 680 万元，最高限价 693.60 万元，现邀请合格供应商参与投标。', '2026-09-20 09:00:00', NULL, '2026-10-10 17:00:00', 'published', 'public', '[{"name":"招标文件.pdf","size":"1.8 MB"},{"name":"技术需求书.docx","size":"420 KB"}]', NULL, 'system', CURRENT_TIMESTAMP),
(95206, 95006, 95106, 'tender', '年度原辅料框架招标（6） 原辅料框架标段 招标公告', '本项目已立项，标段预算 950 万元，最高限价 969 万元，现邀请合格供应商参与投标。', '2026-09-10 09:00:00', NULL, '2026-09-25 17:00:00', 'published', 'invited', '[{"name":"招标文件.pdf","size":"1.8 MB"},{"name":"技术需求书.docx","size":"420 KB"}]', NULL, 'system', CURRENT_TIMESTAMP),
(95207, 95007, 95107, 'tender', '厂区安全环保设施升级（7） 环保治理设备标段 招标公告', '本项目已立项，标段预算 420 万元，最高限价 428.40 万元，现邀请合格供应商参与投标。', '2026-08-25 09:00:00', NULL, '2026-09-15 17:00:00', 'published', 'public', '[{"name":"招标文件.pdf","size":"1.8 MB"},{"name":"技术需求书.docx","size":"420 KB"}]', NULL, 'system', CURRENT_TIMESTAMP),
(95208, 95008, 95108, 'tender', '物流仓储设备采购（8） 仓储货架设备标段 招标公告', '本项目已立项，标段预算 1280 万元，最高限价 1305.60 万元，现邀请合格供应商参与投标。', '2026-08-10 09:00:00', NULL, '2026-08-30 17:00:00', 'published', 'public', '[{"name":"招标文件.pdf","size":"1.8 MB"},{"name":"技术需求书.docx","size":"420 KB"}]', NULL, 'system', CURRENT_TIMESTAMP),
(95209, 95009, 95109, 'tender', '办公终端集中采购（9） 办公终端标段 招标公告', '本项目已立项，标段预算 150 万元，最高限价 153 万元，现邀请合格供应商参与投标。', '2026-07-01 09:00:00', NULL, '2026-07-15 17:00:00', 'published', 'public', '[{"name":"招标文件.pdf","size":"1.8 MB"}]', NULL, 'system', CURRENT_TIMESTAMP),
(95210, 95010, 95110, 'tender', '能源计量器具采购（10） 计量器具标段 招标公告', '本项目已立项，标段预算 260 万元，最高限价 265.20 万元，现邀请合格供应商参与投标。', NULL, NULL, NULL, 'draft', 'public', '[{"name":"招标文件.pdf","size":"1.8 MB"}]', NULL, 'system', CURRENT_TIMESTAMP),
(95211, 95011, 95111, 'tender', '备品备件紧急采购（11） 紧急备件标段 招标公告', '本项目已立项，标段预算 120 万元，最高限价 122.40 万元，现邀请合格供应商参与投标。', NULL, NULL, NULL, 'draft', 'public', '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95212, 95012, 95112, 'tender', '智能仓储系统建设（12） 智能仓储系统标段 招标公告', '本项目已立项，标段预算 1800 万元，最高限价 1836 万元，现邀请合格供应商参与投标。', '2026-07-10 09:00:00', NULL, '2026-07-30 17:00:00', 'published', 'public', '[{"name":"招标文件.pdf","size":"1.8 MB"}]', NULL, 'system', CURRENT_TIMESTAMP),
(95213, 95013, 95113, 'tender', '厂区道路硬化施工（13） 道路硬化施工标段 招标公告', '本项目已立项，标段预算 560 万元，最高限价 571.20 万元，现邀请合格供应商参与投标。', '2026-06-20 09:00:00', NULL, '2026-07-05 17:00:00', 'published', 'public', '[{"name":"招标文件.pdf","size":"1.8 MB"}]', NULL, 'system', CURRENT_TIMESTAMP),
(95214, 95014, 95114, 'tender', '公用工程蒸汽管网改造（14） 蒸汽管网改造标段 招标公告', '本项目已立项，标段预算 720 万元，最高限价 734.40 万元，现邀请合格供应商参与投标。', '2026-11-12 09:00:00', NULL, '2026-11-26 17:00:00', 'published', 'invited', '[{"name":"招标文件.pdf","size":"1.8 MB"},{"name":"技术需求书.docx","size":"420 KB"}]', NULL, 'system', CURRENT_TIMESTAMP),
(95215, 95015, 95115, 'tender', '研发试验设备采购（15） 试验设备标段 招标公告', '本项目已立项，标段预算 980 万元，最高限价 999.60 万元，现邀请合格供应商参与投标。', '2026-11-09 09:00:00', NULL, '2026-11-27 17:00:00', 'published', 'public', '[{"name":"招标文件.pdf","size":"1.8 MB"},{"name":"技术需求书.docx","size":"420 KB"}]', NULL, 'system', CURRENT_TIMESTAMP),
(95216, 95016, 95116, 'tender', '年度运维服务外包（16） 运维服务标段 招标公告', '本项目已立项，标段预算 300 万元，最高限价 306 万元，现邀请合格供应商参与投标。', NULL, NULL, NULL, 'draft', 'public', '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95217, 95017, 95117, 'tender', '特种设备检验检测服务（17） 检验检测服务标段 招标公告', '本项目已立项，标段预算 180 万元，最高限价 183.60 万元，现邀请合格供应商参与投标。', NULL, NULL, NULL, 'draft', 'public', '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95218, 95018, 95118, 'tender', '员工职业健康体检服务（18） 体检服务标段 招标公告', '本项目已立项，标段预算 130 万元，最高限价 132.60 万元，现邀请合格供应商参与投标。', '2026-10-28 09:00:00', NULL, '2026-11-12 17:00:00', 'published', 'public', '[{"name":"招标文件.pdf","size":"1.8 MB"}]', NULL, 'system', CURRENT_TIMESTAMP),
(95219, 95001, 95101, 'change', '年度备品备件集中采购（1） 变更公告（延长报名期）', '因需求调整，报名截止时间顺延 3 个工作日。', '2026-11-13 09:00:00', NULL, NULL, 'published', 'public', '[]', 95201, 'system', CURRENT_TIMESTAMP),
(95220, 95003, 95103, 'clarification', '生产线自动化设备更新（3） 澄清公告（技术参数答复）', '针对潜在投标人提出的技术参数疑问，现统一澄清答复，澄清内容作为招标文件的组成部分。', '2026-11-14 09:00:00', NULL, NULL, 'published', 'public', '[{"name":"澄清答复函.pdf","size":"220 KB"}]', 95203, 'system', CURRENT_TIMESTAMP),
(95221, 95007, 95107, 'candidate', '厂区安全环保设施升级（7） 中标候选人公示', '评标委员会推荐海纳环保科技有限公司为第一中标候选人，公示期不少于 3 日，异议在线受理。', '2026-11-15 09:00:00', '2026-11-18', NULL, 'published', 'public', '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95222, 95008, 95108, 'result', '物流仓储设备采购（8） 中标结果公告', '瑞达物流服务有限公司中标，中标金额 1210 万元，公示期满无异议。', '2026-10-12 09:00:00', '2026-10-12', NULL, 'published', 'public', '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95223, 95009, 95109, 'result', '办公终端集中采购（9） 中标结果公告', '中远工业物资有限公司中标，中标金额 142 万元。', '2026-08-05 09:00:00', NULL, NULL, 'published', 'public', '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95224, 95012, 95112, 'discard', '智能仓储系统建设（12） 流标公告', '因有效投标不足三家，本项目流标，将依法重新组织采购。', '2026-08-16 09:00:00', NULL, NULL, 'published', 'public', '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95225, 95001, NULL, 'comparison', '通用办公耗材比价公告', '通用办公耗材小额快速采购，欢迎合格供应商参与比价报价。', '2026-11-06 09:00:00', NULL, '2026-11-20 17:00:00', 'published', 'public', '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95226, 95002, NULL, 'sale', '废旧物资竞价出售公告', '一批废旧金属物资竞价出售，价高者得，欢迎竞买人报名。', '2026-11-04 09:00:00', NULL, '2026-11-18 17:00:00', 'published', 'public', '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95227, 95003, NULL, 'inquiry', '劳保用品询比价公告', '劳保用品询比价采购，请符合条件的供应商一次性报出不得更改的价格。', '2026-11-02 09:00:00', NULL, '2026-11-16 17:00:00', 'published', 'public', '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95228, 95004, NULL, 'sale_result', '废旧设备竞价出售结果公告', '废旧设备竞价出售已成交，现将成交结果予以公告。', '2026-10-30 09:00:00', NULL, NULL, 'published', 'public', '[]', NULL, 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 报名（29，覆盖 applied/qualifying/qualified/rejected；黑名单供应商无报名）
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_registration (id, project_id, lot_id, supplier_id, applied_at, status, channel, qualify_result, reject_reason, documents, deposit_id, create_by, create_time) VALUES
(95501, 95002, 95102, 95301, '2026-11-09 10:00:00', 'applied', 'public', NULL, NULL, '["营业执照.pdf","资质证书.pdf"]', NULL, 'system', CURRENT_TIMESTAMP),
(95502, 95002, 95102, 95302, '2026-11-09 11:00:00', 'qualifying', 'public', NULL, NULL, '["营业执照.pdf","资质证书.pdf"]', NULL, 'system', CURRENT_TIMESTAMP),
(95503, 95002, 95102, 95303, '2026-11-09 12:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95601, 'system', CURRENT_TIMESTAMP),
(95504, 95003, 95103, 95301, '2026-10-26 10:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95602, 'system', CURRENT_TIMESTAMP),
(95505, 95003, 95103, 95303, '2026-10-26 11:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95603, 'system', CURRENT_TIMESTAMP),
(95506, 95003, 95103, 95305, '2026-10-26 12:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95604, 'system', CURRENT_TIMESTAMP),
(95507, 95003, 95103, 95309, '2026-10-27 10:00:00', 'rejected', 'public', 'rejected', '资质证书已过期待更新', '["营业执照.pdf"]', NULL, 'system', CURRENT_TIMESTAMP),
(95508, 95004, 95104, 95301, '2026-10-11 10:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95605, 'system', CURRENT_TIMESTAMP),
(95509, 95004, 95104, 95303, '2026-10-11 11:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95606, 'system', CURRENT_TIMESTAMP),
(95510, 95004, 95104, 95305, '2026-10-11 12:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95607, 'system', CURRENT_TIMESTAMP),
(95511, 95004, 95104, 95306, '2026-10-12 10:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf"]', 95608, 'system', CURRENT_TIMESTAMP),
(95512, 95005, 95105, 95304, '2026-09-21 10:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95609, 'system', CURRENT_TIMESTAMP),
(95513, 95005, 95105, 95310, '2026-09-21 11:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95610, 'system', CURRENT_TIMESTAMP),
(95514, 95005, 95105, 95311, '2026-09-21 12:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf"]', 95611, 'system', CURRENT_TIMESTAMP),
(95515, 95006, 95106, 95302, '2026-09-11 10:00:00', 'qualified', 'invited', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95612, 'system', CURRENT_TIMESTAMP),
(95516, 95006, 95106, 95305, '2026-09-11 11:00:00', 'qualified', 'invited', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95613, 'system', CURRENT_TIMESTAMP),
(95517, 95006, 95106, 95308, '2026-09-11 12:00:00', 'qualified', 'invited', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf"]', 95614, 'system', CURRENT_TIMESTAMP),
(95518, 95007, 95107, 95306, '2026-08-26 10:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95615, 'system', CURRENT_TIMESTAMP),
(95519, 95007, 95107, 95310, '2026-08-26 11:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95616, 'system', CURRENT_TIMESTAMP),
(95520, 95007, 95107, 95308, '2026-08-26 12:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf"]', 95617, 'system', CURRENT_TIMESTAMP),
(95521, 95008, 95108, 95307, '2026-08-11 10:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95618, 'system', CURRENT_TIMESTAMP),
(95522, 95008, 95108, 95302, '2026-08-11 11:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95619, 'system', CURRENT_TIMESTAMP),
(95523, 95008, 95108, 95301, '2026-08-11 12:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf"]', 95620, 'system', CURRENT_TIMESTAMP),
(95524, 95015, 95115, 95303, '2026-11-10 10:00:00', 'applied', 'public', NULL, NULL, '["营业执照.pdf","资质证书.pdf"]', NULL, 'system', CURRENT_TIMESTAMP),
(95525, 95015, 95115, 95305, '2026-11-10 11:00:00', 'qualifying', 'public', NULL, NULL, '["营业执照.pdf","资质证书.pdf"]', NULL, 'system', CURRENT_TIMESTAMP),
(95526, 95015, 95115, 95308, '2026-11-10 12:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95621, 'system', CURRENT_TIMESTAMP),
(95527, 95018, 95118, 95307, '2026-10-29 10:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf","业绩证明.pdf"]', 95622, 'system', CURRENT_TIMESTAMP),
(95528, 95018, 95118, 95308, '2026-10-29 11:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf"]', 95623, 'system', CURRENT_TIMESTAMP),
(95529, 95018, 95118, 95311, '2026-10-29 12:00:00', 'qualified', 'public', 'qualified', NULL, '["营业执照.pdf","资质证书.pdf"]', 95624, 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 保证金（24，覆盖 unpaid/paid/verified/refunded/forfeited；amount≤估算价×2%；利息=amount×0.0005 四位）
-- 95617 应退日期已过且未退 ⇒ 逾期未退指标样本
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_deposit (id, registration_id, method, amount, cap_ratio, paid_at, verified_at, refund_due_at, refunded_at, interest, status, forfeit_reason, create_by, create_time) VALUES
(95601, 95503, 'transfer', 6.00, 0.017857, NULL, NULL, NULL, NULL, 0.0000, 'unpaid', NULL, 'system', CURRENT_TIMESTAMP),
(95602, 95504, 'transfer', 30.00, 0.019048, '2026-10-28 10:00:00', '2026-10-29 10:00:00', NULL, NULL, 0.0150, 'verified', NULL, 'system', CURRENT_TIMESTAMP),
(95603, 95505, 'guarantee', 30.00, 0.019048, '2026-10-28 11:00:00', NULL, NULL, NULL, 0.0000, 'paid', NULL, 'system', CURRENT_TIMESTAMP),
(95604, 95506, 'cash', 30.00, 0.019048, '2026-10-28 12:00:00', '2026-10-29 12:00:00', NULL, NULL, 0.0150, 'verified', NULL, 'system', CURRENT_TIMESTAMP),
(95605, 95508, 'transfer', 45.00, 0.019481, '2026-10-13 10:00:00', '2026-10-14 10:00:00', NULL, NULL, 0.0225, 'verified', NULL, 'system', CURRENT_TIMESTAMP),
(95606, 95509, 'insurance', 45.00, 0.019481, '2026-10-13 11:00:00', '2026-10-14 11:00:00', NULL, NULL, 0.0225, 'verified', NULL, 'system', CURRENT_TIMESTAMP),
(95607, 95510, 'transfer', 45.00, 0.019481, '2026-10-13 12:00:00', '2026-10-14 12:00:00', NULL, NULL, 0.0225, 'verified', NULL, 'system', CURRENT_TIMESTAMP),
(95608, 95511, 'guarantee', 45.00, 0.019481, '2026-10-14 10:00:00', NULL, NULL, NULL, 0.0000, 'paid', NULL, 'system', CURRENT_TIMESTAMP),
(95609, 95512, 'transfer', 14.00, 0.019608, '2026-09-23 10:00:00', '2026-09-24 10:00:00', NULL, NULL, 0.0070, 'verified', NULL, 'system', CURRENT_TIMESTAMP),
(95610, 95513, 'cash', 14.00, 0.019608, '2026-09-23 11:00:00', '2026-09-24 11:00:00', NULL, NULL, 0.0070, 'verified', NULL, 'system', CURRENT_TIMESTAMP),
(95611, 95514, 'transfer', 14.00, 0.019608, '2026-09-23 12:00:00', '2026-09-24 12:00:00', NULL, NULL, 0.0070, 'verified', NULL, 'system', CURRENT_TIMESTAMP),
(95612, 95515, 'transfer', 19.00, 0.019048, '2026-09-13 10:00:00', '2026-09-14 10:00:00', NULL, NULL, 0.0095, 'verified', NULL, 'system', CURRENT_TIMESTAMP),
(95613, 95516, 'guarantee', 19.00, 0.019048, '2026-09-13 11:00:00', '2026-09-14 11:00:00', NULL, NULL, 0.0095, 'verified', NULL, 'system', CURRENT_TIMESTAMP),
(95614, 95517, 'transfer', 19.00, 0.019048, '2026-09-13 12:00:00', '2026-09-14 12:00:00', NULL, NULL, 0.0095, 'verified', NULL, 'system', CURRENT_TIMESTAMP),
(95615, 95518, 'transfer', 8.00, 0.018141, '2026-08-28 10:00:00', '2026-08-29 10:00:00', NULL, NULL, 0.0040, 'verified', NULL, 'system', CURRENT_TIMESTAMP),
(95616, 95519, 'transfer', 8.00, 0.018141, '2026-08-28 11:00:00', '2026-08-29 11:00:00', '2026-11-15 17:00:00', '2026-11-14 10:00:00', 0.0040, 'refunded', NULL, 'system', CURRENT_TIMESTAMP),
(95617, 95520, 'cash', 8.00, 0.018141, '2026-08-28 12:00:00', '2026-08-29 12:00:00', '2026-11-10 17:00:00', NULL, 0.0040, 'verified', NULL, 'system', CURRENT_TIMESTAMP),
(95618, 95521, 'transfer', 26.00, 0.019345, '2026-08-13 10:00:00', '2026-08-14 10:00:00', '2026-10-20 17:00:00', '2026-10-18 10:00:00', 0.0130, 'refunded', NULL, 'system', CURRENT_TIMESTAMP),
(95619, 95522, 'transfer', 26.00, 0.019345, '2026-08-13 11:00:00', '2026-08-14 11:00:00', '2026-10-20 17:00:00', '2026-10-18 11:00:00', 0.0130, 'refunded', NULL, 'system', CURRENT_TIMESTAMP),
(95620, 95523, 'transfer', 26.00, 0.019345, '2026-08-13 12:00:00', '2026-08-14 12:00:00', NULL, NULL, 0.0000, 'forfeited', '中标后无正当理由放弃中标', 'system', CURRENT_TIMESTAMP),
(95621, 95526, 'transfer', 20.00, 0.019436, NULL, NULL, NULL, NULL, 0.0000, 'unpaid', NULL, 'system', CURRENT_TIMESTAMP),
(95622, 95527, 'transfer', 2.50, 0.018315, '2026-10-31 10:00:00', '2026-11-01 10:00:00', NULL, NULL, 0.0013, 'verified', NULL, 'system', CURRENT_TIMESTAMP),
(95623, 95528, 'guarantee', 2.50, 0.018315, '2026-10-31 11:00:00', NULL, NULL, NULL, 0.0000, 'paid', NULL, 'system', CURRENT_TIMESTAMP),
(95624, 95529, 'transfer', 2.50, 0.018315, '2026-10-31 12:00:00', '2026-11-01 12:00:00', NULL, NULL, 0.0013, 'verified', NULL, 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 投标（23，覆盖 draft/encrypted/submitted/opened/withdrawn/rejected/disqualified；version 递交递增）
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_bid (id, registration_id, project_id, lot_id, supplier_id, tech_file, biz_file, encrypted_at, submitted_at, version, status, quote_amount, clarifications, reject_reason, create_by, create_time) VALUES
(95701, 95504, 95003, 95103, 95301, '技术标-95301.pdf', '商务标-95301.pdf', '2026-11-05 10:00:00', '2026-11-06 10:00:00', 2, 'submitted', 1480.00, '[{"round":1,"question":"请澄清PLC模块冗余配置","answer":"已按双机热备配置响应","at":"2026-11-14 10:00:00","deadline":"2026-11-16 17:00:00"}]', NULL, 'system', CURRENT_TIMESTAMP),
(95702, 95505, 95003, 95103, 95303, '技术标-95303.pdf', '商务标-95303.pdf', '2026-11-05 11:00:00', '2026-11-06 11:00:00', 1, 'submitted', 1450.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95703, 95506, 95003, 95103, 95305, '技术标-95305.pdf', '商务标-95305.pdf', NULL, NULL, 1, 'rejected', 1490.00, '[]', '已过投标截止时间，递交被拒收', 'system', CURRENT_TIMESTAMP),
(95704, 95508, 95004, 95104, 95301, '技术标-95301.pdf', '商务标-95301.pdf', '2026-10-28 10:00:00', '2026-10-29 10:00:00', 2, 'opened', 2180.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95705, 95509, 95004, 95104, 95303, '技术标-95303.pdf', '商务标-95303.pdf', '2026-10-28 11:00:00', '2026-10-29 11:00:00', 2, 'opened', 2150.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95706, 95510, 95004, 95104, 95305, '技术标-95305.pdf', '商务标-95305.pdf', '2026-10-28 12:00:00', '2026-10-29 12:00:00', 1, 'opened', 2200.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95707, 95511, 95004, 95104, 95306, '技术标-95306.pdf', '商务标-95306.pdf', '2026-10-29 10:00:00', '2026-10-30 10:00:00', 1, 'disqualified', 2244.00, '[]', '投标文件未按要求密封', 'system', CURRENT_TIMESTAMP),
(95708, 95512, 95005, 95105, 95304, '技术标-95304.pdf', '商务标-95304.pdf', '2026-10-20 10:00:00', '2026-10-21 10:00:00', 2, 'opened', 670.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95709, 95513, 95005, 95105, 95310, '技术标-95310.pdf', '商务标-95310.pdf', '2026-10-20 11:00:00', '2026-10-21 11:00:00', 2, 'opened', 655.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95710, 95514, 95005, 95105, 95311, '技术标-95311.pdf', '商务标-95311.pdf', '2026-10-20 12:00:00', '2026-10-21 12:00:00', 1, 'opened', 685.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95711, 95515, 95006, 95106, 95302, '技术标-95302.pdf', '商务标-95302.pdf', '2026-10-10 10:00:00', '2026-10-11 10:00:00', 2, 'opened', 930.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95712, 95516, 95006, 95106, 95305, '技术标-95305.pdf', '商务标-95305.pdf', '2026-10-10 11:00:00', '2026-10-11 11:00:00', 2, 'opened', 915.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95713, 95517, 95006, 95106, 95308, '技术标-95308.pdf', '商务标-95308.pdf', '2026-10-10 12:00:00', '2026-10-11 12:00:00', 1, 'opened', 945.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95714, 95518, 95007, 95107, 95306, '技术标-95306.pdf', '商务标-95306.pdf', '2026-09-25 10:00:00', '2026-09-26 10:00:00', 2, 'opened', 410.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95715, 95519, 95007, 95107, 95310, '技术标-95310.pdf', '商务标-95310.pdf', '2026-09-25 11:00:00', '2026-09-26 11:00:00', 2, 'opened', 405.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95716, 95520, 95007, 95107, 95308, '技术标-95308.pdf', '商务标-95308.pdf', '2026-09-25 12:00:00', '2026-09-26 12:00:00', 1, 'opened', 420.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95717, 95521, 95008, 95108, 95307, '技术标-95307.pdf', '商务标-95307.pdf', '2026-09-10 10:00:00', '2026-09-11 10:00:00', 2, 'opened', 1210.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95718, 95522, 95008, 95108, 95302, '技术标-95302.pdf', '商务标-95302.pdf', '2026-09-10 11:00:00', '2026-09-11 11:00:00', 2, 'opened', 1240.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95719, 95523, 95008, 95108, 95301, '技术标-95301.pdf', '商务标-95301.pdf', '2026-09-10 12:00:00', '2026-09-11 12:00:00', 1, 'withdrawn', 1260.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95720, 95527, 95018, 95118, 95307, '技术标-95307.pdf', '商务标-95307.pdf', '2026-11-08 10:00:00', '2026-11-09 10:00:00', 1, 'submitted', 128.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95721, 95528, 95018, 95118, 95308, '技术标-95308.pdf', '商务标-95308.pdf', '2026-11-08 11:00:00', NULL, 1, 'encrypted', 0.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95722, 95529, 95018, 95118, 95311, '技术标-95311.pdf', '商务标-95311.pdf', '2026-11-08 12:00:00', '2026-11-09 12:00:00', 2, 'submitted', 125.00, '[]', NULL, 'system', CURRENT_TIMESTAMP),
(95723, 95502, 95002, 95102, 95302, NULL, NULL, NULL, NULL, 1, 'draft', 0.00, '[]', NULL, 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 开标记录（5，唱标 records + 废标 disqualified JSON）
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_opening (id, project_id, lot_id, opened_at, host, records, disqualified, create_by, create_time) VALUES
(95801, 95004, 95104, '2026-11-02 09:30:00', '采购员丁', '[{"supplierName":"恒信机电设备有限公司","quoteAmount":2180.00,"at":"2026-11-02 09:35:00"},{"supplierName":"华创智能装备有限公司","quoteAmount":2150.00,"at":"2026-11-02 09:38:00"},{"supplierName":"天工精密制造有限公司","quoteAmount":2200.00,"at":"2026-11-02 09:41:00"},{"supplierName":"博远能源设备有限公司","quoteAmount":2244.00,"at":"2026-11-02 09:44:00"}]', '[{"supplierName":"博远能源设备有限公司","reason":"投标文件未按要求密封"}]', 'system', CURRENT_TIMESTAMP),
(95802, 95005, 95105, '2026-10-26 09:30:00', '采购员戊', '[{"supplierName":"东方工程材料有限公司","quoteAmount":670.00,"at":"2026-10-26 09:35:00"},{"supplierName":"海纳环保科技有限公司","quoteAmount":655.00,"at":"2026-10-26 09:38:00"},{"supplierName":"正方机电工程有限公司","quoteAmount":685.00,"at":"2026-10-26 09:41:00"}]', '[]', 'system', CURRENT_TIMESTAMP),
(95803, 95006, 95106, '2026-10-16 09:30:00', '采购员己', '[{"supplierName":"中远工业物资有限公司","quoteAmount":930.00,"at":"2026-10-16 09:35:00"},{"supplierName":"天工精密制造有限公司","quoteAmount":915.00,"at":"2026-10-16 09:38:00"},{"supplierName":"金鼎检测技术有限公司","quoteAmount":945.00,"at":"2026-10-16 09:41:00"}]', '[]', 'system', CURRENT_TIMESTAMP),
(95804, 95007, 95107, '2026-10-01 09:30:00', '采购员甲', '[{"supplierName":"博远能源设备有限公司","quoteAmount":410.00,"at":"2026-10-01 09:35:00"},{"supplierName":"海纳环保科技有限公司","quoteAmount":405.00,"at":"2026-10-01 09:38:00"},{"supplierName":"金鼎检测技术有限公司","quoteAmount":420.00,"at":"2026-10-01 09:41:00"}]', '[]', 'system', CURRENT_TIMESTAMP),
(95805, 95008, 95108, '2026-09-16 09:30:00', '采购员乙', '[{"supplierName":"瑞达物流服务有限公司","quoteAmount":1210.00,"at":"2026-09-16 09:35:00"},{"supplierName":"中远工业物资有限公司","quoteAmount":1240.00,"at":"2026-09-16 09:38:00"},{"supplierName":"恒信机电设备有限公司","quoteAmount":1260.00,"at":"2026-09-16 09:41:00"}]', '[]', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 评标（5，覆盖 committee_formed/reviewing/scored/reported；委员会 5 人单数；回避/偏离样本；draw 可复现）
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_evaluation (id, project_id, lot_id, method, weight_price, weight_tech, weight_commercial, weight_delivery, committee, scores, deviations, report, status, draw_batch, draw_seed, create_by, create_time, update_by, update_time) VALUES
(95901, 95004, 95104, 'comprehensive', 0.400000, 0.350000, 0.150000, 0.100000, '[{"expertId":"95401","name":"陈守拙","org":"演示机械研究院","major":"机械制造","role":"chair","avoided":false,"avoidReason":""},{"expertId":"95402","name":"林慕华","org":"演示电气设计院","major":"电气工程","role":"member","avoided":false,"avoidReason":""},{"expertId":"95404","name":"黄柏川","org":"演示自动化中心","major":"自动化控制","role":"member","avoided":false,"avoidReason":""},{"expertId":"95405","name":"周敬亭","org":"演示工程管理院","major":"工程管理","role":"member","avoided":false,"avoidReason":""},{"expertId":"95407","name":"郑允中","org":"演示信息技术院","major":"信息技术","role":"member","avoided":false,"avoidReason":""}]', '[]', '[]', NULL, 'committee_formed', 'DR-95104-20261115', 20261115, 'system', CURRENT_TIMESTAMP, NULL, NULL),
(95902, 95005, 95105, 'evaluated_lowest', 0.600000, 0.200000, 0.100000, 0.100000, '[{"expertId":"95401","name":"陈守拙","org":"演示机械研究院","major":"机械制造","role":"chair","avoided":false,"avoidReason":""},{"expertId":"95403","name":"赵文轩","org":"演示材料研究所","major":"材料科学","role":"member","avoided":true,"avoidReason":"曾担任该企业技术顾问"},{"expertId":"95404","name":"黄柏川","org":"演示自动化中心","major":"自动化控制","role":"member","avoided":false,"avoidReason":""},{"expertId":"95405","name":"周敬亭","org":"演示工程管理院","major":"工程管理","role":"member","avoided":false,"avoidReason":""},{"expertId":"95406","name":"吴敬之","org":"演示环境科学院","major":"环境工程","role":"member","avoided":false,"avoidReason":""}]', '[{"expertId":"95401","bidId":"95709","price":90,"tech":85,"commercial":80,"delivery":85,"total":87.50}]', '[]', NULL, 'reviewing', 'DR-95105-20261115', 20261115, 'system', CURRENT_TIMESTAMP, NULL, NULL),
(95903, 95006, 95106, 'comprehensive', 0.400000, 0.350000, 0.150000, 0.100000, '[{"expertId":"95401","name":"陈守拙","org":"演示机械研究院","major":"机械制造","role":"chair","avoided":false,"avoidReason":""},{"expertId":"95402","name":"林慕华","org":"演示电气设计院","major":"电气工程","role":"member","avoided":false,"avoidReason":""},{"expertId":"95404","name":"黄柏川","org":"演示自动化中心","major":"自动化控制","role":"member","avoided":false,"avoidReason":""},{"expertId":"95405","name":"周敬亭","org":"演示工程管理院","major":"工程管理","role":"member","avoided":false,"avoidReason":""},{"expertId":"95407","name":"郑允中","org":"演示信息技术院","major":"信息技术","role":"member","avoided":false,"avoidReason":""}]', '[{"expertId":"95401","bidId":"95712","price":92,"tech":90,"commercial":85,"delivery":90,"total":90.45},{"expertId":"95401","bidId":"95711","price":85,"tech":82,"commercial":80,"delivery":85,"total":83.20},{"expertId":"95402","bidId":"95712","price":90,"tech":88,"commercial":84,"delivery":88,"total":88.30},{"expertId":"95404","bidId":"95712","price":88,"tech":92,"commercial":86,"delivery":92,"total":89.50}]', '[{"expertId":"95404","field":"total","deviation":0.091,"level":"notice"}]', NULL, 'scored', 'DR-95106-20261115', 20261115, 'system', CURRENT_TIMESTAMP, NULL, NULL),
(95904, 95007, 95107, 'comprehensive', 0.400000, 0.350000, 0.150000, 0.100000, '[{"expertId":"95401","name":"陈守拙","org":"演示机械研究院","major":"机械制造","role":"chair","avoided":false,"avoidReason":""},{"expertId":"95402","name":"林慕华","org":"演示电气设计院","major":"电气工程","role":"member","avoided":false,"avoidReason":""},{"expertId":"95404","name":"黄柏川","org":"演示自动化中心","major":"自动化控制","role":"member","avoided":false,"avoidReason":""},{"expertId":"95405","name":"周敬亭","org":"演示工程管理院","major":"工程管理","role":"member","avoided":false,"avoidReason":""},{"expertId":"95407","name":"郑允中","org":"演示信息技术院","major":"信息技术","role":"member","avoided":false,"avoidReason":""}]', '[{"expertId":"95401","bidId":"95715","price":90,"tech":88,"commercial":85,"delivery":90,"total":88.55},{"expertId":"95401","bidId":"95714","price":85,"tech":82,"commercial":80,"delivery":85,"total":83.20},{"expertId":"95401","bidId":"95716","price":80,"tech":78,"commercial":82,"delivery":80,"total":79.60},{"expertId":"95402","bidId":"95715","price":92,"tech":86,"commercial":84,"delivery":88,"total":88.30},{"expertId":"95402","bidId":"95714","price":84,"tech":80,"commercial":82,"delivery":84,"total":82.30},{"expertId":"95404","bidId":"95715","price":88,"tech":90,"commercial":86,"delivery":92,"total":88.80},{"expertId":"95404","bidId":"95716","price":70,"tech":65,"commercial":70,"delivery":68,"total":68.35}]', '[{"expertId":"95404","field":"total","deviation":0.162,"level":"warn"}]', '评标委员会按综合评分法完成评审，推荐海纳环保科技有限公司为第一中标候选人，投标报价 405 万元，综合得分排名第一。评审过程合规，打分偏离已说明。', 'reported', 'DR-95107-20261115', 20261115, 'system', CURRENT_TIMESTAMP, 'system', '2026-10-12 16:00:00'),
(95905, 95008, 95108, 'lowest_price', 1.000000, 0.000000, 0.000000, 0.000000, '[{"expertId":"95401","name":"陈守拙","org":"演示机械研究院","major":"机械制造","role":"chair","avoided":false,"avoidReason":""},{"expertId":"95402","name":"林慕华","org":"演示电气设计院","major":"电气工程","role":"member","avoided":false,"avoidReason":""},{"expertId":"95404","name":"黄柏川","org":"演示自动化中心","major":"自动化控制","role":"member","avoided":false,"avoidReason":""},{"expertId":"95405","name":"周敬亭","org":"演示工程管理院","major":"工程管理","role":"member","avoided":false,"avoidReason":""},{"expertId":"95407","name":"郑允中","org":"演示信息技术院","major":"信息技术","role":"member","avoided":false,"avoidReason":""}]', '[{"expertId":"95401","bidId":"95717","price":100,"tech":0,"commercial":0,"delivery":0,"total":100.00},{"expertId":"95401","bidId":"95718","price":90,"tech":0,"commercial":0,"delivery":0,"total":90.00}]', '[]', '本项目采用最低价法，瑞达物流服务有限公司报价 1210 万元为有效最低报价，推荐为中标人。', 'reported', 'DR-95108-20261115', 20261115, 'system', CURRENT_TIMESTAMP, 'system', '2026-09-28 16:00:00')
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 定标与公示（4，覆盖 approving/objected/archived；公示期≥3 日；异议/移交样本）
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_award (id, project_id, lot_id, winner_id, supplier_name, award_amount, approved_by, approved_at, notice_id, publicity_start, publicity_end, status, objections, handover, create_by, create_time) VALUES
(96001, 95006, 95106, 95305, '天工精密制造有限公司', 915.00, '采购员己', '2026-11-10 10:00:00', NULL, NULL, NULL, 'approving', '[]', NULL, 'system', CURRENT_TIMESTAMP),
(96002, 95007, 95107, 95310, '海纳环保科技有限公司', 405.00, '采购员甲', '2026-10-20 10:00:00', 95221, '2026-11-15', '2026-11-18', 'objected', '[{"at":"2026-11-16 10:00:00","reason":"对评标结果有异议，认为技术参数响应不符合招标文件要求","result":null}]', NULL, 'system', CURRENT_TIMESTAMP),
(96003, 95008, 95108, 95307, '瑞达物流服务有限公司', 1210.00, '采购员乙', '2026-10-08 10:00:00', 95222, '2026-10-09', '2026-10-12', 'archived', '[]', '{"contractId":"CT-2026-0008","orderId":"PO-2026-0008","at":"2026-10-15 10:00:00"}', 'system', CURRENT_TIMESTAMP),
(96004, 95009, 95109, 95302, '中远工业物资有限公司', 142.00, '采购员丙', '2026-08-01 10:00:00', 95223, '2026-08-02', '2026-08-05', 'archived', '[]', '{"contractId":"CT-2026-0009","orderId":null,"at":"2026-08-08 10:00:00"}', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 流程审计（16，成功与拦截都写；blocked 3 条 ⇒ 被拦截操作指标源；只增不改不删）
-- ---------------------------------------------------------------------------
INSERT INTO fe_tender_audit (id, at, actor, role, action, target, result, ip, trace_id, remark, create_by, create_time) VALUES
(96101, '2026-11-11 09:00:00', '采购员甲', 'buyer', '发布公告', '95201', 'success', '10.0.0.1', 'tr-96101', NULL, 'system', CURRENT_TIMESTAMP),
(96102, '2026-11-09 10:00:00', '恒信机电设备有限公司', 'supplier', '报名', '95501', 'success', '10.0.0.2', 'tr-96102', NULL, 'system', CURRENT_TIMESTAMP),
(96103, '2026-11-09 14:00:00', '采购员乙', 'buyer', '资格审查', '95503', 'success', '10.0.0.1', 'tr-96103', NULL, 'system', CURRENT_TIMESTAMP),
(96104, '2026-10-28 10:00:00', '恒信机电设备有限公司', 'supplier', '缴纳保证金', '95602', 'success', '10.0.0.2', 'tr-96104', NULL, 'system', CURRENT_TIMESTAMP),
(96105, '2026-11-06 10:00:00', '恒信机电设备有限公司', 'supplier', '递交投标', '95701', 'success', '10.0.0.2', 'tr-96105', NULL, 'system', CURRENT_TIMESTAMP),
(96106, '2026-11-06 12:00:00', '天工精密制造有限公司', 'supplier', '递交投标', '95703', 'blocked', '10.0.0.3', 'tr-96106', '已过投标截止时间，递交被拒收', 'system', CURRENT_TIMESTAMP),
(96107, '2026-11-02 09:30:00', '采购员丁', 'buyer', '开标', '95104', 'success', '10.0.0.1', 'tr-96107', NULL, 'system', CURRENT_TIMESTAMP),
(96108, '2026-11-02 10:00:00', '采购员丁', 'buyer', '抽取专家', '95901', 'success', '10.0.0.1', 'tr-96108', NULL, 'system', CURRENT_TIMESTAMP),
(96109, '2026-10-28 15:00:00', '陈守拙', 'expert', '评审打分', '95903', 'success', '10.0.0.4', 'tr-96109', NULL, 'system', CURRENT_TIMESTAMP),
(96110, '2026-10-12 16:00:00', '陈守拙', 'expert', '出具报告', '95904', 'success', '10.0.0.4', 'tr-96110', NULL, 'system', CURRENT_TIMESTAMP),
(96111, '2026-10-08 10:00:00', '采购员乙', 'buyer', '定标', '96003', 'success', '10.0.0.1', 'tr-96111', NULL, 'system', CURRENT_TIMESTAMP),
(96112, '2026-11-10 11:00:00', '采购员己', 'buyer', '定标', '95106', 'blocked', '10.0.0.1', 'tr-96112', '评标报告未出具，不能定标', 'system', CURRENT_TIMESTAMP),
(96113, '2026-11-16 10:00:00', '海纳环保科技有限公司', 'supplier', '异议受理', '96002', 'success', '10.0.0.5', 'tr-96113', NULL, 'system', CURRENT_TIMESTAMP),
(96114, '2026-10-15 10:00:00', '采购员乙', 'buyer', '公示归档', '96003', 'success', '10.0.0.1', 'tr-96114', NULL, 'system', CURRENT_TIMESTAMP),
(96115, '2026-10-18 10:00:00', '采购员乙', 'buyer', '退还保证金', '95618', 'success', '10.0.0.1', 'tr-96115', NULL, 'system', CURRENT_TIMESTAMP),
(96116, '2026-11-09 15:00:00', '兴华劳保用品有限公司', 'supplier', '报名', '95312', 'blocked', '10.0.0.6', 'tr-96116', '黑名单供应商禁止报名', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;
