package org.flowengine.infrastructure.topology.persistence.adapter;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.domain.model.topology.aggregate.Topology;
import org.flowengine.domain.repository.topology.TopologyRepository;
import org.flowengine.infrastructure.topology.persistence.TopologyMapper;
import org.flowengine.infrastructure.topology.persistence.TopologyPO;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 拓扑仓储适配器（DDD Infrastructure 层）
 * <p>
 * 实现 {@link TopologyRepository} 端口，委托 {@link TopologyMapper} 操作数据库，
 * 内部完成 {@code Topology} ↔ {@code TopologyPO} 转换。
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Component
@RequiredArgsConstructor
public class TopologyRepositoryAdapter implements TopologyRepository {

    private final TopologyMapper topologyMapper;

    @Override
    public Long insert(Topology topology) {
        TopologyPO po = toPO(topology);
        topologyMapper.insert(po);
        if (topology.getId() == null && po.getId() != null) {
            topology.setId(po.getId());
        }
        return po.getId();
    }

    @Override
    public boolean updateById(Topology topology) {
        return topologyMapper.updateById(toPO(topology)) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return topologyMapper.deleteById(id) > 0;
    }

    @Override
    public Optional<Topology> selectById(Long id) {
        return Optional.ofNullable(toDomain(topologyMapper.selectById(id)));
    }

    @Override
    public PageResult<Topology> selectPage(int pageNo, int pageSize, String topologyName, String type, String status) {
        IPage<TopologyPO> page = topologyMapper.selectTopologyPage(
                new Page<>(pageNo, pageSize), topologyName, type, status);
        return toPageResult(page);
    }

    @Override
    public List<Topology> findByCondition(String topologyName, Collection<String> types, Collection<String> statuses) {
        LambdaQueryWrapper<TopologyPO> wrapper = new LambdaQueryWrapper<>();
        if (topologyName != null && !topologyName.isEmpty()) {
            wrapper.like(TopologyPO::getTopologyName, topologyName);
        }
        if (types != null && !types.isEmpty()) {
            wrapper.in(TopologyPO::getType, types);
        }
        if (statuses != null && !statuses.isEmpty()) {
            wrapper.in(TopologyPO::getStatus, statuses);
        }
        wrapper.orderByDesc(TopologyPO::getCreateTime);
        List<TopologyPO> list = topologyMapper.selectList(wrapper);
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public int incrementLookCount(Long id) {
        return topologyMapper.incrementLookCount(id);
    }

    @Override
    public int incrementLoveCount(Long id) {
        return topologyMapper.incrementLoveCount(id);
    }

    @Override
    public int decrementLoveCount(Long id) {
        return topologyMapper.decrementLoveCount(id);
    }

    private Topology toDomain(TopologyPO po) {
        if (po == null) {
            return null;
        }
        return BeanUtil.copyProperties(po, Topology.class);
    }

    private TopologyPO toPO(Topology topology) {
        if (topology == null) {
            return null;
        }
        return BeanUtil.copyProperties(topology, TopologyPO.class);
    }

    private PageResult<Topology> toPageResult(IPage<TopologyPO> result) {
        if (result == null) {
            return PageResult.empty();
        }
        List<Topology> records = result.getRecords() == null
                ? Collections.emptyList()
                : result.getRecords().stream().map(this::toDomain).collect(Collectors.toList());
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }
}
