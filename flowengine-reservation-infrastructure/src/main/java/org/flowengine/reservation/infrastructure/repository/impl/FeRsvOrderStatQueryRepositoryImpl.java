package org.flowengine.reservation.infrastructure.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.repository.FeRsvOrderStatQueryRepository;
import org.flowengine.reservation.domain.valueobject.OrderStatAggRow;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderStatQueryMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/**
 * 订单聚合只读仓储实现。P5。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvOrderStatQueryRepositoryImpl implements FeRsvOrderStatQueryRepository {

    private final FeRsvOrderStatQueryMapper mapper;

    @Override
    public List<OrderStatAggRow> listOrderAgg(LocalDate dateFrom, LocalDate dateTo) {
        if (dateFrom == null || dateTo == null || dateFrom.isAfter(dateTo)) {
            return List.of();
        }
        return mapper.listOrderAgg(dateFrom, dateTo);
    }
}
