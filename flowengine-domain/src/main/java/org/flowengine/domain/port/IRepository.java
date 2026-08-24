package org.flowengine.domain.port;

import java.util.List;
import java.util.Optional;

/**
 * 通用仓储端口接口（输出端口 - 驱动/次端口）
 *
 * 六边形架构设计：
 * - 位于领域层（flowengine-domain），不依赖任何外部框架
 * - 定义数据持久化的标准化接口
 * - 由基础设施层（flowengine-infrastructure）实现
 *
 * 设计原则：
 * - 仓储只负责聚合根的持久化，不涉及业务逻辑
 * - 仓储操作是同步的，由应用层控制事务边界
 * - 支持乐观锁和悲观锁
 * - 仓储方法命名遵循 DDD 规范（find/save/delete）
 *
 * 泛型说明：
 * - T: 聚合根类型
 * - ID: 聚合根唯一标识类型
 *
 * @param <T> 聚合根类型
 * @param <ID> 唯一标识类型
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
public interface IRepository<T, ID> {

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