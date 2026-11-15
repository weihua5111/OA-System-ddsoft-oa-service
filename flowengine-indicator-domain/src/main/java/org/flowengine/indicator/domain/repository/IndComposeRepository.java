package org.flowengine.indicator.domain.repository;

import org.flowengine.indicator.domain.model.IndComposeRow;

import java.util.List;

/**
 * 20261115-chenweihua
 * 构成仓储端口（ind_compose）。返回存储行，应用层按 composeType 分组装配。
 */
public interface IndComposeRepository {

    List<IndComposeRow> findByIndicatorId(String indicatorId);
}