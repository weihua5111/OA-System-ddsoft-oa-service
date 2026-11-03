-- =============================================================================
-- 考勤模块 · 种子数据：让 CRM「考勤统计」页有真实可看的数据（BP-05b）
-- 20261031-chenweihua
--
-- 背景（BP-05b）：
--   CRM 的「考勤统计」页要画「人 × 当月每一天」的色点宽表 + 每人的考勤汇总面板，
--   事实源是宿主考勤模块的 attendance_checkin_record / attendance_daily_summary。
--   但这两张表**以及它们依赖的地点、考勤组、考勤规则表，全部是 0 行** ——
--   宿主考勤模块从来没有人真正用过。
--   端点补齐之后没有数据，页面照样是一片「—」，看不出端点对不对。
--
-- 本次造的数据覆盖以下场景，让页面上能看出差异（而不是一片全绿）：
--   · 正常打卡（绝大多数）
--   · 迟到 / 早退 / 缺卡：每个人落在**不同的日子**上（公式里带 user_id，
--     否则四个人的工作日完全一致 ⇒ seq 完全一致 ⇒ 三个人同一天迟到，看不出差别）
--   · 缺卡：缺卡日**不生成任何打卡记录**，只在日汇总里记 absent='1'。
--     这样「这天没有打卡记录」与「这天有记录但状态异常」在数据上就是两回事，
--     统计口径里的「按天去重」也才有意义。
--   · 一天里上班与下班是**两条独立记录**（宿主 checkIn / checkOut 的既有语义），
--     所以迟到只挂在上班那条、早退只挂在下班那条。
--   · 周末与本月尚未到来的日期不生成任何记录 ⇒ 页面上那天没有色点，而不是补一个空点。
--
-- 日期范围：当前月 1 号到昨天的工作日（周一至周五），不含周末。
--   用相对当前月的日期而不是写死某个月，是为了让「页面默认展示当前月」时永远有数据；
--   已经过去的月份一旦翻页就没有数据 —— 这是事实，不是补造。
--
-- 幂等：地点/组/规则用固定 id + NOT EXISTS 判据；
--       打卡记录按 (user_id, 日期, 上下班类型) 判重，日汇总按 (user_id, 日期) 判重，
--       重复执行结果一致。
-- =============================================================================

-- ---------------------------------------------------------------------------
-- 1) 考勤地点（打卡记录要挂在地点上）
-- ---------------------------------------------------------------------------
INSERT INTO attendance_location (id, loc_name, address, longitude, latitude, check_radius, allow_outside, create_by, create_time, del_flag, remark, tenant_id)
SELECT * FROM (VALUES
 (9001000000000001::bigint,'公司总部','广东省广州市天河区',113.264385,23.129112,200,'0','1',NOW(),'0','BP-05b 考勤统计种子','000000')
) AS t(id,loc_name,address,longitude,latitude,check_radius,allow_outside,create_by,create_time,del_flag,remark,tenant_id)
WHERE NOT EXISTS (SELECT 1 FROM attendance_location l WHERE l.id = t.id);

-- ---------------------------------------------------------------------------
-- 2) 考勤组与考勤规则（打卡记录要挂在组与规则上）
-- ---------------------------------------------------------------------------
INSERT INTO attendance_group (id, group_name, uuid, start_time, end_time, enable, create_by, create_time, del_flag, tenant_id)
SELECT * FROM (VALUES
 (9001000000000001::bigint,'标准班','b7f3c1a94d2e80657f1c3a9b60d45e28','09:00:00','18:00:00','1','1',NOW(),'0','000000')
) AS t(id,group_name,uuid,start_time,end_time,enable,create_by,create_time,del_flag,tenant_id)
WHERE NOT EXISTS (SELECT 1 FROM attendance_group g WHERE g.id = t.id);

INSERT INTO attendance_rule (id, rule_name, work_start_time, work_end_time, late_allow_minutes, early_leave_allow_minutes, enable, group_id, create_by, create_time, del_flag, remark, tenant_id)
SELECT * FROM (VALUES
 (9001000000000001::bigint,'标准班规则','09:00:00','18:00:00',0,0,'1',9001000000000001::bigint,'1',NOW(),'0','BP-05b 考勤统计种子','000000')
) AS t(id,rule_name,work_start_time,work_end_time,late_allow_minutes,early_leave_allow_minutes,enable,group_id,create_by,create_time,del_flag,remark,tenant_id)
WHERE NOT EXISTS (SELECT 1 FROM attendance_rule r WHERE r.id = t.id);

-- ---------------------------------------------------------------------------
-- 3) 打卡记录（每人每天上下班各一条；缺卡日整天不生成记录）
--
--    注意 ROW_NUMBER 必须在「人与日期」这一层算完，再 CROSS JOIN 上下班槽位 ——
--    若把槽位一起放进窗口函数的分区里，同一天的上班与下班会拿到相邻的两个 seq，
--    于是「这一格命中缺卡、那一格没命中」，缺卡就变成了半天缺卡。
-- ---------------------------------------------------------------------------
INSERT INTO attendance_checkin_record (
  id, location_id, rule_id, group_id, user_id, user_name, dept_id, dept_name,
  check_in_date, check_in_time, check_in_type, check_in_type_name, status, shift_name,
  abnormal_minutes, device, device_name, ip_address, actual_address,
  actual_longitude, actual_latitude, create_by, create_time, update_by, update_time, del_flag, remark, tenant_id)
SELECT 9002000000000000::bigint + ROW_NUMBER() OVER (ORDER BY p.user_id, p.day, p.slot)::bigint AS id,
       9001000000000001::bigint, 9001000000000001::bigint, 9001000000000001::bigint,
       p.user_id, p.user_name, p.dept_id, p.dept_name,
       to_char(p.day, 'YYYY-MM-DD'),
       CASE WHEN p.slot = 1 THEN
              CASE WHEN p.late THEN '09:12:00' ELSE '09:00:00' END
            ELSE
              CASE WHEN p.early THEN '17:44:00' ELSE '18:00:00' END
       END,
       CASE WHEN p.slot = 1 THEN '1' ELSE '2' END,
       CASE WHEN p.slot = 1 THEN '上班打卡' ELSE '下班打卡' END,
       CASE WHEN p.slot = 1 THEN
              CASE WHEN p.late THEN '迟到' ELSE '正常' END
            ELSE
              CASE WHEN p.early THEN '早退' ELSE '正常' END
       END,
       '标准班',
       CASE WHEN p.slot = 1 AND p.late THEN 12 WHEN p.slot = 2 AND p.early THEN 16 ELSE 0 END,
       '1', 'PC', '127.0.0.1', '广东省广州市天河区',
       113.264385, 23.129112,
       '1', NOW(), '1', NOW(), '0', 'BP-05b 考勤统计种子', '000000'
FROM (
  SELECT b.user_id, b.user_name, b.dept_id, b.dept_name, b.day, b.late, b.early, b.absent, s.slot
  FROM (
    SELECT e.user_id, e.user_name, e.dept_id, e.dept_name, d.day,
           ROW_NUMBER() OVER (PARTITION BY e.user_id ORDER BY d.day) AS seq,
           (ROW_NUMBER() OVER (PARTITION BY e.user_id ORDER BY d.day) + e.user_id) % 7 = 0 AS late,
           (ROW_NUMBER() OVER (PARTITION BY e.user_id ORDER BY d.day) + e.user_id + 3) % 9 = 0 AS early,
           (ROW_NUMBER() OVER (PARTITION BY e.user_id ORDER BY d.day) + e.user_id + 5) % 13 = 0 AS absent
    FROM (
      SELECT * FROM (VALUES
        (1::bigint,'疯狂的狮子Li',103::bigint,'研发部门'),
        (3::bigint,'张三',101::bigint,'广东XX科技集团有限公司深圳分公司'),
        (4::bigint,'李四',102::bigint,'广东XX科技集团有限公司长沙分公司'),
        (2054014278260736002::bigint,'王五',100::bigint,'广东XX科技集团有限公司')
      ) AS t(user_id,user_name,dept_id,dept_name)
    ) e
    CROSS JOIN (
      SELECT d::date AS day
      FROM generate_series(date_trunc('month', CURRENT_DATE)::date, CURRENT_DATE - 1, '1 day'::interval) d
      WHERE EXTRACT(ISODOW FROM d) BETWEEN 1 AND 5
    ) d
  ) b
  CROSS JOIN (SELECT 1 AS slot UNION ALL SELECT 2) s
) p
WHERE NOT p.absent
  AND NOT EXISTS (
    SELECT 1 FROM attendance_checkin_record c
    WHERE c.user_id = p.user_id
      AND c.check_in_date = to_char(p.day, 'YYYY-MM-DD')
      AND c.check_in_type = CASE WHEN p.slot = 1 THEN '1' ELSE '2' END
      AND c.del_flag = '0'
  );

-- ---------------------------------------------------------------------------
-- 4) 每日考勤汇总（缺卡日也有行，absent='1'）
--
--    缺卡日的迟到 / 早退分钟一律记 0 —— 缺卡的人根本没打卡，
--    说TA「迟到了 12 分钟」是自相矛盾的（那 12 分钟是打卡记录里的，没有记录就没有分钟）。
-- ---------------------------------------------------------------------------
INSERT INTO attendance_daily_summary (
  id, user_id, check_date, check_in_time, check_out_time, check_in_status, check_out_status,
  location_id, group_id, absent, late_minutes, early_leave_minutes, complete_check,
  create_by, create_time, update_by, update_time, del_flag, tenant_id)
SELECT 9003000000000000::bigint + ROW_NUMBER() OVER (ORDER BY p.user_id, p.day)::bigint AS id,
       p.user_id,
       to_char(p.day, 'YYYY-MM-DD'),
       CASE WHEN p.absent THEN NULL ELSE CASE WHEN p.late THEN '09:12:00' ELSE '09:00:00' END END,
       CASE WHEN p.absent THEN NULL ELSE CASE WHEN p.early THEN '17:44:00' ELSE '18:00:00' END END,
       CASE WHEN p.absent THEN NULL ELSE CASE WHEN p.late THEN '迟到' ELSE '正常' END END,
       CASE WHEN p.absent THEN NULL ELSE CASE WHEN p.early THEN '早退' ELSE '正常' END END,
       9001000000000001::bigint, 9001000000000001::bigint,
       CASE WHEN p.absent THEN '1' ELSE '0' END,
       CASE WHEN p.absent OR NOT p.late THEN 0 ELSE 12 END,
       CASE WHEN p.absent OR NOT p.early THEN 0 ELSE 16 END,
       CASE WHEN p.absent THEN '0' ELSE '1' END,
       '1', NOW(), '1', NOW(), '0', '000000'
FROM (
  SELECT e.user_id, d.day,
         ROW_NUMBER() OVER (PARTITION BY e.user_id ORDER BY d.day) AS seq,
         (ROW_NUMBER() OVER (PARTITION BY e.user_id ORDER BY d.day) + e.user_id) % 7 = 0 AS late,
         (ROW_NUMBER() OVER (PARTITION BY e.user_id ORDER BY d.day) + e.user_id + 3) % 9 = 0 AS early,
         (ROW_NUMBER() OVER (PARTITION BY e.user_id ORDER BY d.day) + e.user_id + 5) % 13 = 0 AS absent
  FROM (
    SELECT * FROM (VALUES
      (1::bigint,'疯狂的狮子Li',103::bigint,'研发部门'),
      (3::bigint,'张三',101::bigint,'广东XX科技集团有限公司深圳分公司'),
      (4::bigint,'李四',102::bigint,'广东XX科技集团有限公司长沙分公司'),
      (2054014278260736002::bigint,'王五',100::bigint,'广东XX科技集团有限公司')
    ) AS t(user_id,user_name,dept_id,dept_name)
  ) e
  CROSS JOIN (
    SELECT d::date AS day
    FROM generate_series(date_trunc('month', CURRENT_DATE)::date, CURRENT_DATE - 1, '1 day'::interval) d
    WHERE EXTRACT(ISODOW FROM d) BETWEEN 1 AND 5
  ) d
) p
WHERE NOT EXISTS (
  SELECT 1 FROM attendance_daily_summary s
  WHERE s.user_id = p.user_id
    AND s.check_date = to_char(p.day, 'YYYY-MM-DD')
    AND s.del_flag = '0'
);
