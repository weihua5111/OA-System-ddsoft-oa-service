package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvStatSnapshot;

import java.time.LocalDate;
import java.util.List;

/**
 * 统计快照仓储。P5：一表两用（BI 数据源 + 部门日统计导出）。
 */
public interface FeRsvStatSnapshotRepository {

    /** 按 uk（date+period+dept+scene+service+metric）upsert */
    void upsert(FeRsvStatSnapshot snapshot);

    /** 按日期区间+周期查（BI 大屏取数） */
    List<FeRsvStatSnapshot> listByPeriod(LocalDate dateFrom, LocalDate dateTo, String period, String metricKey);
}
