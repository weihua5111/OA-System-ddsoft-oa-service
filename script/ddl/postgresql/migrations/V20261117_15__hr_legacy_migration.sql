-- ============================================================================
-- V20261117_15 人事管理 · 存量数据迁移（幂等 + 备份 + 映射留痕）（20261117-chenweihua B4-T3）
--
-- 依据文档：D:\dev\oa-service\.superpowers\sdd\20261117-人事管理模块-后端实施计划\b4-t3-brief.md
-- 目标库  ：PostgreSQL @ localhost:5432 / db=postgres（flyway history 最新 20261118.02 实例）
--
-- 号段说明：psql 查 flyway_schema_history 最新已应用 20261118.02（他人 fe_app 迁移），
--   目录占用至 V20261117_14 + V20261118_01/02。本脚本 20261117.15 属 out-of-order 补跑——
--   application.yml flyway.out-of-order=true（20261018 归档迁移先例已开启，_14 同模式），
--   启动时按序补应用并登记，幂等重放安全（本脚本已 psql 真应用 + 二遍增量 0 验证）。
--
-- 加固轮 R1（20261117-chenweihua，审查后微修，flyway 登记前空表窗口落地）：
--   I1 salary_history 防重键解耦可变载荷（溯源锚前缀替代完整 remark 等值）；
--   M2 contract B 路无签订日跳过计数；M3 member_ids 聚合 DISTINCT；
--   M4 段九对账补 hr_salary_structure；M5 extension 空补加在世用户 EXISTS 守卫。
--
-- 勘察真值（20261118 psql 实测，写映射前全列/distinct/孤儿抽样）：
--   attendance_checkin_record 160 行（del_flag 全 '0'，tenant 全 '000000'）：
--     check_in_type distinct：'1'=上班打卡 80 / '2'=下班打卡 80；device distinct：'1'=PC 160；
--     status distinct：正常 140 / 迟到 9 / 早退 11；check_in_date 2026-10-01..2026-10-30（varchar(10)
--     'YYYY-MM-DD'）；check_in_time varchar(8) 'HH:MM:SS'；id 9002000000000001..9002000000000160；
--     user_id ∈ {1,3,4,2054014278260736002} 各 40 行，sys_user 存在率 100%（孤儿 0）；
--     (user_id,check_in_date,check_in_time) 重复 0；日期/时刻格式非法 0。
--   attendance_daily_summary 88 行（del_flag 全 '0'）：check_in_status×check_out_status×absent×
--     complete_check distinct：正常/正常/0/1=60、正常/早退/0/1=11、迟到/正常/0/1=9、
--     空/空/1/0=8（旷工日，签到签退为空）；跨天（签退<签到）0；迟到+早退同现 0；
--     (user_id,check_date) 重复 0；孤儿 0；id 9003000000000001..9003000000000088。
--   attendance_group 1 行：id=9001000000000001 标准班 uuid=b7f3c1a94d2e80657f1c3a9b60d45e28
--     start_time='09:00:00' end_time='18:00:00' enable='1'；attendance_group_user 0 行。
--   oa_employee / oa_employee_education / oa_employee_work / oa_employee_family /
--     oa_contract / oa_wage / oa_wage_item 均 0 行（仍建幂等映射 + 备份结构）。
--   sys_user 6 行（del_flag 全 '0'，employee_no 全空）；sys_user_extension 0 行；
--     hr_punch_record / hr_attendance_daily / hr_attendance_group / hr_shift / hr_education /
--     hr_work_exp / hr_contract / hr_salary_history / hr_salary_structure / hr_salary_item 均 0 行。
--   无遗留 recruit 表（招聘域无存量，不建映射）。
--
-- 与简报的勘察偏差（实测列名/语义修正，不猜列名纪律）：
--   1. hr_punch_record 实表无 punchType/groupId 列（_04 头注释「不臆造字段」纪律明确不建），
--      check_in_type（上班/下班）与 group_id 信息落 remark 留痕；source 枚举 manual/import/device
--      （前端 attendance.ts 真源），遗留 device 码全部为设备来源 → 'device'。
--   2. oa_contract 实为商务合同表（contract_no/title/amount/party_a/party_b/employee_id varchar/
--      sign_date/expire_date），无简报所列 user_id/contract_start/contract_end/contract_type 列——
--      该四列实存于 oa_employee。故 hr_contract 双路映射：A 路 oa_employee 合同属性列
--      （contract_start/end/type，逐字对齐简报列名），B 路 oa_contract 经 employee_id→oa_employee.id
--      →user_id（type 无源列落 NULL 不臆造）。两路共享自然键 (user_id,start_date)，A 路优先。
--   3. oa_wage 为工资批次头表（wage_no/title/wage_month/total_*），无 user_id——按人薪资历史
--      不可由批次头直接映射（孤儿不得伪造 user_id）。以 oa_wage_item（人均宽表）为粒度
--      LEFT JOIN oa_wage 取 wage_month，effect_date=COALESCE(wage_month, make_date(year,month,1))，
--      salary=COALESCE(real_pay,net_pay,0)（实发优先），source_doc='存量迁移'（简报口径）。
--   4. oa_wage_item 无 kind 枚举列，是 10 增项 + 8 扣项宽表数值列；hr_salary_item 实为薪资结构
--      模板行项目（structure_id NOT NULL，amount 是结构默认金额，_08 注释），不是人均工资明细。
--      故映射为「列目录」：源表非空时守卫创建一个 legacy 薪资结构 + 18 个增减项定义
--      （kind earning/deduction 按列语义映射），人均实际金额落 hr_salary_history（real_pay）
--      且全列保留于备份表 hr_mig_bak_wage_item，不污染模板语义。
--      attendance_days（数量）/net_pay/real_pay（合计）不是薪资项，不入目录。
--   5. oa_employee_work 实存（company_name/post_name/start_date/end_date/description，0 行）——
--      简报 hr_work_exp「无源列则跳过」的前提不成立，按实列映射（employee_id→oa_employee.id→user_id）。
--      oa_employee_education / oa_employee_family 亦实存但 0 行且不在简报映射清单，本脚本不映射
--      （勘察留痕于此；若未来有数据需另立迁移，备份不含二者）。
--
-- 口径：
--   * 事务：不写 BEGIN/COMMIT——Flyway 自动为每个 migration 包事务（照 _13 先例）。
--   * 源表只读：全部 legacy 表仅 SELECT，不 UPDATE/DELETE/DDL，不删源数据。
--   * 备份：CREATE TABLE IF NOT EXISTS hr_mig_bak_* (LIKE 源 INCLUDING ALL)；
--     INSERT INTO bak SELECT * FROM 源 WHERE NOT EXISTS (SELECT 1 FROM bak)——
--     以「备份表为空」为一次性快照守卫，重跑不刷新不覆盖（空表也建备份结构）。
--     简报 6 张之外补 group_user/wage_item/employee_work 3 张（本脚本实际读取的源表全备份）。
--   * 幂等：INSERT...SELECT...WHERE NOT EXISTS 自然键防重；可空键列用 IS NOT DISTINCT FROM
--     （NULL=NULL 不成立会导致重跑重复插入）。防重对目标全量行（含逻辑删）判定，
--     避免重跑复活已被逻辑删除的迁移行。源内同键重复用 DISTINCT ON 收敛（实测 0，防御未来）。
--   * 孤儿策略：user_id 不在 sys_user 的行跳过 + RAISE NOTICE 计数，绝不伪造 user_id；
--     存在性按 user_id 直连（不看 sys_user.del_flag——历史打卡/工资属事实数据）。
--     格式非法同样跳过 + 计数，原文保留在备份表：日期=形状正则+pg_temp.b4t3_date 安全解析
--     往返相等（to_date 对日历非法值如 2026-02-30/2026-13-01 直接抛错——PG18 实测，
--     故用 EXCEPTION 捕获返回 NULL 的会话级函数兜底，防 cast 抛错中断 flyway 启动）；
--     时刻=严格 HH:MM:SS 正则（时 00-23/分秒 00-59，拦 25:00:00 等 ::time 抛错值）。
--     pg_temp.b4t3_date 为会话局部函数（CREATE OR REPLACE，重放安全），会话结束自动消失，
--     不落任何永久 schema 对象。
--   * ID：迁移行专用保留号段 [915000000000000000, 915011000000000000)，每目标表 1e12 槽位：
--     punch 915000… / daily 915001… / group 915002… / shift 915003… / extension 915004… /
--     education 915005… / work_exp 915006… / contract 915007… / salary_history 915008… /
--     structure 915009000000000001（固定）/ item 915010000000000000+目录序（固定）。
--     动态槽位取「号段内 max(id)+row_number()」（缺省 base），重跑/增量补跑均不撞键；
--     应用雪花 id 当前量级 ~2.0e18 且单调递增，不会落入 9.15e17 保留段；遗留种子 id
--     9.001e15/9.002e15/9.003e15 亦在段外。保留段内行即迁移行，可程序化对账。
--   * 公共列：del_flag='0'、tenant_id 承源表、revision=0、create_by='migration'
--     （迁移脚本标记，非登录账号——hr 表 create_by 为 varchar(64) 自由文本，无 FK）、
--     create_time=NOW()、update_by/update_time 留 NULL。remark 一律 left(…,500) 防溢出，
--     携带 源表#源id 溯源锚。
--   * 源表缺失守卫：每段 DO 内 IF to_regclass('public.源表') IS NOT NULL——plpgsql 语句
--     仅在分支命中时计划，全新环境无遗留表时整段跳过不报错（flyway 任何环境可启动）。
--   * 计数：每段 GET DIAGNOSTICS + RAISE NOTICE（psql/Flyway 日志可见）：源活行/孤儿跳过/
--     格式跳过/本次插入；末段汇总对账。
--
-- 枚举映射总表（实测 distinct → 目标契约枚举）：
--   check_in_type '1'上班打卡/'2'下班打卡 → hr 无 punchType 列，remark 留痕（契约 time 仅时刻）。
--   device '1'PC（遗留设备码均设备来源）→ hr_punch_record.source='device'（manual/import/device）。
--   checkin.status 正常/迟到/早退 → remark 留痕（hr_punch_record 无状态列，状态在日汇总）。
--   daily：absent='1'→'absent'；check_in_status 或 check_out_status='迟到'→'late'；
--     ='早退'→'early'；complete_check='0'→'missing'；否则 'normal'。
--     优先级 absent>late>early>missing>normal（实测组合无重叠：迟到+早退同现 0）。
--     目标枚举 normal/late/early/absent/missing/leave/rest（leave/rest 无遗留源值，不产出）。
--   oa_employee.gender '0'未知/'1'男/'2'女（EmployeeDTO @Schema 真源）→ sys_user_extension.gender
--     码值原样透传（目标列无枚举注释、hr 投影无性别消费端，不做有损转码）。
--   oa_employee.marital_status '0'未婚/'1'已婚/'2'离婚/'3'丧偶 → 同上码值透传。
--   oa_contract.status（商务草案态，源空无 distinct）→ 不映射合同状态；contract_status 按
--     expire_date 与 CURRENT_DATE 推导 active/expired；approval_status='effected'（存量已履行）。
--   oa_wage_item 宽表列 → kind：10 增项 earning / 8 扣项 deduction；taxable 仅
--     social_security/provident_fund/individual_tax 为 false（_08 注释口径）；social_base 仅
--     base_pay true（_08 注释「仅基本工资 true」）。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 〇之前：会话级安全日期解析函数（pg_temp 局部，零永久对象；OR REPLACE 重放安全）。
--     to_date 对 '2026-02-30'/'2026-13-01' 等日历非法值抛 datetime_field_overflow（PG18 实测），
--     直接用作守卫会把非法行变成迁移中断——EXCEPTION 捕获返回 NULL，非法行跳过+计数。
-- ----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION pg_temp.b4t3_date(p_text text) RETURNS date
LANGUAGE plpgsql AS $func$
BEGIN
    RETURN to_date(p_text, 'YYYY-MM-DD');
EXCEPTION WHEN others THEN
    RETURN NULL;
END
$func$;


-- ----------------------------------------------------------------------------
-- 〇、备份表（一次性快照守卫；LIKE INCLUDING ALL 复制列/默认/约束/索引/注释）
--     备份表默认值仍引用源序列（nextval），INSERT 显式 SELECT * 不触发默认，无副作用。
-- ----------------------------------------------------------------------------

DO $$
DECLARE
    v_n bigint;
BEGIN
    IF to_regclass('public.attendance_checkin_record') IS NOT NULL THEN
        CREATE TABLE IF NOT EXISTS hr_mig_bak_checkin (LIKE attendance_checkin_record INCLUDING ALL);
        INSERT INTO hr_mig_bak_checkin SELECT * FROM attendance_checkin_record
        WHERE NOT EXISTS (SELECT 1 FROM hr_mig_bak_checkin);
        GET DIAGNOSTICS v_n = ROW_COUNT;
        RAISE NOTICE '[B4-T3] 备份 hr_mig_bak_checkin 本次快照 % 行（守卫：备份表空才快照）', v_n;
        COMMENT ON TABLE hr_mig_bak_checkin IS 'B4-T3 存量迁移一次性快照：attendance_checkin_record 全列（含逻辑删行）。映射→hr_punch_record：user_id 直连；check_in_date+check_in_time 合成 punch_time；device 码→source=device；check_in_type/status/group_id/location_id 落 remark；孤儿(user_id 不在 sys_user)与格式非法行跳过不迁，原文以本备份为准。守卫：备份表空才快照，重跑不刷新';
    END IF;
    IF to_regclass('public.attendance_daily_summary') IS NOT NULL THEN
        CREATE TABLE IF NOT EXISTS hr_mig_bak_daily (LIKE attendance_daily_summary INCLUDING ALL);
        INSERT INTO hr_mig_bak_daily SELECT * FROM attendance_daily_summary
        WHERE NOT EXISTS (SELECT 1 FROM hr_mig_bak_daily);
        GET DIAGNOSTICS v_n = ROW_COUNT;
        RAISE NOTICE '[B4-T3] 备份 hr_mig_bak_daily 本次快照 % 行', v_n;
        COMMENT ON TABLE hr_mig_bak_daily IS 'B4-T3 存量迁移一次性快照：attendance_daily_summary 全列。映射→hr_attendance_daily：check_date→work_date；absent/迟到/早退/complete_check→status(absent>late>early>missing>normal)；签到签退时刻差→work_hours(小时,2位,无休息扣除源信息)；late_minutes/early_leave_minutes→late_minutes/early_minutes；原时刻/状态/group_id 落 remark；孤儿跳过。守卫：备份表空才快照';
    END IF;
    IF to_regclass('public.attendance_group') IS NOT NULL THEN
        CREATE TABLE IF NOT EXISTS hr_mig_bak_group (LIKE attendance_group INCLUDING ALL);
        INSERT INTO hr_mig_bak_group SELECT * FROM attendance_group
        WHERE NOT EXISTS (SELECT 1 FROM hr_mig_bak_group);
        GET DIAGNOSTICS v_n = ROW_COUNT;
        RAISE NOTICE '[B4-T3] 备份 hr_mig_bak_group 本次快照 % 行', v_n;
        COMMENT ON TABLE hr_mig_bak_group IS 'B4-T3 存量迁移一次性快照：attendance_group 全列。映射→hr_attendance_group(name/kind=fixed/member_ids 聚合/remark 留痕上下班与 enable) + hr_shift(work_start/work_end 取 HH:mm)；守卫：备份表空才快照';
    END IF;
    IF to_regclass('public.attendance_group_user') IS NOT NULL THEN
        CREATE TABLE IF NOT EXISTS hr_mig_bak_group_user (LIKE attendance_group_user INCLUDING ALL);
        INSERT INTO hr_mig_bak_group_user SELECT * FROM attendance_group_user
        WHERE NOT EXISTS (SELECT 1 FROM hr_mig_bak_group_user);
        GET DIAGNOSTICS v_n = ROW_COUNT;
        RAISE NOTICE '[B4-T3] 备份 hr_mig_bak_group_user 本次快照 % 行', v_n;
        COMMENT ON TABLE hr_mig_bak_group_user IS 'B4-T3 存量迁移一次性快照：attendance_group_user 全列（实测 0 行）。映射→hr_attendance_group.member_ids：按 uuid 关联组，string_agg 成 JSON 字符串数组（契约 string[]），孤儿成员跳过；守卫：备份表空才快照';
    END IF;
    IF to_regclass('public.oa_employee') IS NOT NULL THEN
        CREATE TABLE IF NOT EXISTS hr_mig_bak_employee (LIKE oa_employee INCLUDING ALL);
        INSERT INTO hr_mig_bak_employee SELECT * FROM oa_employee
        WHERE NOT EXISTS (SELECT 1 FROM hr_mig_bak_employee);
        GET DIAGNOSTICS v_n = ROW_COUNT;
        RAISE NOTICE '[B4-T3] 备份 hr_mig_bak_employee 本次快照 % 行', v_n;
        COMMENT ON TABLE hr_mig_bak_employee IS 'B4-T3 存量迁移一次性快照：oa_employee 全列（实测 0 行）。映射→sys_user_extension 缺口列 COALESCE 空补(birth_date/gender/nation/native_place/id_card/political/marital_status/hire_date，已有值不覆盖)+sys_user.employee_no 空补+hr_education(education→degree 学历口径留痕/graduate_school→school/major→major)+hr_contract A 路(contract_start/end/type)；gender/marital 码值透传(EmployeeDTO 0未知1男2女/0未婚1已婚2离婚3丧偶)；id_card 超 18 位不落值留备份；孤儿跳过；守卫：备份表空才快照';
    END IF;
    IF to_regclass('public.oa_employee_work') IS NOT NULL THEN
        CREATE TABLE IF NOT EXISTS hr_mig_bak_employee_work (LIKE oa_employee_work INCLUDING ALL);
        INSERT INTO hr_mig_bak_employee_work SELECT * FROM oa_employee_work
        WHERE NOT EXISTS (SELECT 1 FROM hr_mig_bak_employee_work);
        GET DIAGNOSTICS v_n = ROW_COUNT;
        RAISE NOTICE '[B4-T3] 备份 hr_mig_bak_employee_work 本次快照 % 行', v_n;
        COMMENT ON TABLE hr_mig_bak_employee_work IS 'B4-T3 存量迁移一次性快照：oa_employee_work 全列（实测 0 行）。映射→hr_work_exp：company_name→company/post_name→position/start_date/end_date/description 直映；employee_id→oa_employee.id→user_id；孤儿跳过；守卫：备份表空才快照';
    END IF;
    IF to_regclass('public.oa_contract') IS NOT NULL THEN
        CREATE TABLE IF NOT EXISTS hr_mig_bak_contract (LIKE oa_contract INCLUDING ALL);
        INSERT INTO hr_mig_bak_contract SELECT * FROM oa_contract
        WHERE NOT EXISTS (SELECT 1 FROM hr_mig_bak_contract);
        GET DIAGNOSTICS v_n = ROW_COUNT;
        RAISE NOTICE '[B4-T3] 备份 hr_mig_bak_contract 本次快照 % 行', v_n;
        COMMENT ON TABLE hr_mig_bak_contract IS 'B4-T3 存量迁移一次性快照：oa_contract 全列（实测 0 行，商务合同表）。映射→hr_contract B 路：employee_id→oa_employee.id→user_id；sign_date→sign_date/start_date(源无独立开始列)；expire_date→end_date；type 无源列 NULL；contract_status 按 expire_date 推导 active/expired；approval_status=effected；contract_no/title/amount/原 status/非 JSON 附件落 remark；孤儿跳过；守卫：备份表空才快照';
    END IF;
    IF to_regclass('public.oa_wage') IS NOT NULL THEN
        CREATE TABLE IF NOT EXISTS hr_mig_bak_wage (LIKE oa_wage INCLUDING ALL);
        INSERT INTO hr_mig_bak_wage SELECT * FROM oa_wage
        WHERE NOT EXISTS (SELECT 1 FROM hr_mig_bak_wage);
        GET DIAGNOSTICS v_n = ROW_COUNT;
        RAISE NOTICE '[B4-T3] 备份 hr_mig_bak_wage 本次快照 % 行', v_n;
        COMMENT ON TABLE hr_mig_bak_wage IS 'B4-T3 存量迁移一次性快照：oa_wage 全列（实测 0 行，批次头表无 user_id）。不独立映射；wage_month/wage_no/title 经 wage_id 关联补入 hr_salary_history 的 effect_date/remark；守卫：备份表空才快照';
    END IF;
    IF to_regclass('public.oa_wage_item') IS NOT NULL THEN
        CREATE TABLE IF NOT EXISTS hr_mig_bak_wage_item (LIKE oa_wage_item INCLUDING ALL);
        INSERT INTO hr_mig_bak_wage_item SELECT * FROM oa_wage_item
        WHERE NOT EXISTS (SELECT 1 FROM hr_mig_bak_wage_item);
        GET DIAGNOSTICS v_n = ROW_COUNT;
        RAISE NOTICE '[B4-T3] 备份 hr_mig_bak_wage_item 本次快照 % 行', v_n;
        COMMENT ON TABLE hr_mig_bak_wage_item IS 'B4-T3 存量迁移一次性快照：oa_wage_item 全列（实测 0 行，人均宽表）。映射→hr_salary_history(salary=COALESCE(real_pay,net_pay,0),effect_date=COALESCE(wage_month,make_date(year,month,1)),source_doc=存量迁移)+hr_salary_item 列目录(18 增减项定义,仅源非空时守卫创建)；人均各列实际金额以本备份为准；孤儿跳过；守卫：备份表空才快照';
    END IF;
END $$;


-- ----------------------------------------------------------------------------
-- 一、attendance_checkin_record → hr_punch_record（实数据 160 行）
--     列映射：user_id→user_id；check_in_date||' '||check_in_time→punch_time(timestamp 合成)；
--       device('1'=PC)→source='device'；check_in_type('1'上班/'2'下班)/check_in_type_name/
--       status(正常/迟到/早退)/device_name/group_id/location_id/abnormal_minutes/actual_address
--       →remark 留痕（hr 契约无 punchType/groupId/状态列，_04「不臆造字段」纪律）。
--     自然键：(user_id,punch_time)，对目标全量行防重（含逻辑删，防复活）。
--     孤儿/格式非法：跳过 + 计数（实测均 0）。
-- ----------------------------------------------------------------------------

DO $$
DECLARE
    v_base   bigint := 915000000000000000;
    v_limit  bigint := 915001000000000000;
    v_live   bigint;
    v_orphan bigint;
    v_bad    bigint;
    v_n      bigint;
BEGIN
    IF to_regclass('public.attendance_checkin_record') IS NULL THEN
        RAISE NOTICE '[B4-T3] punch：源表 attendance_checkin_record 不存在，整段跳过';
        RETURN;
    END IF;

    SELECT count(*) INTO v_live FROM attendance_checkin_record WHERE del_flag = '0';
    SELECT count(*) INTO v_orphan FROM attendance_checkin_record c
    WHERE c.del_flag = '0' AND NOT EXISTS (SELECT 1 FROM sys_user u WHERE u.user_id = c.user_id);
    -- 格式守卫：日期形状正则 + b4t3_date 安全解析往返相等（拦日历非法值如 2026-02-30，防 cast 抛错中断 flyway）；
    -- 时刻严格 HH:MM:SS（时 00-23/分秒 00-59，拦 25:00:00 等 ::time 抛错值）。非法行跳过+计数，原文在备份。
    SELECT count(*) INTO v_bad FROM attendance_checkin_record c
    WHERE c.del_flag = '0'
      AND (NOT (c.check_in_date ~ '^[1-9][0-9]{3}-[0-9]{2}-[0-9]{2}$')
        OR COALESCE(pg_temp.b4t3_date(c.check_in_date)::text, '') <> c.check_in_date
        OR NOT (c.check_in_time ~ '^([01][0-9]|2[0-3]):[0-5][0-9]:[0-5][0-9]$'));

    INSERT INTO hr_punch_record (id, user_id, punch_time, source, remark,
                                 del_flag, tenant_id, revision, create_by, create_time)
    SELECT COALESCE((SELECT max(p.id) FROM hr_punch_record p
                     WHERE p.id >= v_base AND p.id < v_limit), v_base)
           + row_number() OVER (ORDER BY c.id),
           c.user_id,
           (c.check_in_date || ' ' || c.check_in_time)::timestamp,
           'device',
           left('存量迁移 attendance_checkin_record#' || c.id::text
                || '; ' || CASE c.check_in_type WHEN '1' THEN '上班打卡' WHEN '2' THEN '下班打卡'
                            ELSE '类型' || c.check_in_type END
                || COALESCE('(' || c.check_in_type_name || ')', '')
                || '; 原状态=' || COALESCE(c.status, '-')
                || '; 设备=' || COALESCE(c.device_name, c.device)
                || '; group_id=' || COALESCE(c.group_id::text, '-')
                || '; location_id=' || COALESCE(c.location_id::text, '-')
                || '; 异常分钟=' || COALESCE(c.abnormal_minutes::text, '0')
                || CASE WHEN NULLIF(btrim(c.actual_address), '') IS NOT NULL
                        THEN '; 地址=' || c.actual_address ELSE '' END, 500),
           '0', c.tenant_id, 0, 'migration', NOW()
    FROM (SELECT DISTINCT ON (c.user_id, c.check_in_date, c.check_in_time) c.*
          FROM attendance_checkin_record c
          WHERE c.del_flag = '0'
            AND c.check_in_date ~ '^[1-9][0-9]{3}-[0-9]{2}-[0-9]{2}$'
            AND pg_temp.b4t3_date(c.check_in_date)::text = c.check_in_date
            AND c.check_in_time ~ '^([01][0-9]|2[0-3]):[0-5][0-9]:[0-5][0-9]$'
            AND EXISTS (SELECT 1 FROM sys_user u WHERE u.user_id = c.user_id)
          ORDER BY c.user_id, c.check_in_date, c.check_in_time, c.id) c
    WHERE NOT EXISTS (SELECT 1 FROM hr_punch_record p
                      WHERE p.user_id = c.user_id
                        AND p.punch_time = (c.check_in_date || ' ' || c.check_in_time)::timestamp);

    GET DIAGNOSTICS v_n = ROW_COUNT;
    RAISE NOTICE '[B4-T3] punch：源活行=% 孤儿跳过=% 格式跳过=% 本次插入=%', v_live, v_orphan, v_bad, v_n;
END $$;


-- ----------------------------------------------------------------------------
-- 二、attendance_group → hr_shift + hr_attendance_group（实数据 1 行）；
--     attendance_group_user → member_ids JSON 聚合（实数据 0 行）
--     【顺序】本段必须先于段三 daily——daily.shift_id 经本段班次 marker 解析。
--     规则字段映射：start_time/end_time('HH:MM:SS')→hr_shift.work_start/work_end（契约 'HH:mm'
--       无秒字符串，_04 口径，left 5 位）；flex/休息/阈值源无列→默认 0/NULL（不臆造）。
--       组→kind='fixed'（源为固定上下班时刻）；overtime_enabled=false（源无加班开关列）。
--     member_ids：按 uuid 关联 attendance_group_user（del_flag='0'），string_agg 成
--       JSON 字符串数组 '["1","3"]'（契约 memberIds: string[]，AttendanceShiftResolver
--       字符串/数字兼容）；同人多行先 DISTINCT 去重再聚合（20261117-chenweihua 加固 M3，
--       子查询去重保数值序，防重复成员入数组）；孤儿成员（user_id 不在 sys_user）跳过 + 计数；空组 '[]'。
--     shift 自然键：remark 溯源锚 '存量迁移 attendance_group#<id>;'（hr_shift 无源列，
--       marker 即迁移身份；前缀含 ';' 终结符防 #1 误配 #10）。
--     group 自然键：name（同名牌组不重复迁入）；shift_id 经 marker 解析。
--     enable='0'（停用组）仍迁入并在 remark 留痕（hr 组无启用列，不臆造）。
-- ----------------------------------------------------------------------------

DO $$
DECLARE
    v_base_s bigint := 915003000000000000;
    v_lim_s  bigint := 915004000000000000;
    v_base_g bigint := 915002000000000000;
    v_lim_g  bigint := 915003000000000000;
    v_live   bigint;
    v_orphan bigint;
    v_bad    bigint;
    v_n      bigint;
    v_m      bigint;
BEGIN
    IF to_regclass('public.attendance_group') IS NULL OR to_regclass('public.attendance_group_user') IS NULL THEN
        RAISE NOTICE '[B4-T3] group/shift：源表 attendance_group/attendance_group_user 不存在，整段跳过';
        RETURN;
    END IF;

    SELECT count(*) INTO v_live FROM attendance_group WHERE del_flag = '0';
    SELECT count(*) INTO v_bad FROM attendance_group g
    WHERE g.del_flag = '0'
      AND (NOT (g.start_time ~ '^([01][0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9])?$')
        OR NOT (g.end_time ~ '^([01][0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9])?$'));
    SELECT count(*) INTO v_orphan FROM attendance_group_user gu
    WHERE gu.del_flag = '0' AND NOT EXISTS (SELECT 1 FROM sys_user u WHERE u.user_id = gu.user_id);

    -- 2a. 规则字段 → hr_shift（先建班次，组与日汇总经 marker 解析 shift_id）
    INSERT INTO hr_shift (id, name, work_start, work_end, flex_minutes, break_start, break_end,
                          late_threshold, early_threshold, remark,
                          del_flag, tenant_id, revision, create_by, create_time)
    SELECT COALESCE((SELECT max(s.id) FROM hr_shift s
                     WHERE s.id >= v_base_s AND s.id < v_lim_s), v_base_s)
           + row_number() OVER (ORDER BY g.id),
           g.group_name, left(g.start_time, 5), left(g.end_time, 5), 0, NULL, NULL, 0, 0,
           left('存量迁移 attendance_group#' || g.id::text
                || '; 原上下班=' || g.start_time || '-' || g.end_time
                || '; 源无弹性/休息/迟到早退阈值列，取默认 0', 500),
           '0', g.tenant_id, 0, 'migration', NOW()
    FROM (SELECT DISTINCT ON (g.id) g.* FROM attendance_group g
          WHERE g.del_flag = '0'
            AND g.start_time ~ '^([01][0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9])?$'
            AND g.end_time ~ '^([01][0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9])?$'
          ORDER BY g.id) g
    WHERE NOT EXISTS (SELECT 1 FROM hr_shift s
                      WHERE starts_with(s.remark, '存量迁移 attendance_group#' || g.id::text || ';'));

    GET DIAGNOSTICS v_n = ROW_COUNT;
    RAISE NOTICE '[B4-T3] shift：源活行=% 格式跳过=% 本次插入=%', v_live, v_bad, v_n;

    -- 2b. 组 → hr_attendance_group（member_ids 聚合 + shift_id marker 解析）
    INSERT INTO hr_attendance_group (id, name, kind, member_ids, dept_ids, shift_id, overtime_enabled,
                                     remark, del_flag, tenant_id, revision, create_by, create_time)
    SELECT COALESCE((SELECT max(x.id) FROM hr_attendance_group x
                     WHERE x.id >= v_base_g AND x.id < v_lim_g), v_base_g)
           + row_number() OVER (ORDER BY g.id),
           g.group_name, 'fixed',
           COALESCE((SELECT '[' || string_agg('"' || m.user_id::text || '"', ',' ORDER BY m.user_id) || ']'
                     FROM (SELECT DISTINCT gu.user_id
                           FROM attendance_group_user gu
                           WHERE gu.uuid = g.uuid AND gu.del_flag = '0'
                             AND EXISTS (SELECT 1 FROM sys_user u WHERE u.user_id = gu.user_id)) m), '[]'),
           '[]',
           (SELECT s.id FROM hr_shift s
            WHERE s.del_flag = '0'
              AND starts_with(s.remark, '存量迁移 attendance_group#' || g.id::text || ';')
            LIMIT 1),
           false,
           left('存量迁移 attendance_group#' || g.id::text
                || '; uuid=' || g.uuid
                || '; 原上下班=' || g.start_time || '-' || g.end_time
                || '; enable=' || g.enable
                || '; dept_ids 源无列取 []', 500),
           '0', g.tenant_id, 0, 'migration', NOW()
    FROM (SELECT DISTINCT ON (g.group_name) g.* FROM attendance_group g
          WHERE g.del_flag = '0' ORDER BY g.group_name, g.id) g
    WHERE NOT EXISTS (SELECT 1 FROM hr_attendance_group x WHERE x.name = g.group_name);

    GET DIAGNOSTICS v_m = ROW_COUNT;
    RAISE NOTICE '[B4-T3] group：源活行=% 成员孤儿跳过=% 本次插入=%', v_live, v_orphan, v_m;
END $$;


-- ----------------------------------------------------------------------------
-- 三、attendance_daily_summary → hr_attendance_daily（实数据 88 行；段二班次先行）
--     列映射：user_id→user_id；check_date→work_date(date)；
--       status=CASE absent='1'→absent > 迟到(in/out)→late > 早退(in/out)→early >
--              complete_check='0'→missing > normal（实测组合无重叠）；
--       work_hours=round((签退::time-签到::time) 秒差/3600, 2)，钳 >=0；源无休息时段列，
--         不扣休息（09:00-18:00 → 9.00，与遗留口径一致）；任一小时刻空/非法→0；
--       late_minutes→late_minutes；early_leave_minutes→early_minutes（COALESCE 0）；
--       shift_id=经组迁移 marker 解析（group_id→hr_shift，组未迁则 NULL）；
--       原签到/签退时刻、原 in/out 状态、absent/complete_check/group_id→remark 留痕。
--     自然键：(user_id,work_date)（uk_hr_att_daily_user_date 部分唯一索引同键，库级兜底）。
--     孤儿/格式非法：跳过 + 计数（实测均 0）。
-- ----------------------------------------------------------------------------

DO $$
DECLARE
    v_base   bigint := 915001000000000000;
    v_limit  bigint := 915002000000000000;
    v_live   bigint;
    v_orphan bigint;
    v_bad    bigint;
    v_n      bigint;
BEGIN
    IF to_regclass('public.attendance_daily_summary') IS NULL THEN
        RAISE NOTICE '[B4-T3] daily：源表 attendance_daily_summary 不存在，整段跳过';
        RETURN;
    END IF;

    SELECT count(*) INTO v_live FROM attendance_daily_summary WHERE del_flag = '0';
    SELECT count(*) INTO v_orphan FROM attendance_daily_summary d
    WHERE d.del_flag = '0' AND NOT EXISTS (SELECT 1 FROM sys_user u WHERE u.user_id = d.user_id);
    SELECT count(*) INTO v_bad FROM attendance_daily_summary d
    WHERE d.del_flag = '0'
      AND (NOT (d.check_date ~ '^[1-9][0-9]{3}-[0-9]{2}-[0-9]{2}$')
        OR COALESCE(pg_temp.b4t3_date(d.check_date)::text, '') <> d.check_date);

    INSERT INTO hr_attendance_daily (id, user_id, work_date, shift_id, status, work_hours,
                                     late_minutes, early_minutes, remark,
                                     del_flag, tenant_id, revision, create_by, create_time)
    SELECT COALESCE((SELECT max(t.id) FROM hr_attendance_daily t
                     WHERE t.id >= v_base AND t.id < v_limit), v_base)
           + row_number() OVER (ORDER BY d.id),
           d.user_id,
           d.check_date::date,
           (SELECT s.id FROM hr_shift s
            WHERE s.del_flag = '0' AND d.group_id IS NOT NULL
              AND starts_with(s.remark, '存量迁移 attendance_group#' || d.group_id::text || ';')
            LIMIT 1),
           CASE WHEN d.absent = '1' THEN 'absent'
                WHEN d.check_in_status = '迟到' OR d.check_out_status = '迟到' THEN 'late'
                WHEN d.check_in_status = '早退' OR d.check_out_status = '早退' THEN 'early'
                WHEN d.complete_check = '0' THEN 'missing'
                ELSE 'normal' END,
           CASE WHEN NULLIF(btrim(d.check_in_time), '') ~ '^([01][0-9]|2[0-3]):[0-5][0-9]:[0-5][0-9]$'
                 AND NULLIF(btrim(d.check_out_time), '') ~ '^([01][0-9]|2[0-3]):[0-5][0-9]:[0-5][0-9]$'
                THEN GREATEST(0, round(extract(epoch FROM (d.check_out_time::time - d.check_in_time::time)) / 3600.0, 2))
                ELSE 0 END,
           COALESCE(d.late_minutes, 0),
           COALESCE(d.early_leave_minutes, 0),
           left('存量迁移 attendance_daily_summary#' || d.id::text
                || '; 原签到=' || COALESCE(NULLIF(btrim(d.check_in_time), ''), '-')
                || '; 原签退=' || COALESCE(NULLIF(btrim(d.check_out_time), ''), '-')
                || '; 原状态=' || COALESCE(d.check_in_status, '-') || '/' || COALESCE(d.check_out_status, '-')
                || '; absent=' || COALESCE(d.absent, '-')
                || '; complete_check=' || COALESCE(d.complete_check, '-')
                || '; group_id=' || COALESCE(d.group_id::text, '-'), 500),
           '0', d.tenant_id, 0, 'migration', NOW()
    FROM (SELECT DISTINCT ON (d.user_id, d.check_date) d.*
          FROM attendance_daily_summary d
          WHERE d.del_flag = '0'
            AND d.check_date ~ '^[1-9][0-9]{3}-[0-9]{2}-[0-9]{2}$'
            AND pg_temp.b4t3_date(d.check_date)::text = d.check_date
            AND EXISTS (SELECT 1 FROM sys_user u WHERE u.user_id = d.user_id)
          ORDER BY d.user_id, d.check_date, d.id) d
    WHERE NOT EXISTS (SELECT 1 FROM hr_attendance_daily t
                      WHERE t.user_id = d.user_id AND t.work_date = d.check_date::date);

    GET DIAGNOSTICS v_n = ROW_COUNT;
    RAISE NOTICE '[B4-T3] daily：源活行=% 孤儿跳过=% 格式跳过=% 本次插入=%', v_live, v_orphan, v_bad, v_n;
END $$;


-- ----------------------------------------------------------------------------
-- 四、oa_employee → sys_user_extension 缺口字段空补 + sys_user.employee_no 空补
--     + hr_education（实数据 0 行，幂等映射）
--     4a. extension 新建：user_id 无 extension 行时整行插入（DISTINCT ON user_id 取最新 id，
--         防源同人多行在同语句内双插）。列映射：birthday(date)→birth_date(timestamp)；
--         gender/marital_status 码值透传（EmployeeDTO：0未知1男2女 / 0未婚1已婚2离婚3丧偶；
--         目标列无枚举注释且 hr 投影无消费端，不做有损转码）；nation→nation；
--         native_place→native_place；id_card→id_card（源 varchar(20)→目标 varchar(18)，
--         超 18 位不落值不截断，计数留痕，原文在备份）；political_status→political；
--         entry_date→hire_date。
--     4b. extension 空补：已有行仅 COALESCE 填 NULL/空白列，已有值一律不覆盖；
--         WHERE 带缺口谓词——无缺口时零行更新（二遍真 no-op，不churn update_time）。
--         加固 M5（20261117-chenweihua）：加 EXISTS sys_user(del_flag='0') 守卫——
--         extension 属在世用户现态画像（异于历史事实数据直连口径），用户已删/残留
--         extension 行不空补，不 churn 其 update_time。
--     4c. employee_no：sys_user.employee_no NULL/空白且 oa_employee.no 非空时补（varchar(50)
--         等长直映）；已有工号不覆盖（_03 口径：工号真源在 sys_user，唯一性服务层管）。
--     4d. hr_education：education→degree（源为学历口径，源无学位列，remark 留痕）；
--         graduate_school→school；major→major；start/end 源无列 NULL。
--         自然键 (user_id,school,major,degree) IS NOT DISTINCT FROM（可空键防 NULL 重插）。
--     孤儿（user_id 空/不在 sys_user）：跳过 + 计数，绝不伪造。
--     源无列不映射：hr_work_exp 见段五（oa_employee_work）；phone/email/personnel_name/
--         login_name/department_id/post_name 等 sys_user 已有主列不覆盖（简报仅要求缺口空补）；
--         salary/avatar_url/on_job_status/user_type/user_role 等无对应缺口列，备份留痕。
-- ----------------------------------------------------------------------------

DO $$
DECLARE
    v_base_x bigint := 915004000000000000;
    v_lim_x  bigint := 915005000000000000;
    v_base_e bigint := 915005000000000000;
    v_lim_e  bigint := 915006000000000000;
    v_live   bigint;
    v_orphan bigint;
    v_idcard bigint;
    v_n      bigint;
    v_u      bigint;
    v_no     bigint;
    v_edu    bigint;
BEGIN
    IF to_regclass('public.oa_employee') IS NULL THEN
        RAISE NOTICE '[B4-T3] employee：源表 oa_employee 不存在，整段跳过';
        RETURN;
    END IF;

    SELECT count(*) INTO v_live FROM oa_employee WHERE del_flag = '0';
    SELECT count(*) INTO v_orphan FROM oa_employee e
    WHERE e.del_flag = '0'
      AND (e.user_id IS NULL OR NOT EXISTS (SELECT 1 FROM sys_user u WHERE u.user_id = e.user_id));
    SELECT count(*) INTO v_idcard FROM oa_employee e
    WHERE e.del_flag = '0' AND NULLIF(btrim(e.id_card), '') IS NOT NULL AND length(btrim(e.id_card)) > 18;

    -- 4a. extension 新建（同人取最新 id 一行）
    INSERT INTO sys_user_extension (id, user_id, birth_date, gender, nation, native_place, id_card,
                                    political, marital_status, hire_date,
                                    del_flag, tenant_id, create_by, create_time, remark)
    SELECT COALESCE((SELECT max(x.id) FROM sys_user_extension x
                     WHERE x.id >= v_base_x AND x.id < v_lim_x), v_base_x)
           + row_number() OVER (ORDER BY e.id),
           e.user_id, e.birthday::timestamp,
           NULLIF(btrim(e.gender), ''), NULLIF(btrim(e.nation), ''), NULLIF(btrim(e.native_place), ''),
           CASE WHEN length(btrim(e.id_card)) <= 18 THEN NULLIF(btrim(e.id_card), '') END,
           NULLIF(btrim(e.political_status), ''), NULLIF(btrim(e.marital_status), ''), e.entry_date,
           '0', e.tenant_id, 'migration', NOW(),
           left('存量迁移 oa_employee#' || e.id::text, 500)
    FROM (SELECT DISTINCT ON (e.user_id) e.* FROM oa_employee e
          WHERE e.del_flag = '0' AND e.user_id IS NOT NULL
            AND EXISTS (SELECT 1 FROM sys_user u WHERE u.user_id = e.user_id)
          ORDER BY e.user_id, e.id DESC) e
    WHERE NOT EXISTS (SELECT 1 FROM sys_user_extension x WHERE x.user_id = e.user_id);

    GET DIAGNOSTICS v_n = ROW_COUNT;

    -- 4b. extension 已有行缺口空补（COALESCE 不覆盖已有值；缺口谓词保证无缺口零更新）
    UPDATE sys_user_extension x
    SET birth_date     = COALESCE(x.birth_date, e.birthday::timestamp),
        gender         = COALESCE(NULLIF(btrim(x.gender), ''), NULLIF(btrim(e.gender), '')),
        nation         = COALESCE(NULLIF(btrim(x.nation), ''), NULLIF(btrim(e.nation), '')),
        native_place   = COALESCE(NULLIF(btrim(x.native_place), ''), NULLIF(btrim(e.native_place), '')),
        id_card        = COALESCE(NULLIF(btrim(x.id_card), ''),
                                  CASE WHEN length(btrim(e.id_card)) <= 18 THEN NULLIF(btrim(e.id_card), '') END),
        political      = COALESCE(NULLIF(btrim(x.political), ''), NULLIF(btrim(e.political_status), '')),
        marital_status = COALESCE(NULLIF(btrim(x.marital_status), ''), NULLIF(btrim(e.marital_status), '')),
        hire_date      = COALESCE(x.hire_date, e.entry_date),
        update_by      = 'migration',
        update_time    = NOW()
    FROM (SELECT DISTINCT ON (e.user_id) e.* FROM oa_employee e
          WHERE e.del_flag = '0' AND e.user_id IS NOT NULL
          ORDER BY e.user_id, e.id DESC) e
    WHERE e.user_id = x.user_id
      -- 加固 M5（20261117-chenweihua）：在世用户守卫，不补残留/已删用户的 extension
      AND EXISTS (SELECT 1 FROM sys_user u WHERE u.user_id = x.user_id AND u.del_flag = '0')
      AND ((x.birth_date IS NULL AND e.birthday IS NOT NULL)
        OR (NULLIF(btrim(x.gender), '') IS NULL AND NULLIF(btrim(e.gender), '') IS NOT NULL)
        OR (NULLIF(btrim(x.nation), '') IS NULL AND NULLIF(btrim(e.nation), '') IS NOT NULL)
        OR (NULLIF(btrim(x.native_place), '') IS NULL AND NULLIF(btrim(e.native_place), '') IS NOT NULL)
        OR (NULLIF(btrim(x.id_card), '') IS NULL AND NULLIF(btrim(e.id_card), '') IS NOT NULL AND length(btrim(e.id_card)) <= 18)
        OR (NULLIF(btrim(x.political), '') IS NULL AND NULLIF(btrim(e.political_status), '') IS NOT NULL)
        OR (NULLIF(btrim(x.marital_status), '') IS NULL AND NULLIF(btrim(e.marital_status), '') IS NOT NULL)
        OR (x.hire_date IS NULL AND e.entry_date IS NOT NULL));

    GET DIAGNOSTICS v_u = ROW_COUNT;

    -- 4c. sys_user.employee_no 空补（已有工号不覆盖）
    --     注意：sys_user.update_by 是 bigint（用户 id 语义，RuoYi-Plus 口径），与 hr 表
    --     varchar 登录账号不同——迁移无对应用户 id，不写 update_by（不伪造），仅 update_time。
    UPDATE sys_user u
    SET employee_no = btrim(e.no),
        update_time = NOW()
    FROM (SELECT DISTINCT ON (e.user_id) e.* FROM oa_employee e
          WHERE e.del_flag = '0' AND e.user_id IS NOT NULL AND NULLIF(btrim(e.no), '') IS NOT NULL
          ORDER BY e.user_id, e.id DESC) e
    WHERE e.user_id = u.user_id AND NULLIF(btrim(u.employee_no), '') IS NULL;

    GET DIAGNOSTICS v_no = ROW_COUNT;

    -- 4d. hr_education（学历/院校/专业任一非空才迁；自然键四元 IS NOT DISTINCT FROM）
    INSERT INTO hr_education (id, user_id, school, major, degree, start_date, end_date, remark,
                              del_flag, tenant_id, revision, create_by, create_time)
    SELECT COALESCE((SELECT max(ed.id) FROM hr_education ed
                     WHERE ed.id >= v_base_e AND ed.id < v_lim_e), v_base_e)
           + row_number() OVER (ORDER BY e.id),
           e.user_id,
           NULLIF(btrim(e.graduate_school), ''), NULLIF(btrim(e.major), ''), NULLIF(btrim(e.education), ''),
           NULL, NULL,
           left('存量迁移 oa_employee#' || e.id::text
                || '（education 为学历口径，源无学位列，落 degree 留痕；start/end 源无列）', 500),
           '0', e.tenant_id, 0, 'migration', NOW()
    FROM (SELECT DISTINCT ON (e.user_id) e.* FROM oa_employee e
          WHERE e.del_flag = '0' AND e.user_id IS NOT NULL
            AND EXISTS (SELECT 1 FROM sys_user u WHERE u.user_id = e.user_id)
            AND (NULLIF(btrim(e.education), '') IS NOT NULL
              OR NULLIF(btrim(e.graduate_school), '') IS NOT NULL
              OR NULLIF(btrim(e.major), '') IS NOT NULL)
          ORDER BY e.user_id, e.id DESC) e
    WHERE NOT EXISTS (SELECT 1 FROM hr_education ed
                      WHERE ed.user_id = e.user_id
                        AND ed.school IS NOT DISTINCT FROM NULLIF(btrim(e.graduate_school), '')
                        AND ed.major  IS NOT DISTINCT FROM NULLIF(btrim(e.major), '')
                        AND ed.degree IS NOT DISTINCT FROM NULLIF(btrim(e.education), ''));

    GET DIAGNOSTICS v_edu = ROW_COUNT;
    RAISE NOTICE '[B4-T3] employee：源活行=% 孤儿跳过=% id_card超18位不落值=% extension新建=% extension空补=% employee_no空补=% education插入=%',
        v_live, v_orphan, v_idcard, v_n, v_u, v_no, v_edu;
END $$;


-- ----------------------------------------------------------------------------
-- 五、oa_employee_work → hr_work_exp（实数据 0 行，幂等映射）
--     列映射：company_name→company；post_name→position；start_date/end_date/description 直映；
--       employee_id(varchar)→oa_employee.id::text→user_id；sort_order 无目标列忽略。
--     自然键：(user_id,company,start_date) IS NOT DISTINCT FROM。
--     孤儿（employee_id 不解析/用户不存在）：跳过 + 计数。
-- ----------------------------------------------------------------------------

DO $$
DECLARE
    v_base   bigint := 915006000000000000;
    v_limit  bigint := 915007000000000000;
    v_live   bigint;
    v_orphan bigint;
    v_n      bigint;
BEGIN
    IF to_regclass('public.oa_employee_work') IS NULL OR to_regclass('public.oa_employee') IS NULL THEN
        RAISE NOTICE '[B4-T3] work_exp：源表 oa_employee_work/oa_employee 不存在，整段跳过';
        RETURN;
    END IF;

    SELECT count(*) INTO v_live FROM oa_employee_work WHERE del_flag = '0';
    SELECT count(*) INTO v_orphan FROM oa_employee_work w
    WHERE w.del_flag = '0'
      AND NOT EXISTS (SELECT 1 FROM oa_employee e JOIN sys_user u ON u.user_id = e.user_id
                      WHERE e.id::text = w.employee_id AND e.del_flag = '0');

    INSERT INTO hr_work_exp (id, user_id, company, position, start_date, end_date, description, remark,
                             del_flag, tenant_id, revision, create_by, create_time)
    SELECT COALESCE((SELECT max(t.id) FROM hr_work_exp t
                     WHERE t.id >= v_base AND t.id < v_limit), v_base)
           + row_number() OVER (ORDER BY w.id),
           e.user_id, NULLIF(btrim(w.company_name), ''), NULLIF(btrim(w.post_name), ''),
           w.start_date, w.end_date, w.description,
           left('存量迁移 oa_employee_work#' || w.id::text || '; employee_id=' || w.employee_id, 500),
           '0', w.tenant_id, 0, 'migration', NOW()
    FROM (SELECT DISTINCT ON (e.user_id, w.company_name, w.start_date)
                 w.id, w.company_name, w.post_name, w.start_date, w.end_date, w.description,
                 w.tenant_id, w.employee_id, e.user_id
          FROM oa_employee_work w
          JOIN oa_employee e ON e.id::text = w.employee_id AND e.del_flag = '0'
          WHERE w.del_flag = '0'
            AND EXISTS (SELECT 1 FROM sys_user u WHERE u.user_id = e.user_id)
          ORDER BY e.user_id, w.company_name, w.start_date, w.id) w
    JOIN oa_employee e ON e.id::text = w.employee_id
    WHERE NOT EXISTS (SELECT 1 FROM hr_work_exp t
                      WHERE t.user_id = e.user_id
                        AND t.company IS NOT DISTINCT FROM NULLIF(btrim(w.company_name), '')
                        AND t.start_date IS NOT DISTINCT FROM w.start_date);

    GET DIAGNOSTICS v_n = ROW_COUNT;
    RAISE NOTICE '[B4-T3] work_exp：源活行=% 孤儿跳过=% 本次插入=%', v_live, v_orphan, v_n;
END $$;


-- ----------------------------------------------------------------------------
-- 六、hr_contract 双路映射（实数据 0 行，幂等映射）
--     A 路 oa_employee 合同属性列（简报列名 contract_start/contract_end/contract_type 实存于此）：
--       user_id 直连；contract_start→sign_date/start_date（源无独立签订日，以开始日代）；
--       contract_end→end_date；contract_type→type（中文枚举自由文本透传，目标 type 可空）；
--       contract_start 非空才迁。
--     B 路 oa_contract（商务合同表）：employee_id→oa_employee.id::text→user_id；
--       sign_date→sign_date/start_date；expire_date→end_date；type 无源列 NULL（不臆造）；
--       attachments 仅当为 JSON 数组文本（'[' 开头）时承源，否则 '[]' 且原文落 remark；
--       contract_no/title/amount/原 status 落 remark 留痕。
--     两路共享：sign_times=1；parent_id NULL；contract_status=CASE end_date<CURRENT_DATE
--       →'expired' ELSE 'active'（临期 expiring 是运营态，迁移不推导）；approval_status='effected'
--       （存量已履行合同视为已生效，枚举 draft/pending/approved/rejected/cancelled/effected）；
--       自然键 (user_id,start_date)，A 路先插优先，B 路同键跳过。
--     孤儿：跳过 + 计数（A 路 user_id 空/不存在；B 路 employee_id 不解析）。
--     B 路 sign_date IS NULL 无法构成自然键 (user_id,start_date)，跳过 + 计数
--       （20261117-chenweihua 加固 M2：照孤儿计数口径，不再静默丢弃，原文在备份）。
-- ----------------------------------------------------------------------------

DO $$
DECLARE
    v_base   bigint := 915007000000000000;
    v_limit  bigint := 915008000000000000;
    v_live_a bigint;
    v_live_b bigint;
    v_orph_a bigint;
    v_orph_b bigint;
    v_nosign_b bigint;
    v_na     bigint;
    v_nb     bigint;
BEGIN
    IF to_regclass('public.oa_employee') IS NULL THEN
        RAISE NOTICE '[B4-T3] contract：源表 oa_employee 不存在，整段跳过';
        RETURN;
    END IF;

    SELECT count(*) INTO v_live_a FROM oa_employee WHERE del_flag = '0' AND contract_start IS NOT NULL;
    SELECT count(*) INTO v_orph_a FROM oa_employee e
    WHERE e.del_flag = '0' AND e.contract_start IS NOT NULL
      AND (e.user_id IS NULL OR NOT EXISTS (SELECT 1 FROM sys_user u WHERE u.user_id = e.user_id));

    -- 6a. A 路：oa_employee 合同属性列
    INSERT INTO hr_contract (id, user_id, type, sign_date, start_date, end_date, sign_times, parent_id,
                             contract_status, attachments, approval_status, remark,
                             del_flag, tenant_id, revision, create_by, create_time)
    SELECT COALESCE((SELECT max(c.id) FROM hr_contract c
                     WHERE c.id >= v_base AND c.id < v_limit), v_base)
           + row_number() OVER (ORDER BY e.id),
           e.user_id, NULLIF(btrim(e.contract_type), ''), e.contract_start, e.contract_start, e.contract_end,
           1, NULL,
           CASE WHEN e.contract_end IS NOT NULL AND e.contract_end < CURRENT_DATE THEN 'expired' ELSE 'active' END,
           '[]', 'effected',
           left('存量迁移 oa_employee#' || e.id::text || ' 合同属性列(contract_start/end/type)；源无独立签订日，sign_date=start_date', 500),
           '0', e.tenant_id, 0, 'migration', NOW()
    FROM (SELECT DISTINCT ON (e.user_id, e.contract_start) e.* FROM oa_employee e
          WHERE e.del_flag = '0' AND e.contract_start IS NOT NULL AND e.user_id IS NOT NULL
            AND EXISTS (SELECT 1 FROM sys_user u WHERE u.user_id = e.user_id)
          ORDER BY e.user_id, e.contract_start, e.id DESC) e
    WHERE NOT EXISTS (SELECT 1 FROM hr_contract c
                      WHERE c.user_id = e.user_id AND c.start_date IS NOT DISTINCT FROM e.contract_start);

    GET DIAGNOSTICS v_na = ROW_COUNT;

    -- 6b. B 路：oa_contract 商务合同（employee_id 解析 user_id）
    IF to_regclass('public.oa_contract') IS NOT NULL THEN
        SELECT count(*) INTO v_live_b FROM oa_contract WHERE del_flag = 0;
        SELECT count(*) INTO v_orph_b FROM oa_contract ct
        WHERE ct.del_flag = 0
          AND NOT EXISTS (SELECT 1 FROM oa_employee e JOIN sys_user u ON u.user_id = e.user_id
                          WHERE e.id::text = ct.employee_id AND e.del_flag = '0');
        -- 加固 M2（20261117-chenweihua）：无签订日行无法构成自然键，跳过计数（照孤儿口径）
        SELECT count(*) INTO v_nosign_b FROM oa_contract WHERE del_flag = 0 AND sign_date IS NULL;

        INSERT INTO hr_contract (id, user_id, type, sign_date, start_date, end_date, sign_times, parent_id,
                                 contract_status, attachments, approval_status, remark,
                                 del_flag, tenant_id, revision, create_by, create_time)
        SELECT COALESCE((SELECT max(c.id) FROM hr_contract c
                         WHERE c.id >= v_base AND c.id < v_limit), v_base)
               + row_number() OVER (ORDER BY j.ct_id),
               j.user_id, NULL, j.sign_date::date, j.sign_date::date, j.expire_date::date,
               1, NULL,
               CASE WHEN j.expire_date IS NOT NULL AND j.expire_date::date < CURRENT_DATE THEN 'expired' ELSE 'active' END,
               CASE WHEN left(btrim(j.attachments), 1) = '[' THEN j.attachments ELSE '[]' END,
               'effected',
               left('存量迁移 oa_contract#' || j.ct_id::text
                    || '; no=' || COALESCE(j.contract_no, '-')
                    || '; title=' || j.title
                    || '; amount=' || COALESCE(j.amount::text, '-')
                    || '; 原status=' || COALESCE(j.status, '-')
                    || '; employee_id=' || COALESCE(j.employee_id, '-')
                    || CASE WHEN j.attachments IS NOT NULL AND left(btrim(j.attachments), 1) <> '['
                            THEN '; 原附件(非JSON)=' || j.attachments ELSE '' END, 500),
               '0', j.tenant_id, 0, 'migration', NOW()
        FROM (SELECT DISTINCT ON (e.user_id, ct.sign_date::date)
                     ct.id AS ct_id, ct.contract_no, ct.title, ct.amount, ct.status, ct.employee_id,
                     ct.sign_date, ct.expire_date, ct.attachments, ct.tenant_id, e.user_id
              FROM oa_contract ct
              JOIN oa_employee e ON e.id::text = ct.employee_id AND e.del_flag = '0'
              WHERE ct.del_flag = 0 AND ct.sign_date IS NOT NULL
                AND EXISTS (SELECT 1 FROM sys_user u WHERE u.user_id = e.user_id)
              ORDER BY e.user_id, ct.sign_date::date, ct.id) j
        WHERE NOT EXISTS (SELECT 1 FROM hr_contract c
                          WHERE c.user_id = j.user_id AND c.start_date IS NOT DISTINCT FROM j.sign_date::date);

        GET DIAGNOSTICS v_nb = ROW_COUNT;
    ELSE
        v_live_b := 0; v_orph_b := 0; v_nosign_b := 0; v_nb := 0;
    END IF;

    RAISE NOTICE '[B4-T3] contract：A路源活行=% A路孤儿跳过=% A路插入=% / B路源活行=% B路孤儿跳过=% B路无签订日跳过=% B路插入=%',
        v_live_a, v_orph_a, v_na, v_live_b, v_orph_b, v_nosign_b, v_nb;
END $$;


-- ----------------------------------------------------------------------------
-- 七、oa_wage_item（join oa_wage 取批次月份）→ hr_salary_history（实数据 0 行，幂等映射）
--     oa_wage 批次头无 user_id，不独立映射（见头注释偏差 3）。
--     列映射：employee_id→oa_employee.id::text→user_id；
--       effect_date=COALESCE(w.wage_month, make_date(wi.year,wi.month,1))（year/month 越界守卫，
--       两者皆空则 effect_date NULL，列可空）；salary=COALESCE(real_pay,net_pay,0)（实发优先）；
--       source_doc='存量迁移'（简报口径）；wage_no/title/net_pay/月份落 remark。
--     防重键（20261117-chenweihua 加固 I1）：source_doc='存量迁移' + remark 溯源锚前缀
--       '存量迁移 oa_wage_item#<id>;'（照段二 shift marker 同款模式，';' 终结符防 #1 误配 #10）。
--       解耦可变载荷：net_pay/wage_no/title/effect_date/user_id 均可变，完整 remark 等值
--       会在源修正后重跑双插；wi_id 全局唯一，锚前缀即迁移身份，同人同月多批次不互斥保留。
--     孤儿（employee_id 不解析/用户不存在）：跳过 + 计数。
-- ----------------------------------------------------------------------------

DO $$
DECLARE
    v_base   bigint := 915008000000000000;
    v_limit  bigint := 915009000000000000;
    v_live   bigint;
    v_orphan bigint;
    v_n      bigint;
BEGIN
    IF to_regclass('public.oa_wage_item') IS NULL OR to_regclass('public.oa_employee') IS NULL
       OR to_regclass('public.oa_wage') IS NULL THEN
        RAISE NOTICE '[B4-T3] salary_history：源表 oa_wage_item/oa_employee/oa_wage 不存在，整段跳过';
        RETURN;
    END IF;

    SELECT count(*) INTO v_live FROM oa_wage_item WHERE del_flag = '0';
    SELECT count(*) INTO v_orphan FROM oa_wage_item wi
    WHERE wi.del_flag = '0'
      AND NOT EXISTS (SELECT 1 FROM oa_employee e JOIN sys_user u ON u.user_id = e.user_id
                      WHERE e.id::text = wi.employee_id AND e.del_flag = '0');

    INSERT INTO hr_salary_history (id, user_id, effect_date, salary, source_doc, remark,
                                   del_flag, tenant_id, revision, create_by, create_time)
    SELECT COALESCE((SELECT max(h.id) FROM hr_salary_history h
                     WHERE h.id >= v_base AND h.id < v_limit), v_base)
           + row_number() OVER (ORDER BY j.wi_id),
           j.user_id, j.effect_date, j.salary, '存量迁移',
           left('存量迁移 oa_wage_item#' || j.wi_id::text
                || '; wage_no=' || COALESCE(j.wage_no, '-')
                || '; title=' || COALESCE(j.wage_title, '-')
                || '; 月份=' || COALESCE(to_char(j.effect_date, 'YYYY-MM'), '-')
                || '; net_pay=' || COALESCE(j.net_pay::text, '-')
                || '; salary 口径=COALESCE(real_pay,net_pay,0) 实发优先', 500),
           '0', j.tenant_id, 0, 'migration', NOW()
    FROM (SELECT wi.id AS wi_id, e.user_id, wi.tenant_id, wi.net_pay,
                 COALESCE(w.wage_month,
                          CASE WHEN wi.year BETWEEN 1 AND 2999 AND wi.month BETWEEN 1 AND 12
                               THEN make_date(wi.year, wi.month, 1) END) AS effect_date,
                 COALESCE(wi.real_pay, wi.net_pay, 0) AS salary,
                 w.wage_no, w.title AS wage_title
          FROM oa_wage_item wi
          JOIN oa_employee e ON e.id::text = wi.employee_id AND e.del_flag = '0'
          LEFT JOIN oa_wage w ON w.id::text = wi.wage_id
          WHERE wi.del_flag = '0'
            AND EXISTS (SELECT 1 FROM sys_user u WHERE u.user_id = e.user_id)) j
    WHERE NOT EXISTS (SELECT 1 FROM hr_salary_history h
                      WHERE h.source_doc = '存量迁移'
                        AND starts_with(h.remark, '存量迁移 oa_wage_item#' || j.wi_id::text || ';'));

    GET DIAGNOSTICS v_n = ROW_COUNT;
    RAISE NOTICE '[B4-T3] salary_history：源活行=% 孤儿跳过=% 本次插入=%', v_live, v_orphan, v_n;
END $$;


-- ----------------------------------------------------------------------------
-- 八、oa_wage_item 宽表列目录 → hr_salary_structure + hr_salary_item（实数据 0 行）
--     仅当源表有活行时守卫创建（空表不产出任何模板行，hr_salary_structure/item 保持 0）。
--     hr_salary_item 是结构模板行项目（structure_id NOT NULL，amount 为结构默认金额，_08 口径），
--     人均实际金额不入模板（落 hr_salary_history + 备份表，见头注释偏差 4）。
--     18 项目录（kind/taxable/social_base 按 _08 注释口径）：
--       earning：base_pay 基本工资(social_base=true) / merit_pay 绩效工资 / bonus 奖金 /
--         overtime_pay 加班费 / meal_allowance 餐饮补贴 / traffic_allowance 交通补贴 /
--         communication_allowance 通讯补贴 / position_allowance 岗位补贴 /
--         full_attendance_allowance 全勤奖 / other_allowance 其他补贴（taxable 均 true）
--       deduction：late_deduction 迟到扣款 / absence_deduction 缺勤扣款 / punishment 违纪处罚 /
--         absence_deduct 旷工扣款 / other_deduction 其他扣款（taxable true）/
--         social_security 社保扣款 / provident_fund 公积金扣款 / individual_tax 个税扣款
--         （taxable false，_08「社保扣款/个税扣款 false」）
--       attendance_days（数量）/net_pay/real_pay（合计）非薪资项不入目录。
--     自然键：structure 固定 id 915009000000000001；item (structure_id,name)，
--       id=915010000000000000+目录序（固定目录，重跑 NOT EXISTS 跳过）。
--     item_ids 为 structure_id 真源的契约投影（_08 注释），按当前行项目重算聚合，
--       IS DISTINCT FROM 守卫防重跑 churn。JSON 字符串元素（契约 itemIds: string[]）。
-- ----------------------------------------------------------------------------

DO $$
DECLARE
    v_struct bigint := 915009000000000001;
    v_item   bigint := 915010000000000000;
    v_n      bigint;
    v_ids    text;
BEGIN
    IF to_regclass('public.oa_wage_item') IS NULL THEN
        RAISE NOTICE '[B4-T3] salary_item：源表 oa_wage_item 不存在，整段跳过';
        RETURN;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM oa_wage_item WHERE del_flag = '0') THEN
        RAISE NOTICE '[B4-T3] salary_item：源表 0 活行，目录守卫不产出模板行（幂等空映射）';
        RETURN;
    END IF;

    INSERT INTO hr_salary_structure (id, name, scope, item_ids, remark,
                                     del_flag, tenant_id, revision, create_by, create_time)
    SELECT v_struct, '存量迁移工资结构', '遗留 oa_wage_item 宽表列目录映射', '[]',
           '存量迁移：oa_wage_item 18 个增减项列的目录定义；人均实际金额见 hr_salary_history(source_doc=存量迁移) 与 hr_mig_bak_wage_item',
           '0', '000000', 0, 'migration', NOW()
    WHERE NOT EXISTS (SELECT 1 FROM hr_salary_structure s WHERE s.id = v_struct);

    INSERT INTO hr_salary_item (id, structure_id, name, kind, taxable, social_base, formula, amount, remark,
                                del_flag, tenant_id, revision, create_by, create_time)
    SELECT v_item + t.ord, v_struct, t.name, t.kind, t.taxable, t.social_base, '', 0,
           '存量迁移列映射 oa_wage_item.' || t.col || '（模板默认金额 0，人均实际以定薪/核算为准）',
           '0', '000000', 0, 'migration', NOW()
    FROM (VALUES
        (1,  'base_pay',                  '基本工资',   'earning',   true,  true),
        (2,  'merit_pay',                 '绩效工资',   'earning',   true,  false),
        (3,  'bonus',                     '奖金',       'earning',   true,  false),
        (4,  'overtime_pay',              '加班费',     'earning',   true,  false),
        (5,  'meal_allowance',            '餐饮补贴',   'earning',   true,  false),
        (6,  'traffic_allowance',         '交通补贴',   'earning',   true,  false),
        (7,  'communication_allowance',   '通讯补贴',   'earning',   true,  false),
        (8,  'position_allowance',        '岗位补贴',   'earning',   true,  false),
        (9,  'full_attendance_allowance', '全勤奖',     'earning',   true,  false),
        (10, 'other_allowance',           '其他补贴',   'earning',   true,  false),
        (11, 'late_deduction',            '迟到扣款',   'deduction', true,  false),
        (12, 'absence_deduction',         '缺勤扣款',   'deduction', true,  false),
        (13, 'punishment',                '违纪处罚',   'deduction', true,  false),
        (14, 'absence_deduct',            '旷工扣款',   'deduction', true,  false),
        (15, 'other_deduction',           '其他扣款',   'deduction', true,  false),
        (16, 'social_security',           '社保扣款',   'deduction', false, false),
        (17, 'provident_fund',            '公积金扣款', 'deduction', false, false),
        (18, 'individual_tax',            '个税扣款',   'deduction', false, false)
    ) AS t(ord, col, name, kind, taxable, social_base)
    WHERE NOT EXISTS (SELECT 1 FROM hr_salary_item i
                      WHERE i.structure_id = v_struct AND i.name = t.name);

    GET DIAGNOSTICS v_n = ROW_COUNT;

    SELECT '[' || string_agg('"' || i.id::text || '"', ',' ORDER BY i.id) || ']'
    INTO v_ids
    FROM hr_salary_item i WHERE i.structure_id = v_struct AND i.del_flag = '0';

    UPDATE hr_salary_structure s
    SET item_ids = COALESCE(v_ids, '[]'), update_by = 'migration', update_time = NOW()
    WHERE s.id = v_struct AND s.item_ids IS DISTINCT FROM COALESCE(v_ids, '[]');

    RAISE NOTICE '[B4-T3] salary_item：目录插入=%（structure id=%，item_ids 投影已同步）', v_n, v_struct;
END $$;


-- ----------------------------------------------------------------------------
-- 九、汇总对账（RAISE NOTICE，psql/Flyway 日志可见）
--     迁移行=保留号段内行；备份行=快照全量（含逻辑删）。
--     动态 SQL 逐表计数：源表缺失环境下备份表未建，to_regclass 守卫跳过（静态 SQL
--     会在计划期因缺表报错，故 EXECUTE）。
-- ----------------------------------------------------------------------------

DO $$
DECLARE
    r record;
    v_migrated bigint;
    v_bak      bigint;
BEGIN
    FOR r IN
        SELECT * FROM (VALUES
            ('hr_punch_record',     915000000000000000, 915001000000000000, 'hr_mig_bak_checkin'),
            ('hr_attendance_daily', 915001000000000000, 915002000000000000, 'hr_mig_bak_daily'),
            ('hr_attendance_group', 915002000000000000, 915003000000000000, 'hr_mig_bak_group'),
            ('hr_shift',            915003000000000000, 915004000000000000, 'hr_mig_bak_group'),
            ('sys_user_extension',  915004000000000000, 915005000000000000, 'hr_mig_bak_employee'),
            ('hr_education',        915005000000000000, 915006000000000000, 'hr_mig_bak_employee'),
            ('hr_work_exp',         915006000000000000, 915007000000000000, 'hr_mig_bak_employee_work'),
            ('hr_contract',         915007000000000000, 915008000000000000, 'hr_mig_bak_contract'),
            ('hr_salary_history',   915008000000000000, 915009000000000000, 'hr_mig_bak_wage_item'),
            -- 加固 M4（20261117-chenweihua）：固定 id 915009000000000001 结构行纳入对账（915009 槽位）
            ('hr_salary_structure', 915009000000000000, 915010000000000000, 'hr_mig_bak_wage_item'),
            ('hr_salary_item',      915010000000000000, 915011000000000000, 'hr_mig_bak_wage_item')
        ) AS t(tbl, lo, hi, bak)
    LOOP
        EXECUTE format('SELECT count(*) FROM %I WHERE id >= %s AND id < %s', r.tbl, r.lo, r.hi)
        INTO v_migrated;
        IF to_regclass('public.' || r.bak) IS NOT NULL THEN
            EXECUTE format('SELECT count(*) FROM %I', r.bak) INTO v_bak;
        ELSE
            v_bak := 0;
        END IF;
        RAISE NOTICE '[B4-T3] 对账 %：迁移行=% 备份源行=%', r.tbl, v_migrated, v_bak;
    END LOOP;
    RAISE NOTICE '[B4-T3] 存量迁移完成（源表只读未改动；孤儿/格式非法行跳过见各段计数；重跑幂等）';
END $$;
