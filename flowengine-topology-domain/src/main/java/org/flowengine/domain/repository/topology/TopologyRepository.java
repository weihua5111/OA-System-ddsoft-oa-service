package org.flowengine.domain.repository.topology;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.domain.model.topology.aggregate.Topology;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 拓扑聚合根仓储接口（DDD 端口）
 * <p>
 * 领域层定义持久化语义；具体实现在 infrastructure 层的 {@code TopologyRepositoryAdapter}。
 * <p>
 * 端口契约中不暴露任何 MyBatis-Plus 类型（{@code IPage}/{@code Page}/{@code LambdaQueryWrapper}），
 * 也不暴露 PO；分页一律返回 {@link PageResult}，由适配器完成 PO↔Domain 互转。
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
public interface TopologyRepository {

    /**
     * 新增拓扑
     *
     * @return 写入后回填的主键
     */
    Long insert(Topology topology);

    /**
     * 按主键更新拓扑
     *
     * @return 是否成功
     */
    boolean updateById(Topology topology);

    /**
     * 按主键删除拓扑
     *
     * @return 是否成功
     */
    boolean deleteById(Long id);

    /**
     * 按主键查询拓扑
     */
    Optional<Topology> selectById(Long id);

    /**
     * 分页查询拓扑
     */
    PageResult<Topology> selectPage(int pageNo, int pageSize, String topologyName, String type, String status);

    /**
     * 根据名称/类型/状态组合条件查询
     */
    List<Topology> findByCondition(String topologyName, Collection<String> types, Collection<String> statuses);

    /**
     * 增加查看次数
     */
    int incrementLookCount(Long id);

    /**
     * 增加点赞次数
     */
    int incrementLoveCount(Long id);

    /**
     * 减少点赞次数
     */
    int decrementLoveCount(Long id);
}
