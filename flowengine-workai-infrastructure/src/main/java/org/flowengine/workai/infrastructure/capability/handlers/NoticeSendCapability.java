package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/** 写操作：向指定员工发送一条站内通知（进入现有 fe_oa_notice 未读列表）。 */
@Component
public class NoticeSendCapability implements WaCapabilityHandler {

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectProvider<OaActionGateway> gateways;

    public NoticeSendCapability(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        this.jdbc = jdbc;
        this.gateways = gateways;
    }

    @Override
    public String code() {
        return "notice.send";
    }

    @Override
    public String name() {
        return "发送站内通知";
    }

    @Override
    public String description() {
        return "以当前员工身份向指定员工发送一条站内通知（写操作，需要审批）";
    }

    @Override
    public String category() {
        return "消息";
    }

    @Override
    public String sideEffect() {
        return "WRITE";
    }

    @Override
    public String parametersSchema() {
        return "{\"type\":\"object\",\"properties\":{"
                + "\"toUserId\":{\"type\":\"string\",\"description\":\"接收人员工ID（数字字符串）\"},"
                + "\"content\":{\"type\":\"string\",\"description\":\"通知内容，不超过500字\"}},"
                + "\"required\":[\"toUserId\",\"content\"],\"additionalProperties\":false}";
    }

    @Override
    public Map<String, Object> execute(CapabilityContext ctx, Map<String, Object> args) {
        OaActionGateway gateway = requireGateway(gateways);
        String toUserId = String.valueOf(args.getOrDefault("toUserId", "")).trim();
        String content = String.valueOf(args.getOrDefault("content", "")).trim();
        if (!toUserId.matches("\\d{1,20}")) {
            throw new IllegalArgumentException("toUserId 必须是数字用户ID");
        }
        if (content.isEmpty() || content.length() > 500) {
            throw new IllegalArgumentException("content 不能为空且不超过 500 字");
        }
        // 接收人存在性与租户归属为只读预检，领域 sendDirectNotice 会再次校验
        Long exists = jdbc.queryForObject("SELECT count(*) FROM sys_user WHERE user_id = :tid AND del_flag = '0' "
                        + "AND tenant_id = :t", new MapSqlParameterSource("tid", Long.parseLong(toUserId))
                        .addValue("t", ctx.tenantId()), Long.class);
        if (exists == null || exists == 0) {
            throw new IllegalArgumentException("接收人不存在或不属于当前租户：" + toUserId);
        }
        return gateway.sendNotice(ctx.tenantId(), ctx.userId(), toUserId, content);
    }

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OA 写操作网关未装配，请确认部署在 server 模块");
        }
        return gateway;
    }

    /** 供审批摘要使用：不依赖 JDBC 的纯参数读取 */
    public static List<String> requiredKeys() {
        return List.of("toUserId", "content");
    }
}