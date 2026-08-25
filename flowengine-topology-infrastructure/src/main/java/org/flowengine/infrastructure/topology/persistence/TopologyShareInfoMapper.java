package org.flowengine.infrastructure.topology.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Param;

/**
 * 20260417-拓扑图分享信息 Mapper接口
 */
public interface TopologyShareInfoMapper extends BaseMapper<TopologyShareInfoPO> {

    /**
     * 分页查询分享信息
     */
    IPage<TopologyShareInfoPO> selectShareInfoPage(Page<TopologyShareInfoPO> page, @Param("topologyId") Long topologyId);

    /**
     * 根据分享码查询分享信息
     */
    TopologyShareInfoPO selectByShareCode(@Param("shareCode") String shareCode);

    /**
     * 根据拓扑图ID查询分享信息
     */
    TopologyShareInfoPO selectByTopologyId(@Param("topologyId") Long topologyId);
}
