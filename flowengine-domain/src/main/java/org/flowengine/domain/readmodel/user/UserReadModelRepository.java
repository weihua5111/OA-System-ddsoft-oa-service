package org.flowengine.domain.readmodel.user;

import java.util.List;
import java.util.Optional;

/**
 * 用户读取模型仓储接口
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public interface UserReadModelRepository {

    /**
     * 根据ID查询
     */
    Optional<UserReadModel> findById(Long id);

    /**
     * 根据用户名查询
     */
    Optional<UserReadModel> findByUserName(String userName);

    /**
     * 查询列表
     */
    List<UserReadModel> findList(UserQueryCondition condition);

    /**
     * 分页查询
     */
    List<UserReadModel> findPage(UserQueryCondition condition, int pageNum, int pageSize);

    /**
     * 获取总数
     */
    long count(UserQueryCondition condition);
}
