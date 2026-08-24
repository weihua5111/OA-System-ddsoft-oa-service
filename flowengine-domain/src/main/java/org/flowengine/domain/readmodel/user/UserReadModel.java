package org.flowengine.domain.readmodel.user;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 用户读取模型
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
@Accessors(chain = true)
public class UserReadModel {

    /** 用户ID */
    private Long userId;

    /** 部门ID */
    private Long deptId;

    /** 用户账号 */
    private String userName;

    /** 用户昵称 */
    private String nickName;

    /** 用户类型 */
    private String userType;

    /** 邮箱 */
    private String email;

    /** 手机号码 */
    private String phonenumber;

    /** 用户性别 */
    private String sex;

    /** 用户性别名称 */
    private String sexName;

    /** 头像地址 */
    private String avatar;

    /** 帐号状态 */
    private String status;

    /** 帐号状态名称 */
    private String statusName;

    /** 是否管理员 */
    private Boolean isAdmin;

    /** 是否离职 */
    private Boolean isDimission;

    /** 删除标志 */
    private Boolean delFlag;

    /** 租户ID */
    private Long tenantId;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;

    /** 部门名称 */
    private String deptName;

    /** 部门路径 */
    private String deptPath;

    /** 父部门ID */
    private Long parentId;

    /** 祖级列表 */
    private String ancestors;

    /** 角色ID列表 */
    private String roleIds;

    /** 角色名称列表 */
    private String roleNames;

    /** 角色Key列表 */
    private String roleKeys;

    /** 数据权限 */
    private String dataScope;

    /** 数据权限名称 */
    private String dataScopeName;

    /** 最后登录IP */
    private String loginIp;

    /** 最后登录时间 */
    private LocalDateTime loginDate;
}
