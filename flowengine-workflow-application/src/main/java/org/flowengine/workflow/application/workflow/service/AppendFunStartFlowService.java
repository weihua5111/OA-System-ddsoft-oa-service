package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceCreateDTO;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 步骤附加操作「启动业务」执行器。
 *
 * <p>三种副本模式（配置字段 example）：
 * <ol>
 *   <li>{@code 1} 仅新建一份：按目标流程首步「用户设置」解析；找不到时回退按钮操作人；</li>
 *   <li>{@code 2} 按当前业务指定步骤（addStepId）能找到的经办人人数 N 新建 N 份，每份首步为其中之一；</li>
 *   <li>{@code 3} 按被新建业务第一步骤的用户设置解析出 N 人，新建 N 份，每份首步为其中之一。</li>
 * </ol>
 *
 * <p>首步人员覆盖通过流程变量 {@link WorkflowStartStepApplicationService#APPEND_FUN_ASSIGNEE_VAR}
 * 传入，由首步初始化服务消费；发起人始终是按钮操作人。
 *
 * <p>结果写到「当前流程」的操作日志里，方便在触发流程的详情页看到每次启动成功/失败。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppendFunStartFlowService {

    private static final String EVENT_START_FLOW = "startFlow";
    private static final int SIGN_USER_TYPE_SPONSOR = 1;
    private static final int SIGN_USER_TYPE_PARTICIPANT = 2;

    private final ProcessInstanceApplicationService processInstanceApplicationService;
    private final WorkflowStartStepApplicationService workflowStartStepApplicationService;
    private final WorkflowModelMapper workflowModelMapper;
    private final ProcInfoMapper procInfoMapper;
    private final StepSignUserMapper stepSignUserMapper;
    private final AppendFunExecutorService appendFunExecutorService;

    public void start(Map<?, ?> config, String instId, String stepId,
                      String userId, String triggerType) {
        String target = firstNonBlank(config.get("value"), config.get("procId"));
        if (target.isBlank()) {
            fail(instId, stepId, userId, triggerType, "未配置要启动的业务流程");
            return;
        }
        String procKey = resolveProcKey(target);
        if (procKey == null || procKey.isBlank()) {
            fail(instId, stepId, userId, triggerType, "无法解析流程定义Key: " + target);
            return;
        }

        String example = firstNonBlank(config.get("example"), "1");
        Map<String, Object> baseVariables = buildVariables(config);
        List<String> assignees = resolveAssignees(example, config, instId, procKey, userId);

        int success = 0;
        if (assignees.isEmpty()) {
            // 模式 1：不覆盖，按目标流程首步用户设置解析；
            // 若目标流程首步没有主办人/经办人，回退为按钮操作人再启动一次。
            if (startOne(procKey, config, baseVariables, null, userId)) {
                success++;
            } else if (startOne(procKey, config, baseVariables, userId, userId)) {
                success++;
            }
        } else {
            for (String assignee : assignees) {
                if (startOne(procKey, config, baseVariables, assignee, userId)) {
                    success++;
                }
            }
        }

        String detail = "启动业务(" + example + ")：计划 " + Math.max(1, assignees.size())
                + " 份，成功 " + success + " 份，procKey=" + procKey;
        appendFunExecutorService.recordResult(EVENT_START_FLOW, instId, stepId, userId,
                triggerType, success > 0, detail);
    }

    /** 按模式算出每份实例的首步人员；空列表表示由目标流程自身配置决定。 */
    private List<String> resolveAssignees(String example, Map<?, ?> config,
                                          String instId, String procKey, String operator) {
        if ("2".equals(example)) {
            String stepId = firstNonBlank(config.get("addStepId"), config.get("relationStep"));
            if (stepId.isBlank()) {
                log.warn("[启动业务] 模式2 未指定步骤: instId={}", instId);
                return List.of();
            }
            List<String> users = collectStepUsers(instId, stepId);
            return users.isEmpty() ? List.of(operator) : users;
        }
        if ("3".equals(example)) {
            ProcInfoPO latest = procInfoMapper.selectLatestByKey(procKey);
            String procId = latest != null ? latest.getProcId() : null;
            Integer version = latest != null ? latest.getVersion() : null;
            String modelId = latest != null ? latest.getModelid() : null;
            List<String> users = workflowStartStepApplicationService.resolveStartStepUsers(
                    procKey, procId, version, modelId, operator);
            return users.isEmpty() ? List.of(operator) : users;
        }
        return List.of();
    }

    /** 指定步骤的经办人优先；经办人为空时取主办人。 */
    private List<String> collectStepUsers(String instId, String stepId) {
        List<String> participants = new ArrayList<>();
        List<String> sponsors = new ArrayList<>();
        try {
            List<StepSignUserPO> rows = stepSignUserMapper.selectByInstIdAndStepId(instId, stepId);
            if (rows == null) {
                return List.of();
            }
            for (StepSignUserPO row : rows) {
                if (row == null || row.getUserId() == null || row.getUserId().isBlank()) {
                    continue;
                }
                if (Integer.valueOf(SIGN_USER_TYPE_PARTICIPANT).equals(row.getUserType())) {
                    participants.add(row.getUserId());
                } else if (Integer.valueOf(SIGN_USER_TYPE_SPONSOR).equals(row.getUserType())) {
                    sponsors.add(row.getUserId());
                }
            }
        } catch (Exception e) {
            log.warn("[启动业务] 查询指定步骤经办人失败: instId={}, stepId={}, err={}",
                    instId, stepId, e.getMessage());
            return List.of();
        }
        Set<String> users = new LinkedHashSet<>(participants);
        if (users.isEmpty()) {
            users.addAll(sponsors);
        }
        return new ArrayList<>(users);
    }

    /** 启动一份实例；assignee 为 null 表示由目标流程首步配置决定。 */
    private boolean startOne(String procKey, Map<?, ?> config,
                             Map<String, Object> baseVariables, String assignee, String operator) {
        Map<String, Object> variables = new HashMap<>(baseVariables);
        // 启动业务的副本流程必须按首步「用户设置」解析，不能用普通手动发起的「首步=发起人」
        variables.put(WorkflowStartStepApplicationService.APPEND_FUN_EXTERNAL_START_VAR, Boolean.TRUE);
        if (assignee != null && !assignee.isBlank()) {
            variables.put(WorkflowStartStepApplicationService.APPEND_FUN_ASSIGNEE_VAR, assignee);
        }
        ProcessInstanceCreateDTO dto = new ProcessInstanceCreateDTO();
        dto.setProcKey(procKey);
        dto.setTitle(firstNonBlank(config.get("flowName"), procKey));
        dto.setVariables(variables);
        try {
            processInstanceApplicationService.start(dto, operator);
            return true;
        } catch (Exception e) {
            log.warn("[启动业务] 启动失败: procKey={}, assignee={}, err={}",
                    procKey, assignee, e.getMessage());
            return false;
        }
    }

    /** 流程选择器返回的是模型数字 ID / procKey / key:version:deployId 三种形态。 */
    private String resolveProcKey(String target) {
        String value = target.strip();
        if (value.matches("\\d+")) {
            try {
                var model = workflowModelMapper.selectById(Long.valueOf(value));
                return model != null ? model.getModelKey() : null;
            } catch (Exception e) {
                log.warn("[启动业务] 模型ID反查procKey失败: target={}, err={}", value, e.getMessage());
                return null;
            }
        }
        if (value.contains(":")) {
            return value.split(":", 2)[0];
        }
        return value;
    }

    /** 启动业务配置的流程参数（[{key,value}] 或 {k:v}）转成流程变量。 */
    private Map<String, Object> buildVariables(Map<?, ?> config) {
        Map<String, Object> variables = new HashMap<>();
        Object params = config.get("flowParams");
        if (params instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> entry) {
                    String key = firstNonBlank(entry.get("key"), entry.get("name"));
                    if (!key.isBlank()) {
                        variables.put(key, entry.get("value"));
                    }
                }
            }
        } else if (params instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() != null) {
                    variables.put(String.valueOf(entry.getKey()), entry.getValue());
                }
            }
        }
        return variables;
    }

    private void fail(String instId, String stepId, String userId, String triggerType, String detail) {
        log.warn("[启动业务] 配置无效: {}", detail);
        appendFunExecutorService.recordResult(EVENT_START_FLOW, instId, stepId, userId,
                triggerType, false, detail);
    }

    private static String firstNonBlank(Object... values) {
        for (Object value : values) {
            if (value != null && !value.toString().isBlank()) {
                return value.toString().strip();
            }
        }
        return "";
    }
}
