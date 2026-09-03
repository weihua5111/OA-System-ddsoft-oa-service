package org.flowengine.domain.facade.system;

import org.flowengine.domain.model.user.aggregate.User;
import org.flowengine.domain.model.role.aggregate.Role;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 系统用户 — 防腐层门面接口（ACL）
 *
 * <p>flowengine-domain 领域层通过此接口安全访问 flowengine-system 的用户数据，
 * 完全隔离外部系统实现细节。
 *
 * @author 陈伟华
 * @since 2026-04-12
 */
public interface SysUserFacade {

    /**
     * 根据用户ID查询用户
     */
    Optional<User> findById(Long userId);

    /**
     * 根据用户名查询用户
     */
    Optional<User> findByUserName(String userName);

    /**
     * 根据部门ID查询用户列表
     */
    List<User> findByDeptId(Long deptId);

    /**
     * 根据用户ID查询角色ID集合
     */
    Set<Long> findRoleIdsByUserId(Long userId);

    /**
     * 根据用户ID查询角色列表
     */
    List<Role> findRolesByUserId(Long userId);

    /**
     * 根据用户ID查询岗位列表
     */
    List<User> findPostsByUserId(Long userId);

    /**
     * 检查用户名是否存在
     */
    boolean existsByUserName(String userName);

    /**
     * 检查手机号是否存在
     */
    boolean existsByPhone(String phoneNumber);

    /**
     * 检查邮箱是否存在
     */
    boolean existsByEmail(String email);
}
