package org.flowengine.domain.service.role;

/**
 * 角色领域服务接口
 *
 * @author 陈伟华
 * @since 2026-04-11
 */
public interface RoleDomainService {

    /**
     * 创建角色
     *
     * @param roleName 角色名称
     * @param roleKey 角色标识
     * @param roleSort 排序号
     * @param tenantId 租户ID
     * @param operatorUserId 操作人ID
     * @return 角色ID
     */
    Long createRole(String roleName, String roleKey, Integer roleSort, String tenantId, Long operatorUserId);

    /**
     * 更新角色
     *
     * @param roleId 角色ID
     * @param roleName 角色名称
     * @param roleKey 角色标识
     * @param roleSort 排序号
     * @param operatorUserId 操作人ID
     */
    void updateRole(Long roleId, String roleName, String roleKey, Integer roleSort, Long operatorUserId);

    /**
     * 检查角色标识是否唯一
     *
     * @param roleKey 角色标识
     * @param excludeRoleId 排除的角色ID
     * @return 是否唯一
     */
    boolean isRoleKeyUnique(String roleKey, Long excludeRoleId);

    /**
     * 检查角色名称是否唯一
     *
     * @param roleName 角色名称
     * @param excludeRoleId 排除的角色ID
     * @return 是否唯一
     */
    boolean isRoleNameUnique(String roleName, Long excludeRoleId);
}
