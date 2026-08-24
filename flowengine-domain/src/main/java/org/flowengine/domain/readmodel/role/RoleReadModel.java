package org.flowengine.domain.readmodel.role;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 角色读取模型
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
@Accessors(chain = true)
public class RoleReadModel {

    /** 角色ID */
    private Long roleId;

    /** 角色名称 */
    private String roleName;

    /** 角色权限字符 */
    private String roleKey;

    /** 显示顺序 */
    private Integer roleSort;

    /** 数据权限 */
    private String dataScope;

    /** 数据权限名称 */
    private String dataScopeName;

    /** 菜单复选框是否严格关联 */
    private Boolean menuCheckStrictly;

    /** 部门复选框是否严格关联 */
    private Boolean deptCheckStrictly;

    /** 角色状态 */
    private String status;

    /** 角色状态名称 */
    private String statusName;

    /** 是否删除 */
    private Boolean delFlag;

    /** 租户ID */
    private Long tenantId;

    /** 备注 */
    private String remark;

    /** 菜单ID列表 */
    private String menuIds;

    /** 菜单名称列表 */
    private String menuNames;

    /** 部门ID列表 */
    private String deptIds;

    /** 部门名称列表 */
    private String deptNames;

    /** 创建者 */
    private String createBy;

    /** 创建者名称 */
    private String createByName;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新者名称 */
    private String updateByName;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 用户数量 */
    private Integer userCount;

    /** 是否系统角色 */
    private Boolean isSystem;
}
