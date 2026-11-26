package org.flowengine.pm.application.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.pm.domain.model.config.PmConfigModel;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.model.entity.PmRisk;
import org.flowengine.pm.domain.model.entity.PmRule;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.flowengine.pm.domain.repository.PmRiskRepository;
import org.flowengine.pm.domain.repository.PmRuleRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.flowengine.pm.domain.service.LexoRank;
import org.flowengine.pm.domain.service.WorkflowValidator;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 自动化规则引擎（20261127-chenweihua，B10）
 * <p>
 * 触发器匹配 → 条件求值（eq/ne/gt/lt/in）→ 动作执行（notify/set_field/assign/create_task）。
 * 供任务/风险服务在写操作后调用 fire(...)；规则自身引发的变更回调须置 actorIsRule=true 短路，
 * 引擎内部链式触发另以 ThreadLocal 计数限深 ≤3，双保险防循环。
 * 单条规则失败只记日志不抛——自动化故障不应回滚宿主业务写操作。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PmRuleEngine {

    private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule()).disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private static final int MAX_CHAIN_DEPTH = 3;
    private static final ThreadLocal<Integer> CHAIN_DEPTH = ThreadLocal.withInitial(() -> 0);
    /** 规则写库的操作人标识（无登录态上下文时的 createBy/updateBy） */
    private static final String RULE_ACTOR = "rule";

    private final PmRuleRepository ruleRepository;
    private final PmProjectRepository projectRepository;
    private final PmTaskRepository taskRepository;
    private final PmRiskRepository riskRepository;
    private final PmMemberRepository memberRepository;
    private final PmNoticeSender noticeSender;
    private final PmActivityRecorder activityRecorder;
    private final WorkflowValidator workflowValidator = new WorkflowValidator();

    /**
     * 触发入口。field/before/after 仅 field_change/status_change 需要；create 传 null。
     * actorIsRule=true 表示本次变更的执行者就是规则引擎（或定时任务等系统动作），直接返回。
     */
    public void fire(Long projectId, String triggerType, String targetType, Long targetId,
                     String field, Object before, Object after, boolean actorIsRule) {
        if (actorIsRule || projectId == null || targetId == null) {
            return;
        }
        int depth = CHAIN_DEPTH.get();
        if (depth >= MAX_CHAIN_DEPTH) {
            log.warn("[PmRule] 链式触发超过 {} 层，截断防循环 projectId={} target={}:{}", MAX_CHAIN_DEPTH, projectId, targetType, targetId);
            return;
        }
        CHAIN_DEPTH.set(depth + 1);
        try {
            PmProject project = projectRepository.selectById(projectId);
            // 归档项目只读冻结：自动化也不得写
            if (project == null || "archived".equals(project.getStatus())) {
                return;
            }
            LambdaQueryWrapper<PmRule> w = new LambdaQueryWrapper<>();
            w.eq(PmRule::getProjectId, projectId)
             .eq(PmRule::getEnabled, "1")
             .eq(PmRule::getTriggerType, triggerType);
            for (PmRule rule : ruleRepository.selectList(w)) {
                try {
                    executeRule(project, rule, triggerType, targetType, targetId, field, after);
                } catch (Exception e) {
                    log.error("[PmRule] 规则执行失败 ruleId={} projectId={} target={}:{}", rule.getId(), projectId, targetType, targetId, e);
                }
            }
        } finally {
            if (depth == 0) {
                CHAIN_DEPTH.remove();
            } else {
                CHAIN_DEPTH.set(depth);
            }
        }
    }

    private void executeRule(PmProject project, PmRule rule, String triggerType, String targetType,
                             Long targetId, String field, Object after) throws Exception {
        JsonNode trigger = readJson(rule.getTriggerConfigJson());
        String target = trigger.path("target").asText(null);
        if (target != null && !target.equals(targetType)) {
            return;
        }
        if ("field_change".equals(triggerType)) {
            String watchField = trigger.path("field").asText(null);
            if (watchField != null && !watchField.equals(field)) {
                return;
            }
        }
        if ("status_change".equals(triggerType) && field != null && !"status".equals(field)) {
            return;
        }
        // 条件求值基于目标当前值；触发字段优先用 after（宿主服务可能尚未落库）
        Map<String, Object> values = fieldValues(targetType, targetId);
        if (values == null) {
            return;
        }
        JsonNode condition = readJson(rule.getConditionJson());
        if (!condition.isMissingNode() && !condition.isNull() && condition.hasNonNull("field")) {
            String cField = condition.path("field").asText();
            Object actual = cField.equals(field) && after != null ? after : values.get(cField);
            if (!matches(actual, condition.path("op").asText("eq"), condition.path("value"))) {
                return;
            }
        }
        JsonNode actions = readJson(rule.getActionsJson());
        if (!actions.isArray()) {
            return;
        }
        for (JsonNode action : actions) {
            executeAction(project, rule, targetType, targetId, action);
        }
    }

    private void executeAction(PmProject project, PmRule rule, String targetType, Long targetId, JsonNode action) {
        String type = action.path("type").asText("");
        switch (type) {
            case "notify" -> {
                String message = action.path("message").asText(null);
                String content = StringUtils.isNotBlank(message) ? message
                        : "自动化规则「" + rule.getName() + "」已触发（" + targetType + " #" + targetId + "）";
                sendToOwner(project, "rule_notify", "自动化规则：" + rule.getName(), content, targetType, targetId);
                activityRecorder.record(project.getId(), targetType, targetId, "rule_notify",
                        List.of(PmActivityRecorder.diff("rule", null, rule.getName())));
            }
            case "set_field" -> {
                if (!"task".equals(targetType)) {
                    log.warn("[PmRule] set_field 仅支持任务目标 ruleId={} targetType={}", rule.getId(), targetType);
                    return;
                }
                setTaskField(project, rule, targetId, action.path("field").asText(""), action.path("value"));
            }
            case "assign" -> {
                if (!"task".equals(targetType)) {
                    log.warn("[PmRule] assign 仅支持任务目标 ruleId={} targetType={}", rule.getId(), targetType);
                    return;
                }
                assignTask(project, rule, targetId, action.path("assigneeId").asLong(0));
            }
            case "create_task" -> createTask(project, rule, action);
            default -> log.warn("[PmRule] 未知动作类型 {} ruleId={}", type, rule.getId());
        }
    }

    /** set_field 白名单：状态跃迁必须走工作流，规则不得绕过 */
    private void setTaskField(PmProject project, PmRule rule, Long taskId, String field, JsonNode value) {
        PmTask task = taskRepository.selectById(taskId);
        if (task == null || value == null || value.isNull() || value.isMissingNode()) {
            return;
        }
        PmTask patch = new PmTask();
        patch.setId(taskId);
        Object before;
        Object after;
        try {
            switch (field) {
                case "priority" -> {
                    before = task.getPriority();
                    after = value.asText();
                    patch.setPriority((String) after);
                }
                case "progress" -> {
                    before = task.getProgress();
                    after = Math.max(0, Math.min(100, value.asInt()));
                    patch.setProgress((Integer) after);
                }
                case "estimatedHours" -> {
                    before = task.getEstimatedHours();
                    after = new BigDecimal(value.asText());
                    patch.setEstimatedHours((BigDecimal) after);
                }
                case "remainingHours" -> {
                    before = task.getRemainingHours();
                    after = new BigDecimal(value.asText());
                    patch.setRemainingHours((BigDecimal) after);
                }
                case "plannedStart" -> {
                    before = task.getPlannedStart();
                    after = LocalDate.parse(value.asText());
                    patch.setPlannedStart((LocalDate) after);
                }
                case "plannedEnd" -> {
                    before = task.getPlannedEnd();
                    after = LocalDate.parse(value.asText());
                    patch.setPlannedEnd((LocalDate) after);
                }
                default -> {
                    log.warn("[PmRule] set_field 不支持字段 {} ruleId={}", field, rule.getId());
                    return;
                }
            }
        } catch (Exception e) {
            log.warn("[PmRule] set_field 值非法 field={} value={} ruleId={}", field, value, rule.getId());
            return;
        }
        patch.setUpdateBy(RULE_ACTOR);
        patch.setUpdateTime(LocalDateTime.now());
        int rows = taskRepository.updateWithVersion(patch, task.getVersion());
        if (rows == 0) {
            // 并发冲突不重试不抛：规则是旁路自动化，宿主业务优先
            log.warn("[PmRule] set_field 乐观锁冲突跳过 taskId={} ruleId={}", taskId, rule.getId());
            return;
        }
        activityRecorder.record(project.getId(), "task", taskId, "rule_set_field",
                List.of(PmActivityRecorder.diff(field, before, after)));
        // 链式触发：规则改字段同样可能命中其他 field_change 规则（深度由 fire 截断）
        fire(project.getId(), "field_change", "task", taskId, field, before, after, false);
    }

    private void assignTask(PmProject project, PmRule rule, Long taskId, long assigneeId) {
        if (assigneeId <= 0) {
            return;
        }
        PmTask task = taskRepository.selectById(taskId);
        if (task == null || Long.valueOf(assigneeId).equals(task.getAssigneeId())) {
            return;
        }
        PmTask patch = new PmTask();
        patch.setId(taskId);
        patch.setAssigneeId(assigneeId);
        patch.setAssigneeName(memberName(project.getId(), assigneeId));
        patch.setUpdateBy(RULE_ACTOR);
        patch.setUpdateTime(LocalDateTime.now());
        int rows = taskRepository.updateWithVersion(patch, task.getVersion());
        if (rows == 0) {
            log.warn("[PmRule] assign 乐观锁冲突跳过 taskId={} ruleId={}", taskId, rule.getId());
            return;
        }
        activityRecorder.record(project.getId(), "task", taskId, "rule_assign",
                List.of(PmActivityRecorder.diff("assigneeId", task.getAssigneeId(), assigneeId)));
        noticeSender.send(assigneeId, project.getId(), "task_assigned", "任务指派",
                "自动化规则「" + rule.getName() + "」将「" + task.getTitle() + "」指派给你", "task", taskId);
        fire(project.getId(), "field_change", "task", taskId, "assigneeId", task.getAssigneeId(), assigneeId, false);
    }

    /** create_task：建根级简单任务（编号/初始状态走项目配置，与手工建任务同口径） */
    private void createTask(PmProject project, PmRule rule, JsonNode action) {
        String title = action.path("title").asText(null);
        if (StringUtils.isBlank(title)) {
            log.warn("[PmRule] create_task 缺少标题 ruleId={}", rule.getId());
            return;
        }
        // 重新取项目：同批动作可能已推进 taskSeq/version
        PmProject fresh = projectRepository.selectById(project.getId());
        if (fresh == null) {
            return;
        }
        PmConfigModel config = PmConfigs.parse(fresh.getConfigJson());
        PmConfigModel.Status initial = workflowValidator.initialStatus(config, "task");
        PmProject seqPatch = new PmProject();
        seqPatch.setId(fresh.getId());
        seqPatch.setTaskSeq((fresh.getTaskSeq() == null ? 0 : fresh.getTaskSeq()) + 1);
        seqPatch.setUpdateBy(RULE_ACTOR);
        seqPatch.setUpdateTime(LocalDateTime.now());
        if (projectRepository.updateWithVersion(seqPatch, fresh.getVersion()) == 0) {
            log.warn("[PmRule] create_task 项目编号并发冲突跳过 projectId={} ruleId={}", fresh.getId(), rule.getId());
            return;
        }
        int taskNo = seqPatch.getTaskSeq();
        PmTask t = new PmTask();
        t.setProjectId(fresh.getId());
        t.setTaskNo(taskNo);
        t.setTaskCode(fresh.getProjectKey() + "-" + taskNo);
        t.setTitle(title.length() > 300 ? title.substring(0, 300) : title);
        t.setItemType("task");
        t.setLevel(1);
        t.setPath("/");
        t.setSortNo(taskNo);
        t.setStatus(initial.getKey());
        t.setStatusCategory(initial.getCategory());
        t.setPriority(action.path("priority").asText("P2"));
        long assigneeId = action.path("assigneeId").asLong(0);
        if (assigneeId > 0) {
            t.setAssigneeId(assigneeId);
            t.setAssigneeName(memberName(fresh.getId(), assigneeId));
        }
        t.setCreatorName("自动化规则");
        t.setRank(nextRootRank(fresh.getId()));
        t.setEstimatedHours(BigDecimal.ZERO);
        t.setRemainingHours(BigDecimal.ZERO);
        t.setConsumedHours(BigDecimal.ZERO);
        t.setProgress(0);
        t.setDurationDays(1);
        t.setIsMilestone("0");
        t.setConstraintType("asap");
        t.setChangeFreeze("0");
        t.setVersion(0);
        t.setTenantId(fresh.getTenantId());
        t.setCreateBy(RULE_ACTOR);
        t.setCreateTime(LocalDateTime.now());
        t.setDelFlag("0");
        taskRepository.insert(t);
        PmTask pathPatch = new PmTask();
        pathPatch.setId(t.getId());
        pathPatch.setPath("/" + t.getId() + "/");
        taskRepository.updateWithVersion(pathPatch, null);
        activityRecorder.record(fresh.getId(), "task", t.getId(), "create",
                List.of(PmActivityRecorder.diff("source", null, "rule:" + rule.getName())));
        if (assigneeId > 0) {
            noticeSender.send(assigneeId, fresh.getId(), "task_assigned", "任务指派",
                    "自动化规则「" + rule.getName() + "」为你创建了任务「" + t.getTitle() + "」", "task", t.getId());
        }
        fire(fresh.getId(), "create", "task", t.getId(), null, null, null, false);
    }

    private void sendToOwner(PmProject project, String eventType, String title, String content,
                             String targetType, Long targetId) {
        Long owner = ownerId(project);
        if (owner == null) {
            log.warn("[PmRule] 项目无负责人，通知丢弃 projectId={}", project.getId());
            return;
        }
        noticeSender.send(owner, project.getId(), eventType, title, content, targetType, targetId);
    }

    private Long ownerId(PmProject project) {
        LambdaQueryWrapper<PmMember> w = new LambdaQueryWrapper<>();
        w.eq(PmMember::getProjectId, project.getId()).eq(PmMember::getRoleCode, "owner");
        PmMember owner = memberRepository.selectList(w).stream().findFirst().orElse(null);
        return owner != null ? owner.getUserId() : project.getManagerId();
    }

    private String memberName(Long projectId, Long userId) {
        LambdaQueryWrapper<PmMember> w = new LambdaQueryWrapper<>();
        w.eq(PmMember::getProjectId, projectId).eq(PmMember::getUserId, userId);
        PmMember m = memberRepository.selectList(w).stream().findFirst().orElse(null);
        return m == null ? null : m.getUserName();
    }

    private String nextRootRank(Long projectId) {
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.eq(PmTask::getProjectId, projectId).isNull(PmTask::getParentId)
         .orderByDesc(PmTask::getRank).last("LIMIT 1");
        List<PmTask> last = taskRepository.selectList(w);
        return last.isEmpty() ? LexoRank.initial(0) : LexoRank.between(last.get(0).getRank(), null);
    }

    /** 条件求值可用的目标字段快照（显式白名单，不反射暴露全实体） */
    private Map<String, Object> fieldValues(String targetType, Long targetId) {
        Map<String, Object> v = new LinkedHashMap<>();
        if ("task".equals(targetType)) {
            PmTask t = taskRepository.selectById(targetId);
            if (t == null) {
                return null;
            }
            v.put("status", t.getStatus());
            v.put("statusCategory", t.getStatusCategory());
            v.put("priority", t.getPriority());
            v.put("assigneeId", t.getAssigneeId());
            v.put("progress", t.getProgress());
            v.put("estimatedHours", t.getEstimatedHours());
            v.put("remainingHours", t.getRemainingHours());
            v.put("plannedStart", t.getPlannedStart());
            v.put("plannedEnd", t.getPlannedEnd());
            v.put("iterationId", t.getIterationId());
            v.put("itemType", t.getItemType());
            v.put("isMilestone", t.getIsMilestone());
            v.put("title", t.getTitle());
            return v;
        }
        if ("risk".equals(targetType)) {
            PmRisk r = riskRepository.selectById(targetId);
            if (r == null) {
                return null;
            }
            v.put("status", r.getStatus());
            v.put("level", r.getLevel());
            v.put("score", r.getScore());
            v.put("probability", r.getProbability());
            v.put("impact", r.getImpact());
            v.put("strategy", r.getStrategy());
            v.put("ownerId", r.getOwnerId());
            v.put("category", r.getCategory());
            v.put("responseTaskId", r.getResponseTaskId());
            return v;
        }
        return null;
    }

    private boolean matches(Object actual, String op, JsonNode expected) {
        switch (op) {
            case "eq":
                return valueEquals(actual, expected);
            case "ne":
                return !valueEquals(actual, expected);
            case "gt":
            case "lt": {
                BigDecimal a = toNumber(actual);
                BigDecimal b = toNumber(expected == null ? null : expected.asText(null));
                if (a == null || b == null) {
                    return false;
                }
                int cmp = a.compareTo(b);
                return "gt".equals(op) ? cmp > 0 : cmp < 0;
            }
            case "in": {
                if (expected == null || !expected.isArray()) {
                    return false;
                }
                for (JsonNode item : expected) {
                    if (valueEquals(actual, item)) {
                        return true;
                    }
                }
                return false;
            }
            default:
                return false;
        }
    }

    private boolean valueEquals(Object actual, JsonNode expected) {
        if (actual == null) {
            return expected == null || expected.isNull() || expected.isMissingNode();
        }
        return expected != null && String.valueOf(actual).equals(expected.asText());
    }

    private BigDecimal toNumber(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private JsonNode readJson(String json) throws Exception {
        if (StringUtils.isBlank(json)) {
            return MAPPER.createObjectNode();
        }
        return MAPPER.readTree(json);
    }
}