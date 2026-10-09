package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvStatSnapshot;
import org.flowengine.reservation.domain.repository.FeRsvStatSnapshotRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvStatSnapshotMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvStatSnapshotConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvStatSnapshotPO;

/**
 * 统计快照仓储实现。写路径全部走 upsert（幂等重跑）。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvStatSnapshotRepositoryImpl implements FeRsvStatSnapshotRepository {

    private final FeRsvStatSnapshotMapper mapper;

    @Override
    public void upsert(FeRsvStatSnapshot snapshot) {
        mapper.upsert(snapshot);
    }

    @Override
    public List<FeRsvStatSnapshot> listByPeriod(LocalDate dateFrom, LocalDate dateTo, String period, String metricKey) {
        return mapper.selectList(new LambdaQueryWrapper<FeRsvStatSnapshotPO>()
                .ge(FeRsvStatSnapshotPO::getSnapshotDate, dateFrom)
                .le(FeRsvStatSnapshotPO::getSnapshotDate, dateTo)
                .eq(period != null && !period.isBlank(), FeRsvStatSnapshotPO::getPeriod, period)
                .eq(metricKey != null && !metricKey.isBlank(), FeRsvStatSnapshotPO::getMetricKey, metricKey)
                .orderByAsc(FeRsvStatSnapshotPO::getSnapshotDate)).stream().map(FeRsvStatSnapshotConverter::toDomain).toList();
    }
}
