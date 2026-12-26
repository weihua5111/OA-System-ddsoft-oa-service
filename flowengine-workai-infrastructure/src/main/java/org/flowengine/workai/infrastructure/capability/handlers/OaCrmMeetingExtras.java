package org.flowengine.workai.infrastructure.capability.handlers;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * CRM 扩展与会议扩展能力。20261228-chenweihua：
 * 联系人/商机/订单/跟进/会议详情均按负责人、公海、客户归属、主持人/参与人做业务边界过滤。
 */
@Configuration
public class OaCrmMeetingExtras {

    private static final String CUSTOMER_ACCESS = "SELECT cu.id FROM fe_crm_customer cu WHERE cu.tenant_id = :t "
            + "AND cu.del_flag = '0' AND COALESCE(cu.is_trash, '0') = '0' "
            + "AND (cu.owner_id = :uid OR COALESCE(cu.is_public, '0') = '1')";
    private static final String OPP_ACCESS = "SELECT o.id FROM fe_crm_opportunity o WHERE o.tenant_id = :t "
            + "AND COALESCE(o.del_flag, '0') = '0' AND (o.owner_id = :uid OR o.customer_id IN (" + CUSTOMER_ACCESS + "))";
    private static final String MEETING_ACCESS = "m.tenant_id = :t AND COALESCE(m.del_flag, '0') = '0' "
            + "AND (m.host = :name OR m.create_by = :uidText OR EXISTS (SELECT 1 FROM mt_participant p "
            + "WHERE p.meeting_id = m.id AND COALESCE(p.del_flag, '0') = '0' AND p.user_id = :uid))";
    private static final String LIST_SCHEMA = "{\"type\":\"object\",\"properties\":{\"keyword\":{\"type\":\"string\","
            + "\"description\":\"关键词，可空\"},\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30,"
            + "\"description\":\"最多返回条数，默认10\"}},\"additionalProperties\":false}";
    private static final String ID_SCHEMA = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\","
            + "\"description\":\"记录数字ID\"}},\"required\":[\"id\"],\"additionalProperties\":false}";

    @Bean
    WaCapabilityHandler crmCustomerDetail(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("crm.customer.detail", "客户详情", "查看当前用户负责或公海客户的详情",
                "客户", "READ", ID_SCHEMA, (ctx, args) -> {
                    Long id = requireId(args);
                    // 实表 fe_crm_customer 无 contact_phone 列，联系电话存在 first_contact_phone；
                    // 直接写 contact_phone 会在 PostgreSQL 抛 column does not exist。用别名保持返回字段名不变。
                    List<Map<String, Object>> rows = jdbc.query("SELECT id, customer_no, customer_name, customer_type, "
                                    + "status, level, industry, first_contact_phone AS contact_phone, owner_name, is_public, remark, create_time "
                                    + "FROM fe_crm_customer WHERE id = :id AND tenant_id = :t AND del_flag = '0' "
                                    + "AND COALESCE(is_trash, '0') = '0' AND (owner_id = :uid OR COALESCE(is_public, '0') = '1')",
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("customerId", String.valueOf(rs.getLong("id")),
                                            "customerNo", rs.getString("customer_no"),
                                            "customerName", rs.getString("customer_name"),
                                            "customerType", rs.getString("customer_type"),
                                            "status", rs.getString("status"), "level", rs.getObject("level"),
                                            "industry", rs.getString("industry"),
                                            "contactPhone", rs.getString("contact_phone"),
                                            "ownerName", rs.getString("owner_name"),
                                            "public", rs.getString("is_public"), "remark", rs.getString("remark"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    if (rows.isEmpty()) {
                        throw new IllegalArgumentException("客户不存在或无权访问：" + id);
                    }
                    return rows.get(0);
                });
    }

    @Bean
    WaCapabilityHandler crmContactList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("crm.contact.list", "联系人列表",
                "查询当前用户负责客户下的联系人或本人负责的联系人", "客户", "READ", LIST_SCHEMA, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT c.id, c.contact_no, c.contact_name, c.position, c.phone, "
                                    + "c.customer_id, c.customer_name, c.owner_name, c.is_key, c.create_time "
                                    + "FROM fe_crm_contact c WHERE c.tenant_id = :t AND COALESCE(c.del_flag, '0') = '0' "
                                    + "AND (c.owner_id = :uid OR c.customer_id IN (" + CUSTOMER_ACCESS + ")) "
                                    + "AND (:kw = '' OR c.contact_name ILIKE :like OR c.customer_name ILIKE :like) "
                                    + "ORDER BY c.create_time DESC NULLS LAST, c.id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "contactId", String.valueOf(rs.getLong("id")),
                                            "contactNo", rs.getString("contact_no"),
                                            "contactName", rs.getString("contact_name"),
                                            "position", rs.getString("position"), "phone", rs.getString("phone"),
                                            "customerId", rs.getObject("customer_id") == null ? null
                                                    : String.valueOf(rs.getObject("customer_id")),
                                            "customerName", rs.getString("customer_name"),
                                            "ownerName", rs.getString("owner_name"),
                                            "key", rs.getObject("is_key"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler crmOpportunityList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("crm.opportunity.list", "商机列表",
                "查询当前用户负责或归属客户的商机", "客户", "READ", LIST_SCHEMA, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT o.id, o.opp_no, o.opp_name, o.customer_name, o.amount, o.stage, "
                                    + "o.probability, o.status, o.expected_close_date, o.owner_name, o.create_time "
                                    + "FROM fe_crm_opportunity o WHERE o.tenant_id = :t AND COALESCE(o.del_flag, '0') = '0' "
                                    + "AND (o.owner_id = :uid OR o.customer_id IN (" + CUSTOMER_ACCESS + ")) "
                                    + "AND (:kw = '' OR o.opp_name ILIKE :like OR o.customer_name ILIKE :like) "
                                    + "ORDER BY o.create_time DESC NULLS LAST, o.id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "opportunityId", String.valueOf(rs.getLong("id")),
                                            "oppNo", rs.getString("opp_no"), "oppName", rs.getString("opp_name"),
                                            "customerName", rs.getString("customer_name"),
                                            "amount", rs.getObject("amount"), "stage", rs.getString("stage"),
                                            "probability", rs.getObject("probability"),
                                            "status", rs.getString("status"),
                                            "expectedCloseDate", OaCapabilitySupport.fmtTimestamp(
                                                    rs.getObject("expected_close_date")),
                                            "ownerName", rs.getString("owner_name"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler crmOpportunityCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"oppName\":{\"type\":\"string\",\"description\":\"商机名称\"},"
                + "\"customerId\":{\"type\":\"string\",\"description\":\"客户ID，须为当前用户可见客户\"},"
                + "\"amount\":{\"type\":\"number\",\"description\":\"预计金额，默认0\"},"
                + "\"stage\":{\"type\":\"string\",\"description\":\"阶段，可空\"},"
                + "\"remark\":{\"type\":\"string\",\"description\":\"备注，可空\"}},"
                + "\"required\":[\"oppName\",\"customerId\"],\"additionalProperties\":false}";
        return new SimpleCapability("crm.opportunity.create", "新建商机",
                "在可见客户下创建商机（写操作，需审批）", "客户", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String name = OaCapabilitySupport.str(args, "oppName", true, 200);
                    Long customerId = OaCapabilitySupport.longArg(args, "customerId", true);
                    BigDecimal amount = BigDecimal.valueOf(OaCapabilitySupport.numArg(args, "amount", 0d));
                    String stage = OaCapabilitySupport.str(args, "stage", false, 50);
                    String remark = OaCapabilitySupport.str(args, "remark", false, 1000);
                    // 客户可见性由领域 createByCapability 再次校验，能力侧保留只读预检以给出原有报错口径
                    List<String> customerNames = jdbc.query("SELECT customer_name FROM fe_crm_customer WHERE id = :id "
                                    + "AND tenant_id = :t AND del_flag = '0' AND COALESCE(is_trash, '0') = '0' "
                                    + "AND (owner_id = :uid OR COALESCE(is_public, '0') = '1')",
                            OaCapabilitySupport.params(ctx).addValue("id", customerId), (rs, i) -> rs.getString(1));
                    if (customerNames.isEmpty()) {
                        throw new IllegalArgumentException("客户不存在或无权访问：" + customerId);
                    }
                    return gateway.createCrmOpportunity(ctx.tenantId(), ctx.userId(), name, customerId, amount,
                            stage, remark);
                });
    }

    @Bean
    WaCapabilityHandler crmOrderList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("crm.order.list", "订单列表",
                "查询当前用户负责或归属客户的订单", "客户", "READ", LIST_SCHEMA, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT o.id, o.order_no, o.order_name, o.customer_name, o.amount, "
                                    + "o.order_status, o.pay_status, o.delivery_status, o.order_date, o.owner_name "
                                    + "FROM fe_crm_order o WHERE o.tenant_id = :t AND COALESCE(o.del_flag, '0') = '0' "
                                    + "AND (o.owner_id = :uid OR o.customer_id IN (" + CUSTOMER_ACCESS + ")) "
                                    + "AND (:kw = '' OR o.order_no ILIKE :like OR o.customer_name ILIKE :like) "
                                    + "ORDER BY o.create_time DESC NULLS LAST, o.id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "orderId", String.valueOf(rs.getLong("id")),
                                            "orderNo", rs.getString("order_no"),
                                            "orderName", rs.getString("order_name"),
                                            "customerName", rs.getString("customer_name"),
                                            "amount", rs.getObject("amount"),
                                            "orderStatus", rs.getString("order_status"),
                                            "payStatus", rs.getString("pay_status"),
                                            "deliveryStatus", rs.getString("delivery_status"),
                                            "orderDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("order_date")),
                                            "ownerName", rs.getString("owner_name")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler crmProductList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("crm.product.list", "产品目录", "查询租户内 CRM 产品目录（只读）",
                "客户", "READ", LIST_SCHEMA, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT id, product_no, product_name, unit, standard_price, cost_price, "
                                    + "spec, status FROM fe_crm_product WHERE tenant_id = :t "
                                    + "AND COALESCE(del_flag, '0') = '0' AND (:kw = '' OR product_name ILIKE :like) "
                                    + "ORDER BY id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "productId", String.valueOf(rs.getLong("id")),
                                            "productNo", rs.getString("product_no"),
                                            "productName", rs.getString("product_name"),
                                            "unit", rs.getString("unit"),
                                            "standardPrice", rs.getObject("standard_price"),
                                            "costPrice", rs.getObject("cost_price"),
                                            "spec", rs.getString("spec"), "status", rs.getString("status")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler crmFollowupList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("crm.followup.list", "跟进记录",
                "查询本人创建或归属客户/商机的跟进记录", "客户", "READ", LIST_SCHEMA, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT f.id, f.biz_type, f.biz_id, f.biz_name, f.follow_type, f.content, "
                                    + "f.follow_time, f.next_followup_time, f.next_content, f.creator_name "
                                    + "FROM fe_crm_followup f WHERE f.tenant_id = :t AND COALESCE(f.del_flag, '0') = '0' "
                                    + "AND (f.creator_id = :uid "
                                    + "OR (f.biz_type = 'CUSTOMER' AND f.biz_id IN (" + CUSTOMER_ACCESS + ")) "
                                    + "OR (f.biz_type = 'OPPORTUNITY' AND f.biz_id IN (" + OPP_ACCESS + "))) "
                                    + "AND (:kw = '' OR f.biz_name ILIKE :like OR f.content ILIKE :like) "
                                    + "ORDER BY f.follow_time DESC NULLS LAST, f.id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "followupId", String.valueOf(rs.getLong("id")),
                                            "bizType", rs.getString("biz_type"),
                                            "bizId", rs.getObject("biz_id") == null ? null
                                                    : String.valueOf(rs.getObject("biz_id")),
                                            "bizName", rs.getString("biz_name"),
                                            "followType", rs.getString("follow_type"),
                                            "content", OaCapabilitySupport.cut(rs.getString("content"), 1000),
                                            "followTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("follow_time")),
                                            "nextTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("next_followup_time")),
                                            "nextContent", rs.getString("next_content"),
                                            "creatorName", rs.getString("creator_name")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler crmFollowupCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"bizType\":{\"type\":\"string\","
                + "\"description\":\"业务类型：CUSTOMER 或 OPPORTUNITY\"},\"bizId\":{\"type\":\"string\","
                + "\"description\":\"客户ID或商机ID\"},\"followType\":{\"type\":\"string\",\"description\":\"跟进方式，默认电话\"},"
                + "\"content\":{\"type\":\"string\",\"description\":\"跟进内容\"},\"nextContent\":{\"type\":\"string\","
                + "\"description\":\"下次跟进计划，可空\"},\"nextTime\":{\"type\":\"string\","
                + "\"description\":\"下次跟进时间 yyyy-MM-dd HH:mm，可空\"}},"
                + "\"required\":[\"bizType\",\"bizId\",\"content\"],\"additionalProperties\":false}";
        return new SimpleCapability("crm.followup.create", "新增跟进记录",
                "为可见客户或商机新增一条跟进记录（写操作，需审批）", "客户", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String bizType = OaCapabilitySupport.str(args, "bizType", true, 32).toUpperCase();
                    Long bizId = OaCapabilitySupport.longArg(args, "bizId", true);
                    String followType = OaCapabilitySupport.str(args, "followType", false, 50);
                    String content = OaCapabilitySupport.str(args, "content", true, 5000);
                    String nextContent = OaCapabilitySupport.str(args, "nextContent", false, 1000);
                    // 校验时间格式后原样交给网关解析（yyyy-MM-dd HH:mm / ISO 均受支持）
                    OaCapabilitySupport.dateTime(args, "nextTime", false);
                    String nextTimeText = OaCapabilitySupport.str(args, "nextTime", false, 32);
                    // 领域 createByCapability 会再次按同一口径校验可见性；能力侧保留只读预检以给出原有报错
                    if ("CUSTOMER".equals(bizType)) {
                        List<String> names = jdbc.query("SELECT customer_name FROM fe_crm_customer WHERE id = :id "
                                        + "AND tenant_id = :t AND del_flag = '0' AND COALESCE(is_trash, '0') = '0' "
                                        + "AND (owner_id = :uid OR COALESCE(is_public, '0') = '1')",
                                OaCapabilitySupport.params(ctx).addValue("id", bizId), (rs, i) -> rs.getString(1));
                        if (names.isEmpty()) {
                            throw new IllegalArgumentException("客户不存在或无权访问：" + bizId);
                        }
                    } else if ("OPPORTUNITY".equals(bizType)) {
                        List<String> names = jdbc.query("SELECT o.opp_name FROM fe_crm_opportunity o WHERE o.id = :id "
                                        + "AND o.tenant_id = :t AND COALESCE(o.del_flag, '0') = '0' "
                                        + "AND (o.owner_id = :uid OR o.customer_id IN (" + CUSTOMER_ACCESS + "))",
                                OaCapabilitySupport.params(ctx).addValue("id", bizId), (rs, i) -> rs.getString(1));
                        if (names.isEmpty()) {
                            throw new IllegalArgumentException("商机不存在或无权访问：" + bizId);
                        }
                    } else {
                        throw new IllegalArgumentException("bizType 仅支持 CUSTOMER 或 OPPORTUNITY");
                    }
                    Map<String, Object> out = new LinkedHashMap<>(gateway.createCrmFollowup(ctx.tenantId(),
                            ctx.userId(), bizType, bizId, followType, content, nextContent,
                            nextTimeText.isEmpty() ? null : nextTimeText));
                    // 领域落库与返回使用小写枚举码（customer/opportunity），能力输出保持原大写语义
                    out.put("bizType", bizType);
                    return out;
                });
    }

    @Bean
    WaCapabilityHandler meetingDetail(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("meeting.detail", "会议详情", "查看当前用户主持或参与的会议详情",
                "会议", "READ", ID_SCHEMA, (ctx, args) -> {
                    Long id = requireId(args);
                    String name = OaCapabilitySupport.userName(jdbc, ctx);
                    List<Map<String, Object>> rows = jdbc.query("SELECT m.id, m.code, m.title, m.type, m.status, "
                                    + "m.use_date, m.start_time, m.end_time, m.host, m.content, m.room_id "
                                    + "FROM mt_meeting m WHERE m.id = :id AND " + MEETING_ACCESS,
                            OaCapabilitySupport.params(ctx).addValue("id", id).addValue("name", name), (rs, i) ->
                                    OaCapabilitySupport.mapOf("meetingId", String.valueOf(rs.getLong("id")),
                                            "code", rs.getString("code"), "title", rs.getString("title"),
                                            "type", rs.getString("type"), "status", rs.getString("status"),
                                            "useDate", OaCapabilitySupport.objStr(rs.getObject("use_date")),
                                            "startTime", OaCapabilitySupport.objStr(rs.getObject("start_time")),
                                            "endTime", OaCapabilitySupport.objStr(rs.getObject("end_time")),
                                            "host", rs.getString("host"),
                                            "content", OaCapabilitySupport.cut(rs.getString("content"), 4000),
                                            "roomId", rs.getObject("room_id") == null ? null
                                                    : String.valueOf(rs.getObject("room_id"))));
                    if (rows.isEmpty()) {
                        throw new IllegalArgumentException("会议不存在或无权访问：" + id);
                    }
                    return rows.get(0);
                });
    }

    @Bean
    WaCapabilityHandler meetingParticipantList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("meeting.participant.list", "会议参与人", "查看有权限会议的参与人及回执",
                "会议", "READ", ID_SCHEMA, (ctx, args) -> {
                    Long id = requireId(args);
                    String name = OaCapabilitySupport.userName(jdbc, ctx);
                    Long cnt = jdbc.queryForObject("SELECT count(*) FROM mt_meeting m WHERE m.id = :id "
                                    + "AND " + MEETING_ACCESS,
                            OaCapabilitySupport.params(ctx).addValue("id", id).addValue("name", name), Long.class);
                    if (cnt == null || cnt == 0) {
                        throw new IllegalArgumentException("会议不存在或无权访问：" + id);
                    }
                    var rows = jdbc.query("SELECT id, name, dept, role, reply, signin, user_id FROM mt_participant "
                                    + "WHERE meeting_id = :id AND tenant_id = :t AND COALESCE(del_flag, '0') = '0' "
                                    + "ORDER BY role, id",
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("participantId", String.valueOf(rs.getLong("id")),
                                            "name", rs.getString("name"), "dept", rs.getString("dept"),
                                            "role", rs.getString("role"), "reply", rs.getString("reply"),
                                            "signin", rs.getObject("signin"), "userId", rs.getObject("user_id")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler meetingParticipantReply(NamedParameterJdbcTemplate jdbc,
                                                ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\",\"description\":\"会议ID\"},"
                + "\"reply\":{\"type\":\"string\",\"maxLength\":16,"
                + "\"description\":\"回执状态，如 accepted / declined / pending，不超过16字符\"}},"
                + "\"required\":[\"id\",\"reply\"],\"additionalProperties\":false}";
        return new SimpleCapability("meeting.participant.reply", "会议回执",
                "当前用户对参与的会议提交参会回执（写操作，需审批）", "会议", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    String reply = OaCapabilitySupport.str(args, "reply", true, 16);
                    String name = OaCapabilitySupport.userName(jdbc, ctx);
                    Long cnt = jdbc.queryForObject("SELECT count(*) FROM mt_meeting m WHERE m.id = :id "
                                    + "AND " + MEETING_ACCESS,
                            OaCapabilitySupport.params(ctx).addValue("id", id).addValue("name", name), Long.class);
                    if (cnt == null || cnt == 0) {
                        throw new IllegalArgumentException("会议不存在或无权访问：" + id);
                    }
                    return gateway.replyMeeting(ctx.tenantId(), ctx.userId(), id, reply);
                });
    }

    @Bean
    WaCapabilityHandler meetingCancel(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("meeting.cancel", "取消会议", "由会议主持人或创建人取消会议（写操作，需审批）",
                "会议", "WRITE", ID_SCHEMA, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    String name = OaCapabilitySupport.userName(jdbc, ctx);
                    return gateway.cancelMeeting(ctx.tenantId(), ctx.userId(), name, id);
                });
    }

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OA 写操作网关未装配，请确认部署在 server 模块");
        }
        return gateway;
    }

    private static Long requireId(Map<String, Object> args) {
        Long id = OaCapabilitySupport.longArg(args, "id", true);
        if (id == null) {
            throw new IllegalArgumentException("id 不能为空");
        }
        return id;
    }
}