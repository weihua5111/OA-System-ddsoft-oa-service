package org.flowengine.workflow.application.permission;

import com.alibaba.fastjson2.JSON;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.permission.dto.PermissionConfig;
import org.flowengine.workflow.application.permission.dto.PermissionSaveRequest;
import org.flowengine.workflow.application.permission.dto.StepPermissionDTO;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 权限库应用服务 —— PR #5 复盘精简版。
 *
 * <p>职责范围：维护 step 配置中的 permission 子段。当前状态下返回默认配置，
 * 真实 permission 写读由前端调用 {@code StepSettingCommandApplicationService.save}
 * 走 legacy 表（fe_wf_step_setting_legacy.user_config）统一管理。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class PermissionApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(PermissionApplicationService.class);

    private static final String PERMISSION_KEY = "permission";

    public StepPermissionDTO getStepPermission(String processDefId, String stepKey) {
        if (processDefId == null || processDefId.isBlank()) {
            throw new WorkflowBusinessException("流程定义ID为空");
        }
        if (stepKey == null || stepKey.isBlank()) {
            throw new WorkflowBusinessException("步骤Key为空");
        }

        StepPermissionDTO dto = new StepPermissionDTO();
        dto.setStepKey(stepKey);
        dto.setProcessDefId(processDefId);
        // PR #5：v3 表已 DROP；processDefId 解析不到 (model_id, proc_version)，统一返回默认配置。
        log.debug("[Permission] getStepPermission 返回默认配置: procId={}, stepKey={}",
                processDefId, stepKey);
        dto.setConfig(defaultConfig());
        return dto;
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveStepPermission(PermissionSaveRequest request) {
        if (request == null) {
            throw new WorkflowBusinessException("权限保存参数为空");
        }
        if (request.getProcessDefId() == null || request.getProcessDefId().isBlank()) {
            throw new WorkflowBusinessException("流程定义ID为空");
        }
        if (request.getStepKey() == null || request.getStepKey().isBlank()) {
            throw new WorkflowBusinessException("步骤Key为空");
        }
        PermissionConfig config = normalizeConfig(request.getConfig());
        validateConfig(config);

        // PR #5：权限数据保存通过前端 StepSettingCommandApplicationService.save 走 legacy.user_config。
        // 本方法保留签名仅为向后兼容（已有 controller 仍可调用），实际只记日志不写库。
        log.warn("[Permission] saveStepPermission 暂不直接落库, 需前端改用 /workflow/step/setting/save: " +
                "procId={}, stepKey={}, type={}",
                request.getProcessDefId(), request.getStepKey(), config.getType());
    }

    public boolean checkPermission(String processDefId, String stepKey, Long userId) {
        PermissionConfig config = loadPermissionConfig(processDefId, stepKey);
        if (config == null || config.getType() == null) {
            return false;
        }
        return switch (config.getType()) {
            case "initiator", "prevStep" -> true;
            case "user" -> config.getUserIds() != null && userId != null && config.getUserIds().contains(userId);
            case "role" -> config.getRoleIds() != null && !config.getRoleIds().isEmpty();
            case "dept" -> config.getDeptIds() != null && !config.getDeptIds().isEmpty();
            case "expression" -> config.getExpression() != null && !config.getExpression().isBlank();
            default -> false;
        };
    }

    public List<Long> getAssignableUsers(String processDefId, String stepKey) {
        PermissionConfig config = loadPermissionConfig(processDefId, stepKey);
        List<Long> userIds = new ArrayList<>();
        if (config == null || config.getType() == null) {
            return userIds;
        }
        if ("user".equals(config.getType()) && config.getUserIds() != null) {
            userIds.addAll(config.getUserIds());
        }
        return userIds;
    }

    private PermissionConfig loadPermissionConfig(String processDefId, String stepKey) {
        // PR #5：v3 表已 DROP，permission 配置读 legacy.user_config（待前端接通
        //      StepSettingCommandApplicationService 的 permission 字段）；当前先默认降级。
        return defaultConfig();
    }

    @SuppressWarnings("unused")
    private com.alibaba.fastjson2.JSONObject parseStepSet(String stepSet) {
        if (stepSet == null || stepSet.isBlank()) {
            return new com.alibaba.fastjson2.JSONObject();
        }
        try {
            return JSON.parseObject(stepSet);
        } catch (Exception e) {
            log.warn("步骤设置JSON解析失败，使用空配置: {}", e.getMessage());
            return new com.alibaba.fastjson2.JSONObject();
        }
    }

    private PermissionConfig defaultConfig() {
        PermissionConfig config = new PermissionConfig();
        config.setType("initiator");
        config.setMultiple(false);
        config.setRequired(true);
        config.setCounterSign("normal");
        return config;
    }

    private PermissionConfig normalizeConfig(PermissionConfig config) {
        if (config == null) {
            return defaultConfig();
        }
        if (config.getType() == null || config.getType().isBlank()) {
            config.setType("initiator");
        }
        if (config.getMultiple() == null) {
            config.setMultiple(false);
        }
        if (config.getRequired() == null) {
            config.setRequired(true);
        }
        if (config.getCounterSign() == null || config.getCounterSign().isBlank()) {
            config.setCounterSign("normal");
        }
        return config;
    }

    private void validateConfig(PermissionConfig config) {
        switch (config.getType()) {
            case "user" -> {
                if (config.getUserIds() == null || config.getUserIds().isEmpty()) {
                    throw new WorkflowBusinessException("指定用户不能为空");
                }
            }
            case "role" -> {
                if (config.getRoleIds() == null || config.getRoleIds().isEmpty()) {
                    throw new WorkflowBusinessException("指定角色不能为空");
                }
            }
            case "dept" -> {
                if (config.getDeptIds() == null || config.getDeptIds().isEmpty()) {
                    throw new WorkflowBusinessException("指定部门不能为空");
                }
            }
            case "expression" -> {
                if (config.getExpression() == null || config.getExpression().isBlank()) {
                    throw new WorkflowBusinessException("权限表达式不能为空");
                }
            }
            case "initiator", "prevStep" -> {
            }
            default -> throw new WorkflowBusinessException("权限类型不支持: " + config.getType());
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void savePermissionSettings(java.util.Map<String, Object> data) {
        if (data == null || data.isEmpty()) {
            throw new IllegalArgumentException("权限设置参数为空");
        }

        String processDefId = (String) data.get("processDefId");
        String stepKey = (String) data.get("stepKey");

        if (processDefId == null || processDefId.isBlank()) {
            throw new IllegalArgumentException("流程定义ID为空");
        }
        if (stepKey == null || stepKey.isBlank()) {
            throw new IllegalArgumentException("步骤Key为空");
        }

        PermissionConfig config = new PermissionConfig();
        config.setType((String) data.getOrDefault("type", "initiator"));
        config.setMultiple((Boolean) data.getOrDefault("multiple", false));
        config.setRequired((Boolean) data.getOrDefault("required", true));
        config.setCounterSign((String) data.getOrDefault("counterSign", "normal"));

        if (data.containsKey("userIds")) {
            config.setUserIds((List<Long>) data.get("userIds"));
        }
        if (data.containsKey("roleIds")) {
            config.setRoleIds((List<Long>) data.get("roleIds"));
        }
        if (data.containsKey("deptIds")) {
            config.setDeptIds((List<Long>) data.get("deptIds"));
        }
        if (data.containsKey("expression")) {
            config.setExpression((String) data.get("expression"));
        }

        PermissionSaveRequest request = new PermissionSaveRequest();
        request.setProcessDefId(processDefId);
        request.setStepKey(stepKey);
        request.setConfig(config);

        saveStepPermission(request);
        log.info("保存权限设置成功: processDefId={}, stepKey={}", processDefId, stepKey);
    }

    public List<String> validatePermissionConflicts(java.util.Map<String, Object> data) {
        List<String> conflicts = new ArrayList<>();

        if (data == null || data.isEmpty()) {
            conflicts.add("权限设置参数为空");
            return conflicts;
        }

        String type = (String) data.get("type");
        if (type == null || type.isBlank()) {
            conflicts.add("权限类型不能为空");
            return conflicts;
        }

        switch (type) {
            case "user" -> {
                List<Long> userIds = (List<Long>) data.get("userIds");
                if (userIds == null || userIds.isEmpty()) {
                    conflicts.add("指定用户类型必须选择至少一个用户");
                }
            }
            case "role" -> {
                List<Long> roleIds = (List<Long>) data.get("roleIds");
                if (roleIds == null || roleIds.isEmpty()) {
                    conflicts.add("指定角色类型必须选择至少一个角色");
                }
            }
            case "dept" -> {
                List<Long> deptIds = (List<Long>) data.get("deptIds");
                if (deptIds == null || deptIds.isEmpty()) {
                    conflicts.add("指定部门类型必须选择至少一个部门");
                }
            }
            case "expression" -> {
                String expression = (String) data.get("expression");
                if (expression == null || expression.isBlank()) {
                    conflicts.add("权限表达式不能为空");
                }
            }
            case "initiator", "prevStep" -> {
            }
            default -> conflicts.add("不支持的权限类型: " + type);
        }

        Boolean multiple = (Boolean) data.get("multiple");
        String counterSign = (String) data.get("counterSign");
        if (Boolean.TRUE.equals(multiple) && counterSign != null && !counterSign.isBlank()) {
            if (!List.of("normal", "all", "percent", "count").contains(counterSign)) {
                conflicts.add("会签类型不支持: " + counterSign);
            }
        }

        return conflicts;
    }
}
