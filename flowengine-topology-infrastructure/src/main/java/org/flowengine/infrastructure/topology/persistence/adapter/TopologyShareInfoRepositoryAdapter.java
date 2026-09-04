package org.flowengine.infrastructure.topology.persistence.adapter;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.domain.model.topology.aggregate.TopologyShareInfo;
import org.flowengine.domain.repository.topology.TopologyShareInfoRepository;
import org.flowengine.infrastructure.topology.persistence.TopologyShareInfoMapper;
import org.flowengine.infrastructure.topology.persistence.TopologyShareInfoPO;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 拓扑分享信息仓储适配器（DDD Infrastructure 层）
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Component
@RequiredArgsConstructor
public class TopologyShareInfoRepositoryAdapter implements TopologyShareInfoRepository {

    private final TopologyShareInfoMapper shareInfoMapper;

    @Override
    public Long insert(TopologyShareInfo shareInfo) {
        TopologyShareInfoPO po = toPO(shareInfo);
        shareInfoMapper.insert(po);
        if (shareInfo.getId() == null && po.getId() != null) {
            shareInfo.setId(po.getId());
        }
        return po.getId();
    }

    @Override
    public boolean updateById(TopologyShareInfo shareInfo) {
        return shareInfoMapper.updateById(toPO(shareInfo)) > 0;
    }

    @Override
    public Optional<TopologyShareInfo> selectById(Long id) {
        return Optional.ofNullable(toDomain(shareInfoMapper.selectById(id)));
    }

    @Override
    public Optional<TopologyShareInfo> selectByShareCode(String shareCode) {
        return Optional.ofNullable(toDomain(shareInfoMapper.selectByShareCode(shareCode)));
    }

    @Override
    public Optional<TopologyShareInfo> selectByTopologyId(Long topologyId) {
        return Optional.ofNullable(toDomain(shareInfoMapper.selectByTopologyId(topologyId)));
    }

    @Override
    public int deleteByTopologyId(Long topologyId) {
        return shareInfoMapper.delete(new LambdaQueryWrapper<TopologyShareInfoPO>()
                .eq(TopologyShareInfoPO::getTopologyId, topologyId));
    }

    private TopologyShareInfo toDomain(TopologyShareInfoPO po) {
        if (po == null) {
            return null;
        }
        return BeanUtil.copyProperties(po, TopologyShareInfo.class);
    }

    private TopologyShareInfoPO toPO(TopologyShareInfo shareInfo) {
        if (shareInfo == null) {
            return null;
        }
        return BeanUtil.copyProperties(shareInfo, TopologyShareInfoPO.class);
    }
}
