package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.model.MetricDaily;

import java.time.LocalDate;

/**
 * 20261116-chenweihua：度量快照仓储（ct 重构 T0-07，stat_date+set_id 幂等 upsert）
 */
public interface MetricDailyRepository {

    void upsert(MetricDaily snapshot);

    MetricDaily find(LocalDate statDate, Long setId);
}