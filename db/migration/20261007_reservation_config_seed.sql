-- 20261007-chenweihua：综合预约服务系统 · 配置域预置数据 seed（P2 开箱即用）
--
-- 作用：让「工单 / 报修 / 上门」三个专业形态的配置域打开即有数据可演示：
--       SLA 策略（P1-P4 四档默认）、优先级自动判定规则、资产（轻量 CMDB）、
--       故障分类树、知识库条目、配件耗材、服务范围（地理围栏）、派单规则、
--       通知模板、支付渠道（沙箱停用态）、巡检维保计划、周期预约模板。
--
-- 设计要点：
--   1. ID 段规划 991xxx，与既有脚本错开（portal seed 202610070001-0005、
--      it_seed 990001-990013），可重复执行。
--   2. 幂等：全部 ON CONFLICT (id) DO NOTHING，可重复执行；del_flag='1'
--      的记录不参与唯一索引，删除后重新执行脚本可恢复预置数据。
--   3. 各表启停语义（务必在 INSERT 里写对，详见各表注释）：
--        sla_policy.status            '0'=启用
--        ticket_prio_rule.enabled    '0'=启用
--        asset.status                 '0'=在用 '1'=停用 '2'=报废
--        fault_code.status            '0'=启用
--        kb.status                    '0'=启用
--        part.status                  '0'=启用
--        service_area.status          '0'=启用
--        maint_plan.status            '0'=启用
--        recurring_template.status    '0'=启用
--        dispatch_rule.enabled        '1'=启用（注意与其他表相反！）
--        notify_tpl.enabled           '1'=启用（同上）
--        pay_channel.enabled          '1'=启用；sandbox '1'=沙箱
--   4. 支付渠道仅给「沙箱 + 停用」预置记录：渠道密钥属敏感配置，必须由
--      管理员在配置页填写后才可启用，seed 不携带任何密钥值。
--   5. 故障分类树 parent_id 用 NULL 表示一级分类（对齐 DDL 注释「空=一级」），
--      不使用 0 占位。

-- ============================================================================
-- 1. SLA 策略（P1-P4 全局默认四档，工单/报修双时钟）
-- ============================================================================
INSERT INTO fe_rsv_sla_policy (
    id, name, code, service_id, priority,
    first_response_min, resolve_min, clock_type, business_hour_only,
    warn_ratio, warn_to, escalate_to, suspend_on_wait,
    status, remark, del_flag, create_time, update_time
) VALUES
(991401, 'P1-紧急默认SLA', 'SLA_P1', NULL, 'P1',
  15, 120, 'dual', '1', 80,
  '[{"type":"role","target":"值班主管"}]',
  '[{"afterMin":120,"target":"部门经理"},{"afterMin":180,"target":"分管领导"}]',
  '1', '0', '紧急故障：15 分钟响应 / 2 小时解决', '0', now(), now()),
(991402, 'P2-高默认SLA', 'SLA_P2', NULL, 'P2',
  30, 240, 'dual', '1', 80,
  '[{"type":"role","target":"值班主管"}]',
  '[{"afterMin":240,"target":"部门经理"}]',
  '1', '0', '高优先级：30 分钟响应 / 4 小时解决', '0', now(), now()),
(991403, 'P3-中默认SLA', 'SLA_P3', NULL, 'P3',
  120, 480, 'dual', '1', 80,
  '[{"type":"role","target":"值班人员"}]',
  '[{"afterMin":480,"target":"部门经理"}]',
  '1', '0', '中优先级：2 小时响应 / 8 小时解决', '0', now(), now()),
(991404, 'P4-低默认SLA', 'SLA_P4', NULL, 'P4',
  480, 2880, 'single', '1', 80,
  '[{"type":"role","target":"值班人员"}]',
  '[]', '1', '0', '低优先级：8 小时响应 / 次日解决', '0', now(), now())
ON CONFLICT (id) DO NOTHING;

-- ============================================================================
-- 2. 工单优先级自动判定规则（多规则命中取最高优先级，sort 小的先判）
-- ============================================================================
INSERT INTO fe_rsv_ticket_prio_rule (
    id, name, service_id, field_code, operator, value, target_prio,
    sort, enabled, del_flag, create_time, update_time
) VALUES
(991501, '生产停机必为P1',   NULL, 'is_downtime', 'eq', 'true', 'P1', 1, '0', '0', now(), now()),
(991502, '影响人数≥50为P1',  NULL, 'impact_scope', 'ge', '50',   'P1', 2, '0', '0', now(), now()),
(991503, '影响人数≥10为P2',  NULL, 'impact_scope', 'ge', '10',   'P2', 3, '0', '0', now(), now()),
(991504, '客户等级A级为P2',  NULL, 'cust_level',   'eq', 'A',    'P2', 4, '0', '0', now(), now()),
(991505, '含停机/故障关键字P3', NULL, 'keyword', 'contains', '卡顿,报错,异常', 'P3', 5, '0', '0', now(), now())
ON CONFLICT (id) DO NOTHING;

-- ============================================================================
-- 3. 资产 / 设备（轻量 CMDB，报修维修场景关联）
-- ============================================================================
INSERT INTO fe_rsv_asset (
    id, asset_no, asset_name, category_path, model, brand, location,
    dept_id, owner_user_id, warranty_end, maint_cycle, status, del_flag,
    create_time, update_time
) VALUES
(991601, 'AST-2026-0001', '3F东区投影仪',   '办公设备/投影仪', 'CB-L200W',  '爱普生', '总部大楼3F东区会议室',  NULL, NULL, '2027-06-30'::timestamp, 'monthly', '0', '0', now(), now()),
(991602, 'AST-2026-0002', '1F中央空调主机',  '机电设备/空调',   'VRV-X8',    '大金',   '总部大楼1F设备间',       NULL, NULL, '2028-01-31'::timestamp, 'monthly', '0', '0', now(), now()),
(991603, 'AST-2026-0003', '设计部高配工作站', 'IT设备/工作站',  'Precision 7960', '戴尔', '总部大楼5F设计部',      NULL, NULL, '2026-12-31'::timestamp, 'weekly',  '0', '0', now(), now())
ON CONFLICT (id) DO NOTHING;

-- ============================================================================
-- 4. 故障分类树（两级：一级分类 parent_id=NULL）
-- ============================================================================
INSERT INTO fe_rsv_fault_code (
    id, parent_id, code, name, default_sla_id, hint, sort, status, del_flag,
    create_time, update_time
) VALUES
(991701, NULL, 'FC_IT',      'IT类故障', NULL, '网络/系统/办公软件', 1, '0', '0', now(), now()),
(991702, 991701, 'FC_IT_NET', '网络故障', 991401, '先查网线/无线连接，再试重启交换口', 1, '0', '0', now(), now()),
(991703, 991701, 'FC_IT_HW',  '硬件故障', 991403, '检查电源指示灯，尝试重启设备', 2, '0', '0', now(), now()),
(991704, 991701, 'FC_IT_SW',  '软件故障', 991403, '备份数据后尝试重装或升级版本', 3, '0', '0', now(), now()),
(991705, NULL, 'FC_FAC',     '后勤设施类故障', NULL, '空调/照明/水电', 2, '0', '0', now(), now()),
(991706, 991705, 'FC_FAC_AC', '空调故障', 991403, '检查温度设定与滤网', 1, '0', '0', now(), now()),
(991707, 991705, 'FC_FAC_LT', '照明故障', 991404, '更换灯管或联系物业', 2, '0', '0', now(), now())
ON CONFLICT (id) DO NOTHING;

-- ============================================================================
-- 5. 知识库条目（关联故障分类）
-- ============================================================================
INSERT INTO fe_rsv_kb (
    id, title, fault_code_id, content, tags, view_count, helpful_count,
    status, remark, del_flag, create_time, update_time
) VALUES
(991801, '网络断连快速排查手册', 991702,
  '步骤1：检查网线或 Wi-Fi 信号；步骤2：ping 网关确认链路；步骤3：重启交换机对应端口；步骤4：仍异常则提报工单并注明排查过程。',
  '["网络","排查","手册"]', 128, 56, '0', 'IT 服务台维护', '0', now(), now()),
(991802, '投影仪无法开机处理', 991703,
  '确认电源指示灯状态：红灯=待机按下 POWER；无灯=检查电源线；开机风扇异响=复位滤网后重启。',
  '["投影仪","硬件"]', 86, 34, '0', '3F 设备维护', '0', now(), now()),
(991803, '空调温度异常自查', 991706,
  '先检查控制面板是否显示故障码，再确认滤网清洁度；设定温度与室温差小于 5℃ 时属正常波动。',
  '["空调","后勤"]', 42, 17, '0', '物业维护', '0', now(), now())
ON CONFLICT (id) DO NOTHING;

-- ============================================================================
-- 6. 配件 / 耗材（维修结果录入时计费）
-- ============================================================================
INSERT INTO fe_rsv_part (
    id, code, name, spec, unit, price, stock, source, status, del_flag,
    create_time, update_time
) VALUES
(991901, 'PART-HDMI-2M',  'HDMI 高清线 2米',  'HDMI 2.0',   '根', 45.00,  20,  'stock',    '0', '0', now(), now()),
(991902, 'PART-LAMP-EPS', '投影灯泡（爱普生）', 'UHE 240W',   '个', 680.00, 5,   'purchase', '0', '0', now(), now()),
(991903, 'PART-KB-104',   '键盘 104 键',     'USB 标准',    '个', 89.00,  30,  'stock',    '0', '0', now(), now()),
(991904, 'PART-RAM-16G',  '内存条 16G',      'DDR4-3200',  '条', 329.00, 12,  'stock',    '0', '0', now(), now())
ON CONFLICT (id) DO NOTHING;

-- ============================================================================
-- 7. 服务范围（地理围栏：半径 + 行政区两种形态示例）
-- ============================================================================
INSERT INTO fe_rsv_service_area (
    id, name, area_type, center_lng, center_lat, radius_km,
    district_codes, polygon_geojson, remark, status, del_flag, create_time, update_time
) VALUES
(992001, '总部 5 公里服务圈', 'radius',   121.4737000, 31.2304000, 5, NULL, NULL, '总部周边上门/报修覆盖',    '0', '0', now(), now()),
(992002, '同城全行政区域',    'district', NULL, NULL, NULL, '["310101","310104","310105","310106","310107","310109","310110","310112","310113","310114","310115","310116","310117","310118"]', NULL, '全市行政区域覆盖', '0', '0', now(), now())
ON CONFLICT (id) DO NOTHING;

-- ============================================================================
-- 8. 派单规则（service_id NOT NULL，示例指向联调服务 990002，enabled='1' 为启用）
-- ============================================================================
INSERT INTO fe_rsv_dispatch_rule (
    id, service_id, name, mode, strategy, match_tags, fixed_resource_id,
    rule_chain, max_daily_per_resource, timeout_min, defer_times,
    claim_pool_enabled, claim_qualify_rule, claim_minutes, claim_max_per_person,
    claim_release_mode, fallback_mode, cursor_value, enabled, del_flag,
    create_time, update_time
) VALUES
(992101, 990002, '手动派单-兜底', 'manual', 'round_robin', NULL, NULL,
  '{"weights":{"skill":0,"load":0,"distance":0,"score":0,"dept":0},"deferTimes":2,"timeoutSec":1800,"claimPoolEnabled":false,"slaMinutes":30}',
  0, 30, 2, '0', 'service', 5, 0, 'expire', 'to_manual', NULL,
  '1', '0', now(), now()),
(992102, 990002, '自动轮询-示例', 'auto', 'round_robin', NULL, NULL,
  '{"weights":{"skill":30,"load":40,"distance":0,"score":10,"dept":20},"deferTimes":2,"timeoutSec":1800,"claimPoolEnabled":false,"slaMinutes":15}',
  5, 15, 2, '0', 'service', 5, 0, 'expire', 'to_manual', NULL,
  '0', '0', now(), now())
ON CONFLICT (id) DO NOTHING;

-- ============================================================================
-- 9. 通知模板（event_key 枚举见功能方案 §8.1.12，enabled='1' 为启用）
-- ============================================================================
INSERT INTO fe_rsv_notify_tpl (
    id, service_id, event_key, channel, title_tpl, content_tpl,
    offset_min, enabled, del_flag, create_time, update_time
) VALUES
(992201, NULL, 'book_success', 'site', '预约成功通知',
  '您已成功预约「${serviceName}」${slotDate} ${timeRange}，请按时到场。', 0, '1', '0', now(), now()),
(992202, NULL, 'dispatch', 'site', '派单通知',
  '您被指派处理「${serviceName}」${orderNo}，请及时接单。', 0, '1', '0', now(), now()),
(992203, NULL, 'remind', 'site', '服务开始提醒',
  '您的「${serviceName}」将于 ${slotDate} ${timeRange} 开始，请提前准备。', -120, '1', '0', now(), now()),
(992204, NULL, 'result', 'site', '服务结果通知',
  '「${serviceName}」${orderNo} 已完成，欢迎评价本次服务。', 0, '1', '0', now(), now()),
(992205, NULL, 'cancel', 'site', '预约取消通知',
  '您的「${serviceName}」预约已被取消，可在平台重新预约。', 0, '1', '0', now(), now())
ON CONFLICT (id) DO NOTHING;

-- ============================================================================
-- 10. 支付渠道（仅沙箱 + 停用预置，密钥由管理员配置页填写后启用）
-- ============================================================================
INSERT INTO fe_rsv_pay_channel (
    id, name, channel, merchant_no, app_id, cert_path, private_key_path,
    api_url, notify_url, min_amount, fee_rate, settle_account, refund_support,
    priority, sandbox, enabled, remark, del_flag, create_time, update_time
) VALUES
(992301, '微信支付-沙箱', 'wechat', NULL, NULL, NULL, NULL,
  'https://api.mch.weixin.qq.com/sandboxnew', 'https://oa.example.com/api/reservation/pay/notify/wechat',
  0.01, 0.0060, NULL, '1', 1, '1', '0', '沙箱渠道，配置商户号与证书后启用', '0', now(), now()),
(992302, '支付宝-沙箱', 'alipay', '2088123456789012', '2021000000000000', NULL, NULL,
  'https://openapi-sandbox.dl.alipaydev.com/gateway.do', 'https://oa.example.com/api/reservation/pay/notify/alipay',
  0.01, 0.0060, NULL, '1', 2, '1', '0', '沙箱渠道，配置密钥后启用', '0', now(), now()),
(992303, '线下转账-对公', 'offline', NULL, NULL, NULL, NULL,
  NULL, NULL, 0.00, 0.0000, '对公账户：XX银行 6222 0200 0000 0000 000', '0',
  9, '1', '0', '线下收款渠道，结算账户展示给申请人', '0', now(), now())
ON CONFLICT (id) DO NOTHING;

-- ============================================================================
-- 11. 巡检 / 预防性维护计划（关联资产的周巡检，status='0' 为启用）
--      注意：计划启用后由每日补齐任务扫描 next_generate_time 生成工单，
--      示例计划指向联调服务 990002 便于验证生成链路。
-- ============================================================================
INSERT INTO fe_rsv_maint_plan (
    id, name, service_id, asset_id, freq, week_days, month_days,
    generate_ahead_days, assignee_rule, assignee_user_id, skip_if_exist,
    last_generate_time, next_generate_time, status, del_flag, create_time, update_time
) VALUES
(992401, '投影仪周巡检', 990002, 991601, 'weekly', '[1,4]'::jsonb, NULL,
  1, 'auto', NULL, '1', NULL, now() + interval '1 day', '0', '0', now(), now())
ON CONFLICT (id) DO NOTHING;

-- ============================================================================
-- 12. 周期性预约模板（每周一/三/五，指向联调服务 990002，status='0' 为启用）
-- ============================================================================
INSERT INTO fe_rsv_recurring_template (
    id, name, service_id, resource_id, freq, week_days, month_days,
    repeat_count, start_date, end_date, base_slot_rule_id,
    applicant_type, applicant_user_id, external_id, skip_conflict,
    last_generate_date, status, remark, del_flag, create_time, update_time
) VALUES
(992501, '联调会议室-每周一三五', 990002, NULL, 'weekly', '[1,3,5]'::jsonb, NULL,
  0, '2026-10-08'::timestamp, '2026-12-31'::timestamp, NULL,
  'employee', NULL, NULL, '1', NULL, '0', '示例周期模板：周一到周五之外不生成', '0', now(), now())
ON CONFLICT (id) DO NOTHING;

-- ============================================================================
-- 兜底校验段：预置数据必须存在（幂等），防止被误删或部分执行后脚本仍报成功。
-- ============================================================================
DO $$
DECLARE
    missing text := '';
BEGIN
    IF NOT EXISTS (SELECT 1 FROM fe_rsv_sla_policy WHERE id IN (991401,991402,991403,991404)) THEN
        missing := missing || ' sla_policy';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM fe_rsv_ticket_prio_rule WHERE id = 991501) THEN
        missing := missing || ' ticket_prio_rule';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM fe_rsv_asset WHERE id = 991601) THEN
        missing := missing || ' asset';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM fe_rsv_fault_code WHERE id = 991701) THEN
        missing := missing || ' fault_code';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM fe_rsv_kb WHERE id = 991801) THEN
        missing := missing || ' kb';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM fe_rsv_part WHERE id = 991901) THEN
        missing := missing || ' part';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM fe_rsv_service_area WHERE id = 992001) THEN
        missing := missing || ' service_area';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM fe_rsv_dispatch_rule WHERE id = 992101) THEN
        missing := missing || ' dispatch_rule';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM fe_rsv_notify_tpl WHERE id = 992201) THEN
        missing := missing || ' notify_tpl';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM fe_rsv_pay_channel WHERE id = 992301) THEN
        missing := missing || ' pay_channel';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM fe_rsv_maint_plan WHERE id = 992401) THEN
        missing := missing || ' maint_plan';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM fe_rsv_recurring_template WHERE id = 992501) THEN
        missing := missing || ' recurring_template';
    END IF;
    IF missing <> '' THEN
        RAISE EXCEPTION '配置域 seed 不完整，缺失: %', missing;
    END IF;
END $$;