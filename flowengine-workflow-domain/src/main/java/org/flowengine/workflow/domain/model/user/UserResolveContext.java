package org.flowengine.workflow.domain.model.user;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 用户解析上下文
 * 用于在用户解析过程中传递参数
 */
@Data
@Builder
public class UserResolveContext {

    /**
     * 流程实例ID
     */
    private String instId;

    /**
     * 流程定义ID
     */
    private String procId;

    /**
     * 步骤ID
     */
    private String stepId;

    /**
     * 当前用户ID（操作人）
     */
    private String currentUserId;

    /**
     * 流程发起人ID
     */
    private String starterId;

    /**
     * 配置的用户ID列表（如指定用户ID列表）
     */
    private List<String> userIds;

    /**
     * 配置的部门ID列表
     */
    private List<String> deptIds;

    /**
     * 配置的角色ID列表
     */
    private List<String> roleIds;

    /**
     * 配置的职位ID列表
     */
    private List<String> positionIds;

    /**
     * 表单ID（用于表单字段获取用户场景）
     */
    private String formId;

    /**
     * 表单字段ID
     */
    private String fieldId;

    /**
     * 表单版本
     */
    private String formVersion;

    /**
     * 流程变量（用于变量替换等）
     */
    private Map<String, Object> variables;

    /**
     * 表单数据（用于表单字段获取用户场景）
     */
    private Map<String, Object> formData;

    /**
     * 租户ID
     */
    private String tenantId;

    /**
     * 创建默认上下文
     */
    public static UserResolveContext create(String instId, String procId, String stepId, String currentUserId) {
        return UserResolveContext.builder()
                .instId(instId)
                .procId(procId)
                .stepId(stepId)
                .currentUserId(currentUserId)
                .build();
    }
}
