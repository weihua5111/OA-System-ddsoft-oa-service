package org.flowengine.meeting.domain.model.meeting.statistics;

/**
 * 统计看板只读聚合端口。一次查询取回全部指标，避免逐 count 往返与全表拉取内存过滤。
 */
public interface MeetingStatisticsRepository {

    /** 一次性聚合全部 12 项统计指标。 */
    StatisticsSnapshot querySnapshot();
}
