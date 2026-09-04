package org.flowengine.domain.repository.topology;

import org.flowengine.domain.model.topology.aggregate.TopologyMember;

import java.util.List;
import java.util.Optional;

/**
 * 拓扑分享成员仓储接口（DDD 端口）
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
public interface TopologyMemberRepository {

    /**
     * 新增成员
     *
     * @return 写入后回填的主键
     */
    Long insert(TopologyMember member);

    /**
     * 按主键更新成员
     *
     * @return 是否成功
     */
    boolean updateById(TopologyMember member);

    /**
     * 按拓扑图ID删除其全部成员
     *
     * @return 受影响行数
     */
    int deleteByTopologyId(Long topologyId);

    /**
     * 查询用户对指定拓扑图的成员记录
     */
    Optional<TopologyMember> selectByUserAndTopology(Long topologyId, Long userId);

    /**
     * 查询指定拓扑图的收藏用户列表
     */
    List<TopologyMember> selectLoveMembersByTopologyId(Long topologyId);

    /**
     * 查询指定拓扑图的成员列表
     */
    List<TopologyMember> selectMembersByTopologyId(Long topologyId);

    /**
     * 删除指定用户对指定拓扑图的收藏
     *
     * @return 受影响行数
     */
    int deleteLove(Long topologyId, Long userId);

    /**
     * 统计指定拓扑图的成员数量
     */
    long countByTopologyId(Long topologyId);
}
