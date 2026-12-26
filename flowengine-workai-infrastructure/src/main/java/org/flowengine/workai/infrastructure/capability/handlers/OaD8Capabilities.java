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
 * D8 治理域运行时能力（社区/内容/考试/知识/问答，共 18 条）：
 * 把规划态 Action 契约注册为同名能力码，使契约可进入 {@code spec/mapping/action-capability.json}。
 *
 * <p>统一约束：
 * <ul>
 *   <li>一律经 {@link OaActionGateway#invokeAction} 走 Action 网关：Manifest/权限/Policy/风险/HITL/幂等/审计
 *       全部由网关承担，本类不直写任何业务表（G3 写通道合规）。</li>
 *   <li>能力码与契约动作码同名，映射关系一一对应；参数 Schema 与
 *       {@code spec/schema/action/<action>.input.json} 对齐（保留关键 required）。</li>
 *   <li>每次调用使用独立 requestKey（UUID），不与 AiCompat 兼容层、Agent OS 的幂等键冲突。</li>
 *   <li>agent_allowed=false 的动作交由网关返回 ACTION_AGENT_FORBIDDEN，不绕过、不伪装成功。</li>
 * </ul>
 */
@Configuration
public class OaD8Capabilities {

    private static final String COMMUNITY_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"subjectType\":{\"type\":\"string\",\"description\":\"社区对象类型：POST/VOTE/ACTIVITY/REPORT/APPEAL，必填\"},"
            + "\"status\":{\"type\":\"string\",\"description\":\"状态过滤，可空\"}},"
            + "\"required\":[\"subjectType\"],\"additionalProperties\":true}";

    private static final String COMMUNITY_MODERATE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"subjectType\":{\"type\":\"string\",\"description\":\"社区对象类型，必填\"},"
            + "\"subjectId\":{\"type\":\"string\",\"description\":\"对象ID（数字字符串），可空\"},"
            + "\"decision\":{\"type\":\"string\",\"description\":\"审核动作：PUBLISH/REJECT/CLOSE，必填\"},"
            + "\"reason\":{\"type\":\"string\",\"description\":\"审核原因，可空\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"required\":[\"subjectType\"],\"additionalProperties\":true}";

    private static final String COMMUNITY_APPEAL_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"subjectId\":{\"type\":\"string\",\"description\":\"被驳回对象ID（数字字符串），必填\"},"
            + "\"reason\":{\"type\":\"string\",\"description\":\"申诉原因，可空\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"required\":[\"subjectId\"],\"additionalProperties\":true}";

    private static final String COMMUNITY_POINTS_ADJUST_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"actorId\":{\"type\":\"string\",\"description\":\"积分账户员工ID（数字字符串），必填\"},"
            + "\"pointsDelta\":{\"type\":\"string\",\"description\":\"积分变动值（非0整数），必填\"},"
            + "\"reason\":{\"type\":\"string\",\"description\":\"调整原因，可空\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"required\":[\"actorId\"],\"additionalProperties\":true}";

    private static final String CONTENT_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"contentType\":{\"type\":\"string\",\"description\":\"内容类型：ARTICLE/CAROUSEL/ANNOUNCEMENT/COLUMN，必填\"},"
            + "\"status\":{\"type\":\"string\",\"description\":\"状态过滤，可空\"},"
            + "\"columnCode\":{\"type\":\"string\",\"description\":\"栏目编码，可空\"}},"
            + "\"required\":[\"contentType\"],\"additionalProperties\":true}";

    private static final String CONTENT_DRAFT_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"contentType\":{\"type\":\"string\",\"description\":\"内容类型：ARTICLE/CAROUSEL/ANNOUNCEMENT/COLUMN，必填\"},"
            + "\"title\":{\"type\":\"string\",\"description\":\"标题，可空\"},"
            + "\"summary\":{\"type\":\"string\",\"description\":\"摘要，可空\"},"
            + "\"tags\":{\"type\":\"string\",\"description\":\"标签，可空\"},"
            + "\"columnCode\":{\"type\":\"string\",\"description\":\"栏目编码，可空\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"required\":[\"contentType\"],\"additionalProperties\":true}";

    private static final String CONTENT_REVIEW_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"id\":{\"type\":\"string\",\"description\":\"内容ID（数字字符串），必填\"},"
            + "\"decision\":{\"type\":\"string\",\"description\":\"审核动作：PUBLISH/REJECT/OFFLINE，必填\"},"
            + "\"auditNote\":{\"type\":\"string\",\"description\":\"审核意见，可空\"}},"
            + "\"required\":[\"id\"],\"additionalProperties\":true}";

    private static final String EXAM_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"examId\":{\"type\":\"string\",\"description\":\"考试ID（数字字符串），必填\"},"
            + "\"status\":{\"type\":\"string\",\"description\":\"状态过滤，可空\"}},"
            + "\"required\":[\"examId\"],\"additionalProperties\":true}";

    private static final String EXAM_GRADE_AI_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"examId\":{\"type\":\"string\",\"description\":\"考试ID（数字字符串），必填\"},"
            + "\"answerSheetId\":{\"type\":\"string\",\"description\":\"答卷ID（数字字符串），可空\"},"
            + "\"aiScore\":{\"type\":\"string\",\"description\":\"AI 评分建议（0..100，数字字符串），可空\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"required\":[\"examId\"],\"additionalProperties\":true}";

    private static final String EXAM_SCORE_REVIEW_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"examId\":{\"type\":\"string\",\"description\":\"考试ID（数字字符串），必填\"},"
            + "\"answerSheetId\":{\"type\":\"string\",\"description\":\"答卷ID（数字字符串），可空\"},"
            + "\"humanScore\":{\"type\":\"string\",\"description\":\"人工复核成绩（0..100，数字字符串），可空\"},"
            + "\"publish\":{\"type\":\"string\",\"description\":\"是否发布：true/false 或 1/0，缺省 false\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"required\":[\"examId\"],\"additionalProperties\":true}";

    private static final String EXAM_CHEAT_FLAG_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"examId\":{\"type\":\"string\",\"description\":\"考试ID（数字字符串），必填\"},"
            + "\"answerSheetId\":{\"type\":\"string\",\"description\":\"答卷ID（数字字符串），可空\"},"
            + "\"reason\":{\"type\":\"string\",\"description\":\"作弊标记原因，可空\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"required\":[\"examId\"],\"additionalProperties\":true}";

    private static final String KNOWLEDGE_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"knowledgeType\":{\"type\":\"string\",\"description\":\"知识类型：NOTE/KNOWLEDGE/POLICY/DOCUMENT，必填\"},"
            + "\"status\":{\"type\":\"string\",\"description\":\"状态过滤，可空\"},"
            + "\"keyword\":{\"type\":\"string\",\"description\":\"标题/来源关键词，可空\"}},"
            + "\"required\":[\"knowledgeType\"],\"additionalProperties\":true}";

    private static final String KNOWLEDGE_DRAFT_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"knowledgeType\":{\"type\":\"string\",\"description\":\"知识类型：NOTE/KNOWLEDGE/POLICY/DOCUMENT，必填\"},"
            + "\"sourceId\":{\"type\":\"string\",\"description\":\"来源标识，可空\"},"
            + "\"title\":{\"type\":\"string\",\"description\":\"标题，可空\"},"
            + "\"aiSummary\":{\"type\":\"string\",\"description\":\"AI 摘要草稿，可空\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"required\":[\"knowledgeType\"],\"additionalProperties\":true}";

    private static final String KNOWLEDGE_REGISTER_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"knowledgeType\":{\"type\":\"string\",\"description\":\"知识类型：NOTE/KNOWLEDGE/POLICY/DOCUMENT，必填\"},"
            + "\"sourceId\":{\"type\":\"string\",\"description\":\"来源标识，可空\"},"
            + "\"sourceVersion\":{\"type\":\"string\",\"description\":\"来源版本，可空\"},"
            + "\"visibility\":{\"type\":\"string\",\"description\":\"可见范围：PRIVATE/DEPARTMENT/TENANT，可空\"},"
            + "\"sourceTrace\":{\"type\":\"string\",\"description\":\"来源追踪（须含来源标识与版本），可空\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"required\":[\"knowledgeType\"],\"additionalProperties\":true}";

    private static final String KNOWLEDGE_EXPIRE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"id\":{\"type\":\"string\",\"description\":\"知识ID（数字字符串），必填\"},"
            + "\"reason\":{\"type\":\"string\",\"description\":\"过期原因，可空\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"required\":[\"id\"],\"additionalProperties\":true}";

    private static final String QA_DUPLICATE_CHECK_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"questionId\":{\"type\":\"string\",\"description\":\"问题ID（数字字符串），必填\"},"
            + "\"content\":{\"type\":\"string\",\"description\":\"候选回答内容，可空\"}},"
            + "\"required\":[\"questionId\"],\"additionalProperties\":true}";

    private static final String QA_DRAFT_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"questionId\":{\"type\":\"string\",\"description\":\"问题ID（数字字符串），必填\"},"
            + "\"content\":{\"type\":\"string\",\"description\":\"AI 回答草稿内容，可空\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"required\":[\"questionId\"],\"additionalProperties\":true}";

    private static final String QA_ADOPT_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"questionId\":{\"type\":\"string\",\"description\":\"问题ID（数字字符串），必填\"},"
            + "\"answerId\":{\"type\":\"string\",\"description\":\"回答ID（数字字符串），可空\"},"
            + "\"bountyPoints\":{\"type\":\"string\",\"description\":\"悬赏积分（整数，缺省 0）\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"required\":[\"questionId\"],\"additionalProperties\":true}";

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways == null ? null : gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OaActionGateway 未装配");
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
    WaCapabilityHandler d8CommunityQuery(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.community.query", "查询社区治理记录",
                "按租户查询社区审核、申诉与积分流水（只读）",
                "D8 治理", "READ", COMMUNITY_QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.community.query"));
    }

    @Bean
    WaCapabilityHandler d8CommunityModerate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.community.moderate", "社区内容审核",
                "对帖子/投票/活动/举报执行人工审核并记录风险分与事件（写操作，需人工确认，禁止 Agent 自动执行）",
                "D8 治理", "WRITE", COMMUNITY_MODERATE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.community.moderate"));
    }

    @Bean
    WaCapabilityHandler d8CommunityAppeal(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.community.appeal", "提交社区申诉",
                "为被驳回内容登记申诉并进入人工复核（写操作，经 Action 网关审计）",
                "D8 治理", "WRITE", COMMUNITY_APPEAL_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.community.appeal"));
    }

    @Bean
    WaCapabilityHandler d8CommunityPointsAdjust(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.community.points.adjust", "积分调整审计",
                "人工确认后执行积分增减并写入积分流水（写操作，需人工审批，禁止 Agent 自动执行）",
                "D8 治理", "WRITE", COMMUNITY_POINTS_ADJUST_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.community.points.adjust"));
    }

    @Bean
    WaCapabilityHandler d8ContentQuery(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.content.query", "查询内容治理记录",
                "按租户与栏目查询内容草稿、审核与发布记录（只读）",
                "D8 治理", "READ", CONTENT_QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.content.query"));
    }

    @Bean
    WaCapabilityHandler d8ContentDraft(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.content.draft", "生成内容草稿",
                "按栏目与内容类型生成文章/轮播/公告草稿，拦截脚本注入且不自动发布（写操作）",
                "D8 治理", "WRITE", CONTENT_DRAFT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.content.draft"));
    }

    @Bean
    WaCapabilityHandler d8ContentReview(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.content.review", "人工审核内容",
                "内容管理员确认后发布、驳回或下线内容（写操作，需人工审批，禁止 Agent 自动执行）",
                "D8 治理", "WRITE", CONTENT_REVIEW_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.content.review"));
    }

    @Bean
    WaCapabilityHandler d8ExamQuery(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.exam.query", "查询考试治理记录",
                "按租户查询阅卷评分、复核分差与防作弊记录（只读）",
                "D8 治理", "READ", EXAM_QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.exam.query"));
    }

    @Bean
    WaCapabilityHandler d8ExamGradeAi(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.exam.grade.ai", "AI 辅助阅卷",
                "对已提交答卷生成 AI 评分建议，不发布最终成绩（写操作）",
                "D8 治理", "WRITE", EXAM_GRADE_AI_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.exam.grade.ai"));
    }

    @Bean
    WaCapabilityHandler d8ExamScoreReview(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.exam.score.review", "人工复核并发布成绩",
                "教师复核 AI 评分并录入最终成绩，确认后发布并记录分差审计（写操作，需人工审批，禁止 Agent 自动执行）",
                "D8 治理", "WRITE", EXAM_SCORE_REVIEW_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.exam.score.review"));
    }

    @Bean
    WaCapabilityHandler d8ExamCheatFlag(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.exam.cheat.flag", "标记考试作弊风险",
                "人工确认后标记防作弊异常并冻结答卷成绩发布（写操作，需人工审批，禁止 Agent 自动执行）",
                "D8 治理", "WRITE", EXAM_CHEAT_FLAG_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.exam.cheat.flag"));
    }

    @Bean
    WaCapabilityHandler d8KnowledgeQuery(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.knowledge.query", "权限内知识检索",
                "按租户、可见范围与所有者裁剪后返回知识条目（只读，个人笔记严格隔离）",
                "D8 治理", "READ", KNOWLEDGE_QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.knowledge.query"));
    }

    @Bean
    WaCapabilityHandler d8KnowledgeDraft(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.knowledge.draft", "生成知识摘要草稿",
                "为笔记/知识/制度生成摘要草稿并保留来源指针，不直接入库生效（写操作）",
                "D8 治理", "WRITE", KNOWLEDGE_DRAFT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.knowledge.draft"));
    }

    @Bean
    WaCapabilityHandler d8KnowledgeRegister(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.knowledge.register", "登记知识资产与版本",
                "人工确认后登记知识来源、版本与可见范围（写操作，禁止 Agent 自动执行）",
                "D8 治理", "WRITE", KNOWLEDGE_REGISTER_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.knowledge.register"));
    }

    @Bean
    WaCapabilityHandler d8KnowledgeExpire(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.knowledge.expire", "标记知识过期",
                "人工确认后标记制度或知识过期并发出可发现事件（写操作，禁止 Agent 自动执行）",
                "D8 治理", "WRITE", KNOWLEDGE_EXPIRE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.knowledge.expire"));
    }

    @Bean
    WaCapabilityHandler d8QaDuplicateCheck(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.qa.duplicate.check", "问答重复检测",
                "按租户与问题维度检查重复回答与重复提问风险（只读）",
                "D8 治理", "READ", QA_DUPLICATE_CHECK_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.qa.duplicate.check"));
    }

    @Bean
    WaCapabilityHandler d8QaDraft(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.qa.draft", "生成 AI 回答草稿",
                "生成带 AI 标识的回答草稿并计算与既有回答的重复度，不直接采纳或结算（写操作）",
                "D8 治理", "WRITE", QA_DRAFT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.qa.draft"));
    }

    @Bean
    WaCapabilityHandler d8QaAdopt(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d8.qa.adopt", "采纳回答并结算悬赏",
                "人工确认采纳最佳答案并一次性结算悬赏积分（写操作，需人工审批，禁止 Agent 自动执行）",
                "D8 治理", "WRITE", QA_ADOPT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d8.qa.adopt"));
    }
}
