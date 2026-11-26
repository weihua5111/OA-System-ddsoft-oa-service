package org.flowengine.pm.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmRule;
import org.flowengine.pm.domain.repository.PmRuleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 自动化规则应用服务（20261127-chenweihua，B10，契约 05 §23）
 * <p>
 * 规则 CRUD + 启停；项目权限口径：仅负责人（owner）可管理。
 * 三份 JSON（触发/条件/动作）入库前结构校验，避免运行期引擎才暴露脏配置。
 */
@Service
@RequiredArgsConstructor
public class PmRuleApplicationService {

    private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule()).disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private static final Set<String> TRIGGER_TYPES = Set.of("create", "field_change", "status_change");
    private static final Set<String> TARGETS = Set.of("task", "risk");
    private static final Set<String> CONDITION_OPS = Set.of("eq", "ne", "gt", "lt", "in");
    private static final Set<String> ACTION_TYPES = Set.of("notify", "set_field", "assign", "create_task");

    private final PmRuleRepository ruleRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;

    public List<PmRule> list(Long projectId) {
        requireOwner(projectId);
        // 规则三份 JSON 是编辑本体，列表不排除
        return ruleRepository.selectByProjectId(projectId);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long insert(PmRule entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("projectId不能为空");
        }
        requireOwner(entity.getProjectId());
        permission.requireWritable(entity.getProjectId());
        validateRule(entity.getName(), entity.getTriggerType(), entity.getTriggerConfigJson(),
                entity.getConditionJson(), entity.getActionsJson());
        if (StringUtils.isBlank(entity.getEnabled())) {
            entity.setEnabled("1");
        }
        validateEnabled(entity.getEnabled());
        entity.setVersion(0);
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        ruleRepository.insert(entity);
        activityRecorder.record(entity.getProjectId(), "rule", entity.getId(), "create", null);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer update(PmRule entity) {
        PmRule existing = requireRule(entity.getId());
        requireOwner(existing.getProjectId());
        permission.requireWritable(existing.getProjectId());
        // 校验合并视图：未提供字段沿用存量，保证改名单字段也过整体结构校验
        validateRule(
                entity.getName() != null ? entity.getName() : existing.getName(),
                entity.getTriggerType() != null ? entity.getTriggerType() : existing.getTriggerType(),
                entity.getTriggerConfigJson() != null ? entity.getTriggerConfigJson() : existing.getTriggerConfigJson(),
                entity.getConditionJson() != null ? entity.getConditionJson() : existing.getConditionJson(),
                entity.getActionsJson() != null ? entity.getActionsJson() : existing.getActionsJson());
        if (entity.getEnabled() != null) {
            validateEnabled(entity.getEnabled());
        }
        PmRule patch = new PmRule();
        patch.setId(existing.getId());
        patch.setName(entity.getName());
        patch.setTriggerType(entity.getTriggerType());
        patch.setTriggerConfigJson(entity.getTriggerConfigJson());
        patch.setConditionJson(entity.getConditionJson());
        patch.setActionsJson(entity.getActionsJson());
        patch.setEnabled(entity.getEnabled());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = ruleRepository.updateWithVersion(patch, entity.getVersion());
        if (rows == 0) {
            if (entity.getVersion() != null) {
                throw new ServiceException("规则已被其他人修改，请刷新后重试", 409);
            }
            throw new ServiceException("规则不存在或已被删除");
        }
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        if (entity.getName() != null) {
            PmActivityRecorder.addIfChanged(diffs, "name", existing.getName(), entity.getName());
        }
        if (entity.getTriggerType() != null) {
            PmActivityRecorder.addIfChanged(diffs, "triggerType", existing.getTriggerType(), entity.getTriggerType());
        }
        if (entity.getTriggerConfigJson() != null) {
            PmActivityRecorder.addIfChanged(diffs, "triggerConfigJson", existing.getTriggerConfigJson(), entity.getTriggerConfigJson());
        }
        if (entity.getConditionJson() != null) {
            PmActivityRecorder.addIfChanged(diffs, "conditionJson", existing.getConditionJson(), entity.getConditionJson());
        }
        if (entity.getActionsJson() != null) {
            PmActivityRecorder.addIfChanged(diffs, "actionsJson", existing.getActionsJson(), entity.getActionsJson());
        }
        if (entity.getEnabled() != null) {
            PmActivityRecorder.addIfChanged(diffs, "enabled", existing.getEnabled(), entity.getEnabled());
        }
        activityRecorder.record(existing.getProjectId(), "rule", existing.getId(), "update", diffs);
        return (existing.getVersion() == null ? 0 : existing.getVersion()) + 1;
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer toggle(Long id) {
        PmRule existing = requireRule(id);
        requireOwner(existing.getProjectId());
        permission.requireWritable(existing.getProjectId());
        String target = "1".equals(existing.getEnabled()) ? "0" : "1";
        PmRule patch = new PmRule();
        patch.setId(id);
        patch.setEnabled(target);
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = ruleRepository.updateWithVersion(patch, existing.getVersion());
        if (rows == 0) {
            throw new ServiceException("规则已被其他人修改，请刷新后重试", 409);
        }
        activityRecorder.record(existing.getProjectId(), "rule", id, "toggle",
                List.of(PmActivityRecorder.diff("enabled", existing.getEnabled(), target)));
        return (existing.getVersion() == null ? 0 : existing.getVersion()) + 1;
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的规则");
        }
        List<PmRule> rules = new ArrayList<>();
        for (Long id : ids) {
            PmRule rule = requireRule(id);
            requireOwner(rule.getProjectId());
            permission.requireWritable(rule.getProjectId());
            rules.add(rule);
        }
        ruleRepository.deleteByIds(ids);
        // 逻辑删后查不回，用删前快照记活动
        for (PmRule rule : rules) {
            activityRecorder.record(rule.getProjectId(), "rule", rule.getId(), "delete", null);
        }
    }

    private PmRule requireRule(Long id) {
        PmRule rule = ruleRepository.selectById(id);
        if (rule == null) {
            throw new ServiceException("规则不存在或已被删除");
        }
        return rule;
    }

    /** 契约口径：项目权限负责人（superadmin 经 roleOf 视为 owner） */
    private void requireOwner(Long projectId) {
        permission.requireProject(projectId);
        if (!"owner".equals(permission.roleOf(projectId))) {
            throw new ServiceException("仅项目负责人可管理自动化规则", 403);
        }
    }

    private void validateEnabled(String enabled) {
        if (!"0".equals(enabled) && !"1".equals(enabled)) {
            throw new ServiceException("启用标记仅支持 0/1");
        }
    }

    private void validateRule(String name, String triggerType, String triggerConfigJson,
                              String conditionJson, String actionsJson) {
        if (StringUtils.isBlank(name)) {
            throw new ServiceException("规则名称不能为空");
        }
        if (name.length() > 100) {
            throw new ServiceException("规则名称最多 100 字");
        }
        if (!TRIGGER_TYPES.contains(triggerType)) {
            throw new ServiceException("触发类型仅支持 create/field_change/status_change");
        }
        JsonNode trigger = parseObject(triggerConfigJson, "触发配置");
        if (!TARGETS.contains(trigger.path("target").asText(null))) {
            throw new ServiceException("触发目标 target 仅支持 task/risk");
        }
        if (StringUtils.isNotBlank(conditionJson)) {
            JsonNode condition = parseObject(conditionJson, "条件配置");
            if (StringUtils.isBlank(condition.path("field").asText(null))) {
                throw new ServiceException("条件缺少 field");
            }
            String op = condition.path("op").asText(null);
            if (!CONDITION_OPS.contains(op)) {
                throw new ServiceException("条件操作符仅支持 eq/ne/gt/lt/in");
            }
            JsonNode value = condition.path("value");
            if (value.isMissingNode() || value.isNull()) {
                throw new ServiceException("条件缺少 value");
            }
            if ("in".equals(op) && !value.isArray()) {
                throw new ServiceException("in 操作符的 value 必须是数组");
            }
        }
        if (StringUtils.isBlank(actionsJson)) {
            throw new ServiceException("动作清单不能为空");
        }
        JsonNode actions;
        try {
            actions = MAPPER.readTree(actionsJson);
        } catch (Exception e) {
            throw new ServiceException("动作清单不是合法 JSON");
        }
        if (actions == null || !actions.isArray() || actions.isEmpty()) {
            throw new ServiceException("至少配置一个动作");
        }
        for (JsonNode action : actions) {
            String type = action.path("type").asText(null);
            if (!ACTION_TYPES.contains(type)) {
                throw new ServiceException("动作类型仅支持 notify/set_field/assign/create_task");
            }
            switch (type) {
                case "set_field" -> {
                    if (StringUtils.isBlank(action.path("field").asText(null))
                            || action.path("value").isMissingNode() || action.path("value").isNull()) {
                        throw new ServiceException("set_field 动作需要 field 与 value");
                    }
                }
                case "assign" -> {
                    if (action.path("assigneeId").asLong(0) <= 0) {
                        throw new ServiceException("assign 动作需要有效 assigneeId");
                    }
                }
                case "create_task" -> {
                    if (StringUtils.isBlank(action.path("title").asText(null))) {
                        throw new ServiceException("create_task 动作需要 title");
                    }
                }
                default -> {
                    // notify 无必填项
                }
            }
        }
    }

    private JsonNode parseObject(String json, String label) {
        if (StringUtils.isBlank(json)) {
            throw new ServiceException(label + "不能为空");
        }
        try {
            JsonNode node = MAPPER.readTree(json);
            if (!node.isObject()) {
                throw new ServiceException(label + "必须是 JSON 对象");
            }
            return node;
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException(label + "不是合法 JSON");
        }
    }
}