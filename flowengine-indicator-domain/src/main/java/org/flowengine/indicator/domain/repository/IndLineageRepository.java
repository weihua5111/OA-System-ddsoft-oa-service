package org.flowengine.indicator.domain.repository;

import org.flowengine.indicator.domain.model.IndLineageGraph;

/**
 * 20261115-chenweihua
 * 血缘图仓储端口。节点按 (indicator_id, id) 存储，一次取回本指标的完整图。
 */
public interface IndLineageRepository {

    IndLineageGraph findGraph(String indicatorId);
}