package org.flowengine.indicator.domain.repository;

import org.flowengine.indicator.domain.model.IndUnitConversion;

import java.util.List;

/**
 * 20261115-chenweihua
 * 单位换算仓储端口（全局配置，不区分指标）。
 */
public interface IndUnitConversionRepository {

    List<IndUnitConversion> findAll();
}