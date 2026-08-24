package org.flowengine.domain.cqrs.query.role;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.domain.cqrs.query.IQuery;

/**
 * 角色查询对象
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
@Accessors(chain = true)
public class RoleQuery implements IQuery {

    /** 角色ID */
    private Long roleId;

    /** 租户ID */
    private Long tenantId;

    /** 角色名称 */
    private String roleName;

    /** 角色权限字符 */
    private String roleKey;

    /** 角色状态 */
    private String status;

    /** 关键词 */
    private String keyword;

    /** 排序字段 */
    private String orderBy;

    /** 排序方向 */
    private String sortDirection;

    /** 页码 */
    private int pageNum = 1;

    /** 每页大小 */
    private int pageSize = 10;

    // ==================== 静态工厂方法 ====================

    /**
     * 根据ID查询
     */
    public static RoleQuery ofId(Long roleId) {
        RoleQuery query = new RoleQuery();
        query.setRoleId(roleId);
        return query;
    }

    /**
     * 根据角色key查询
     */
    public static RoleQuery ofRoleKey(String roleKey) {
        RoleQuery query = new RoleQuery();
        query.setRoleKey(roleKey);
        return query;
    }

    /**
     * 查询租户下的角色
     */
    public static RoleQuery ofTenant(Long tenantId) {
        RoleQuery query = new RoleQuery();
        query.setTenantId(tenantId);
        return query;
    }

    /**
     * 查询正常状态角色
     */
    public static RoleQuery normalOnly(Long tenantId) {
        RoleQuery query = new RoleQuery();
        query.setTenantId(tenantId);
        query.setStatus("0"); // 正常状态
        return query;
    }
}
