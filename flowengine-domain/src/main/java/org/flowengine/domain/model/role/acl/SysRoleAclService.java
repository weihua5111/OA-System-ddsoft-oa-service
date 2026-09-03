package org.flowengine.domain.model.role.acl;

import org.flowengine.domain.model.role.aggregate.Role;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 角色防腐层接口（ACL - Anti-Corruption Layer）
 * <p>
 * 定义基础设施层访问外部系统（flowengine-system）时的契约，
 * 隔离外部 DO/VO，领域层仅感知 Role 聚合根。
 * <p>
 * 该接口由 {@code flowengine-system-infrastructure} 模块实现，
 * 委托 flowengine-system 的 ISysRoleService 获取数据。
 *
 * @author 陈伟华
 */
public interface SysRoleAclService {

    /**
     * 根据角色ID查询
     */
    Optional<Role> findById(Long roleId);

    /**
     * 根据角色标识（roleKey）查询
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
     * 检查角色标识是否存在
     */
    boolean existsByRoleKey(String roleKey);

    /**
     * 检查角色名称是否存在
     */
    boolean existsByRoleName(String roleName);

    /**
     * 根据用户ID查询权限标识集合（用于权限校验）
     */
    Set<String> selectRolePermissionByUserId(Long userId);
}
