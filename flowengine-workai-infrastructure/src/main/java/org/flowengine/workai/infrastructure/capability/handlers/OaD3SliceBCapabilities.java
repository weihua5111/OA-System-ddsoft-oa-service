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
 * D3 治理域（B 片）能力处理器：把 12 条规划态 Action 契约（6 个领域 × save/act）
 * 注册为运行时能力码，使契约可以进入 {@code spec/mapping/action-capability.json} 的 mappings。
 *
 * <p>统一约束：
 * <ul>
 *   <li>一律经 {@link OaActionGateway#invokeAction} 走 Action 网关：Manifest/权限/Policy/风险/
 *       HITL/幂等/审计全部由网关承担，本类不直写任何业务表（G3 写通道合规）。</li>
 *   <li>能力码与契约动作码同名，映射关系一一对应；参数 Schema 与
 *       {@code spec/schema/action/<action>.input.json} 对齐。</li>
 *   <li>每次调用使用独立 requestKey（UUID），不与 AiCompat 兼容层、Agent OS 的幂等键冲突。</li>
 *   <li>网关拒绝（如 {@code agent_allowed=false} 的动作返回 ACTION_AGENT_FORBIDDEN）
 *       时原样返回 code/message，不伪装成功、不绕过。</li>
 * </ul>
 */
@Configuration
public class OaD3SliceBCapabilities {

    private static final String SAVE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"bizKey\":{\"type\":\"string\",\"description\":\"业务标识，必填\"},"
            + "\"payloadJson\":{\"type\":\"string\",\"description\":\"业务载荷 JSON 字符串，缺省 {}\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等请求键，缺省自动生成 UUID\"},"
            + "\"aiOriginated\":{\"type\":\"boolean\",\"description\":\"是否 AI 发起，缺省 true\"},"
            + "\"action\":{\"type\":\"string\",\"description\":\"动作标识（预留）\"},"
            + "\"id\":{\"type\":\"integer\",\"description\":\"记录 ID（预留）\"}"
            + "},\"required\":[\"bizKey\"]}";

    private static final String ACT_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"id\":{\"type\":\"integer\",\"description\":\"记录 ID，必填\"},"
            + "\"action\":{\"type\":\"string\",\"description\":\"受控动作，缺省为该能力的默认动作\"},"
            + "\"payloadJson\":{\"type\":\"string\",\"description\":\"动作载荷 JSON 字符串，缺省 {}\"},"
            + "\"bizKey\":{\"type\":\"string\",\"description\":\"业务标识（预留）\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等请求键（预留）\"},"
            + "\"aiOriginated\":{\"type\":\"boolean\",\"description\":\"是否 AI 发起（预留）\"}"
            + "},\"required\":[\"id\"]}";

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways == null ? null : gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OaActionGateway 未装配");
        }
        return gateway;
    }

    /** 统一委派：经 Action 网关真实执行（dryRun=false），独立幂等键。 */
    private static Map<String, Object> invoke(OaActionGateway gateway, CapabilityContext ctx,
                                              Map<String, Object> args, String actionCode) {
        String requestKey = "kernel:" + actionCode + ":" + UUID.randomUUID();
        return gateway.invokeAction(ctx.tenantId(), ctx.userId(), actionCode, null,
                args == null ? Map.of() : args, requestKey, true, null, Boolean.FALSE);
    }

    @Bean
    WaCapabilityHandler d30501Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30501.save", "Studio 项目保存",
                "保存 Studio 项目/页面/画布/组件配置（写操作，经 Action 网关审计；XSS 拦截并保留版本快照可回滚）",
                "D3 治理", "WRITE", SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d30501.save"));
    }

    @Bean
    WaCapabilityHandler d30501Act(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30501.act", "版本快照与回滚",
                "对 Studio 项目执行受控动作（仅支持 rollback：回滚到版本快照；需人工确认）",
                "D3 治理", "WRITE", ACT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d30501.act"));
    }

    @Bean
    WaCapabilityHandler d30502Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30502.save", "AI 页面草案生成",
                "保存 Studio AI 生成/编辑草案（写操作，仅接受 AI 生成草案；XSS 拦截）",
                "D3 治理", "WRITE", SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d30502.save"));
    }

    @Bean
    WaCapabilityHandler d30502Act(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30502.act", "人工应用与回退",
                "对 Studio AI 草案执行受控动作（仅支持 apply：人工应用 AI 草案；需人工确认）",
                "D3 治理", "WRITE", ACT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d30502.act"));
    }

    @Bean
    WaCapabilityHandler d30601Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30601.save", "表格/应用创建",
                "创建 Teable/低代码/超级业务应用（写操作，经 Action 网关审计）",
                "D3 治理", "WRITE", SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d30601.save"));
    }

    @Bean
    WaCapabilityHandler d30601Act(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30601.act", "记录字段类型校验",
                "对 Teable 应用执行受控动作（仅支持 addRecord：校验 NUMBER/BOOLEAN/TEXT 字段类型）",
                "D3 治理", "WRITE", ACT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d30601.act"));
    }

    @Bean
    WaCapabilityHandler d30701Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30701.save", "查询/报表定义",
                "保存代码生成/数据查询/报表定义（写操作，仅允许只读 SELECT）",
                "D3 治理", "WRITE", SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d30701.save"));
    }

    @Bean
    WaCapabilityHandler d30701Act(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30701.act", "沙箱校验与人工执行",
                "对查询定义执行受控动作（仅支持 execute：沙箱校验与人工执行；需人工确认）",
                "D3 治理", "WRITE", ACT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d30701.act"));
    }

    @Bean
    WaCapabilityHandler d30801Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30801.save", "文档/模板创建",
                "创建 OA Office/OnlyOffice 文档、表格或演示（写操作；docType 仅 DOC/SHEET/SLIDE）",
                "D3 治理", "WRITE", SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d30801.save"));
    }

    @Bean
    WaCapabilityHandler d30801Act(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30801.act", "OnlyOffice 回调与版本",
                "处理 OnlyOffice 文档回调（仅支持 callback：校验回调签名并递增版本、防重放）",
                "D3 治理", "WRITE", ACT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d30801.act"));
    }

    @Bean
    WaCapabilityHandler d30901Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30901.save", "桌面端同步记录",
                "保存桌面端与 Web 核心一致的同步记录（写操作；禁止落库明文凭据）",
                "D3 治理", "WRITE", SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d30901.save"));
    }

    @Bean
    WaCapabilityHandler d30901Act(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30901.act", "状态一致校验与降级",
                "桌面端与 Web 状态一致校验（默认 sync，可传 degrade 降级；断网/弱网不丢状态）",
                "D3 治理", "WRITE", ACT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d30901.act"));
    }
}
