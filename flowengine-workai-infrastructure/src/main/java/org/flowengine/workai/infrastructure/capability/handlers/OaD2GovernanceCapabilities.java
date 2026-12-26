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
 * D2 协同办公治理域运行时能力（d2202.query/save ~ d2212.query/save，共 22 条）：
 * 把契约动作码注册为同名能力码，使契约可进入 {@code spec/mapping/action-capability.json}。
 *
 * <p>统一约束：
 * <ul>
 *   <li>一律经 {@link OaActionGateway#invokeAction} 走 Action 网关：Manifest/权限/Policy/风险/HITL/幂等/审计
 *       全部由网关承担，本类不直写任何业务表（G3 写通道合规）。</li>
 *   <li>能力码与契约动作码同名，映射关系一一对应；参数 Schema 与
 *       {@code spec/schema/action/<action>.input.json} 对齐（保留 required，additionalProperties=false）。</li>
 *   <li>每次调用使用独立 requestKey（UUID），不与 AiCompat 兼容层、Agent OS 的幂等键冲突。</li>
 * </ul>
 */
@Configuration
public class OaD2GovernanceCapabilities {

    private static final String QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"status\":{\"type\":\"string\",\"maxLength\":40,\"description\":\"投影记录状态过滤（如 APPLIED），可空\"}},"
            + "\"required\":[],\"additionalProperties\":false}";

    private static final String REQ_KEY_PROP =
            "\"requestKey\":{\"type\":\"string\",\"maxLength\":128,\"description\":\"幂等键，可空；缺省由执行器生成 UUID\"}";

    private static final String D2202_SAVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"title\":{\"type\":\"string\",\"minLength\":1,\"maxLength\":300,\"description\":\"协同任务标题，必填，不超过300字\"},"
            + "\"description\":{\"type\":\"string\",\"maxLength\":5000,\"description\":\"协同任务描述，可空，不超过5000字\"},"
            + REQ_KEY_PROP + "},"
            + "\"required\":[\"title\"],\"additionalProperties\":false}";

    private static final String D2203_SAVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + REQ_KEY_PROP + "},"
            + "\"required\":[],\"additionalProperties\":false}";

    private static final String D2204_SAVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"title\":{\"type\":\"string\",\"minLength\":1,\"maxLength\":200,\"description\":\"日程标题，必填，不超过200字\"},"
            + "\"startAt\":{\"type\":\"string\",\"description\":\"开始时间（ISO-8601 本地日期时间，如 2026-12-25T09:00:00），必填\"},"
            + "\"endAt\":{\"type\":\"string\",\"description\":\"结束时间（ISO-8601 本地日期时间，须晚于开始时间），必填\"},"
            + REQ_KEY_PROP + "},"
            + "\"required\":[\"title\",\"startAt\",\"endAt\"],\"additionalProperties\":false}";

    private static final String D2205_SAVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"meetingId\":{\"type\":\"string\",\"pattern\":\"^[0-9]+$\",\"description\":\"会议ID（数字字符串），必填\"},"
            + "\"minutes\":{\"type\":\"string\",\"description\":\"会议纪要，可空\"},"
            + REQ_KEY_PROP + "},"
            + "\"required\":[\"meetingId\"],\"additionalProperties\":false}";

    private static final String D2206_SAVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"roomId\":{\"type\":\"string\",\"pattern\":\"^[0-9]+$\",\"description\":\"会议室ID（数字字符串），必填\"},"
            + "\"date\":{\"type\":\"string\",\"description\":\"预定日期（yyyy-MM-dd），必填\"},"
            + "\"startAt\":{\"type\":\"string\",\"description\":\"开始时间（HH:mm），必填\"},"
            + "\"endAt\":{\"type\":\"string\",\"description\":\"结束时间（HH:mm，须晚于开始时间），必填\"},"
            + REQ_KEY_PROP + "},"
            + "\"required\":[\"roomId\",\"date\",\"startAt\",\"endAt\"],\"additionalProperties\":false}";

    private static final String D2207_SAVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"sessionId\":{\"type\":\"string\",\"minLength\":1,\"description\":\"IM 会话ID，必填\"},"
            + "\"content\":{\"type\":\"string\",\"description\":\"回复草稿内容，可空；命中敏感/脚本注入片段时拒绝\"},"
            + REQ_KEY_PROP + "},"
            + "\"required\":[\"sessionId\"],\"additionalProperties\":false}";

    private static final String D2208_SAVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"title\":{\"type\":\"string\",\"minLength\":1,\"description\":\"公告/制度标题，必填\"},"
            + "\"version\":{\"type\":\"string\",\"minLength\":1,\"description\":\"制度版本（作为 docCode/bizKey），必填\"},"
            + "\"content\":{\"type\":\"string\",\"description\":\"公告/制度正文，可空\"},"
            + REQ_KEY_PROP + "},"
            + "\"required\":[\"title\",\"version\"],\"additionalProperties\":false}";

    private static final String D2209_SAVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"fileId\":{\"type\":\"string\",\"pattern\":\"^[0-9]+$\",\"description\":\"文件ID（数字字符串），必填\"},"
            + "\"newName\":{\"type\":\"string\",\"minLength\":1,\"description\":\"新文件名，必填\"},"
            + REQ_KEY_PROP + "},"
            + "\"required\":[\"fileId\",\"newName\"],\"additionalProperties\":false}";

    private static final String D2210_SAVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"title\":{\"type\":\"string\",\"minLength\":1,\"description\":\"资讯标题，必填\"},"
            + "\"columnCode\":{\"type\":\"string\",\"minLength\":1,\"description\":\"发布栏目编码，必填（须为信息系统配置中已勾选的发布栏目，否则委派拒绝）\"},"
            + "\"content\":{\"type\":\"string\",\"description\":\"资讯正文，可空；命中脚本注入片段时拒绝\"},"
            + REQ_KEY_PROP + "},"
            + "\"required\":[\"title\",\"columnCode\"],\"additionalProperties\":false}";

    private static final String D2211_SAVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"title\":{\"type\":\"string\",\"minLength\":1,\"maxLength\":200,\"description\":\"问答标题，必填，不超过200字\"},"
            + "\"content\":{\"type\":\"string\",\"minLength\":1,\"maxLength\":50000,\"description\":\"问答正文，必填，不超过50000字；命中不安全片段时拒绝\"},"
            + "\"categoryId\":{\"type\":\"integer\",\"minimum\":1,\"description\":\"问答分类ID（qa_category.id），必填，须存在且启用\"},"
            + REQ_KEY_PROP + "},"
            + "\"required\":[\"title\",\"content\",\"categoryId\"],\"additionalProperties\":false}";

    private static final String D2212_SAVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"sessionId\":{\"type\":\"string\",\"pattern\":\"^[0-9]+$\",\"description\":\"考试会话ID（数字字符串），必填\"},"
            + REQ_KEY_PROP + "},"
            + "\"required\":[\"sessionId\"],\"additionalProperties\":false}";

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways == null ? null : gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OaActionGateway 未装配，D2 协同办公能力不可用");
        }
        return gateway;
    }

    /** 统一委派：经 Action 网关真实执行（agent=true，dryRun=false），独立幂等键。 */
    private static Map<String, Object> invoke(OaActionGateway gateway, CapabilityContext ctx,
                                              Map<String, Object> args, String actionCode) {
        String requestKey = "kernel:" + actionCode + ":" + UUID.randomUUID();
        return gateway.invokeAction(ctx.tenantId(), ctx.userId(), actionCode, null,
                args == null ? Map.of() : args, requestKey, true, null, Boolean.FALSE);
    }

    @Bean
    WaCapabilityHandler d2202Query(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2202.query", "查询协同任务生命周期投影记录",
                "按状态查询协同任务生命周期的 AI 双轨投影记录（租户隔离，只读）",
                "D2 协同办公", "READ", QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2202.query"));
    }

    @Bean
    WaCapabilityHandler d2202Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2202.save", "创建协同任务并记录 AI 投影",
                "创建协同任务并记录 AI 双轨投影（委派 collab.task.create，requestKey 幂等，经 Action 网关审计）",
                "D2 协同办公", "WRITE", D2202_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2202.save"));
    }

    @Bean
    WaCapabilityHandler d2203Query(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2203.query", "查询个人事项汇总投影记录",
                "按状态查询个人事项汇总的 AI 双轨投影记录（租户隔离，只读）",
                "D2 协同办公", "READ", QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2203.query"));
    }

    @Bean
    WaCapabilityHandler d2203Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2203.save", "生成个人事项汇总并记录 AI 投影",
                "按当前登录人生成个人事项汇总并记录 AI 双轨投影（委派 personal.items.summary，requestKey 幂等）",
                "D2 协同办公", "WRITE", D2203_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2203.save"));
    }

    @Bean
    WaCapabilityHandler d2204Query(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2204.query", "查询日程创建投影记录",
                "按状态查询日程创建的 AI 双轨投影记录（租户隔离，只读）",
                "D2 协同办公", "READ", QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2204.query"));
    }

    @Bean
    WaCapabilityHandler d2204Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2204.save", "创建日程并记录 AI 投影",
                "创建个人日程并记录 AI 双轨投影（委派 schedule.create，requestKey 幂等，经 Action 网关审计）",
                "D2 协同办公", "WRITE", D2204_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2204.save"));
    }

    @Bean
    WaCapabilityHandler d2205Query(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2205.query", "查询会议归档投影记录",
                "按状态查询会议归档的 AI 双轨投影记录（租户隔离，只读）",
                "D2 协同办公", "READ", QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2205.query"));
    }

    @Bean
    WaCapabilityHandler d2205Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2205.save", "归档会议并记录 AI 投影",
                "归档会议并记录 AI 双轨投影（委派 meeting.archive，requestKey 幂等，经 Action 网关审计）",
                "D2 协同办公", "WRITE", D2205_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2205.save"));
    }

    @Bean
    WaCapabilityHandler d2206Query(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2206.query", "查询会议室预约投影记录",
                "按状态查询会议室预约的 AI 双轨投影记录（租户隔离，只读）",
                "D2 协同办公", "READ", QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2206.query"));
    }

    @Bean
    WaCapabilityHandler d2206Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2206.save", "预定会议室并记录 AI 投影",
                "预定会议室并记录 AI 双轨投影（冲突检测后委派 room.booking.create，requestKey 幂等）",
                "D2 协同办公", "WRITE", D2206_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2206.save"));
    }

    @Bean
    WaCapabilityHandler d2207Query(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2207.query", "查询 IM 回复草稿投影记录",
                "按状态查询 IM 回复草稿的 AI 双轨投影记录（租户隔离，只读）",
                "D2 协同办公", "READ", QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2207.query"));
    }

    @Bean
    WaCapabilityHandler d2207Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2207.save", "记录 IM 回复草稿并落 AI 投影",
                "记录 IM 回复草稿并落 AI 双轨投影（敏感/脚本片段拦截，委派 im.draft，requestKey 幂等）",
                "D2 协同办公", "WRITE", D2207_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2207.save"));
    }

    @Bean
    WaCapabilityHandler d2208Query(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2208.query", "查询公告/制度策略投影记录",
                "按状态查询公告/制度策略的 AI 双轨投影记录（租户隔离，只读）",
                "D2 协同办公", "READ", QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2208.query"));
    }

    @Bean
    WaCapabilityHandler d2208Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2208.save", "发布公告/制度策略并记录 AI 投影",
                "发布公告/制度策略并记录 AI 双轨投影（写 sys_d2_notice_policy 并归档旧 ACTIVE，委派 notice.publish）",
                "D2 协同办公", "WRITE", D2208_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2208.save"));
    }

    @Bean
    WaCapabilityHandler d2209Query(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2209.query", "查询文件共享投影记录",
                "按状态查询文件共享/重命名的 AI 双轨投影记录（租户隔离，只读）",
                "D2 协同办公", "READ", QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2209.query"));
    }

    @Bean
    WaCapabilityHandler d2209Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2209.save", "受控重命名共享文件并记录 AI 投影",
                "受控重命名共享文件并记录 AI 双轨投影（委派 file.share，requestKey 幂等，经 Action 网关审计）",
                "D2 协同办公", "WRITE", D2209_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2209.save"));
    }

    @Bean
    WaCapabilityHandler d2210Query(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2210.query", "查询资讯 AI 草稿投影记录",
                "按状态查询资讯 AI 草稿的 AI 双轨投影记录（租户隔离，只读）",
                "D2 协同办公", "READ", QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2210.query"));
    }

    @Bean
    WaCapabilityHandler d2210Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2210.save", "生成资讯 AI 草稿并记录 AI 投影",
                "生成资讯 AI 草稿并记录 AI 双轨投影（脚本注入拦截，委派 info.ai.draft，requestKey 幂等）",
                "D2 协同办公", "WRITE", D2210_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2210.save"));
    }

    @Bean
    WaCapabilityHandler d2211Query(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2211.query", "查询问答 AI 回答投影记录",
                "按状态查询问答 AI 回答的 AI 双轨投影记录（租户隔离，只读）",
                "D2 协同办公", "READ", QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2211.query"));
    }

    @Bean
    WaCapabilityHandler d2211Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2211.save", "生成问答 AI 回答草稿并记录 AI 投影",
                "生成问答 AI 回答并记录 AI 双轨投影（不安全片段拦截，委派 qa.ai.answer，requestKey 幂等）",
                "D2 协同办公", "WRITE", D2211_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2211.save"));
    }

    @Bean
    WaCapabilityHandler d2212Query(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2212.query", "查询考试提交投影记录",
                "按状态查询考试提交的 AI 双轨投影记录（租户隔离，只读）",
                "D2 协同办公", "READ", QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2212.query"));
    }

    @Bean
    WaCapabilityHandler d2212Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d2212.save", "提交考试并记录 AI 投影",
                "提交考试并记录 AI 双轨投影（委派 exam.submit，requestKey 幂等，经 Action 网关审计）",
                "D2 协同办公", "WRITE", D2212_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d2212.save"));
    }
}
