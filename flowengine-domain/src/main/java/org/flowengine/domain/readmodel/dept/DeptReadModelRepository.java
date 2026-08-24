package org.flowengine.domain.readmodel.dept;

import java.util.List;
import java.util.Optional;

/**
 * 部门读取模型仓储接口
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public interface DeptReadModelRepository {

    /**
     * 根据ID查询
     */
    Optional<DeptReadModel> findById(Long id);

    /**
     * 查询列表
     */
    List<DeptReadModel> findList(DeptQueryCondition condition);

    /**
     * 分页查询
     */
    List<DeptReadModel> findPage(DeptQueryCondition condition, int pageNum, int pageSize);

    /**
     * 获取总数
     */
    long count(DeptQueryCondition condition);

    /**
     * 查询完整部门树
     */
    List<DeptReadModel> findFullTree(Long tenantId);

    /**
     * 查询叶子节点
     */
    List<DeptReadModel> findLeafDepts(Long tenantId);
}
