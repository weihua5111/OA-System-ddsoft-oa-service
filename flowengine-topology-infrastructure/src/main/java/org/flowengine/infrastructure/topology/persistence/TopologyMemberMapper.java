package org.flowengine.infrastructure.topology.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 20260417-拓扑图分享成员 Mapper接口
 */
public interface TopologyMemberMapper extends BaseMapper<TopologyMemberPO> {

    /**
     * 查询拓扑图的收藏用户列表
     */
    List<TopologyMemberPO> selectLoveMembersByTopologyId(@Param("topologyId") Long topologyId);

    /**
     * 查询用户是否收藏该拓扑图
     */
    TopologyMemberPO selectByUserAndTopology(@Param("topologyId") Long topologyId, @Param("userId") Long userId);

    /**
     * 查询拓扑图的成员列表
     */
    List<TopologyMemberPO> selectMembersByTopologyId(@Param("topologyId") Long topologyId);

    /**
     * 删除收藏
     */
    int deleteLove(@Param("topologyId") Long topologyId, @Param("userId") Long userId);
}
