package org.flowengine.indicator.domain.repository;

import org.flowengine.indicator.domain.model.IndUnitAgg;

import java.util.List;

/**
 * 20261115-chenweihua
 * 单位口径聚合仓储端口（ind_unit_value）。
 */
public interface IndUnitValueRepository {

    List<IndUnitAgg> findByIndicatorId(String indicatorId);
}