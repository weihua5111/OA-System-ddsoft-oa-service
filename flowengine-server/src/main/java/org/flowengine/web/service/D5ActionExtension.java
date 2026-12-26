package org.flowengine.web.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.flowengine.system.service.D5ActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * D5 AI 原生 50 条 Action 契约的执行器扩展（24 条 d5xxxx.* + 26 条 project.* 与 okr.*）：
 * 只做参数归一化并委派确定性领域端口 {@link D5ActionPort}。
 *
 * <p>约束：
 * <ul>
 *   <li>权限、Schema、风险、HITL、幂等、审计与事件 Outbox 均由 Action Gateway 闸门统一承担；</li>
 *   <li>本类不写 SQL、不改业务表、不吞异常、不伪造成功，领域服务返回值原样透传；</li>
 *   <li>读动作返回 {@code LinkedHashMap} 包装（{@code items} 与 {@code count}）。</li>
 * </ul>
 */
@Component
public class D5ActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "d50101.project.query", "d50101.project.plan.draft", "d50101.project.status.transit",
            "d50102.risk.query", "d50102.budget.analyze", "d50102.risk.mitigate",
            "d50201.task.query", "d50201.task.ai.breakdown", "d50201.task.accept",
            "d50301.okr.query", "d50301.okr.draft", "d50301.okr.align",
            "d50302.okr.review.query", "d50302.okr.score.suggest", "d50302.okr.score.finalize",
            "d50401.indicator.query", "d50401.indicator.lineage", "d50401.indicator.govern",
            "d50402.indicator.ask", "d50402.indicator.anomaly", "d50402.indicator.ops.retry",
            "d50501.report.query", "d50501.report.summary", "d50501.report.subscribe",
            "project.create", "project.detail", "project.form.template.list", "project.issue.create",
            "project.issue.list", "project.list", "project.member.add", "project.member.list",
            "project.milestone.list", "project.risk.list", "project.stage.list", "project.update",
            "okr.checkin.create", "okr.checkin.list", "okr.cycle.list", "okr.delete", "okr.detail",
            "okr.kr.create", "okr.kr.list", "okr.kr.update", "okr.objective.create", "okr.objective.list",
            "okr.plan.create", "okr.plan.list", "okr.review.list", "okr.update");

    private final ObjectProvider<D5ActionPort> port;

    public D5ActionExtension(ObjectProvider<D5ActionPort> port) {
        this.port = port;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        D5ActionPort p = require(code(actionCode));
        return switch (actionCode) {
            case "d50101.project.query" -> p.queryProjects(optText(a, "keyword"), optText(a, "status"),
                    optInt(a, "pageNum"), optInt(a, "pageSize"));
            case "d50101.project.plan.draft" -> p.draftProjectPlan(reqText(a, "projectName"), optText(a, "description"),
                    optLong(a, "ownerId"), requestKey(a));
            case "d50101.project.status.transit" -> p.transitProjectStatus(reqLong(a, "projectId"),
                    reqText(a, "toStatus"), optText(a, "note"), requestKey(a));
            case "d50102.risk.query" -> p.queryRisks(optLong(a, "projectId"),
                    optText(a, "level"), optText(a, "status"));
            case "d50102.budget.analyze" -> p.analyzeBudget(reqLong(a, "projectId"));
            case "d50102.risk.mitigate" -> p.mitigateRisk(reqLong(a, "riskId"), optText(a, "strategy"),
                    optText(a, "status"), requestKey(a));
            case "d50201.task.query" -> p.queryTasks(optText(a, "keyword"), optText(a, "status"),
                    optLong(a, "projectId"), optInt(a, "pageNum"), optInt(a, "pageSize"));
            case "d50201.task.ai.breakdown" -> p.draftTaskBreakdown(reqLong(a, "parentTaskId"),
                    reqText(a, "title"), optText(a, "description"), requestKey(a));
            case "d50201.task.accept" -> p.acceptTask(reqLong(a, "taskId"), reqText(a, "decision"),
                    optText(a, "comment"), requestKey(a));
            case "d50301.okr.query" -> p.queryOkrs(optLong(a, "cycleId"),
                    optText(a, "status"), optText(a, "keyword"));
            case "d50301.okr.draft" -> p.draftOkr(reqLong(a, "cycleId"), reqText(a, "title"),
                    optLong(a, "ownerId"), requestKey(a));
            case "d50301.okr.align" -> p.alignOkr(reqLong(a, "objectiveId"), reqLong(a, "targetObjectiveId"),
                    optText(a, "relationType"), requestKey(a));
            case "d50302.okr.review.query" -> p.queryOkrReviews(optLong(a, "objectiveId"),
                    optText(a, "reviewType"));
            case "d50302.okr.score.suggest" -> p.suggestOkrScore(reqLong(a, "objectiveId"));
            case "d50302.okr.score.finalize" -> p.finalizeOkrScore(reqLong(a, "objectiveId"),
                    reqDecimal(a, "score"), optText(a, "comment"), requestKey(a));
            case "d50401.indicator.query" -> p.queryIndicators(optText(a, "keyword"),
                    optText(a, "domain"), optText(a, "status"));
            case "d50401.indicator.lineage" -> p.queryIndicatorLineage(reqText(a, "indicatorId"),
                    optText(a, "direction"));
            case "d50401.indicator.govern" -> p.governIndicator(reqText(a, "indicatorId"),
                    optText(a, "status"), optText(a, "caliber"), requestKey(a));
            case "d50402.indicator.ask" -> p.askIndicator(reqText(a, "question"), optText(a, "keyword"));
            case "d50402.indicator.anomaly" -> p.detectIndicatorAnomaly(optText(a, "indicatorId"),
                    optInt(a, "statYear"), optInt(a, "monthNo"), optDecimal(a, "threshold"));
            case "d50402.indicator.ops.retry" -> p.retryIngest(reqLong(a, "ingestId"), requestKey(a));
            case "d50501.report.query" -> p.queryDailyReports(optInt(a, "statYear"),
                    optLong(a, "deptId"), optInt(a, "limit"));
            case "d50501.report.summary" -> p.summarizeReport(optLong(a, "projectId"));
            case "d50501.report.subscribe" -> p.draftReportSubscription(reqText(a, "indicatorId"),
                    optText(a, "channel"), optText(a, "cron"), requestKey(a));
            case "project.create" -> p.createProject(reqText(a, "name"), optText(a, "description"),
                    optText(a, "plannedStart"), optText(a, "plannedEnd"), optText(a, "visibility"),
                    reqLong(a, "typeId"), requestKey(a));
            case "project.detail" -> p.getProjectDetail(reqLong(a, "id"));
            case "project.form.template.list" -> p.listProjectFormTemplates(optText(a, "keyword"), optInt(a, "limit"));
            case "project.issue.create" -> p.createProjectIssue(reqLong(a, "projectId"), reqText(a, "title"),
                    optText(a, "description"), optText(a, "issueType"), optText(a, "priority"),
                    reqText(a, "targetDate"), requestKey(a));
            case "project.issue.list" -> p.listProjectIssues(reqLong(a, "projectId"), optText(a, "keyword"),
                    optInt(a, "limit"));
            case "project.list" -> p.listProjects(optText(a, "keyword"), optInt(a, "limit"));
            case "project.member.add" -> p.addProjectMember(reqLong(a, "projectId"), reqLong(a, "userId"),
                    optText(a, "roleCode"), requestKey(a));
            case "project.member.list" -> p.listProjectMembers(reqLong(a, "id"));
            case "project.milestone.list" -> p.listProjectMilestones(reqLong(a, "id"));
            case "project.risk.list" -> p.listProjectRisks(reqLong(a, "id"));
            case "project.stage.list" -> p.listProjectStages(reqLong(a, "id"));
            case "project.update" -> p.updateProject(reqLong(a, "id"), optText(a, "name"),
                    optText(a, "description"), reqInt(a, "version"), requestKey(a));
            case "okr.checkin.create" -> p.createOkrCheckin(reqLong(a, "krId"), reqDecimal(a, "currentValue"),
                    optText(a, "confidence"), optText(a, "progressDesc"), optLong(a, "planId"),
                    optLong(a, "taskId"), requestKey(a));
            case "okr.checkin.list" -> p.listOkrCheckins(optLong(a, "objectiveId"), optLong(a, "krId"),
                    optInt(a, "limit"));
            case "okr.cycle.list" -> p.listOkrCycles();
            case "okr.delete" -> p.deleteOkrObjective(reqLong(a, "id"), requestKey(a));
            case "okr.detail" -> p.getOkrDetail(reqLong(a, "id"));
            case "okr.kr.create" -> p.createOkrKeyResult(reqLong(a, "objectiveId"), reqText(a, "title"),
                    optText(a, "description"), optText(a, "unit"), optDecimal(a, "startValue"),
                    optDecimal(a, "targetValue"), optDecimal(a, "currentValue"), requestKey(a));
            case "okr.kr.list" -> p.listOkrKeyResults(reqLong(a, "objectiveId"));
            case "okr.kr.update" -> p.updateOkrKeyResult(reqLong(a, "krId"), optText(a, "title"),
                    optDecimal(a, "currentValue"), optText(a, "status"), optText(a, "confidence"), requestKey(a));
            case "okr.objective.create" -> p.createOkrObjective(reqText(a, "title"), optText(a, "description"),
                    optLong(a, "cycleId"), optDecimal(a, "weight"), requestKey(a));
            case "okr.objective.list" -> p.listOkrObjectives(optInt(a, "limit"));
            case "okr.plan.create" -> p.createOkrPlan(reqLong(a, "objectiveId"), reqLong(a, "krId"),
                    reqText(a, "title"), optText(a, "description"), optText(a, "startDate"),
                    optText(a, "endDate"), reqList(a, "tasks"), requestKey(a));
            case "okr.plan.list" -> p.listOkrPlans(reqLong(a, "objectiveId"));
            case "okr.review.list" -> p.listOkrReviews(optText(a, "keyword"), optInt(a, "limit"));
            case "okr.update" -> p.updateOkrObjective(reqLong(a, "id"), optText(a, "title"),
                    optText(a, "description"), optText(a, "status"), optInt(a, "progress"), requestKey(a));
            default -> throw new IllegalArgumentException("[D5_UNSUPPORTED_ACTION] 未支持的 D5 action: " + actionCode);
        };
    }

    private D5ActionPort require(String actionCode) {
        D5ActionPort target = port == null ? null : port.getIfAvailable();
        if (target == null) {
            throw new IllegalStateException("[D5_PORT_UNAVAILABLE] 领域端口未装配: D5ActionPort");
        }
        return target;
    }

    private static String code(String actionCode) {
        if (actionCode == null || !SUPPORTED.contains(actionCode)) {
            throw new IllegalArgumentException("[D5_UNSUPPORTED_ACTION] 未支持的 D5 action: " + actionCode);
        }
        return actionCode;
    }

    private static boolean isMissing(Object v) {
        return v == null || (v instanceof String s && s.isBlank());
    }

    private static String optText(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? null : s;
    }

    private static String reqText(Map<String, Object> a, String key) {
        String s = optText(a, key);
        if (s == null) {
            throw new IllegalArgumentException("[D5_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        return s;
    }

    private static Long optLong(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[D5_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
    }

    private static Long reqLong(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            throw new IllegalArgumentException("[D5_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        return optLong(a, key);
    }

    private static Integer optInt(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[D5_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
    }

    private static Integer reqInt(Map<String, Object> a, String key) {
        Integer v = optInt(a, key);
        if (v == null) {
            throw new IllegalArgumentException("[D5_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        return v;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> reqList(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (v == null || (v instanceof List<?> list && list.isEmpty())) {
            throw new IllegalArgumentException("[D5_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        if (!(v instanceof List<?> list)) {
            throw new IllegalArgumentException("[D5_PARAM_INVALID] 字段必须为数组: " + key);
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException("[D5_PARAM_INVALID] 数组元素必须为对象: " + key);
            }
            out.add((Map<String, Object>) map);
        }
        return out;
    }

    private static BigDecimal optDecimal(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        try {
            if (v instanceof BigDecimal bd) {
                return bd;
            }
            if (v instanceof Number n) {
                return new BigDecimal(n.toString());
            }
            return new BigDecimal(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[D5_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
    }

    private static BigDecimal reqDecimal(Map<String, Object> a, String key) {
        BigDecimal v = optDecimal(a, key);
        if (v == null) {
            throw new IllegalArgumentException("[D5_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        return v;
    }

    private static String requestKey(Map<String, Object> a) {
        return optText(a, "requestKey");
    }
}
