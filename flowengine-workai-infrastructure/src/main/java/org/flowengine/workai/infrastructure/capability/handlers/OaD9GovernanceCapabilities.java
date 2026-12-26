package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.Map;
import java.util.UUID;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * D9 治理域运行时能力（统一身份 / 移动端工作台 / 开放平台插件 / 支付订单，共 4 条）：
 * 把规划态 Action 契约注册为同名能力码。
 *
 * <p>统一约束：
 * <ul>
 *   <li>一律经 {@link OaActionGateway#invokeAction} 走 Action 网关：Manifest/权限/Policy/风险/HITL/幂等/审计
 *       全部由网关承担，本类不直写任何业务表（G3 写通道合规）。</li>
 *   <li>能力码与契约动作码同名，映射关系一一对应；参数 Schema 与
 *       {@code spec/schema/action/<action>.input.json} 对齐（保留关键 required）。</li>
 *   <li>每次调用使用独立 requestKey（UUID），不与 AiCompat 兼容层、Agent OS 的幂等键冲突。</li>
 *   <li>agent_allowed=false / L4 的动作交由网关返回 ACTION_AGENT_FORBIDDEN，不绕过、不伪装成功。</li>
 * </ul>
 */
@Configuration
public class OaD9GovernanceCapabilities {

    private static final String IDENTITY_LINK_SCHEMA = "{\"type\":\"object\",\"required\":[\"provider\",\"externalId\","
            + "\"userId\",\"challengeId\",\"code\",\"secret\"],\"properties\":{"
            + "\"provider\":{\"type\":\"string\",\"enum\":[\"WECOM\",\"DINGTALK\",\"FEISHU\",\"SMS\",\"EMAIL\"],"
            + "\"description\":\"身份提供方白名单，必填\"},"
            + "\"externalId\":{\"type\":\"string\",\"description\":\"外部身份唯一标识，必填\"},"
            + "\"userId\":{\"type\":\"integer\",\"minimum\":1,\"description\":\"内部员工ID（大于0），必填\"},"
            + "\"challengeId\":{\"type\":\"string\",\"description\":\"一次性验证码挑战ID，必填\"},"
            + "\"code\":{\"type\":\"string\",\"description\":\"挑战验证码，必填\"},"
            + "\"secret\":{\"type\":\"string\",\"description\":\"挑战密钥，必填\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"additionalProperties\":false}";

    private static final String MOBILE_SYNC_ACK_SCHEMA = "{\"type\":\"object\",\"required\":[\"deviceId\",\"syncCursor\"],"
            + "\"properties\":{"
            + "\"deviceId\":{\"type\":\"string\",\"description\":\"设备标识，必填\"},"
            + "\"syncCursor\":{\"type\":\"string\",\"description\":\"已确认的同步游标，必填\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"additionalProperties\":false}";

    private static final String OPEN_PLUGIN_INSTALL_SCHEMA = "{\"type\":\"object\",\"required\":[\"pluginCode\","
            + "\"version\",\"manifest\",\"signature\",\"secret\",\"scopes\"],\"properties\":{"
            + "\"pluginCode\":{\"type\":\"string\",\"description\":\"插件编码，必填\"},"
            + "\"version\":{\"type\":\"string\",\"description\":\"插件版本，必填\"},"
            + "\"manifest\":{\"type\":\"string\",\"description\":\"插件清单原文，必填\"},"
            + "\"signature\":{\"type\":\"string\",\"description\":\"清单 HMAC 签名，必填\"},"
            + "\"secret\":{\"type\":\"string\",\"description\":\"签名密钥，必填\"},"
            + "\"scopes\":{\"type\":\"array\",\"items\":{\"type\":\"string\",\"enum\":[\"read:object\","
            + "\"write:task\",\"read:notice\",\"notify:webhook\"]},\"description\":\"授权 scope 白名单，必填\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"additionalProperties\":false}";

    private static final String PAYMENT_ORDER_CREATE_SCHEMA = "{\"type\":\"object\",\"required\":[\"orderNo\","
            + "\"amountCents\",\"channel\"],\"properties\":{"
            + "\"orderNo\":{\"type\":\"string\",\"description\":\"商户订单号（不超过64字符），必填\"},"
            + "\"amountCents\":{\"type\":\"integer\",\"minimum\":1,\"description\":\"订单金额（分，大于0），必填\"},"
            + "\"channel\":{\"type\":\"string\",\"enum\":[\"WECHAT_PAY\",\"ALIPAY\",\"OFFLINE\",\"BANK_TRANSFER\"],"
            + "\"description\":\"支付渠道白名单，必填\"},"
            + "\"aiOriginated\":{\"type\":\"boolean\",\"description\":\"是否 AI 发起，缺省 true（强制人工接手）\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"additionalProperties\":false}";

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways == null ? null : gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OaActionGateway 未装配，D9 治理能力不可用");
        }
        return gateway;
    }

    /** 统一委派：经 Action 网关真实执行（agent=true，dryRun=false），独立幂等键。 */
    private static Map<String, Object> invoke(OaActionGateway gateway, CapabilityContext ctx,
                                              String actionCode, Map<String, Object> args) {
        String requestKey = "kernel:" + actionCode + ":" + UUID.randomUUID();
        return gateway.invokeAction(ctx.tenantId(), ctx.userId(), actionCode, null,
                args == null ? Map.of() : args, requestKey, true, null, Boolean.FALSE);
    }

    @Bean
    WaCapabilityHandler d9IdentityFederationCreate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d9-identity-federation.create", "绑定统一身份映射",
                "通过验证码挑战核验后绑定外部身份与内部用户的统一身份映射（L3 写操作，含验证码/密钥，禁止 Agent 自动执行）",
                "D9 治理", "WRITE", IDENTITY_LINK_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, "d9-identity-federation.create", args));
    }

    @Bean
    WaCapabilityHandler d9MobileWorkbenchCreate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d9-mobile-workbench.create", "确认移动端/企微工作台同步游标",
                "确认设备同步游标并幂等写入 ACKED 同步投影，落 D9MobileSynced 事件（L2 写操作，需人工确认）",
                "D9 治理", "WRITE", MOBILE_SYNC_ACK_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, "d9-mobile-workbench.create", args));
    }

    @Bean
    WaCapabilityHandler d9OpenPlatformCreate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d9-open-platform.create", "安装开放平台插件",
                "校验清单签名后安装开放平台插件并记录授权 scope，落 D9PluginInstalled 事件（L3 写操作，需人工确认）",
                "D9 治理", "WRITE", OPEN_PLUGIN_INSTALL_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, "d9-open-platform.create", args));
    }

    @Bean
    WaCapabilityHandler d9PaymentGovernanceCreate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d9-payment-governance.create", "创建支付订单并标记人工接手治理",
                "创建支付订单并标记人工接手/对账治理，AI 发起订单强制 hitlRequired=true（L4 写操作，需人工审批，禁止 Agent 自动执行）",
                "D9 治理", "WRITE", PAYMENT_ORDER_CREATE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, "d9-payment-governance.create", args));
    }
}
