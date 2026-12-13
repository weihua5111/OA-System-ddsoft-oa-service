package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmCalendar;

import java.time.LocalDate;
import java.util.List;

/** pm_calendar 仓储端口（M4 pm P2 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；实体无 delFlag，口径与纯化前一致）。 */
public interface PmCalendarRepository {

    PmCalendar selectById(Long id);

    List<PmCalendar> selectByIds(List<Long> ids);

    /** 年度日历：cal_date 区间 + cal_date ASC（整行返回） */
    List<PmCalendar> selectByCalDateRange(LocalDate from, LocalDate to);

    /** 假期日期集：只取 cal_date 列，day_type != 'workday'，cal_date 闭区间 */
    List<PmCalendar> selectNonWorkdayDates(LocalDate from, LocalDate to);

    /** 全量非工作日行（排程引擎跨年假期用，day_type != 'workday'） */
    List<PmCalendar> selectAllNonWorkdays();

    int insert(PmCalendar entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmCalendar patch);
}
