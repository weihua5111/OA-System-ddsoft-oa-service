package org.flowengine.workai.application.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.model.ai.AiModels.AuditLog;
import org.flowengine.workai.domain.model.ai.AiModels.Run;
import org.flowengine.workai.domain.model.ai.AiModels.RunStep;
import org.flowengine.workai.domain.port.AiChatRepository;
import org.springframework.stereotype.Service;

/** 运营与审计：运行记录、审计日志（导出 CSV）、概览统计、用量分析、高频问题。 */
@Service
public class AiOpsAppService {

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AiChatRepository chatRepo;

    public AiOpsAppService(AiChatRepository chatRepo) {
        this.chatRepo = chatRepo;
    }

    public Map<String, Object> runs(AiContext ctx, Map<String, Object> filters, int pageNum, int pageSize) {
        String tenant = ctx.tenantId();
        Long userId = AiJson.longVal(filters, "userId");
        Long agentId = AiJson.longVal(filters, "agentId");
        // 20261230-chenweihua：工作流 / 自动化任务使用明细日志按目标 ID 过滤
        Long workflowId = AiJson.longVal(filters, "workflowId");
        Long automationId = AiJson.longVal(filters, "automationId");
        String status = blankToNull(AiJson.trimStr(filters, "status"));
        String triggerType = blankToNull(AiJson.trimStr(filters, "triggerType"));
        LocalDateTime from = parseDateTime(AiJson.str(filters, "from", null), false);
        LocalDateTime to = parseDateTime(AiJson.str(filters, "to", null), true);
        int num = Math.max(1, pageNum);
        int size = Math.max(1, Math.min(100, pageSize));
        List<Map<String, Object>> rows = chatRepo.listRuns(tenant, userId, agentId, workflowId, automationId, status,
                triggerType, from, to, (num - 1) * size, size).stream().map(AiOpsAppService::runView).toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("rows", rows);
        out.put("total", chatRepo.countRuns(tenant, userId, agentId, workflowId, automationId, status, triggerType,
                from, to));
        out.put("pageNum", num);
        out.put("pageSize", size);
        return out;
    }

    public Map<String, Object> runDetail(AiContext ctx, Long id) {
        Run r = chatRepo.findRun(ctx.tenantId(), id);
        if (r == null) {
            throw new ServiceException("[AI_RUN_001] 运行记录不存在");
        }
        List<Map<String, Object>> steps = new ArrayList<>();
        for (RunStep s : chatRepo.listRunSteps(ctx.tenantId(), id)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.id() == null ? null : String.valueOf(s.id()));
            m.put("seq", s.seq());
            m.put("stepType", s.stepType());
            m.put("name", s.name());
            m.put("status", s.status());
            m.put("inputText", s.inputText());
            m.put("outputText", s.outputText());
            m.put("durationMs", s.durationMs());
            m.put("errorMessage", s.errorMessage());
            m.put("createTime", s.createTime());
            steps.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("run", runView(r));
        out.put("steps", steps);
        return out;
    }

    public Map<String, Object> audits(AiContext ctx, Map<String, Object> filters, int pageNum, int pageSize) {
        String tenant = ctx.tenantId();
        Long userId = AiJson.longVal(filters, "userId");
        String toolCode = blankToNull(AiJson.trimStr(filters, "toolCode"));
        Boolean success = boolFilter(filters);
        LocalDateTime from = parseDateTime(AiJson.str(filters, "from", null), false);
        LocalDateTime to = parseDateTime(AiJson.str(filters, "to", null), true);
        int num = Math.max(1, pageNum);
        int size = Math.max(1, Math.min(100, pageSize));
        List<AuditLog> logs = chatRepo.listAudits(tenant, userId, toolCode, success, from, to, (num - 1) * size, size);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("rows", logs.stream().map(AiOpsAppService::auditView).toList());
        out.put("total", chatRepo.countAudits(tenant, userId, toolCode, success, from, to));
        out.put("pageNum", num);
        out.put("pageSize", size);
        return out;
    }

    public String auditExportCsv(AiContext ctx, Map<String, Object> filters) {
        String tenant = ctx.tenantId();
        Long userId = AiJson.longVal(filters, "userId");
        String toolCode = blankToNull(AiJson.trimStr(filters, "toolCode"));
        Boolean success = boolFilter(filters);
        LocalDateTime from = parseDateTime(AiJson.str(filters, "from", null), false);
        LocalDateTime to = parseDateTime(AiJson.str(filters, "to", null), true);
        List<AuditLog> logs = chatRepo.listAudits(tenant, userId, toolCode, success, from, to, 0, 5000);
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("ID,时间,用户ID,智能体ID,运行ID,工具编码,参数摘要,结果摘要,是否成功,耗时(ms),IP,错误信息\r\n");
        for (AuditLog a : logs) {
            sb.append(csv(str(a.id()))).append(',').append(csv(a.createTime() == null ? "" : a.createTime().format(DT_FMT)))
                    .append(',').append(csv(str(a.userId()))).append(',').append(csv(str(a.agentId())))
                    .append(',').append(csv(str(a.runId()))).append(',').append(csv(a.toolCode())).append(',')
                    .append(csv(a.paramsDigest())).append(',').append(csv(a.resultDigest())).append(',')
                    .append(a.success() ? "是" : "否").append(',').append(a.durationMs()).append(',')
                    .append(csv(a.ip())).append(',').append(csv(a.errorMessage())).append("\r\n");
        }
        return sb.toString();
    }

    public Map<String, Object> dashboard(AiContext ctx) {
        String tenant = ctx.tenantId();
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        Map<String, Object> summary = camel(chatRepo.dashboardSummary(tenant, todayStart));
        List<Map<String, Object>> trend = new ArrayList<>();
        for (Map<String, Object> row : chatRepo.runTrend(tenant, todayStart.minusDays(29))) {
            trend.add(camel(row));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("summary", summary);
        out.put("trend", trend);
        return out;
    }

    public Map<String, Object> usage(AiContext ctx, String fromStr, String toStr) {
        String tenant = ctx.tenantId();
        LocalDateTime to = parseDateTime(toStr, true);
        LocalDateTime from = parseDateTime(fromStr, false);
        if (to == null) {
            to = LocalDateTime.now();
        }
        if (from == null) {
            from = to.minusDays(29).toLocalDate().atStartOfDay();
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("summary", camel(chatRepo.usageSummary(tenant, from, to)));
        out.put("byModel", chatRepo.usageByModel(tenant, from, to).stream().map(AiOpsAppService::camel).toList());
        out.put("byAgent", chatRepo.usageByAgent(tenant, from, to).stream().map(AiOpsAppService::camel).toList());
        out.put("byDept", chatRepo.usageByDept(tenant, from, to).stream().map(AiOpsAppService::camel).toList());
        out.put("byDate", chatRepo.usageByDate(tenant, from, to).stream().map(AiOpsAppService::camel).toList());
        out.put("failures", chatRepo.usageFailureCategories(tenant, from, to).stream()
                .map(AiOpsAppService::camel).toList());
        List<Map<String, Object>> users = new ArrayList<>();
        for (Map<String, Object> row : chatRepo.usageByUser(tenant, from, to)) {
            Map<String, Object> m = camel(row);
            Object uid = m.remove("userId");
            m.put("userId", uid == null ? null : String.valueOf(uid));
            users.add(m);
        }
        out.put("byUser", users);
        return out;
    }

    /** 用量统计导出：日期 / 模型 / 智能体 / 部门 / 用户 多维度明细。 */
    public String usageExportCsv(AiContext ctx, String fromStr, String toStr) {
        Map<String, Object> data = usage(ctx, fromStr, toStr);
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("维度,名称,调用次数,失败次数,Token,费用\r\n");
        appendUsageRows(sb, "日期", data.get("byDate"), "date", true);
        appendUsageRows(sb, "模型", data.get("byModel"), "name", true);
        appendUsageRows(sb, "智能体", data.get("byAgent"), "name", true);
        appendUsageRows(sb, "部门", data.get("byDept"), "name", true);
        appendUsageRows(sb, "用户", data.get("byUser"), "name", true);
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static void appendUsageRows(StringBuilder sb, String dimension, Object rowsObj, String nameKey,
                                        boolean withFailed) {
        if (!(rowsObj instanceof List<?> rows)) {
            return;
        }
        for (Object item : rows) {
            if (!(item instanceof Map<?, ?> raw)) {
                continue;
            }
            Map<String, Object> m = (Map<String, Object>) raw;
            sb.append(csv(dimension)).append(',').append(csv(String.valueOf(m.getOrDefault(nameKey, "")))).append(',')
                    .append(csv(String.valueOf(m.getOrDefault("calls", 0)))).append(',')
                    .append(csv(withFailed ? String.valueOf(m.getOrDefault("failed", 0)) : "0")).append(',')
                    .append(csv(String.valueOf(m.getOrDefault("tokens", 0)))).append(',')
                    .append(csv(String.valueOf(m.getOrDefault("cost", 0)))).append("\r\n");
        }
    }

    public List<Map<String, Object>> hotPaths(AiContext ctx, int days, int limit) {
        int d = Math.max(1, Math.min(90, days <= 0 ? 7 : days));
        int lim = Math.max(1, Math.min(50, limit <= 0 ? 10 : limit));
        LocalDateTime from = LocalDateTime.now().minusDays(d);
        List<PathCluster> clusters = clusterRuns(chatRepo.evolutionRuns(ctx.tenantId(), from, 3000));
        clusters.sort(Comparator.comparingLong((PathCluster c) -> c.count).reversed()
                .thenComparingInt(c -> -c.avgDuration()));
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i = 0; i < clusters.size() && out.size() < lim; i++) {
            out.add(clusters.get(i).toView());
        }
        return out;
    }

    private static List<PathCluster> clusterRuns(List<Map<String, Object>> runs) {
        List<PathCluster> clusters = new ArrayList<>();
        for (Map<String, Object> run : runs) {
            String question = text(run.get("question")).trim();
            String norm = normalizeQuestion(question);
            if (norm.isEmpty()) {
                continue;
            }
            PathCluster target = matchCluster(clusters, norm);
            if (target == null) {
                if (clusters.size() >= 300) {
                    continue;
                }
                target = new PathCluster(question, norm);
                clusters.add(target);
            }
            target.add(run);
        }
        return clusters;
    }

    private static PathCluster matchCluster(List<PathCluster> clusters, String norm) {
        PathCluster best = null;
        double bestScore = 0.45;
        for (PathCluster c : clusters) {
            if (norm.equals(c.norm)) {
                return c;
            }
            if (norm.length() < 4 || c.norm.length() < 4) {
                continue;
            }
            double score = similarity(c, norm);
            if (score >= bestScore) {
                best = c;
                bestScore = score;
            }
        }
        return best;
    }

    private static double similarity(PathCluster c, String norm) {
        if (c.norm.contains(norm) || norm.contains(c.norm)) {
            return 1.0;
        }
        int inter = 0;
        for (String g : c.grams) {
            if (norm.contains(g)) {
                inter++;
            }
        }
        int total = c.grams.size() + Math.max(1, norm.length() - 1) - inter;
        return total <= 0 ? 0 : (double) inter / total;
    }

    private static String normalizeQuestion(String question) {
        return question.toLowerCase().replaceAll("[^\\p{IsHan}a-z0-9]", "");
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static final class PathCluster {
        private final String question;
        private final String norm;
        private final Set<String> grams = new LinkedHashSet<>();
        private final Set<String> samples = new LinkedHashSet<>();
        private final Map<String, Integer> errors = new HashMap<>();
        private String agentId;
        private long count;
        private long success;
        private long sumDuration;
        private long sumTokens;
        private int lastDuration;
        private int lastTokens;

        PathCluster(String question, String norm) {
            this.question = question;
            this.norm = norm;
            for (int i = 0; i + 1 < norm.length(); i++) {
                grams.add(norm.substring(i, i + 2));
            }
            if (grams.isEmpty()) {
                grams.add(norm);
            }
        }

        void add(Map<String, Object> run) {
            count++;
            int duration = intValue(run.get("duration"));
            int tokens = intValue(run.get("tokens"));
            sumDuration += duration;
            sumTokens += tokens;
            lastDuration = duration;
            lastTokens = tokens;
            if ("SUCCESS".equalsIgnoreCase(text(run.get("status")))) {
                success++;
            }
            String error = text(run.get("error")).trim();
            if (!error.isEmpty()) {
                String key = error.length() > 120 ? error.substring(0, 120) : error;
                errors.merge(key, 1, Integer::sum);
            }
            if (agentId == null && run.get("agentId") != null) {
                agentId = String.valueOf(run.get("agentId"));
            }
            if (samples.size() < 3 && !text(run.get("question")).isBlank()) {
                samples.add(text(run.get("question")).trim());
            }
        }

        private static int intValue(Object v) {
            return v instanceof Number n ? n.intValue() : 0;
        }

        int avgDuration() {
            return count == 0 ? 0 : (int) (sumDuration / count);
        }

        Map<String, Object> toView() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("question", question.length() > 120 ? question.substring(0, 120) : question);
            m.put("samples", new ArrayList<>(samples));
            m.put("count", count);
            m.put("avgDurationMs", avgDuration());
            m.put("avgTokens", count == 0 ? 0 : (int) (sumTokens / count));
            m.put("successRate", count == 0 ? 100 : Math.round(success * 100.0 / count));
            m.put("failedCount", count - success);
            m.put("errorSummary", topError());
            m.put("agentId", agentId);
            m.put("lastTokens", lastTokens);
            m.put("lastDurationMs", lastDuration);
            return m;
        }

        private String topError() {
            return errors.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("");
        }
    }

    public Map<String, Object> myUsage(AiContext ctx, int days) {
        int d = Math.max(1, Math.min(365, days <= 0 ? 30 : days));
        LocalDateTime from = LocalDate.now().minusDays(d - 1L).atStartOfDay();
        LocalDateTime to = LocalDateTime.now();
        long pending = chatRepo.countPendingByUser(ctx.tenantId(), ctx.userId());
        Map<String, Object> usage = chatRepo.userUsageSummary(ctx.tenantId(), ctx.userId(), from, to);
        long totalTokens = num(usage.get("tokens"));
        long failed = num(usage.get("failed_runs"));
        List<Run> recent = chatRepo.listRuns(ctx.tenantId(), ctx.userId(), null, null, null, null, null, from, to, 0, 20);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("days", d);
        out.put("totalRuns", num(usage.get("runs")));
        out.put("totalTokens", totalTokens);
        out.put("failedRuns", failed);
        out.put("pendingApprovals", pending);
        out.put("latestRunId", recent.isEmpty() ? null : String.valueOf(recent.get(0).id()));
        out.put("recent", recent.stream().map(AiOpsAppService::runView).toList());
        return out;
    }

    private static long num(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }

    static Map<String, Object> runView(Run r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(r.id()));
        m.put("conversationId", r.conversationId() == null ? null : String.valueOf(r.conversationId()));
        m.put("messageId", r.messageId() == null ? null : String.valueOf(r.messageId()));
        m.put("agentId", r.agentId() == null ? null : String.valueOf(r.agentId()));
        m.put("workflowId", r.workflowId() == null ? null : String.valueOf(r.workflowId()));
        m.put("automationId", r.automationId() == null ? null : String.valueOf(r.automationId()));
        m.put("userId", r.userId() == null ? null : String.valueOf(r.userId()));
        m.put("triggerType", r.triggerType());
        m.put("modelName", r.modelName());
        m.put("status", r.status());
        m.put("errorMessage", r.errorMessage());
        m.put("promptTokens", r.promptTokens());
        m.put("completionTokens", r.completionTokens());
        m.put("totalTokens", r.totalTokens());
        m.put("cost", r.cost());
        m.put("durationMs", r.durationMs());
        m.put("inputText", r.inputText());
        m.put("outputText", r.outputText());
        m.put("createTime", r.createTime());
        m.put("finishedTime", r.finishedTime());
        return m;
    }

    static Map<String, Object> auditView(AuditLog a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(a.id()));
        m.put("userId", a.userId() == null ? null : String.valueOf(a.userId()));
        m.put("agentId", a.agentId() == null ? null : String.valueOf(a.agentId()));
        m.put("runId", a.runId() == null ? null : String.valueOf(a.runId()));
        m.put("toolCode", a.toolCode());
        m.put("paramsDigest", a.paramsDigest());
        m.put("resultDigest", a.resultDigest());
        m.put("success", a.success());
        m.put("durationMs", a.durationMs());
        m.put("ip", a.ip());
        m.put("errorMessage", a.errorMessage());
        m.put("createTime", a.createTime());
        return m;
    }

    static LocalDateTime parseDateTime(String raw, boolean endOfDay) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String s = raw.trim();
        try {
            if (s.length() == 10) {
                LocalDate d = LocalDate.parse(s);
                return endOfDay ? d.atTime(23, 59, 59) : d.atStartOfDay();
            }
            return LocalDateTime.parse(s.length() > 19 ? s.substring(0, 19) : s);
        } catch (Exception e) {
            throw new ServiceException("[AI_RUN_002] 时间格式不正确，应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss");
        }
    }

    private static Boolean boolFilter(Map<String, Object> filters) {
        if (filters == null || !filters.containsKey("success")) {
            return null;
        }
        Object v = filters.get("success");
        if (v == null || String.valueOf(v).isBlank()) {
            return null;
        }
        return AiJson.boolVal(filters, "success", true);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String str(Long v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static String csv(String v) {
        if (v == null) {
            return "";
        }
        String s = v.replace("\r", " ").replace("\n", " ");
        if (s.contains(",") || s.contains("\"")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    static Map<String, Object> camel(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (row == null) {
            return out;
        }
        row.forEach((k, v) -> {
            if (k == null) {
                return;
            }
            StringBuilder sb = new StringBuilder();
            boolean upper = false;
            for (char c : k.toLowerCase().toCharArray()) {
                if (c == '_') {
                    upper = true;
                } else {
                    sb.append(upper ? Character.toUpperCase(c) : c);
                    upper = false;
                }
            }
            out.put(sb.toString(), v);
        });
        return out;
    }
}