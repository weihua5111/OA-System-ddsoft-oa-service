package org.flowengine.web.service.dto;

import lombok.Data;
import java.util.List;

/**
 * 用户信息 DTO
 *
 * @author 陈伟华 Team
 */
@Data
public class UserInfoDTO {
    /** 用户ID */
    private Long userId;
    /** 用户名 */
    private String username;
    /** 昵称 */
    private String nickname;
    /** 租户ID */
    private String tenantId;
    /** 部门ID */
    private Long deptId;
    /** 部门名称 */
    private String deptName;
    /** 用户类型 */
    private String userType;
    /** 角色列表 */
    private List<Object> roles;
    /** 岗位列表 */
    private List<Object> posts;
    /** 菜单权限 */
    private String menuPermission;
    /** 角色权限 */
    private String rolePermission;
}
