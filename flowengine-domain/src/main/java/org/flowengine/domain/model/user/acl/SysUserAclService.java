package org.flowengine.domain.model.user.acl;

import org.flowengine.domain.model.user.aggregate.User;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 用户防腐层接口（ACL - Anti-Corruption Layer）
 * <p>
 * 定义基础设施层访问外部系统（flowengine-system）时的契约，
 * 隔离外部 DO/VO，领域层仅感知 User 聚合根。
 * <p>
 * 该接口由 {@code flowengine-system-infrastructure} 模块实现，
 * 委托 flowengine-system 的 ISysUserService 获取数据。
 *
 * @author 陈伟华
 */
public interface SysUserAclService {

    /**
     * 根据用户ID查询
     */
    Optional<User> findById(Long userId);

    /**
     * 根据用户名查询
     */
    Optional<User> findByUserName(String userName);

    /**
     * 根据部门ID查询用户列表
     */
    List<User> findByDeptId(Long deptId);

    /**
     * 根据角色ID查询用户列表
     */
    List<User> findByRoleId(Long roleId);

    /**
     * 根据用户ID查询所拥有的角色ID集合
     */
    Set<Long> findRoleIdsByUserId(Long userId);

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
