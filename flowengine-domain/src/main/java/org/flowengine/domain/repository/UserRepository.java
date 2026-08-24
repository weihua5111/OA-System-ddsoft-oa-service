package org.flowengine.domain.repository;

import org.flowengine.domain.model.user.aggregate.User;

import java.util.List;
import java.util.Optional;

/**
 * 用户仓储接口
 *
 * @author 陈伟华
 */
public interface UserRepository {

    Optional<User> findById(Long userId);

    Optional<User> findByUserName(String userName);

    User save(User user);

    void deleteById(Long userId);

    List<User> findByDeptId(Long deptId);

    List<User> findByTenantId(String tenantId);

    /**
     * 检查用户名是否存在
     *
     * @param userName 用户名
     * @param excludeUserId 排除的用户ID（用于更新时校验）
     * @return 是否存在
     */
    boolean existsByUserName(String userName, Long excludeUserId);

    /**
     * 检查手机号是否存在
     *
     * @param phonenumber 手机号
     * @param excludeUserId 排除的用户ID（用于更新时校验）
     * @return 是否存在
     */
    boolean existsByPhone(String phonenumber, Long excludeUserId);

    /**
     * 检查邮箱是否存在
     *
     * @param email 邮箱
     * @param excludeUserId 排除的用户ID（用于更新时校验）
     * @return 是否存在
     */
    boolean existsByEmail(String email, Long excludeUserId);
}
