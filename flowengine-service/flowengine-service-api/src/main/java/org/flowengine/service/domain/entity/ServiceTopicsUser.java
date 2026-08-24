package org.flowengine.service.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 服务专题权限实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("service_topics_user")
public class ServiceTopicsUser extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("id")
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

    /** 删除标志 (0-存在 1-删除) */
    private String delFlag;

    public static final int USER_TYPE_USER = 1;
    public static final int USER_TYPE_DEPT = 2;
    public static final int USER_TYPE_ROLE = 3;
}
