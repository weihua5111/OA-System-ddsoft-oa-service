package org.flowengine.workflow.domain.model.definition;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程权限领域模型
 * 对应 fe_wf_process_authority 表
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessAuthority {

    /** 主键 */
    private Long id;

    /** 权限ID */
    private String authorityId;

    /** 流程ID */
    private String flowId;

    /** 步骤ID */
    private String stepId;

    /** 权限类型: 1-发起, 2-管理, 3-办理 */
    private Integer authorityType;

    /** 用户ID */
    private String userId;

    /** 用户名称 */
    private String userName;

    /** 用户登录名 */
    private String userLoginName;

    /** 部门ID */
    private String deptId;

    /** 部门名称 */
    private String deptName;

    /** 岗位ID */
    private String postId;

    /** 岗位名称 */
    private String postName;

    /** 角色ID */
    private String roleId;

    /** 角色名称 */
    private String roleName;

    /** 表达式 */
    private String expression;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 删除标志 */
    private Integer delFlag;
}
