package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvSlotException;
import org.flowengine.reservation.domain.repository.FeRsvSlotExceptionRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvSlotExceptionMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 时段例外仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同门户配置仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvSlotExceptionRepositoryImpl implements FeRsvSlotExceptionRepository {

    private final FeRsvSlotExceptionMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public List<FeRsvSlotException> listByDate(Long serviceId, Long resourceId, LocalDate date) {
        if (serviceId == null || date == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvSlotException> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotException::getServiceId, serviceId)
                .eq(FeRsvSlotException::getExceptionDate, date)
                .eq(FeRsvSlotException::getDelFlag, NOT_DELETED)
                // 服务级例外与该资源级例外都要取：整日检修是服务级的，
                // 而某位医生临时停诊是资源级的，两者叠加生效
                .and(w -> w.isNull(FeRsvSlotException::getResourceId)
                        .or(resourceId != null, i -> i.eq(FeRsvSlotException::getResourceId, resourceId)))
                .orderByAsc(FeRsvSlotException::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<FeRsvSlotException> listByServiceId(Long serviceId) {
        if (serviceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvSlotException> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotException::getServiceId, serviceId)
                .eq(FeRsvSlotException::getDelFlag, NOT_DELETED)
                .orderByDesc(FeRsvSlotException::getExceptionDate)
                .orderByAsc(FeRsvSlotException::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public FeRsvSlotException selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvSlotException> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotException::getId, id)
                .eq(FeRsvSlotException::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public int insert(FeRsvSlotException exception) {
        return mapper.insert(exception);
    }

    @Override
    public int update(FeRsvSlotException exception) {
        return mapper.updateById(exception);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvSlotException> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvSlotException::getId, id)
                .eq(FeRsvSlotException::getDelFlag, NOT_DELETED)
                .set(FeRsvSlotException::getDelFlag, DELETED)
                .set(FeRsvSlotException::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public IPage<FeRsvSlotException> selectPage(IPage<FeRsvSlotException> page, String keyword) {
        LambdaQueryWrapper<FeRsvSlotException> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotException::getDelFlag, NOT_DELETED)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvSlotException::getReason, keyword)
                        .or().like(FeRsvSlotException::getExceptionType, keyword))
                .orderByDesc(FeRsvSlotException::getExceptionDate)
                .orderByAsc(FeRsvSlotException::getId);
        return mapper.selectPage(page, wrapper);
    }
}
