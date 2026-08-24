package org.flowengine.domain.readmodel.user;

import lombok.Data;

import java.util.List;

/**
 * 用户查询条件
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
public class UserQueryCondition {

    /** 用户ID */
    private Long userId;

    /** 用户账号 */
    private String userName;

    /** 用户昵称 */
    private String nickName;

    /** 手机号码 */
    private String phonenumber;

    /** 邮箱 */
    private String email;

    /** 用户状态 */
    private String status;

    /** 用户状态列表 */
    private List<String> statuses;

    /** 用户类型 */
    private String userType;

    /** 部门ID */
    private Long deptId;

    /** 部门ID列表 */
    private List<Long> deptIds;

    /** 角色ID */
    private Long roleId;

    /** 角色ID列表 */
    private List<Long> roleIds;

    /** 租户ID */
    private Long tenantId;

    /** 是否管理员 */
    private Boolean isAdmin;

    /** 是否离职 */
    private Boolean isDimission;

    /** 性别 */
    private String sex;

    /** 创建时间开始 */
    private String createTimeStart;

    /** 创建时间结束 */
    private String createTimeEnd;

    /** 更新人 */
    private String updateBy;

    /** 关键词 */
    private String keyword;

    /** 排序字段 */
    private String orderBy;

    /** 排序方向 */
    private String sortDirection;
}
