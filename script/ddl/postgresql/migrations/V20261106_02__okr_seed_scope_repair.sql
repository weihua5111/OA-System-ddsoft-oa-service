-- ============================================================================
-- 20261106-chenweihua：OKR 联调种子的部门/负责人重指向
--
-- 问题：
--   V20261104_09__okr_seed_data.sql 用的是「假想组织架构」——
--   dept_id 10/20/30、owner_id 1001~1032 在本库 sys_dept / sys_user 里一条都不存在
--   （实测真实部门 100~109 + 两个雪花部门；真实用户 1 admin / 3 张三 / 4 李四 / 2054014278260736002 王五）。
--
-- 后果（不是「不好看」，是「看不到」）：
--   ①DEPT 数据档位按 dept_id in (可见部门) 收窄，种子行的部门是野值 ⇒
--     普通用户登录后 OKR 列表全空，联调时会被误判成「接口没数据」；
--   ②SELF 档位（我的目标 / 我的待办）按 owner_id = 当前用户过滤 ⇒ 同样全空；
--   ③负责人列走 USER_ID_TO_NICKNAME 翻译，野 id 翻不出名字 ⇒ 页面 ownerName 全空。
--
-- 处置口径：
--   按「种子里的一组 = 真实世界的一个部门 + 该部门能看到它的人」重指向，
--   并刻意让三组落在不同子树，使 DEPT 档位的边界在联调时是<b>可验证</b>的：
--     1001 公司级营收      → 1   admin / dept 100 集团       （超管，全量视角）
--     1002 公司级产品      → 1   admin / dept 100 集团
--     1003 公司级人效      → 2054014278260736002 王五 / dept 100 集团（集团部门 ⇒ 下钻全公司）
--     1011 销售部 / 1012 市场部 → 3 张三 / dept 104 市场部门（深圳，张三在 101，可见 104）
--     1021 研发部          → 1   admin / dept 103 研发部门（admin 本人就在 103）
--     1031 运营部          → 3   张三  / dept 107 运维部门
--     1032 人力部          → 4   李四  / dept 109 财务部门（长沙分支子树，验证跨分公司不可见）
--   周期行 dept_id 由 NULL 补成 100：周期查询本身不按部门收窄（CycleApplicationService
--   无 scope），但留 NULL 会让任何后续按部门聚合的统计出现「无归属」桶。
--
-- 规范符合性（§2.4）：
--   幂等（只认野值 owner_id，重放自然 0 行）、事务包裹、
--   改动前落备份表 xxx_bak_20261106_02、结尾 DO $$ 守卫发现野值直接 RAISE EXCEPTION 回滚。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- 1. 备份：仅备份本次会被改到的行（表本身不动，改的是行内容）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_okr_cycle_bak_20261106_02 AS
SELECT * FROM fe_okr_cycle WHERE id = 1900000000000000001;

CREATE TABLE IF NOT EXISTS fe_okr_objective_bak_20261106_02 AS
SELECT * FROM fe_okr_objective
WHERE owner_id BETWEEN 1001 AND 1032 OR dept_id IN (10, 20, 30);

CREATE TABLE IF NOT EXISTS fe_okr_key_result_bak_20261106_02 AS
SELECT * FROM fe_okr_key_result
WHERE owner_id BETWEEN 1001 AND 1032 OR dept_id IN (10, 20, 30);

CREATE TABLE IF NOT EXISTS fe_okr_checkin_bak_20261106_02 AS
SELECT * FROM fe_okr_checkin
WHERE owner_id BETWEEN 1001 AND 1032 OR dept_id IN (10, 20, 30);

-- ----------------------------------------------------------------------------
-- 2. 映射表（唯一口径来源，三张业务表共用，避免逐表手写 UPDATE 写歪）
-- ----------------------------------------------------------------------------
CREATE TEMP TABLE tmp_okr_owner_map ON COMMIT DROP AS
SELECT *
FROM (VALUES
          -- 旧 owner, 新 owner, 新 dept
          (1001::bigint, 1::bigint, 100::bigint),
          (1002::bigint, 1::bigint, 100::bigint),
          (1003::bigint, 2054014278260736002::bigint, 100::bigint),
          (1011::bigint, 3::bigint, 104::bigint),
          (1012::bigint, 3::bigint, 104::bigint),
          (1021::bigint, 1::bigint, 103::bigint),
          (1031::bigint, 3::bigint, 107::bigint),
          (1032::bigint, 4::bigint, 109::bigint)
     ) AS m(old_owner_id, new_owner_id, new_dept_id);

UPDATE fe_okr_objective o
SET owner_id = m.new_owner_id,
    dept_id  = m.new_dept_id,
    update_by = 1,
    update_time = NOW()
FROM tmp_okr_owner_map m
WHERE o.owner_id = m.old_owner_id;

UPDATE fe_okr_key_result k
SET owner_id = m.new_owner_id,
    dept_id  = m.new_dept_id,
    update_by = 1,
    update_time = NOW()
FROM tmp_okr_owner_map m
WHERE k.owner_id = m.old_owner_id;

UPDATE fe_okr_checkin c
SET owner_id = m.new_owner_id,
    dept_id  = m.new_dept_id,
    update_by = 1,
    update_time = NOW()
FROM tmp_okr_owner_map m
WHERE c.owner_id = m.old_owner_id;

UPDATE fe_okr_cycle
SET dept_id = 100,
    update_by = 1,
    update_time = NOW()
WHERE id = 1900000000000000001
  AND dept_id IS NULL;

-- ----------------------------------------------------------------------------
-- 3. 守卫：本次负责的种子 id 段（1900000000000000xxx）改完之后不允许再有
--    「野部门 / 野负责人」。只扫种子段而不扫全表，是因为真实业务行由应用层
--    （LoginHelper 写入的 dept/owner）产生，其历史脏数据不该让本迁移整体失败；
--    但种子行是本次改动唯一负责的对象，脏了就宁可回滚也不要留一份
--    「列表为空但没人知道为什么」的数据。
-- ----------------------------------------------------------------------------
DO
$$
    DECLARE
        v_bad int;
    BEGIN
        SELECT count(*)
        INTO v_bad
        FROM (SELECT o.dept_id, o.owner_id, FALSE AS owner_optional
              FROM fe_okr_objective o
              WHERE o.id BETWEEN 1900000000000000000 AND 1900000000000999999
              UNION ALL
              SELECT k.dept_id, k.owner_id, FALSE
              FROM fe_okr_key_result k
              WHERE k.id BETWEEN 1900000000000000000 AND 1900000000000999999
              UNION ALL
              SELECT c.dept_id, c.owner_id, FALSE
              FROM fe_okr_checkin c
              WHERE c.id BETWEEN 1900000000000000000 AND 1900000000000999999
              UNION ALL
              -- 周期没有负责人字段，只校验部门
              SELECT y.dept_id, NULL::bigint, TRUE
              FROM fe_okr_cycle y
              WHERE y.id BETWEEN 1900000000000000000 AND 1900000000000999999) rows
        WHERE (rows.dept_id IS NOT NULL AND
               NOT EXISTS (SELECT 1 FROM sys_dept d WHERE d.dept_id = rows.dept_id AND d.del_flag = '0'))
           OR (NOT rows.owner_optional AND
               NOT EXISTS (SELECT 1 FROM sys_user u WHERE u.user_id = rows.owner_id AND u.del_flag = '0'));

        IF v_bad > 0 THEN
            RAISE EXCEPTION 'OKR 种子数据仍存在不存在的部门/负责人引用共 % 行，迁移回滚', v_bad;
        END IF;
    END
$$;

COMMIT;
