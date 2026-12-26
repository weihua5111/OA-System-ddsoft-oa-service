package org.flowengine.workai.application.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.support.AiChatSink;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.model.ai.AiModels.Automation;
import org.flowengine.workai.domain.model.ai.AiModels.AutomationClaim;
import org.flowengine.workai.domain.model.ai.AiModels.Run;
import org.flowengine.workai.domain.model.ai.AiModels.Workflow;
import org.flowengine.workai.domain.model.ai.AiModels.WorkflowVersion;
import org.flowengine.workai.domain.port.AiChatRepository;
import org.flowengine.workai.domain.port.AiContentRepository;
import org.flowengine.workai.domain.port.AiModelAgentRepository;
import org.flowengine.workai.domain.service.AiIds;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;

/** 自动化：定时(CRON)/一次性(ONCE)/Webhook 触发智能体或工作流，按 runAsUserId 身份执行并记录每次结果。 */
@Service
public class AiAutomationAppService {

    private static final List<String> TRIGGERS = List.of("CRON", "ONCE", "WEBHOOK");
    /** 调度租约：应大于单次任务的最长执行时间，进程崩溃后到期自动由其他实例接管 */
    private static final long LEASE_MINUTES = 10;
    private static final String INSTANCE_ID = resolveInstanceId();

    private final AiContentRepository contentRepo;
    private final AiModelAgentRepository modelRepo;
    private final AiChatRepository chatRepo;
    private final AiAgentAppService agentService;
    private final AiChatEngine chatEngine;
    private final AiWorkflowEngine workflowEngine;

    public AiAutomationAppService(AiContentRepository contentRepo, AiModelAgentRepository modelRepo,
                                  AiChatRepository chatRepo, AiAgentAppService agentService,
                                  AiChatEngine chatEngine, AiWorkflowEngine workflowEngine) {
        this.contentRepo = contentRepo;
        this.modelRepo = modelRepo;
        this.chatRepo = chatRepo;
        this.agentService = agentService;
        this.chatEngine = chatEngine;
        this.workflowEngine = workflowEngine;
    }

    public List<Map<String, Object>> list(AiContext ctx) {
        return contentRepo.listAutomations(ctx.tenantId()).stream().map(AiAutomationAppService::view).toList();
    }

    public List<Map<String, Object>> listArchived(AiContext ctx) {
        return contentRepo.listArchivedAutomations(ctx.tenantId()).stream().map(AiAutomationAppService::view).toList();
    }

    public Map<String, Object> save(AiContext ctx, Long id, Map<String, Object> body) {
        String tenant = ctx.tenantId();
        Automation old = id == null ? null : require(tenant, id);
        String name = AiJson.trimStr(body, "name");
        if (name.isEmpty() && old != null) {
            name = old.name();
        }
        if (name.isEmpty() || name.length() > 80) {
            throw new ServiceException("[AI_AUTO_001] 自动化名称不能为空且不超过 80 字");
        }
        String triggerType = AiJson.trimStr(body, "triggerType").toUpperCase(Locale.ROOT);
        if (triggerType.isEmpty()) {
            triggerType = old == null ? "CRON" : old.triggerType();
        }
        if (!TRIGGERS.contains(triggerType)) {
            throw new ServiceException("[AI_AUTO_002] 触发方式仅支持 CRON / ONCE / WEBHOOK");
        }
        boolean enabled = AiJson.boolVal(body, "enabled", old == null || old.enabled());
        LocalDateTime now = LocalDateTime.now();
        String cronExpr = null;
        LocalDateTime runAt = null;
        String webhookKey = null;
        LocalDateTime nextRunTime = null;
        if ("CRON".equals(triggerType)) {
            cronExpr = AiJson.str(body, "cronExpr", old == null ? "" : old.cronExpr()).trim();
            CronExpression parsed;
            try {
                parsed = CronExpression.parse(cronExpr);
            } catch (Exception e) {
                throw new ServiceException("[AI_AUTO_003] Cron 表达式不合法（需为 6 段：秒 分 时 日 月 周），如 0 0 9 * * MON-FRI");
            }
            nextRunTime = enabled ? parsed.next(now) : null;
        } else if ("ONCE".equals(triggerType)) {
            runAt = parseRunAt(AiJson.str(body, "runAt", old == null ? null : old.runAt() == null ? null : old.runAt().toString()));
            if (runAt == null || runAt.isBefore(now.minusMinutes(1))) {
                throw new ServiceException("[AI_AUTO_004] 一次性执行时间需晚于当前时间");
            }
            nextRunTime = enabled ? runAt : null;
        } else {
            webhookKey = old != null && "WEBHOOK".equals(old.triggerType()) && old.webhookKey() != null
                    && !old.webhookKey().isBlank() ? old.webhookKey() : UUID.randomUUID().toString().replace("-", "");
        }
        String targetType = AiJson.trimStr(body, "targetType").toUpperCase(Locale.ROOT);
        if (targetType.isEmpty()) {
            targetType = old == null ? "AGENT" : old.targetType();
        }
        if (!List.of("AGENT", "WORKFLOW").contains(targetType)) {
            throw new ServiceException("[AI_AUTO_005] 执行目标仅支持 AGENT / WORKFLOW");
        }
        Long targetId = AiJson.longVal(body, "targetId");
        if (targetId == null && old != null) {
            targetId = old.targetId();
        }
        if (targetId == null) {
            throw new ServiceException("[AI_AUTO_006] 请选择要执行的智能体或工作流");
        }
        if ("AGENT".equals(targetType)) {
            final Long tid = targetId;
            var agent = agentService.allAgents(tenant).stream().filter(a -> a.id().equals(tid)).findFirst()
                    .orElse(null);
            if (agent == null) {
                throw new ServiceException("[AI_AUTO_007] 目标智能体不存在或已删除");
            }
            if (!"PUBLISHED".equals(agent.status())) {
                throw new ServiceException("[AI_AUTO_008] 目标智能体尚未发布，请先发布后再配置自动化");
            }
        } else if (contentRepo.findWorkflow(tenant, targetId) == null) {
            throw new ServiceException("[AI_AUTO_009] 目标工作流不存在或已删除");
        }
        String inputText = AiJson.str(body, "inputText", old == null ? "" : old.inputText()).trim();
        if (inputText.length() > 4000) {
            throw new ServiceException("[AI_AUTO_010] 执行输入不能超过 4000 字");
        }
        Long runAsUserId = AiJson.longVal(body, "runAsUserId");
        if (runAsUserId == null) {
            runAsUserId = old == null ? ctx.userId() : old.runAsUserId();
        }
        if (runAsUserId == null || modelRepo.findActiveUserIdsByIds(tenant, List.of(runAsUserId)).isEmpty()) {
            throw new ServiceException("[AI_AUTO_018] 运行身份用户不存在、已停用或不属于当前租户");
        }
        int maxRetries = AiJson.intVal(body, "maxRetries", old == null ? 3 : old.maxRetries());
        if (maxRetries < 0 || maxRetries > 10) {
            throw new ServiceException("[AI_AUTO_016] 最大重试次数需在 0 ~ 10 之间");
        }
        Automation a = new Automation(id, tenant, AiRules.truncate(name, 80), triggerType, cronExpr, runAt, webhookKey,
                targetType, targetId, inputText, runAsUserId, enabled, old == null ? null : old.lastRunTime(),
                old == null ? null : old.lastStatus(), old == null ? null : old.lastError(), nextRunTime,
                maxRetries, 0, false, null);
        Automation saved;
        if (old == null) {
            saved = contentRepo.insertAutomation(tenant, ctx.userId(), a);
        } else if (contentRepo.updateAutomation(tenant, ctx.userId(), a) > 0) {
            saved = a;
        } else {
            throw new ServiceException("[AI_AUTO_011] 自动化不存在或已删除");
        }
        return view(saved);
    }

    public void delete(AiContext ctx, Long id) {
        if (contentRepo.deleteAutomation(ctx.tenantId(), id, ctx.userId()) == 0) {
            throw new ServiceException("[AI_AUTO_011] 自动化不存在或已删除");
        }
    }

    /** 归档（隐藏并停止调度，可恢复）/ 取消归档。 */
    public Map<String, Object> archive(AiContext ctx, Long id, boolean archived) {
        String tenant = ctx.tenantId();
        Automation a = require(tenant, id);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime next = archived || !a.enabled() ? null : nextRunAfter(a, now);
        if (next == null && !archived && a.enabled() && "ONCE".equals(a.triggerType())) {
            throw new ServiceException("[AI_AUTO_017] 一次性任务执行时间已过，取消归档前请先修改执行时间");
        }
        if (contentRepo.setAutomationArchived(tenant, id, ctx.userId(), archived, next) == 0) {
            throw new ServiceException("[AI_AUTO_011] 自动化不存在或已删除");
        }
        return view(require(tenant, id));
    }

    public Map<String, Object> runNow(AiContext ctx, Long id) {
        Automation a = require(ctx.tenantId(), id);
        return executeAndRecord(a, null, null, manualRunKey(a));
    }

    /** 公开 Webhook 入口（无需登录，凭不可猜测的 webhookKey） */
    public Map<String, Object> webhook(String webhookKey, Map<String, Object> body) {
        if (webhookKey == null || webhookKey.isBlank()) {
            throw new ServiceException("[AI_AUTO_012] Webhook 标识无效");
        }
        Automation a = contentRepo.findAutomationByWebhookKey(webhookKey.trim());
        if (a == null) {
            throw new ServiceException("[AI_AUTO_013] Webhook 不存在或已删除");
        }
        if (!a.enabled()) {
            throw new ServiceException("[AI_AUTO_014] 该自动化已停用");
        }
        if (!"WEBHOOK".equals(a.triggerType())) {
            throw new ServiceException("[AI_AUTO_015] 该自动化未配置为 Webhook 触发");
        }
        String input = body == null ? "" : AiJson.trimStr(body, "input");
        if (input.length() > 4000) {
            throw new ServiceException("[AI_AUTO_010] 执行输入不能超过 4000 字");
        }
        return executeAndRecord(a, input.isEmpty() ? null : input, null, manualRunKey(a));
    }

    @Scheduled(fixedDelay = 30_000L, initialDelay = 15_000L)
    public void runDue() {
        LocalDateTime now = LocalDateTime.now();
        List<AutomationClaim> due;
        try {
            // 数据库层原子抢占 + 租约，多实例同时调度时同一任务只会被一个实例拿到
            due = contentRepo.claimDueAutomations(now, now.plusMinutes(LEASE_MINUTES), INSTANCE_ID, 20);
        } catch (Exception e) {
            return;
        }
        for (AutomationClaim claim : due) {
            Automation a = claim.automation();
            try {
                executeAndRecord(a, null, INSTANCE_ID, claim.runKey());
            } catch (Exception e) {
                try {
                    LocalDateTime failedAt = LocalDateTime.now();
                    String msg = AiRules.maskSensitive(String.valueOf(e.getMessage()));
                    if (a.maxRetries() > 0 && a.retryCount() < a.maxRetries()) {
                        LocalDateTime retryAt = failedAt.plusSeconds(backoffSeconds(a.retryCount() + 1));
                        contentRepo.updateAutomationRun(a.tenantId(), a.id(), INSTANCE_ID, false, failedAt, "FAILED",
                                AiRules.truncate(msg, 500), retryAt, a.retryCount() + 1, retryAt);
                    } else {
                        contentRepo.updateAutomationRun(a.tenantId(), a.id(), INSTANCE_ID, true, failedAt, "FAILED",
                                AiRules.truncate(msg, 500), nextRunAfter(a, failedAt), 0, null);
                    }
                } catch (Exception ignore) {
                    // 调度异常不上抛，租约到期后由下一轮或其它实例接管
                }
            }
        }
    }

    private Map<String, Object> executeAndRecord(Automation a, String inputOverride, String leaseOwner,
                                                 String runKey) {
        String tenant = a.tenantId();
        Long uid = a.runAsUserId();
        Long deptId = uid == null ? null : modelRepo.findUserDeptId(uid);
        String ip = "automation";
        String input = inputOverride != null ? inputOverride : (a.inputText() == null ? "" : a.inputText());
        String trigger = "WEBHOOK".equals(a.triggerType()) ? "WEBHOOK" : "AUTOMATION";
        AiContext runCtx = new AiContext(tenant, uid, deptId, false, ip);
        Map<String, Object> out = new LinkedHashMap<>();
        String status;
        String error = null;
        String output = "";
        Long runId = null;
        try {
            if ("AGENT".equals(a.targetType())) {
                AiAgentAppService.PublishedAgent pa = agentService.published(tenant, a.targetId());
                if (pa == null) {
                    status = "FAILED";
                    error = "目标智能体未发布或已下线";
                } else {
                    AiChatEngine.ChatResult r = chatEngine.chat(runCtx, pa.agent(), pa.versionId(), null, null,
                            List.of(), input, null, trigger, a.id(), AiChatSink.silent());
                    runId = r.runId();
                    status = r.status();
                    output = r.content() == null ? "" : r.content();
                    error = r.error();
                }
            } else {
                Workflow wf = contentRepo.findWorkflow(tenant, a.targetId());
                if (wf == null) {
                    status = "FAILED";
                    error = "目标工作流不存在或已删除";
                } else if (wf.publishedVersionId() == null) {
                    status = "FAILED";
                    error = "目标工作流尚未发布";
                } else {
                    WorkflowVersion v = contentRepo.findWorkflowVersion(tenant, wf.publishedVersionId());
                    String graph = v == null ? wf.graphJson() : v.graphJson();
                    Long modelId = v != null && v.modelId() != null ? v.modelId() : wf.modelId();
                    long rid = AiIds.next();
                    LocalDateTime now = LocalDateTime.now();
                    chatRepo.insertRun(tenant, new Run(rid, null, null, null, null, wf.id(), a.id(), uid, trigger,
                            null, "RUNNING", null, 0, 0, 0, BigDecimal.ZERO, 0, AiRules.truncate(input, 2000), null,
                            null, now, null));
                    AiWorkflowEngine.WorkflowRun wr = workflowEngine.run(tenant, uid, deptId, false, ip, wf.id(), graph,
                            modelId, input, rid, null, null, null, runKey);
                    int dur = (int) java.time.Duration.between(now, LocalDateTime.now()).toMillis();
                    int total = wr.promptTokens() + wr.completionTokens();
                    chatRepo.updateRun(tenant, new Run(rid, null, null, null, null, wf.id(), a.id(), uid, trigger, null,
                            wr.status(), wr.error(), wr.promptTokens(), wr.completionTokens(), total, BigDecimal.ZERO,
                            dur, AiRules.truncate(input, 2000), AiRules.truncate(wr.content() == null ? "" : wr.content(), 8000),
                            wr.resumeJson(), now, LocalDateTime.now()));
                    runId = rid;
                    status = wr.status();
                    output = wr.content() == null ? "" : wr.content();
                    error = wr.error();
                }
            }
        } catch (Exception e) {
            status = "FAILED";
            error = AiRules.truncate(AiRules.maskSensitive(String.valueOf(e.getMessage())), 500);
        }
        LocalDateTime finished = LocalDateTime.now();
        LocalDateTime next;
        int retryCount = 0;
        LocalDateTime nextRetryTime = null;
        if ("FAILED".equals(status)) {
            if (a.maxRetries() > 0 && a.retryCount() < a.maxRetries()) {
                retryCount = a.retryCount() + 1;
                nextRetryTime = finished.plusSeconds(backoffSeconds(retryCount));
                next = nextRetryTime;
            } else {
                next = nextRunAfter(a, finished);
            }
        } else if ("SUCCESS".equals(status) || "STOPPED".equals(status)) {
            next = nextRunAfter(a, finished);
        } else {
            next = "WAITING_APPROVAL".equals(status) ? null : a.nextRunTime();
        }
        try {
            contentRepo.updateAutomationRun(tenant, a.id(), leaseOwner, leaseOwner != null && nextRetryTime == null,
                    finished, status, error, next, retryCount, nextRetryTime);
        } catch (Exception ignore) {
            // 状态回写失败不影响本次执行结果，租约到期后由调度接管
        }
        out.put("runId", runId == null ? null : String.valueOf(runId));
        out.put("status", status);
        out.put("output", output);
        out.put("error", error);
        out.put("retryCount", retryCount);
        out.put("nextRetryTime", nextRetryTime);
        return out;
    }

    /** 指数退避：30s、60s、120s… 上限 1 小时。 */
    private static long backoffSeconds(int attempt) {
        int shift = Math.min(Math.max(attempt - 1, 0), 7);
        return Math.min(30L << shift, 3600L);
    }

    /** 手动触发/Webhook 每次独立幂等键，保证单次执行内节点重试仍可复用 */
    private static String manualRunKey(Automation a) {
        return "manual:" + a.id() + ":" + UUID.randomUUID().toString().replace("-", "");
    }

    private static String resolveInstanceId() {
        String configured = System.getenv("WORKAI_INSTANCE_ID");
        if (configured != null && !configured.isBlank()) {
            return AiRules.truncate(configured.trim(), 120);
        }
        String host = System.getenv("HOSTNAME");
        if (host == null || host.isBlank()) {
            host = "local";
        }
        String pid = String.valueOf(ProcessHandle.current().pid());
        return AiRules.truncate(host + ":" + pid + ":" + UUID.randomUUID().toString().substring(0, 8), 128);
    }

    private static LocalDateTime nextRunAfter(Automation a, LocalDateTime now) {
        try {
            if ("CRON".equals(a.triggerType()) && a.cronExpr() != null && !a.cronExpr().isBlank()) {
                return CronExpression.parse(a.cronExpr()).next(now);
            }
            if ("ONCE".equals(a.triggerType())) {
                return a.runAt() != null && a.runAt().isAfter(now) ? a.runAt() : null;
            }
        } catch (Exception ignore) {
            return null;
        }
        return null;
    }

    private Automation require(String tenant, Long id) {
        Automation a = contentRepo.findAutomation(tenant, id);
        if (a == null) {
            throw new ServiceException("[AI_AUTO_011] 自动化不存在或已删除");
        }
        return a;
    }

    private static LocalDateTime parseRunAt(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String s = raw.trim().replace(' ', 'T');
        try {
            if (s.length() == 16) {
                s = s + ":00";
            }
            return LocalDateTime.parse(s.length() > 19 ? s.substring(0, 19) : s);
        } catch (Exception e) {
            throw new ServiceException("[AI_AUTO_004] 执行时间格式不正确，应为 yyyy-MM-dd HH:mm:ss");
        }
    }

    static Map<String, Object> view(Automation a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(a.id()));
        m.put("name", a.name());
        m.put("triggerType", a.triggerType());
        m.put("cronExpr", a.cronExpr());
        m.put("runAt", a.runAt());
        m.put("webhookKey", a.webhookKey());
        m.put("targetType", a.targetType());
        m.put("targetId", a.targetId() == null ? null : String.valueOf(a.targetId()));
        m.put("inputText", a.inputText());
        m.put("runAsUserId", a.runAsUserId() == null ? null : String.valueOf(a.runAsUserId()));
        m.put("enabled", a.enabled());
        m.put("lastRunTime", a.lastRunTime());
        m.put("lastStatus", a.lastStatus());
        m.put("lastError", a.lastError());
        m.put("nextRunTime", a.nextRunTime());
        m.put("maxRetries", a.maxRetries());
        m.put("retryCount", a.retryCount());
        m.put("archived", a.archived());
        m.put("nextRetryTime", a.nextRetryTime());
        return m;
    }
}