package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmCalendarMapper;
import org.flowengine.infrastructure.pm.persistence.PmCalendarPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmCalendarConverter;
import org.flowengine.pm.domain.model.entity.PmCalendar;
import org.flowengine.pm.domain.repository.PmCalendarRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

/** pm_calendar 仓储实现（：照 avue 模板。M4 pm P2：Mapper 挂钩 PO，域实体经转换器出入；实体无 delFlag，del_flag 口径与纯化前一致＝不追加）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmCalendarRepositoryImpl implements PmCalendarRepository {

    private final PmCalendarMapper mapper;

    @Override
    public PmCalendar selectById(Long id) {
        LambdaQueryWrapper<PmCalendarPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmCalendarPO::getId, id);
        return PmCalendarConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmCalendar> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmCalendarPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmCalendarPO::getId, ids);
        return PmCalendarConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmCalendar> selectByCalDateRange(LocalDate from, LocalDate to) {
        LambdaQueryWrapper<PmCalendarPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(PmCalendarPO::getCalDate, from);
        wrapper.le(PmCalendarPO::getCalDate, to);
        wrapper.orderByAsc(PmCalendarPO::getCalDate);
        return PmCalendarConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmCalendar> selectNonWorkdayDates(LocalDate from, LocalDate to) {
        LambdaQueryWrapper<PmCalendarPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(PmCalendarPO::getCalDate);
        wrapper.ne(PmCalendarPO::getDayType, "workday");
        wrapper.ge(PmCalendarPO::getCalDate, from).le(PmCalendarPO::getCalDate, to);
        return PmCalendarConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmCalendar> selectAllNonWorkdays() {
        LambdaQueryWrapper<PmCalendarPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.ne(PmCalendarPO::getDayType, "workday");
        return PmCalendarConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmCalendar entity) {
        PmCalendarPO po = PmCalendarConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmCalendar patch) {
        LambdaUpdateWrapper<PmCalendarPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmCalendarPO::getId, patch.getId());
        wrapper
               .set(patch.getCalDate() != null, PmCalendarPO::getCalDate, patch.getCalDate())
               .set(patch.getDayType() != null, PmCalendarPO::getDayType, patch.getDayType())
               .set(patch.getRemark() != null, PmCalendarPO::getRemark, patch.getRemark())
               .set(PmCalendarPO::getUpdateBy, patch.getUpdateBy())
               .set(PmCalendarPO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }
}
