package org.flowengine.domain.repository.topology;

import org.flowengine.domain.model.topology.aggregate.TopologyShareInfo;

import java.util.Optional;

/**
 * 拓扑分享信息仓储接口（DDD 端口）
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
public interface TopologyShareInfoRepository {

    /**
     * 新增分享信息
     *
     * @return 写入后回填的主键
     */
    Long insert(TopologyShareInfo shareInfo);

    /**
     * 按主键更新分享信息
     *
     * @return 是否成功
     */
    boolean updateById(TopologyShareInfo shareInfo);

    /**
     * 按主键查询分享信息
     */
    Optional<TopologyShareInfo> selectById(Long id);

    /**
     * 按分享码查询分享信息
     */
    Optional<TopologyShareInfo> selectByShareCode(String shareCode);

    /**
     * 按拓扑图ID查询分享信息
     */
    Optional<TopologyShareInfo> selectByTopologyId(Long topologyId);

    /**
     * 按拓扑图ID删除分享信息
     *
     * @return 受影响行数
     */
    int deleteByTopologyId(Long topologyId);
}
