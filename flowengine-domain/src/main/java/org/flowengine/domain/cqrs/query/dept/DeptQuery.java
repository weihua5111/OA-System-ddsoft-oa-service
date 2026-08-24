package org.flowengine.domain.cqrs.query.dept;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.domain.cqrs.query.IQuery;

/**
 * 部门查询对象
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
@Accessors(chain = true)
public class DeptQuery implements IQuery {

    /** 部门ID */
    private Long deptId;

    /** 父部门ID */
    private Long parentId;

    /** 租户ID */
    private Long tenantId;

    /** 部门名称 */
    private String deptName;

    /** 部门状态 */
    private String status;

    /** 是否仅查询叶子节点 */
    private Boolean leafOnly;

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
    public static DeptQuery ofId(Long deptId) {
        DeptQuery query = new DeptQuery();
        query.setDeptId(deptId);
        return query;
    }

    /**
     * 查询部门树
     */
    public static DeptQuery tree(Long tenantId) {
        DeptQuery query = new DeptQuery();
        query.setTenantId(tenantId);
        return query;
    }
}
