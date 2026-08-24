package org.flowengine.domain.readmodel.role;

import java.util.List;
import java.util.Optional;

/**
 * 角色读取模型仓储接口
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public interface RoleReadModelRepository {

    /**
     * 根据ID查询
     */
    Optional<RoleReadModel> findById(Long id);

    /**
     * 查询列表
     */
    List<RoleReadModel> findList(RoleQueryCondition condition);

    /**
     * 分页查询
     */
    List<RoleReadModel> findPage(RoleQueryCondition condition, int pageNum, int pageSize);

    /**
     * 获取总数
     */
    long count(RoleQueryCondition condition);
}
