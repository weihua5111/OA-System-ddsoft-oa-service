package org.flowengine.meeting.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.meeting.application.vo.InfoVO;
import org.flowengine.meeting.application.vo.StatisticsVO;
import org.flowengine.meeting.domain.model.meeting.statistics.MeetingStatisticsRepository;
import org.flowengine.meeting.domain.model.meeting.statistics.StatisticsSnapshot;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 统计看板应用服务。口径权威 = 前端 store.stats；全部指标由一条聚合 SQL 取回，
 * 不再把 5 张表全量拉进内存过滤。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class, readOnly = true)
public class StatisticsAppService {

    private final MeetingStatisticsRepository statisticsRepository;

    /** 就绪探测：轻量无 DB 查询，专供前端 backendReady 判定。 */
    public InfoVO info() {
        return new InfoVO("meeting", "1.0.0", true);
    }

    public StatisticsVO stats() {
        StatisticsSnapshot s = statisticsRepository.querySnapshot();
        StatisticsVO vo = new StatisticsVO();
        vo.setTotal(s.total());
        vo.setPublished(s.published());
        vo.setOngoing(s.ongoing());
        // 已归档计入已完成（store.ts:796）
        vo.setCompleted(s.completed());
        vo.setToday(s.today());
        vo.setRooms(s.rooms());
        vo.setRoomsEnabled(s.roomsEnabled());
        // 只排除 cancelled，released 计入（store.ts:800）；口径以聚合 SQL 为准
        vo.setTodayReservations(s.todayReservations());
        vo.setPendingTasks(s.pendingTasks());
        // overdue 含 cancelled（store.ts:802），与任务页排除 cancelled 的口径以本处为准。
        vo.setOverdueTasks(s.overdueTasks());
        vo.setSignins(s.signins());
        vo.setCloseRate(s.closeRate());
        return vo;
    }
}
