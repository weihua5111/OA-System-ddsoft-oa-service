package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmCalendar;

import java.util.List;

/** pm_calendar 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmCalendarRepository {

    PmCalendar selectById(Long id);

    List<PmCalendar> selectByIds(List<Long> ids);

    List<PmCalendar> selectList(LambdaQueryWrapper<PmCalendar> wrapper);

    IPage<PmCalendar> selectPage(IPage<PmCalendar> page, LambdaQueryWrapper<PmCalendar> wrapper);

    long selectCount(LambdaQueryWrapper<PmCalendar> wrapper);

    int insert(PmCalendar entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmCalendar patch);
}
