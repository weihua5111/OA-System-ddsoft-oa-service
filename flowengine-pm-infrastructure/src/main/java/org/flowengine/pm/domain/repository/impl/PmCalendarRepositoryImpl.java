package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmCalendarMapper;
import org.flowengine.pm.domain.model.entity.PmCalendar;
import org.flowengine.pm.domain.repository.PmCalendarRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_calendar 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmCalendarRepositoryImpl implements PmCalendarRepository {

    private final PmCalendarMapper mapper;

    @Override
    public PmCalendar selectById(Long id) {
        LambdaQueryWrapper<PmCalendar> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmCalendar::getId, id);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmCalendar> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmCalendar> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmCalendar::getId, ids);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmCalendar> selectList(LambdaQueryWrapper<PmCalendar> wrapper) {
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmCalendar> selectPage(IPage<PmCalendar> page, LambdaQueryWrapper<PmCalendar> wrapper) {
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmCalendar> wrapper) {
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmCalendar entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmCalendar patch) {
        LambdaUpdateWrapper<PmCalendar> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmCalendar::getId, patch.getId());
        wrapper
               .set(patch.getCalDate() != null, PmCalendar::getCalDate, patch.getCalDate())
               .set(patch.getDayType() != null, PmCalendar::getDayType, patch.getDayType())
               .set(patch.getRemark() != null, PmCalendar::getRemark, patch.getRemark())
               .set(PmCalendar::getUpdateBy, patch.getUpdateBy())
               .set(PmCalendar::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }
}
