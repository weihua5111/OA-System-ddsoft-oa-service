package org.flowengine.community.domain.repository.oa;

import org.flowengine.community.domain.model.oa.calendar.CalendarEvent;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 日历事件仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface CalendarEventRepository {

    Optional<CalendarEvent> findById(String id);

    /**
     * 按 id 集合批量查询未删除事件。
     *
     * <p>协同人可见性场景：先按 user_id 从协同人表反查 event_id 集合，
     * 再一次性把日程装载出来（避免逐条 findById）。</p>
     */
    List<CalendarEvent> findByIds(Collection<Long> ids);

    List<CalendarEvent> findByUserId(String userId);

    List<CalendarEvent> findByDateRange(String userId, String startDate, String endDate);

    /**
     * 查询与指定时间区间有交集的单条事件（不含重复事件展开）。
     *
     * <p>判定口径是「区间重叠」而不是「开始时间落在区间内」：跨天事件（如 3 天出差）
     * 的开始时间可能在查询窗口之前，只看 start_time 会让它整条消失。</p>
     *
     * @param userId 归属用户
     * @param start  窗口起点（含）
     * @param end    窗口终点（含）
     */
    List<CalendarEvent> findByUserIdAndRange(Long userId, LocalDateTime start, LocalDateTime end);

    /**
     * 查询某用户「序列起点早于窗口终点」的未删除重复事件（recurrence_rule 非空且非 NONE）。
     *
     * <p>重复事件的展开依赖序列起点，无法在 SQL 里按窗口完整过滤；
     * 但起点晚于窗口终点的序列不可能在窗口内发生，可以先用 start_time 截掉，
     * 避免长期使用后把全部历史序列拉进内存（应用层再按规则展开）。</p>
     *
     * @param userId 归属用户
     * @param before 窗口终点（不含）
     */
    List<CalendarEvent> findRecurringByUserId(Long userId, LocalDateTime before);

    List<CalendarEvent> findByKeyword(String keyword, String userId);

    List<CalendarEvent> findByType(String eventType, String userId);

    CalendarEvent save(CalendarEvent event);

    void deleteById(String id);

    int deleteByUserId(String userId);

    long countByUserId(String userId);

    long countByDateRange(String userId, String startDate, String endDate);

    int updateReminder(String id, Integer remindMinutes);
}
