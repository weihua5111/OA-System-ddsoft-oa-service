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
 * D5 项目、任务、OKR、指标与经营报表域运行时能力（24 条）：
 * 把 D5 Action 契约注册为同名能力码，使 Agent 工具层可发现并调用这些动作。
 *
 * <p>统一约束：
 * <ul>
 *   <li>一律经 {@link OaActionGateway#invokeAction} 走 Action 网关：权限/Policy/风险/HITL/幂等/审计
 *       全部由网关承担，本类不直写任何业务表。</li>
 *   <li>能力码与契约动作码同名，映射一一对应；入参 Schema 与 spec/schema/action/*.input.json 对齐。</li>
 *   <li>每次调用使用独立 requestKey（UUID），不与其它入口的幂等键冲突。</li>
 * </ul>
 */
@Configuration
public class OaD5Capabilities {

    private static final String D50101_PROJECT_PLAN_DRAFT_SCHEMA = "{\"type\":\"object\",\"properties\":{\"projectName\":{\"type\":\"string\",\"minLength\":1},\"description\":{\"type\":\"string\",\"minLength\":1},\"ownerId\":{\"type\":\"integer\"},\"requestKey\":{\"type\":\"string\",\"minLength\":1}},\"required\":[\"projectName\"],\"additionalProperties\":false}";

    private static final String D50101_PROJECT_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{\"keyword\":{\"type\":\"string\",\"minLength\":1},\"status\":{\"type\":\"string\",\"minLength\":1},\"pageNum\":{\"type\":\"integer\",\"minimum\":1},\"pageSize\":{\"type\":\"integer\",\"minimum\":1}},\"required\":[],\"additionalProperties\":false}";

    private static final String D50101_PROJECT_STATUS_TRANSIT_SCHEMA = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"integer\"},\"toStatus\":{\"type\":\"string\",\"minLength\":1},\"note\":{\"type\":\"string\",\"minLength\":1},\"requestKey\":{\"type\":\"string\",\"minLength\":1}},\"required\":[\"projectId\",\"toStatus\"],\"additionalProperties\":false}";

    private static final String D50102_BUDGET_ANALYZE_SCHEMA = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"integer\"}},\"required\":[\"projectId\"],\"additionalProperties\":false}";

    private static final String D50102_RISK_MITIGATE_SCHEMA = "{\"type\":\"object\",\"properties\":{\"riskId\":{\"type\":\"integer\"},\"strategy\":{\"type\":\"string\",\"minLength\":1},\"status\":{\"type\":\"string\",\"minLength\":1},\"requestKey\":{\"type\":\"string\",\"minLength\":1}},\"required\":[\"riskId\"],\"additionalProperties\":false}";

    private static final String D50102_RISK_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"integer\"},\"level\":{\"type\":\"string\",\"minLength\":1},\"status\":{\"type\":\"string\",\"minLength\":1}},\"required\":[],\"additionalProperties\":false}";

    private static final String D50201_TASK_ACCEPT_SCHEMA = "{\"type\":\"object\",\"properties\":{\"taskId\":{\"type\":\"integer\"},\"decision\":{\"type\":\"string\",\"minLength\":1},\"comment\":{\"type\":\"string\",\"minLength\":1},\"requestKey\":{\"type\":\"string\",\"minLength\":1}},\"required\":[\"taskId\",\"decision\"],\"additionalProperties\":false}";

    private static final String D50201_TASK_AI_BREAKDOWN_SCHEMA = "{\"type\":\"object\",\"properties\":{\"parentTaskId\":{\"type\":\"integer\"},\"title\":{\"type\":\"string\",\"minLength\":1},\"description\":{\"type\":\"string\",\"minLength\":1},\"requestKey\":{\"type\":\"string\",\"minLength\":1}},\"required\":[\"parentTaskId\",\"title\"],\"additionalProperties\":false}";

    private static final String D50201_TASK_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{\"keyword\":{\"type\":\"string\",\"minLength\":1},\"status\":{\"type\":\"string\",\"minLength\":1},\"projectId\":{\"type\":\"integer\"},\"pageNum\":{\"type\":\"integer\",\"minimum\":1},\"pageSize\":{\"type\":\"integer\",\"minimum\":1}},\"required\":[],\"additionalProperties\":false}";

    private static final String D50301_OKR_ALIGN_SCHEMA = "{\"type\":\"object\",\"properties\":{\"objectiveId\":{\"type\":\"integer\"},\"targetObjectiveId\":{\"type\":\"integer\"},\"relationType\":{\"type\":\"string\",\"minLength\":1},\"requestKey\":{\"type\":\"string\",\"minLength\":1}},\"required\":[\"objectiveId\",\"targetObjectiveId\"],\"additionalProperties\":false}";

    private static final String D50301_OKR_DRAFT_SCHEMA = "{\"type\":\"object\",\"properties\":{\"cycleId\":{\"type\":\"integer\"},\"title\":{\"type\":\"string\",\"minLength\":1},\"ownerId\":{\"type\":\"integer\"},\"requestKey\":{\"type\":\"string\",\"minLength\":1}},\"required\":[\"cycleId\",\"title\"],\"additionalProperties\":false}";

    private static final String D50301_OKR_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{\"cycleId\":{\"type\":\"integer\"},\"status\":{\"type\":\"string\",\"minLength\":1},\"keyword\":{\"type\":\"string\",\"minLength\":1}},\"required\":[],\"additionalProperties\":false}";

    private static final String D50302_OKR_REVIEW_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{\"objectiveId\":{\"type\":\"integer\"},\"reviewType\":{\"type\":\"string\",\"minLength\":1}},\"required\":[],\"additionalProperties\":false}";

    private static final String D50302_OKR_SCORE_FINALIZE_SCHEMA = "{\"type\":\"object\",\"properties\":{\"objectiveId\":{\"type\":\"integer\"},\"score\":{\"type\":\"number\"},\"comment\":{\"type\":\"string\",\"minLength\":1},\"requestKey\":{\"type\":\"string\",\"minLength\":1}},\"required\":[\"objectiveId\",\"score\"],\"additionalProperties\":false}";

    private static final String D50302_OKR_SCORE_SUGGEST_SCHEMA = "{\"type\":\"object\",\"properties\":{\"objectiveId\":{\"type\":\"integer\"}},\"required\":[\"objectiveId\"],\"additionalProperties\":false}";

    private static final String D50401_INDICATOR_GOVERN_SCHEMA = "{\"type\":\"object\",\"properties\":{\"indicatorId\":{\"type\":\"string\",\"minLength\":1},\"status\":{\"type\":\"string\",\"minLength\":1},\"caliber\":{\"type\":\"string\",\"minLength\":1},\"requestKey\":{\"type\":\"string\",\"minLength\":1}},\"required\":[\"indicatorId\"],\"additionalProperties\":false}";

    private static final String D50401_INDICATOR_LINEAGE_SCHEMA = "{\"type\":\"object\",\"properties\":{\"indicatorId\":{\"type\":\"string\",\"minLength\":1},\"direction\":{\"type\":\"string\",\"minLength\":1}},\"required\":[\"indicatorId\"],\"additionalProperties\":false}";

    private static final String D50401_INDICATOR_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{\"keyword\":{\"type\":\"string\",\"minLength\":1},\"domain\":{\"type\":\"string\",\"minLength\":1},\"status\":{\"type\":\"string\",\"minLength\":1}},\"required\":[],\"additionalProperties\":false}";

    private static final String D50402_INDICATOR_ANOMALY_SCHEMA = "{\"type\":\"object\",\"properties\":{\"indicatorId\":{\"type\":\"string\",\"minLength\":1},\"statYear\":{\"type\":\"integer\"},\"monthNo\":{\"type\":\"integer\"},\"threshold\":{\"type\":\"number\",\"description\":\"偏差百分比阈值（10 表示 10%，默认 10），与 POST /api/analysis/anomaly 口径一致\"}},\"required\":[],\"additionalProperties\":false}";

    private static final String D50402_INDICATOR_ASK_SCHEMA = "{\"type\":\"object\",\"properties\":{\"question\":{\"type\":\"string\",\"minLength\":1},\"keyword\":{\"type\":\"string\",\"minLength\":1}},\"required\":[\"question\"],\"additionalProperties\":false}";

    private static final String D50402_INDICATOR_OPS_RETRY_SCHEMA = "{\"type\":\"object\",\"properties\":{\"ingestId\":{\"type\":\"integer\"},\"requestKey\":{\"type\":\"string\",\"minLength\":1}},\"required\":[\"ingestId\"],\"additionalProperties\":false}";

    private static final String D50501_REPORT_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{\"statYear\":{\"type\":\"integer\"},\"deptId\":{\"type\":\"integer\"},\"limit\":{\"type\":\"integer\",\"minimum\":1}},\"required\":[],\"additionalProperties\":false}";

    private static final String D50501_REPORT_SUBSCRIBE_SCHEMA = "{\"type\":\"object\",\"properties\":{\"indicatorId\":{\"type\":\"string\",\"minLength\":1},\"channel\":{\"type\":\"string\",\"minLength\":1},\"cron\":{\"type\":\"string\",\"minLength\":1},\"requestKey\":{\"type\":\"string\",\"minLength\":1}},\"required\":[\"indicatorId\"],\"additionalProperties\":false}";

    private static final String D50501_REPORT_SUMMARY_SCHEMA = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"integer\"}},\"required\":[],\"additionalProperties\":false}";

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways == null ? null : gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OaActionGateway 未装配，D5 项目与经营能力不可用");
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
    WaCapabilityHandler d50101ProjectPlanDraft(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50101.project.plan.draft", "生成项目计划草稿",
                "依据自然语言项目名称、描述与负责人生成项目计划草稿并返回待确认内容，不启动项目、不直接落业务表",
                "D5 项目与经营", "WRITE", D50101_PROJECT_PLAN_DRAFT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50101.project.plan.draft"));
    }

    @Bean
    WaCapabilityHandler d50101ProjectQuery(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50101.project.query", "按条件查询 PM 项目列表与统计",
                "依据关键词、状态与分页参数只读查询租户内 PM 项目列表及统计信息，不做任何状态变更",
                "D5 项目与经营", "READ", D50101_PROJECT_QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50101.project.query"));
    }

    @Bean
    WaCapabilityHandler d50101ProjectStatusTransit(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50101.project.status.transit", "迁移项目状态",
                "按项目状态机迁移项目状态，校验前置状态与权限，写入审计与 Outbox 事件；按 requestKey 幂等",
                "D5 项目与经营", "WRITE", D50101_PROJECT_STATUS_TRANSIT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50101.project.status.transit"));
    }

    @Bean
    WaCapabilityHandler d50102BudgetAnalyze(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50102.budget.analyze", "分析项目预算成本与EVM",
                "按项目汇总预算项、成本记录与 EVM 指标（PV/EV/AC/CPI/SPI），使用确定性计算，不做推断",
                "D5 项目与经营", "READ", D50102_BUDGET_ANALYZE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50102.budget.analyze"));
    }

    @Bean
    WaCapabilityHandler d50102RiskMitigate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50102.risk.mitigate", "记录风险应对决定",
                "记录风险应对策略与状态变更，校验风险归属与租户隔离，写审计与 Outbox；按 requestKey 幂等",
                "D5 项目与经营", "WRITE", D50102_RISK_MITIGATE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50102.risk.mitigate"));
    }

    @Bean
    WaCapabilityHandler d50102RiskQuery(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50102.risk.query", "查询项目风险与问题",
                "按项目、等级与状态只读查询项目风险与问题清单及预算成本相关口径",
                "D5 项目与经营", "READ", D50102_RISK_QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50102.risk.query"));
    }

    @Bean
    WaCapabilityHandler d50201TaskAccept(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50201.task.accept", "登记任务验收结论",
                "人工确认后登记任务验收结论与意见，联动任务状态，写审计与 Outbox；按 requestKey 幂等",
                "D5 项目与经营", "WRITE", D50201_TASK_ACCEPT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50201.task.accept"));
    }

    @Bean
    WaCapabilityHandler d50201TaskAiBreakdown(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50201.task.ai.breakdown", "生成任务拆分草稿",
                "将父任务目标拆分为子任务草稿并返回待人工确认清单，不直接写入子任务业务状态",
                "D5 项目与经营", "WRITE", D50201_TASK_AI_BREAKDOWN_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50201.task.ai.breakdown"));
    }

    @Bean
    WaCapabilityHandler d50201TaskQuery(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50201.task.query", "查询统一任务与验收",
                "按关键词、状态、项目与分页只读查询 OAPProject/Collab 统一任务及验收记录",
                "D5 项目与经营", "READ", D50201_TASK_QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50201.task.query"));
    }

    @Bean
    WaCapabilityHandler d50301OkrAlign(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50301.okr.align", "建立OKR目标对齐",
                "建立目标对齐关系并执行有向无环校验，写审计与 Outbox；按 requestKey 幂等",
                "D5 项目与经营", "WRITE", D50301_OKR_ALIGN_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50301.okr.align"));
    }

    @Bean
    WaCapabilityHandler d50301OkrDraft(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50301.okr.draft", "生成OKR目标草稿",
                "依据周期与标题生成目标与 KR 草稿，不修改评分与已确认目标状态",
                "D5 项目与经营", "WRITE", D50301_OKR_DRAFT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50301.okr.draft"));
    }

    @Bean
    WaCapabilityHandler d50301OkrQuery(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50301.okr.query", "查询OKR周期目标与对齐",
                "按周期、状态与关键词只读查询 OKR 周期、目标、KR 与对齐关系",
                "D5 项目与经营", "READ", D50301_OKR_QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50301.okr.query"));
    }

    @Bean
    WaCapabilityHandler d50302OkrReviewQuery(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50302.okr.review.query", "查询OKR复盘与评分记录",
                "按目标与复盘类型只读查询检查、复盘、评分与风险记录",
                "D5 项目与经营", "READ", D50302_OKR_REVIEW_QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50302.okr.review.query"));
    }

    @Bean
    WaCapabilityHandler d50302OkrScoreFinalize(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50302.okr.score.finalize", "定稿OKR评分",
                "人工确认后定稿评分并锁定评分版本，写审计与 Outbox；按 requestKey 幂等",
                "D5 项目与经营", "WRITE", D50302_OKR_SCORE_FINALIZE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50302.okr.score.finalize"));
    }

    @Bean
    WaCapabilityHandler d50302OkrScoreSuggest(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50302.okr.score.suggest", "生成OKR评分建议",
                "基于 KR 完成度确定性生成评分建议草稿，不落最终分数",
                "D5 项目与经营", "WRITE", D50302_OKR_SCORE_SUGGEST_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50302.okr.score.suggest"));
    }

    @Bean
    WaCapabilityHandler d50401IndicatorGovern(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50401.indicator.govern", "治理指标状态与口径",
                "在人工确认后变更指标启用状态或口径版本，写审计与 Outbox；按 requestKey 幂等",
                "D5 项目与经营", "WRITE", D50401_INDICATOR_GOVERN_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50401.indicator.govern"));
    }

    @Bean
    WaCapabilityHandler d50401IndicatorLineage(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50401.indicator.lineage", "查询指标血缘上下游",
                "按指标与方向只读查询指标血缘上下游节点与依赖边",
                "D5 项目与经营", "READ", D50401_INDICATOR_LINEAGE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50401.indicator.lineage"));
    }

    @Bean
    WaCapabilityHandler d50401IndicatorQuery(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50401.indicator.query", "查询指标定义与口径",
                "按关键词、领域与状态只读查询指标定义、计算口径与元数据",
                "D5 项目与经营", "READ", D50401_INDICATOR_QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50401.indicator.query"));
    }

    @Bean
    WaCapabilityHandler d50402IndicatorAnomaly(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50402.indicator.anomaly", "指标异常检测与归因",
                "按指标、年度、月份与阈值执行确定性异常检测并返回归因序列（对应 POST /api/analysis/anomaly；threshold 为偏差百分比阈值，如 10 表示 10%，缺省 10）",
                "D5 项目与经营", "READ", D50402_INDICATOR_ANOMALY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50402.indicator.anomaly"));
    }

    @Bean
    WaCapabilityHandler d50402IndicatorAsk(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50402.indicator.ask", "按口径检索指标",
                "按问题与关键词检索指标定义与口径，并附真实数据来源引用",
                "D5 项目与经营", "READ", D50402_INDICATOR_ASK_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50402.indicator.ask"));
    }

    @Bean
    WaCapabilityHandler d50402IndicatorOpsRetry(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50402.indicator.ops.retry", "重试指标采集任务",
                "幂等重新触发失败的指标采集任务，写审计与 Outbox；按 requestKey 防止重复采集",
                "D5 项目与经营", "WRITE", D50402_INDICATOR_OPS_RETRY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50402.indicator.ops.retry"));
    }

    @Bean
    WaCapabilityHandler d50501ReportQuery(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50501.report.query", "查询经营日报与透视",
                "按年度、部门与行数上限只读查询经营日报快照与管理透视数据",
                "D5 项目与经营", "READ", D50501_REPORT_QUERY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50501.report.query"));
    }

    @Bean
    WaCapabilityHandler d50501ReportSubscribe(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50501.report.subscribe", "生成经营报表订阅草稿",
                "依据指标、渠道与定时表达式生成经营报表/指标订阅草稿，待人工确认后生效",
                "D5 项目与经营", "WRITE", D50501_REPORT_SUBSCRIBE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50501.report.subscribe"));
    }

    @Bean
    WaCapabilityHandler d50501ReportSummary(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d50501.report.summary", "确定性汇总项目经营口径",
                "按项目确定性汇总预算、成本、进度与 EVM 指标，不做生成式推断",
                "D5 项目与经营", "READ", D50501_REPORT_SUMMARY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "d50501.report.summary"));
    }
}
