-- 20261007-chenweihua：五形态门户预置数据（P2-5）
--
-- 作用：让「五系统合一」开箱即用。装完这五条记录，前端访问五个不同 portalKey
--       就能看到五套完全不同的门户（品牌、配色、文案、默认流程），无需任何额外配置。
--
-- 设计要点：
--   1. 这五条是「形态默认档」门户，parent_id 全部为空。用户若要改配色，直接改这五条；
--      若只想给某个部门/某类业务换个皮，新建子门户并把 parent_id 指向对应形态门户即可继承。
--   2. default_config 存该形态的九项环节开关与 SLA 口径，是「差异只落在默认值上」的落点。
--      服务级未配置的项读此值，因此换形态只是换一条记录，不改一行代码。
--   3. 编号前缀与 BizFormEnum 保持一致（RSV/ENR/WO/RP/OS），
--      不用方案文档早期版本写的 YY/BM/GD/BX/SM——三字母可读性更好且与订单表缩写统一。
--   4. 幂等：ON CONFLICT DO NOTHING，可重复执行。del_flag='1' 的记录不视为已存在，
--      允许把删掉的预置门户重新执行脚本恢复。
--
-- 20261007-chenweihua 重要提醒（本次核对实测踩到）：
--   ON CONFLICT DO NOTHING 只保证「不报错」，**不保证「数据是新的」**。
--   改了脚本里的预置值再重跑，冲突记录会被原样跳过 —— 库里仍是旧值，
--   而脚本看起来「执行成功」（INSERT 0 0），极易误判成已生效。
--   本次实证：credentialType 从 event_ticket/service_code 改成合法枚举后，
--   重跑脚本返回 INSERT 0 0，库里那5 条仍是旧非法值，只能靠下方兜底 UPDATE 修掉。
--   因此凡预置值有变更，必须同时改 INSERT 与兜底 UPDATE 两处。
--
--   下方 UPDATE 的写法：只改default_config 这一个 JSON 键，不整列覆盖。
--   整列覆盖会连带抹掉用户在门户配置页做过的品牌/配色定制——
--   这些预置记录是「用户可以直接改的那五条」，不是只读模板。

INSERT INTO fe_rsv_portal (
    id, code, name, biz_form, parent_id, portal_key,
    site_name, site_subtitle,
    brand_color, accent_color, color_tokens,
    theme_mode, font_family, radius_style, density,
    hero_title, hero_subtitle, notice_text,
    banner_urls, quick_entries, layout_blocks,
    nav_labels, action_labels, status_labels,
    feature_flags, default_config,
    status, remark, del_flag, create_time, update_time
) VALUES
-- ========== 1. 预约（booking）：时段为主 + 名额，支付默认关闭 ==========
(
    202610070001, 'PORTAL_BOOKING', '预约门户', 'booking', NULL, 'booking',
    '在线预约', '按时段预约 · 免排队',
    '#0EA5E9', '#0F172A',
    '{"sidebarBg":"#FFFFFF","textColor":"#0F172A","borderColor":"#E2E8F0","cardBg":"#F8FAFC"}',
    'light', NULL, 'rounded', 'compact',
    '在线预约', '选择服务与时段，提交后由受理人员确认',
    '预约成功后请按时段到场，凭动态二维码签到',
    '[]',
    '[{"bizForm":"booking","icon":"calendar","title":"我要预约","route":"/booking/create"},{"bizForm":"booking","icon":"list","title":"我的预约","route":"/booking/my"}]',
    '[{"type":"hero","enabled":true,"order":1,"props":{}},{"type":"serviceCatalog","enabled":true,"order":2,"props":{}},{"type":"myOrders","enabled":true,"order":3,"props":{}}]',
    '{"home":"首页","myOrder":"我的预约","create":"立即预约","catalog":"可预约服务"}',
    '{"submit":"提交预约","cancel":"取消预约","reschedule":"改约","checkin":"签到"}',
    '{"submitted":{"label":"待受理","color":"#F59E0B"},"accepted":{"label":"已受理","color":"#0EA5E9"},"completed":{"label":"已完成","color":"#10B981"},"cancelled":{"label":"已取消","color":"#94A3B8"},"noshow":{"label":"已爽约","color":"#EF4444"}}',
    '{"showReview":false,"needPayDefault":false}',
    -- 20261007-chenweihua：credentialType 必须取CredentialTypeEnum 的三个合法值之一
    -- （visitor_pass / registration_ticket / service_voucher）。该列是普通 VARCHAR、
    -- 落库链路没有枚举校验，写错值不会报错，只会静默入库后在前端类型上失配。
    -- 预约形态=访客到场，填visitor_pass。
    '{"noPrefix":"RSV","needAccept":true,"needDispatch":true,"needDoubleConfirm":true,"needServiceForm":false,"needStart":true,"needFinish":true,"needResultConfirm":false,"needReview":false,"needPay":false,"needApproval":false,"checkinMode":"qrcode","credentialType":"visitor_pass","qrMode":"dynamic","slaClockType":"single","ledgerName":"预约台账","ticketLabel":"立即预约"}',
    '0', '系统预置：预约形态默认门户', '0', now(), now()
),
-- ========== 2. 报名（signup）：名额池为主，服务表单关闭，确认后发电子票 ==========
(
    202610070002, 'PORTAL_SIGNUP', '报名门户', 'signup', NULL, 'signup',
    '活动报名', '报名成功即出电子票',
    '#7C3AED', '#0F172A',
    '{"sidebarBg":"#FFFFFF","textColor":"#0F172A","borderColor":"#E2E8F0","cardBg":"#F8FAFC"}',
    'light', NULL, 'rounded', 'compact',
    '活动报名', '名额有限，报名通过后自动签发电子票',
    '报名审核通过后请凭电子票入场',
    '[]',
    '[{"bizForm":"signup","icon":"ticket","title":"我要报名","route":"/signup/create"},{"bizForm":"signup","icon":"list","title":"我的报名","route":"/signup/my"}]',
    '[{"type":"hero","enabled":true,"order":1,"props":{}},{"type":"serviceCatalog","enabled":true,"order":2,"props":{}},{"type":"myOrders","enabled":true,"order":3,"props":{}}]',
    '{"home":"首页","myOrder":"我的报名","create":"立即报名","catalog":"可报名活动"}',
    '{"submit":"提交报名","cancel":"取消报名","review":"发表评价"}',
    '{"submitted":{"label":"待审核","color":"#F59E0B"},"accepted":{"label":"已通过","color":"#10B981"},"completed":{"label":"已参加","color":"#0EA5E9"},"cancelled":{"label":"已取消","color":"#94A3B8"}}',
    '{"showReview":true,"autoIssueTicket":true,"needWaitlist":true}',
    '{"noPrefix":"ENR","needAccept":true,"needDispatch":false,"needDoubleConfirm":true,"needServiceForm":false,"needStart":false,"needFinish":false,"needResultConfirm":false,"needReview":true,"needPay":false,"needApproval":true,"checkinMode":"qrcode","credentialType":"registration_ticket","qrMode":"static_inline","slaClockType":"single","ledgerName":"报名台账","ticketLabel":"立即报名"}',
    '0', '系统预置：报名形态默认门户', '0', now(), now()
),
-- ========== 3. 工单（workorder）：SLA 双时钟，逐级升级 ==========
(
    202610070003, 'PORTAL_WORKORDER', '工单门户', 'workorder', NULL, 'workorder',
    '服务工单', 'IT 报障 · 咨询 · 需求',
    '#DC2626', '#0F172A',
    '{"sidebarBg":"#FFFFFF","textColor":"#0F172A","borderColor":"#E2E8F0","cardBg":"#F8FAFC"}',
    'light', NULL, 'flat', 'compact',
    '提交工单', '受理后全程可查进度，超时自动升级',
    '紧急故障请在标题中注明「停机」以便优先处理',
    '[]',
    '[{"bizForm":"workorder","icon":"tool","title":"我要报障","route":"/workorder/create"},{"bizForm":"workorder","icon":"list","title":"我的工单","route":"/workorder/my"}]',
    '[{"type":"hero","enabled":true,"order":1,"props":{}},{"type":"serviceCatalog","enabled":true,"order":2,"props":{}},{"type":"myOrders","enabled":true,"order":3,"props":{}}]',
    '{"home":"首页","myOrder":"我的工单","create":"提交工单","catalog":"服务目录"}',
    '{"submit":"提交工单","cancel":"撤销工单","review":"满意度评价"}',
    '{"submitted":{"label":"待受理","color":"#F59E0B"},"accepted":{"label":"处理中","color":"#0EA5E9"},"completed":{"label":"已解决","color":"#10B981"},"rejected":{"label":"已驳回","color":"#94A3B8"}}',
    '{"slaDualClock":true,"escalation":true,"showReview":true}',
    '{"noPrefix":"WO","needAccept":true,"needDispatch":true,"needDoubleConfirm":false,"needServiceForm":true,"needStart":true,"needFinish":true,"needResultConfirm":false,"needReview":true,"needPay":false,"needApproval":false,"checkinMode":"manual","credentialType":"service_voucher","qrMode":"static_inline","slaClockType":"dual","ledgerName":"工单台账","ticketLabel":"立即叫单"}',
    '0', '系统预置：工单形态默认门户', '0', now(), now()
),
-- ========== 4. 报修维修（repair）：关联资产 + 巡检维保 + 配件计费 ==========
(
    202610070004, 'PORTAL_REPAIR', '报修门户', 'repair', NULL, 'repair',
    '报修服务', '设备故障 · 快速响应',
    '#EA580C', '#0F172A',
    '{"sidebarBg":"#FFFFFF","textColor":"#0F172A","borderColor":"#E2E8F0","cardBg":"#F8FAFC"}',
    'light', NULL, 'flat', 'compact',
    '在线报修', '关联资产后自动匹配维修标准与配件',
    '紧急停机请选择「影响生产」以便优先派单',
    '[]',
    '[{"bizForm":"repair","icon":"wrench","title":"我要报修","route":"/repair/create"},{"bizForm":"repair","icon":"list","title":"我的维修","route":"/repair/my"}]',
    '[{"type":"hero","enabled":true,"order":1,"props":{}},{"type":"serviceCatalog","enabled":true,"order":2,"props":{}},{"type":"myOrders","enabled":true,"order":3,"props":{}}]',
    '{"home":"首页","myOrder":"我的维修","create":"立即报修","catalog":"报修服务"}',
    '{"submit":"提交报修","cancel":"取消报修","review":"服务评价"}',
    '{"submitted":{"label":"待受理","color":"#F59E0B"},"assigned":{"label":"已派单","color":"#0EA5E9"},"servicing":{"label":"维修中","color":"#F59E0B"},"completed":{"label":"已修复","color":"#10B981"}}',
    '{"needAsset":true,"needPart":true,"slaDualClock":true}',
    '{"noPrefix":"RP","needAccept":true,"needDispatch":true,"needDoubleConfirm":false,"needServiceForm":true,"needStart":true,"needFinish":true,"needResultConfirm":true,"needReview":true,"needPay":false,"needApproval":false,"checkinMode":"code","credentialType":"service_voucher","qrMode":"static_inline","slaClockType":"dual","ledgerName":"维修台账","ticketLabel":"立即报修"}',
    '0', '系统预置：报修形态默认门户', '0', now(), now()
),
-- ========== 5. 上门服务（onsite）：地理围栏派单，按距离排序 ==========
(
    202610070005, 'PORTAL_ONSITE', '上门服务门户', 'onsite', NULL, 'onsite',
    '上门服务', '就近派单 · 上门办理',
    '#059669', '#0F172A',
    '{"sidebarBg":"#FFFFFF","textColor":"#0F172A","borderColor":"#E2E8F0","cardBg":"#F8FAFC"}',
    'light', NULL, 'rounded', 'loose',
    '立即叫单', '填写地址，系统按距离就近派单',
    '请准确填写服务地址与联系人电话，技师会先电话确认',
    '[]',
    '[{"bizForm":"onsite","icon":"car","title":"立即叫单","route":"/onsite/create"},{"bizForm":"onsite","icon":"list","title":"我的服务","route":"/onsite/my"}]',
    '[{"type":"hero","enabled":true,"order":1,"props":{}},{"type":"serviceCatalog","enabled":true,"order":2,"props":{}},{"type":"myOrders","enabled":true,"order":3,"props":{}}]',
    '{"home":"首页","myOrder":"我的服务","create":"立即叫单","catalog":"可预约服务"}',
    '{"submit":"确认叫单","cancel":"取消服务","review":"服务评价"}',
    '{"submitted":{"label":"待派单","color":"#F59E0B"},"assigned":{"label":"技师已接单","color":"#0EA5E9"},"servicing":{"label":"服务中","color":"#F59E0B"},"completed":{"label":"已完成","color":"#10B981"}}',
    '{"geoFence":true,"dispatchByDistance":true,"needResultConfirm":true}',
    '{"noPrefix":"OS","needAccept":true,"needDispatch":true,"needDoubleConfirm":false,"needServiceForm":true,"needStart":true,"needFinish":true,"needResultConfirm":true,"needReview":true,"needPay":false,"needApproval":false,"checkinMode":"code","credentialType":"service_voucher","qrMode":"static_inline","slaClockType":"dual","ledgerName":"上门服务台账","ticketLabel":"立即叫单"}',
    '0', '系统预置：上门服务形态默认门户', '0', now(), now()
)
ON CONFLICT (id) DO NOTHING;

-- 20261007-chenweihua：预置值的自愈段（务必与上方 INSERT 同步维护）。
--
-- 为什么需要：ON CONFLICT DO NOTHING 只保证「不报错」，不保证「数据是新的」。
-- 改了预置值重跑脚本，冲突记录会被跳过，库里仍是旧值，而脚本输出 INSERT 0 0
-- 看起来像执行成功。凡预置值有变更，此段必须同步更新。
--
-- 只改目标 JSON 键、不整列覆盖：预置记录是「用户可直接改的那五条」，
-- 整列覆盖会抹掉用户在配置页做过的品牌与配色定制。
--
-- credentialType 的值域见 CredentialTypeEnum（visitor_pass / registration_ticket /
-- service_voucher）。这列是 jsonb 且落库链路无枚举校验，写错值不会报错，
-- 只会静默入库后在前端 TS 联合类型上失配——两边都不报错，最难查的一类。
UPDATE fe_rsv_portal SET default_config = jsonb_set(default_config, '{credentialType}', '"visitor_pass"')
WHERE portal_key = 'booking' AND default_config->>'credentialType' IS NULL;

UPDATE fe_rsv_portal SET default_config = jsonb_set(default_config, '{credentialType}', '"registration_ticket"')
WHERE portal_key = 'signup' AND default_config->>'credentialType' = 'event_ticket';

UPDATE fe_rsv_portal SET default_config = jsonb_set(default_config, '{credentialType}', '"service_voucher"')
WHERE portal_key IN ('workorder', 'repair', 'onsite') AND default_config->>'credentialType' = 'service_code';

-- statusLabels 里的 key 是订单状态码，必须与 OrderStatusEnum 的 code 一致。
-- 原先写的 dispatched 是臆造值（真值 assigned），前端按状态码取文案
-- （statusLabels[status].label），匹配不上就回落显示裸英文码 dispatched。
-- jsonb_set 只能改已有键的值，改名要先删旧键再加新键。
UPDATE fe_rsv_portal
SET status_labels = (status_labels - 'dispatched') || jsonb_build_object('assigned', status_labels->'dispatched')
WHERE portal_key IN ('repair', 'onsite') AND status_labels ? 'dispatched';

-- 20261007-chenweihua：为 portal_key 建唯一索引。
-- 不加唯一约束的话，两个门户可以抢同一个访问地址，外部人员点链接会随机看到其中一套配置，
-- 且这种问题只在特定用户、特定时间出现，极难定位。portal_key 是对外入口，必须唯一。
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_portal_key ON fe_rsv_portal (portal_key) WHERE del_flag = '0';

-- 20261007-chenweihua：同一门户下同一语言同一文案键必须唯一，
-- 否则「按键取值」会拿到不确定的一条，配置页改完显示的还是旧文案。
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_portal_i18n ON fe_rsv_portal_i18n (portal_id, lang, label_group, label_key) WHERE del_flag = '0';
