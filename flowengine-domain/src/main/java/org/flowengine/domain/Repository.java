package org.flowengine.domain;

import java.util.List;
import java.util.Optional;

/**
 * DDD 通用仓储接口基类
 *
 * 所有子模块的仓储接口（如 WorklistRepository、ProjectRepository 等）
 * 应继承此接口，以获得标准 CRUD 能力。
 *
 * 设计原则：
 * - 位于 flowengine-domain 模块，不依赖任何外部框架
 * - 定义数据持久化的标准化接口，由基础设施层实现
 * - 仓储只负责聚合根的持久化，不涉及业务逻辑
 * - 泛型 T: 聚合根类型，ID: 唯一标识类型
 *
 * @param <T> 聚合根类型
 * @param <ID> 唯一标识类型
 * @author ChenWeihua
 * @date 2026-04-09
 */
public interface Repository<T, ID> {

    /**
     * 根据ID查询聚合根
     *
     * @param id 唯一标识
     * @return 聚合根（可选）
     */
    Optional<T> findById(ID id);

    /**
     * 保存或更新聚合根
     * 如果聚合根.isNew() 为 true，执行插入
     * 否则执行更新
     *
     * @param entity 聚合根
     * @return 保存后的聚合根（包含生成的ID）
     */
    T save(T entity);

    /**
     * 删除聚合根
     *
     * @param id 唯一标识
     */
    void deleteById(ID id);

    /**
     * 检查聚合根是否存在
     *
     * @param id 唯一标识
     * @return true=存在
     */
    boolean existsById(ID id);

    /**
     * 查询所有聚合根
     *
     * @return 聚合根列表
     */
    List<T> findAll();

    /**
     * 批量保存
     *
     * @param entities 聚合根列表
     * @return 保存后的聚合根列表
     */
    default List<T> saveAll(List<T> entities) {
        return entities.stream().map(this::save).toList();
    }

    /**
     * 批量删除
     *
     * @param ids 唯一标识列表
     */
    default void deleteByIds(List<ID> ids) {
        ids.forEach(this::deleteById);
    }

    /**
     * 统计聚合根数量
     *
     * @return 数量
     */
    long count();
}
