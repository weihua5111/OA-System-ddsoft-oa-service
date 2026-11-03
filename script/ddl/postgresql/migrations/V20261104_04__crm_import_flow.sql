-- =============================================================================
-- CMR 模块 · 迁移：批量导入流程（BP-06）
-- 20261102-chenweihua（BP-06）
--
-- 背景（BP-06）：
--   全域 12 个列表页的「导入」按钮此前都只给一个入口 + 一句
--   「批量导入流程尚未接入」—— 原型的四步向导（上传文件 → 数据预览 →
--   导入数据 → 导入记录）是在前端拿会话内假数组撑着的：
--   ① 预览表格里是一行空占位，不解析文件；
--   ② 「正常数量条数: 100条 / 异常数量条数: 9条」是**写死的原型示例值**；
--   ③ 异常提示是 CRM_IMPORT_ABNORMAL_SAMPLES 这个前端常量。
--
--   库里其实已经有 fe_crm_import_record（导入记录），但它只有
--   「记一笔」的字段（module / file_name / total_count / success_count /
--   fail_count / status / error_msg），**装不下一次导入的中间态**：
--   · 不知道用的是哪张模板（不同模块的表头不一样）；
--   · 解析出来的行没地方放 ⇒ 「预览」这一步只能在前端做，
--     一刷新就没了，校验结果也无法在「入库」这一步复用；
--   · 只有一段 error_msg 文本 ⇒ 多行错误挤成一段字符串，
--     用户看不出是第几行出的问题。
--
-- 本次补三列，把「上传 → 预览 → 校验 → 入库」四段撑起来：
--   · template_key    模板键（= 模块标识 + 模板版本），
--                     决定按哪套表头解析、往哪张表入库；
--   · preview_payload jsonb，存解析后的行（预览与入库共用同一份，
--                     避免「预览时校验通过、入库时又解析一次」两边口径不一样）；
--   · error_detail    jsonb，存逐行错误 [{row, field, message}]，
--                     页面上能按行号定位。
--
-- 口径决定（写在这里，避免以后各说各话）：
--   · **导入记录仍是一张表**（fe_crm_import_record），不新建「导入任务表」：
--     一次导入 = 一条记录，中间的预览/错误挂在这一行上。
--     另建一张任务表就要处理「记录与任务对不上」的孤儿问题，
--     而导入本来就是一个短事务，不需要独立生命周期。
--   · **计数由服务端回填，不采信前端传值**（延续既有 ImportRecordCmd 的约定）：
--     成功数/失败数如果让前端传，导入成功率就成了手工填的数字。
--   · **error_detail 用 jsonb 数组而不是拼进 error_msg**：
--     error_msg 保留给「整个文件级别的失败」（如格式不支持、超过 3000 条），
--     逐行错误走 error_detail —— 两种粒度混在一段文本里，谁都读不出来。
--   · **preview_payload 也用 jsonb**：行数据要按「模块各自的表头」存，
--     列名各模块不同，用一张宽表存不下。
--
-- 幂等：ALTER TABLE ... ADD COLUMN IF NOT EXISTS；权限种子按 perms 判重，
--       重复执行结果一致。
--
-- 权限码：menu_id 10168 起（V20261104_03 用到 10167）。
--   已有的 crm:import-record:list（10139）/ query（10140）不重复种，
--   这次补 add / edit / remove 与导入流程端的 crm:import:*。
-- =============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- 1) fe_crm_import_record 加三列
-- ----------------------------------------------------------------------------
-- template_key：模板键。用「模块标识」即可（customer / contact / …），
-- 模板版本等真要区分时再往里加后缀 —— 现在加一个没人用的维度，
-- 只会让每个调用点多填一个参数。
ALTER TABLE fe_crm_import_record
    ADD COLUMN IF NOT EXISTS template_key varchar(64);

-- preview_payload：解析后的行（jsonb 数组，每行一个对象 {列名: 值}）。
-- 预览与入库共用这一份，避免两边解析口径不一致。
ALTER TABLE fe_crm_import_record
    ADD COLUMN IF NOT EXISTS preview_payload jsonb;

-- error_detail：逐行错误（jsonb 数组，每项 {row, field, message}）。
-- error_msg 留给文件级失败（格式不支持 / 超条数上限 / 模板不匹配）。
ALTER TABLE fe_crm_import_record
    ADD COLUMN IF NOT EXISTS error_detail jsonb;

COMMENT ON COLUMN fe_crm_import_record.template_key IS '导入模板键（模块标识，如 customer / contact）';
COMMENT ON COLUMN fe_crm_import_record.preview_payload IS '解析后的行数据（jsonb 数组），预览与入库共用';
COMMENT ON COLUMN fe_crm_import_record.error_detail IS '逐行错误（jsonb 数组 [{row, field, message}]）';

-- ----------------------------------------------------------------------------
-- 2) 导入记录增删改权限码
--    list（10139）/ query（10140）已存在，这里补齐其余三个。
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10168, '导入记录新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:import-record:add', '#', 1, NOW(), 'CRM 导入记录 新增', 610, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:import-record:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10169, '导入记录修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:import-record:edit', '#', 1, NOW(), 'CRM 导入记录 修改', 611, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:import-record:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10170, '导入记录删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:import-record:remove', '#', 1, NOW(), 'CRM 导入记录 删除', 612, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:import-record:remove');

-- ----------------------------------------------------------------------------
-- 3) 导入流程端点权限码
--    template=下模板 / preview=上传并预览 / commit=入库
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10171, '批量导入模板', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:import:template', '#', 1, NOW(), 'CRM 批量导入 下载模板', 613, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:import:template');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10172, '批量导入预览', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:import:preview', '#', 1, NOW(), 'CRM 批量导入 上传并预览', 614, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:import:preview');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10173, '批量导入入库', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:import:commit', '#', 1, NOW(), 'CRM 批量导入 入库', 615, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:import:commit');

COMMIT;
