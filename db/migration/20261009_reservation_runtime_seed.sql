-- =====================================================================
-- 20261009 预约模块运行域数据补齐（解 C 类数据空表）
-- 目标：让 book 页「选服务 → 选资源 → 选时段 → 下单」主链路可跑通
-- 前置：fe_rsv_service(990002 联调测试会议室预约, published) 已存在
-- 重复执行安全：资源按 code 幂等；时段按唯一索引 uk_rsv_slot 防重
-- =====================================================================

-- 1. 资源：2 个会议室（service 990002 下，asset/meeting_room）
INSERT INTO fe_rsv_resource
  (id, service_id, resource_type, resource_kind, ref_type, name, code, title,
   location, capacity, daily_quota, status, sort, del_flag, create_time, update_time)
SELECT v.id, v.service_id, v.resource_type, v.resource_kind, v.ref_type, v.name, v.code, v.title,
       v.location, v.capacity, v.daily_quota, v.status, v.sort, '0', now(), now()
FROM (VALUES
  (990031, 990002, 'asset', 'meeting_room', 'custom', '第一会议室', 'RSV-MT-001', '第一会议室',
   'A 栋 3 层 301', 12, 0, 'enabled', 1),
  (990032, 990002, 'asset', 'meeting_room', 'custom', '第二会议室', 'RSV-MT-002', '第二会议室',
   'A 栋 3 层 302', 8, 0, 'enabled', 2)
) AS v(id, service_id, resource_type, resource_kind, ref_type, name, code, title,
       location, capacity, daily_quota, status, sort)
WHERE NOT EXISTS (SELECT 1 FROM fe_rsv_resource r WHERE r.code = v.code AND r.del_flag = '0');

-- 2. 时段：今天起连续 5 个工作日 × 上午/下午两场（resource_id 为空 = 服务级公共库存，
--    前端 fetchSlots 不传 resourceId 时走 isNull 分支可查到；兼容量 6 人）
INSERT INTO fe_rsv_slot
  (id, service_id, resource_id, slot_date, start_time, end_time, session_name,
   capacity, booked_count, locked_count, waitlist_count, status, version,
   gen_source, del_flag, create_time, update_time)
SELECT 990040 + ((g.d::date - current_date) * 2) + s.seq,
       v.service_id, NULL, g.d, s.st, s.et, s.sn, 6, 0, 0, 0, 'open', 0,
       'manual', '0', now(), now()
FROM generate_series(current_date, current_date + 4, INTERVAL '1 day') AS g(d)
CROSS JOIN (VALUES
  (1, TIME '09:00', TIME '12:00', '上午场'),
  (2, TIME '14:00', TIME '18:00', '下午场')
) AS s(seq, st, et, sn)
CROSS JOIN (VALUES (990002)) AS v(service_id)
WHERE EXTRACT(ISODOW FROM g.d) < 6   -- 周一至周五
  AND NOT EXISTS (
    SELECT 1 FROM fe_rsv_slot x
    WHERE x.service_id = 990002 AND x.resource_id IS NULL
      AND x.slot_date = g.d AND x.start_time = s.st AND x.end_time = s.et
      AND x.del_flag = '0'
  );

-- 3. 校验提示（无数据时输出告警不影响执行）
DO $$
DECLARE
  r_cnt integer;
  s_cnt integer;
BEGIN
  SELECT count(*) INTO r_cnt FROM fe_rsv_resource WHERE service_id = 990002 AND del_flag = '0';
  SELECT count(*) INTO s_cnt FROM fe_rsv_slot WHERE service_id = 990002 AND del_flag = '0';
  RAISE NOTICE 'resource=% slot=%', r_cnt, s_cnt;
END $$;