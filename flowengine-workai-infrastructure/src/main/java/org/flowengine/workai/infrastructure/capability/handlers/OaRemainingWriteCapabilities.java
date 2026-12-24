package org.flowengine.workai.infrastructure.capability.handlers;

import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/** 剩余 OA 写能力（20261227-chenweihua）：表单数据、IM 消息、请假提交，全部经领域网关且声明 WRITE 走审批。 */
@Configuration
public class OaRemainingWriteCapabilities {

    private static final DateTimeFormatter HR_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String FORM_SAVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"formId\":{\"type\":\"string\",\"description\":\"表单设计ID（form_design.form_id）\"},"
            + "\"formData\":{\"type\":\"object\",\"description\":\"字段值对象，key 为字段名，例如 {\\\"Fabc\\\":\\\"值\\\"}\"},"
            + "\"draft\":{\"type\":\"boolean\",\"description\":\"是否草稿，默认 false 正式提交\"},"
            + "\"bizKey\":{\"type\":\"string\",\"description\":\"业务主键，可空；传入已有 bizKey 可更新对应数据\"}},"
            + "\"required\":[\"formId\",\"formData\"],\"additionalProperties\":false}";

    private static final String IM_SEND_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"toUserId\":{\"type\":\"string\",\"description\":\"接收人员工ID\"},"
            + "\"content\":{\"type\":\"string\",\"description\":\"文本内容，不超过2000字\"}},"
            + "\"required\":[\"toUserId\",\"content\"],\"additionalProperties\":false}";

    private static final String LEAVE_SUBMIT_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"leaveTypeId\":{\"type\":\"string\",\"description\":\"假期类型ID（与leaveTypeName二选一）\"},"
            + "\"leaveTypeName\":{\"type\":\"string\",\"description\":\"假期类型名称，例如 年假/事假/病假（与leaveTypeId二选一）\"},"
            + "\"startTime\":{\"type\":\"string\",\"description\":\"开始时间 yyyy-MM-dd HH:mm\"},"
            + "\"endTime\":{\"type\":\"string\",\"description\":\"结束时间 yyyy-MM-dd HH:mm\"},"
            + "\"reason\":{\"type\":\"string\",\"description\":\"请假事由，不超过500字\"},"
            + "\"agentId\":{\"type\":\"string\",\"description\":\"工作代理人ID，可空\"},"
            + "\"remark\":{\"type\":\"string\",\"description\":\"备注，可空\"}},"
            + "\"required\":[\"startTime\",\"endTime\",\"reason\"],\"additionalProperties\":false}";

    @Bean
    WaCapabilityHandler formDataSave(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("form.data.save", "保存表单数据",
                "以当前员工身份向指定表单写入一条数据（写操作，需要审批）；传入已有 bizKey 时更新对应数据",
                "表单", "WRITE", FORM_SAVE_SCHEMA, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String formIdText = OaCapabilitySupport.str(args, "formId", true, 20);
                    if (!formIdText.matches("\\d{1,10}")) {
                        throw new IllegalArgumentException("formId 必须是数字");
                    }
                    Long formId = Long.valueOf(formIdText);
                    List<Integer> versions = jdbc.query("SELECT form_version FROM form_design WHERE form_id = :fid "
                                    + "AND tenant_id = :t AND COALESCE(del_flag, 0) = 0",
                            OaCapabilitySupport.params(ctx).addValue("fid", formId), (rs, i) -> rs.getInt(1));
                    if (versions.isEmpty()) {
                        throw new IllegalArgumentException("表单模板不存在或不属于当前租户：" + formId);
                    }
                    int version = versions.get(0) == null || versions.get(0) <= 0 ? 1 : versions.get(0);
                    Map<String, Object> formData = objectArg(args, "formData", true, 100);
                    boolean draft = boolArg(args, "draft", false);
                    String bizKey = OaCapabilitySupport.str(args, "bizKey", false, 100);
                    return gateway.saveFormData(ctx.tenantId(), ctx.userId(), "fd_" + formId, version, formData, draft, bizKey);
                });
    }

    @Bean
    WaCapabilityHandler imMessageSend(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("im.message.send", "发送IM消息",
                "以当前员工身份向指定员工发送一条 IM 好友文本消息（写操作，需要审批）",
                "消息", "WRITE", IM_SEND_SCHEMA, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String toUserId = OaCapabilitySupport.str(args, "toUserId", true, 20);
                    if (!toUserId.matches("\\d{1,20}")) {
                        throw new IllegalArgumentException("toUserId 必须是数字员工ID");
                    }
                    String content = OaCapabilitySupport.str(args, "content", true, 2000);
                    Long count = jdbc.queryForObject("SELECT count(*) FROM sys_user WHERE user_id = :tid "
                                    + "AND tenant_id = :t AND del_flag = '0'",
                            OaCapabilitySupport.params(ctx).addValue("tid", Long.valueOf(toUserId)), Long.class);
                    if (count == null || count == 0) {
                        throw new IllegalArgumentException("接收人不存在或不属于当前租户：" + toUserId);
                    }
                    String fromName = OaCapabilitySupport.userName(jdbc, ctx);
                    return gateway.sendImMessage(ctx.tenantId(), ctx.userId(), fromName, toUserId, content);
                });
    }

    @Bean
    WaCapabilityHandler hrLeaveSubmit(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("hr.leave.submit", "提交请假申请",
                "以当前员工身份创建并提交请假单（写操作，需要审批；会校验假期余额并冻结）",
                "考勤", "WRITE", LEAVE_SUBMIT_SCHEMA, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long leaveTypeId = resolveLeaveType(jdbc, ctx, args);
                    var start = OaCapabilitySupport.dateTime(args, "startTime", true);
                    var end = OaCapabilitySupport.dateTime(args, "endTime", true);
                    if (!end.isAfter(start)) {
                        throw new IllegalArgumentException("endTime 必须晚于 startTime");
                    }
                    String reason = OaCapabilitySupport.str(args, "reason", true, 500);
                    Long agentId = OaCapabilitySupport.longArg(args, "agentId", false);
                    String remark = OaCapabilitySupport.str(args, "remark", false, 500);
                    return gateway.submitLeave(ctx.tenantId(), ctx.userId(), leaveTypeId, HR_FMT.format(start), HR_FMT.format(end),
                            reason, agentId, remark);
                });
    }

    private static Long resolveLeaveType(NamedParameterJdbcTemplate jdbc, CapabilityContext ctx,
                                         Map<String, Object> args) {
        Long leaveTypeId = OaCapabilitySupport.longArg(args, "leaveTypeId", false);
        String leaveTypeName = OaCapabilitySupport.str(args, "leaveTypeName", false, 64);
        List<Long> found;
        if (leaveTypeId != null) {
            found = jdbc.query("SELECT id FROM hr_leave_type WHERE id = :id AND tenant_id = :t "
                            + "AND COALESCE(del_flag, '0') = '0'",
                    OaCapabilitySupport.params(ctx).addValue("id", leaveTypeId), (rs, i) -> rs.getLong(1));
        } else if (!leaveTypeName.isEmpty()) {
            found = jdbc.query("SELECT id FROM hr_leave_type WHERE name = :name AND tenant_id = :t "
                            + "AND COALESCE(del_flag, '0') = '0' ORDER BY id LIMIT 1",
                    OaCapabilitySupport.params(ctx).addValue("name", leaveTypeName), (rs, i) -> rs.getLong(1));
        } else {
            throw new IllegalArgumentException("leaveTypeId 与 leaveTypeName 至少填写一个");
        }
        if (found.isEmpty()) {
            throw new IllegalArgumentException("假期类型不存在或不属于当前租户");
        }
        return found.get(0);
    }

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OA 写操作网关未装配，请确认部署在 server 模块");
        }
        return gateway;
    }

    private static Map<String, Object> objectArg(Map<String, Object> args, String key, boolean required, int maxKeys) {
        Object value = args == null ? null : args.get(key);
        if (value == null) {
            if (required) {
                throw new IllegalArgumentException(key + " 不能为空");
            }
            return new LinkedHashMap<>();
        }
        if (!(value instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException(key + " 必须是对象");
        }
        if (map.size() > maxKeys) {
            throw new IllegalArgumentException(key + " 最多 " + maxKeys + " 个字段");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            String k = String.valueOf(entry.getKey()).trim();
            if (k.isEmpty() || k.length() > 64 || k.startsWith("__")) {
                throw new IllegalArgumentException(key + " 字段名长度应为 1-64，且不能以 __ 开头");
            }
            Object v = entry.getValue();
            if (v != null && !(v instanceof String || v instanceof Number || v instanceof Boolean
                    || v instanceof List<?> || v instanceof Map<?, ?>)) {
                throw new IllegalArgumentException(key + "." + k + " 类型不支持");
            }
            out.put(k, v);
        }
        return out;
    }

    private static boolean boolArg(Map<String, Object> args, String key, boolean def) {
        Object v = args == null ? null : args.get(key);
        if (v instanceof Boolean b) {
            return b;
        }
        return v != null && "true".equalsIgnoreCase(String.valueOf(v).trim());
    }
}