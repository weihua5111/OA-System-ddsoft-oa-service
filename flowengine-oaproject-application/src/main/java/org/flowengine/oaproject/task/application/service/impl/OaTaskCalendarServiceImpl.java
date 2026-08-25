package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.oaproject.task.application.converter.TaskConverter;
import org.flowengine.oaproject.task.application.dto.OaTaskCalendarVO;
import org.flowengine.oaproject.task.application.dto.OaTaskVO;
import org.flowengine.oaproject.task.application.service.OaTaskCalendarService;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 日历视图服务实现（B-P2-04）
 *
 * <p>任务在 [min(planStart,dueDate), max(planEnd,dueDate)] 内逐日展开，按归属日期分组返回。
 * 对长跨度任务限制单次展开最多 366 天，避免接口被异常放大。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskCalendarServiceImpl implements OaTaskCalendarService {

    /** 单任务最大展开天数，避免异常数据放大响应。 */
    private static final int MAX_SPAN_DAYS = 366;

    private final CollabTaskMapper taskMapper;

    public OaTaskCalendarServiceImpl(CollabTaskMapper taskMapper) {
        this.taskMapper = taskMapper;
    }

    @Override
    public List<OaTaskCalendarVO> calendar(Long projectId, Long ownerId,
                                           LocalDate startDate, LocalDate endDate) {
        LocalDate start = startDate == null ? LocalDate.now().minusMonths(1) : startDate;
        LocalDate end = endDate == null ? LocalDate.now().plusYears(1) : endDate;
        if (end.isBefore(start)) {
            return List.of();
        }
        // 预查询下界放宽一个展开窗口，覆盖从窗口外延伸到区间内的长跨度任务
        LocalDate lower = start.minusDays(MAX_SPAN_DAYS);
        LocalDate upper = end.plusDays(1);

        List<CollabTaskPO> tasks = taskMapper.selectList(Wrappers.<CollabTaskPO>lambdaQuery()
                .eq(projectId != null, CollabTaskPO::getProjectId, projectId)
                .eq(ownerId != null, CollabTaskPO::getOwnerId, ownerId)
                .and(w -> w
                        .between(CollabTaskPO::getPlanStart, lower.atStartOfDay(), upper.atTime(23, 59, 59))
                        .or()
                        .between(CollabTaskPO::getPlanEnd, lower.atStartOfDay(), upper.atTime(23, 59, 59))
                        .or()
                        .between(CollabTaskPO::getDueDate, lower.atStartOfDay(), upper.atTime(23, 59, 59))));
        if (tasks.isEmpty()) {
            return List.of();
        }

        Map<LocalDate, List<OaTaskVO>> bucket = new LinkedHashMap<>();
        for (CollabTaskPO po : tasks) {
            OaTaskVO vo = TaskConverter.toVO(po);
            for (LocalDate day : expandDays(po, start, end)) {
                bucket.computeIfAbsent(day, k -> new ArrayList<>()).add(vo);
            }
        }
        return bucket.entrySet().stream()
                .map(e -> new OaTaskCalendarVO(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
    }

    /**
     * 计算任务在查询区间内实际占用的日期集合。
     */
    private List<LocalDate> expandDays(CollabTaskPO po, LocalDate start, LocalDate end) {
        LocalDate tStart = firstDate(po.getPlanStart(), po.getDueDate());
        LocalDate tEnd = lastDate(po.getPlanEnd(), po.getDueDate());
        if (tStart == null && tEnd == null) {
            return List.of();
        }
        if (tStart == null) {
            tStart = tEnd;
        }
        if (tEnd == null) {
            tEnd = tStart;
        }
        LocalDate from = tStart.isBefore(start) ? start : tStart;
        LocalDate to = tEnd.isAfter(end) ? end : tEnd;
        List<LocalDate> days = new ArrayList<>();
        LocalDate cursor = from;
        while (!cursor.isAfter(to) && days.size() < MAX_SPAN_DAYS) {
            days.add(cursor);
            cursor = cursor.plusDays(1);
        }
        return days;
    }

    private LocalDate firstDate(java.time.LocalDateTime a, java.time.LocalDateTime b) {
        if (a == null && b == null) {
            return null;
        }
        if (a == null) {
            return b.toLocalDate();
        }
        if (b == null) {
            return a.toLocalDate();
        }
        return a.toLocalDate().isBefore(b.toLocalDate()) ? a.toLocalDate() : b.toLocalDate();
    }

    private LocalDate lastDate(java.time.LocalDateTime a, java.time.LocalDateTime b) {
        if (a == null && b == null) {
            return null;
        }
        if (a == null) {
            return b.toLocalDate();
        }
        if (b == null) {
            return a.toLocalDate();
        }
        return a.toLocalDate().isAfter(b.toLocalDate()) ? a.toLocalDate() : b.toLocalDate();
    }
}