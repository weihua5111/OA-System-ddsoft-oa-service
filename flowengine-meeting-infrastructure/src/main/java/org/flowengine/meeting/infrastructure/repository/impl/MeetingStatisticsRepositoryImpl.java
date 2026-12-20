package org.flowengine.meeting.infrastructure.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.meeting.domain.model.meeting.statistics.MeetingStatisticsRepository;
import org.flowengine.meeting.domain.model.meeting.statistics.StatisticsSnapshot;
import org.flowengine.meeting.infrastructure.mapper.MeetingStatisticsMapper;
import org.flowengine.meeting.infrastructure.persistence.StatisticsPO;
import org.springframework.stereotype.Repository;

/**
 * 统计看板聚合适配器。全部口径在 SQL 内一次算完，Java 侧只做 PO → 领域快照转换。
 */
@Repository
@RequiredArgsConstructor
public class MeetingStatisticsRepositoryImpl implements MeetingStatisticsRepository {

    private final MeetingStatisticsMapper mapper;

    @Override
    public StatisticsSnapshot querySnapshot() {
        StatisticsPO po = mapper.aggregate();
        if (po == null) {
            // 无 FROM 的 SELECT 恒返回一行；防御性兜底，避免异常上下文里 NPE。
            return new StatisticsSnapshot(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.0);
        }
        return new StatisticsSnapshot(
                num(po.getTotal()),
                num(po.getPublished()),
                num(po.getOngoing()),
                num(po.getCompleted()),
                num(po.getToday()),
                num(po.getRooms()),
                num(po.getRoomsEnabled()),
                num(po.getTodayReservations()),
                num(po.getPendingTasks()),
                num(po.getOverdueTasks()),
                num(po.getSignins()),
                po.getCloseRate() == null ? 0.0 : po.getCloseRate()
        );
    }

    private static long num(Long value) {
        return value == null ? 0L : value;
    }
}
