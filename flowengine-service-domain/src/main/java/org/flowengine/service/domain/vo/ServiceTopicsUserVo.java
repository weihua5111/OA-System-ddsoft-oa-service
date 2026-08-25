package org.flowengine.service.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 服务专题权限视图对象
 */
@Data
public class ServiceTopicsUserVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 权限ID */
    private Long id;

    /** 专题ID */
    private Long topicsId;

    /** 用户类型 (1-用户 2-部门 3-角色) */
    private Integer userType;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 部门ID */
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /** 角色ID */
    private Long roleId;

    /** 角色名称 */
    private String roleName;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;
}
