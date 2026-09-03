package org.flowengine.domain.facade.system;

import org.flowengine.domain.model.role.aggregate.Role;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 系统角色 — 防腐层门面接口（ACL）
 * 
 * <p>flowengine-domain 领域层通过此接口安全访问 flowengine-system 的角色数据，
 * 完全隔离外部系统实现细节。
 *
 * @author 陈伟华
 * @since 2026-04-12
 */
public interface SysRoleFacade {

    /**
     * 根据角色ID查询
     */
    Optional<Role> findById(Long roleId);

    /**
     * 根据角色标识查询
     */
    Optional<Role> findByRoleKey(String roleKey);

    /**
     * 查询所有角色
     */
    List<Role> findAll();

    /**
     * 根据用户ID查询角色列表
     */
    List<Role> findByUserId(Long userId);

    /**
     * 查询用户的权限标识集合
     */
    Set<String> selectRolePermissionByUserId(Long userId);

    /**
     * 检查角色标识是否已存在
     */
    boolean existsByRoleKey(String roleKey);

    /**
     * 检查角色名称是否已存在
     */
    boolean existsByRoleName(String roleName);
}
