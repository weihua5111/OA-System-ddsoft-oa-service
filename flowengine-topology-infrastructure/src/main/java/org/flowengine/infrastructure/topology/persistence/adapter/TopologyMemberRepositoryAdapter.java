package org.flowengine.infrastructure.topology.persistence.adapter;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.domain.model.topology.aggregate.TopologyMember;
import org.flowengine.domain.repository.topology.TopologyMemberRepository;
import org.flowengine.infrastructure.topology.persistence.TopologyMemberMapper;
import org.flowengine.infrastructure.topology.persistence.TopologyMemberPO;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 拓扑成员仓储适配器（DDD Infrastructure 层）
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Component
@RequiredArgsConstructor
public class TopologyMemberRepositoryAdapter implements TopologyMemberRepository {

    private final TopologyMemberMapper memberMapper;

    @Override
    public Long insert(TopologyMember member) {
        TopologyMemberPO po = toPO(member);
        memberMapper.insert(po);
        if (member.getId() == null && po.getId() != null) {
            member.setId(po.getId());
        }
        return po.getId();
    }

    @Override
    public boolean updateById(TopologyMember member) {
        return memberMapper.updateById(toPO(member)) > 0;
    }

    @Override
    public int deleteByTopologyId(Long topologyId) {
        return memberMapper.delete(new LambdaQueryWrapper<TopologyMemberPO>()
                .eq(TopologyMemberPO::getTopologyId, topologyId));
    }

    @Override
    public Optional<TopologyMember> selectByUserAndTopology(Long topologyId, Long userId) {
        return Optional.ofNullable(toDomain(memberMapper.selectByUserAndTopology(topologyId, userId)));
    }

    @Override
    public List<TopologyMember> selectLoveMembersByTopologyId(Long topologyId) {
        List<TopologyMemberPO> list = memberMapper.selectLoveMembersByTopologyId(topologyId);
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<TopologyMember> selectMembersByTopologyId(Long topologyId) {
        List<TopologyMemberPO> list = memberMapper.selectMembersByTopologyId(topologyId);
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public int deleteLove(Long topologyId, Long userId) {
        return memberMapper.deleteLove(topologyId, userId);
    }

    @Override
    public long countByTopologyId(Long topologyId) {
        return memberMapper.selectCount(new LambdaQueryWrapper<TopologyMemberPO>()
                .eq(TopologyMemberPO::getTopologyId, topologyId)
                .eq(TopologyMemberPO::getDelFlag, 0));
    }

    private TopologyMember toDomain(TopologyMemberPO po) {
        if (po == null) {
            return null;
        }
        return BeanUtil.copyProperties(po, TopologyMember.class);
    }

    private TopologyMemberPO toPO(TopologyMember member) {
        if (member == null) {
            return null;
        }
        return BeanUtil.copyProperties(member, TopologyMemberPO.class);
    }
}
