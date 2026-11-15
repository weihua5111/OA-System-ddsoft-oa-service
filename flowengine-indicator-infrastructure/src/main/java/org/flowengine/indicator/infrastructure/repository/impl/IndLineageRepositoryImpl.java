package org.flowengine.indicator.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.indicator.domain.model.IndLineageGraph;
import org.flowengine.indicator.domain.repository.IndLineageRepository;
import org.flowengine.indicator.infrastructure.mapper.IndLineageEdgeMapper;
import org.flowengine.indicator.infrastructure.mapper.IndLineageNodeMapper;
import org.flowengine.indicator.infrastructure.persistence.IndLineageEdgePO;
import org.flowengine.indicator.infrastructure.persistence.IndLineageNodePO;
import org.flowengine.indicator.infrastructure.persistence.converter.IndGovernanceConverter;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;

/**
 * 20261115-chenweihua
 * 血缘图仓储实现。节点按 level+id 排序（层级即渲染列序），边按 id 升序即插入序
 * （来源×3 → 衍生×n → 消费×5）。同层节点按字典序，与演示层插入序仅末位指标略有差异，
 * 不影响图的数据正确性（交付报告注明）。
 */
@RequiredArgsConstructor
@Repository
public class IndLineageRepositoryImpl implements IndLineageRepository {

    private final IndLineageNodeMapper nodeMapper;
    private final IndLineageEdgeMapper edgeMapper;

    @Override
    public IndLineageGraph findGraph(String indicatorId) {
        LambdaQueryWrapper<IndLineageNodePO> nodeWrapper = new LambdaQueryWrapper<>();
        nodeWrapper.eq(IndLineageNodePO::getIndicatorId, indicatorId)
            .orderByAsc(IndLineageNodePO::getLevel)
            .orderByAsc(IndLineageNodePO::getId);
        LambdaQueryWrapper<IndLineageEdgePO> edgeWrapper = new LambdaQueryWrapper<>();
        edgeWrapper.eq(IndLineageEdgePO::getIndicatorId, indicatorId)
            .orderByAsc(IndLineageEdgePO::getId);
        IndLineageGraph graph = new IndLineageGraph();
        graph.setNodes(new ArrayList<>(nodeMapper.selectList(nodeWrapper).stream()
            .map(IndGovernanceConverter::toLineageNode).toList()));
        graph.setEdges(new ArrayList<>(edgeMapper.selectList(edgeWrapper).stream()
            .map(IndGovernanceConverter::toLineageEdge).toList()));
        return graph;
    }
}