package org.flowengine.domain.repository.role;

import org.flowengine.domain.model.role.aggregate.Role;

import java.util.List;
import java.util.Optional;

public interface RoleRepository {

    Optional<Role> findById(Long roleId);

    Role save(Role role);

    void deleteById(Long roleId);

    List<Role> findByTenantId(String tenantId);

    boolean existsByRoleKey(String roleKey, Long excludeRoleId);

    boolean existsByRoleName(String roleName, Long excludeRoleId);

    /**
     * 按 roleKey 精确查询角色
     */
    Optional<Role> findByRoleKey(String roleKey);

    /**
     * 查询所有角色
     */
    List<Role> findAll();

    /**
     * 按用户ID查询角色列表
     */
    List<Role> findByUserId(Long userId);
}
