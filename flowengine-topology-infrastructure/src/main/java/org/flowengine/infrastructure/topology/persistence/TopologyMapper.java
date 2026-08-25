package org.flowengine.infrastructure.topology.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Param;

/**
 * 20260417-拓扑图 Mapper接口
 */
public interface TopologyMapper extends BaseMapper<TopologyPO> {

    /**
     * 分页查询拓扑图列表
     */
    IPage<TopologyPO> selectTopologyPage(Page<TopologyPO> page, @Param("topologyName") String topologyName,
                                        @Param("type") String type, @Param("status") String status);

    /**
     * 增加查看次数
     */
    int incrementLookCount(@Param("id") Long id);

    /**
     * 增加点赞次数
     */
    int incrementLoveCount(@Param("id") Long id);

    /**
     * 减少点赞次数
     */
    int decrementLoveCount(@Param("id") Long id);
}
