package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.model.Risk;

import java.util.List;

/**
 * 20261116-chenweihua：风险仓储（ct 重构 T0-07，扫描幂等 upsert）
 */
public interface RiskRepository {

    Long save(Risk risk);

    Risk findOpenByTaskAndType(Long taskId, String riskType);

    List<Risk> findOpen(int limit);
}