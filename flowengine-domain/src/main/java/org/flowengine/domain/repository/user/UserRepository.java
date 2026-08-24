package org.flowengine.domain.repository.user;

import org.flowengine.domain.model.user.aggregate.User;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface UserRepository {

    Optional<User> findById(Long userId);

    Optional<User> findByUserName(String userName);

    User save(User user);

    void deleteById(Long userId);

    List<User> findByDeptId(Long deptId);

    List<User> findByTenantId(String tenantId);

    boolean existsByUserName(String userName, Long excludeUserId);

    boolean existsByPhone(String phonenumber, Long excludeUserId);

    boolean existsByEmail(String email, Long excludeUserId);

    /**
     * 按手机号查询
     */
    Optional<User> findByPhone(String phone);

    /**
     * 按邮箱查询
     */
    Optional<User> findByEmail(String email);

    /**
     * 批量查询
     */
    List<User> findByIds(Set<Long> ids);

    /**
     * 查询所有用户
     */
    List<User> findAll();

    /**
     * 统计用户总数
     */
    long countAll();

    /**
     * 按状态查询所有用户
     *
     * @param status 用户状态："0"=正常, "2"=停用
     * @return 符合状态条件的用户列表
     */
    List<User> findAllByStatus(String status);
}
