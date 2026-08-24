package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程权限持久化对象 - 对应 flowsvc 的 process_authority 表
 */
@Data
@TableName("fe_wf_process_authority")
public class ProcessAuthorityPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 权限ID */
    private String authorityId;

    /** 流程ID */
    private String flowId;

    /** 步骤ID */
    private String stepId;

    /** 权限类型: 1-发起权限, 2-管理权限, 3-办理权限 */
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

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
