package org.flowengine.domain.readmodel.role;

import lombok.Data;

import java.util.List;

/**
 * 角色查询条件
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
public class RoleQueryCondition {

    /** 角色ID */
    private Long roleId;

    /** 角色名称 */
    private String roleName;

    /** 角色权限字符 */
    private String roleKey;

    /** 角色状态 */
    private String status;

    /** 角色状态列表 */
    private List<String> statuses;

    /** 租户ID */
    private Long tenantId;

    /** 数据权限 */
    private String dataScope;

    /** 创建时间开始 */
    private String createTimeStart;

    /** 创建时间结束 */
    private String createTimeEnd;

    /** 关键词 */
    private String keyword;

    /** 排序字段 */
    private String orderBy;

    /** 排序方向 */
    private String sortDirection;
}
