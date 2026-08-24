package org.flowengine.workflow.application.permission.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 权限配置DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class PermissionConfig implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 权限类型: user-指定用户, role-指定角色, dept-指定部门, expression-表达式
     * initiator-流程发起人, prevStep-上一步办理人
     */
    private String type;

    /**
     * 指定的用户的ID列表
     */
    private List<Long> userIds;

    /**
     * 指定的角色的ID列表
     */
    private List<Long> roleIds;

    /**
     * 指定的部门的ID列表
     */
    private List<Long> deptIds;

    /**
     * 是否包含子部门
     */
    private Boolean includeChildren;

    /**
     * 权限表达式
     */
    private String expression;

    /**
     * 是否支持多选
     */
    private Boolean multiple;

    /**
     * 是否必选
     */
    private Boolean required;

    /**
     * 会签规则: normal-普通, or-或签, and-与签
     */
    private String counterSign;
}
