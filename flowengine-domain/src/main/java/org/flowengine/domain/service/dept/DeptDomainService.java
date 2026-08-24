package org.flowengine.domain.service.dept;

/**
 * 部门领域服务接口
 *
 * @author 陈伟华
 * @since 2026-04-11
 */
public interface DeptDomainService {

    /**
     * 创建部门
     *
     * @param deptName 部门名称
     * @param parentId 父部门ID
     * @param deptCategoryCode 部门类别编码
     * @param orderNum 排序号
     * @param tenantId 租户ID
     * @param operatorUserId 操作人ID
     * @return 部门ID
     */
    Long createDept(String deptName, Long parentId, String deptCategoryCode, Integer orderNum, String tenantId, Long operatorUserId);

    /**
     * 检查部门名称是否唯一
     *
     * @param deptName 部门名称
     * @param parentId 父部门ID
     * @param tenantId 租户ID
     * @return 是否唯一
     */
    boolean isDeptNameUnique(String deptName, Long parentId, String tenantId);

    /**
     * 检查是否有子部门
     *
     * @param deptId 部门ID
     * @return 是否有子部门
     */
    boolean hasChildren(Long deptId);

    /**
     * 检查部门是否被用户使用
     *
     * @param deptId 部门ID
     * @return 是否被使用
     */
    boolean isUsedByUsers(Long deptId);

    /**
     * 检查是否为根部门
     *
     * @param deptId 部门ID
     * @return 是否为根部门
     */
    boolean isRootDept(Long deptId);
}
