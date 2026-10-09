package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvSlotException;
import org.flowengine.reservation.domain.repository.FeRsvSlotExceptionRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvSlotExceptionMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvSlotExceptionConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.reservation.infrastructure.persistence.FeRsvSlotExceptionPO;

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
        LambdaQueryWrapper<FeRsvSlotExceptionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotExceptionPO::getServiceId, serviceId)
                .eq(FeRsvSlotExceptionPO::getExceptionDate, date)
                .eq(FeRsvSlotExceptionPO::getDelFlag, NOT_DELETED)
                // 服务级例外与该资源级例外都要取：整日检修是服务级的，
                // 而某位医生临时停诊是资源级的，两者叠加生效
                .and(w -> w.isNull(FeRsvSlotExceptionPO::getResourceId)
                        .or(resourceId != null, i -> i.eq(FeRsvSlotExceptionPO::getResourceId, resourceId)))
                .orderByAsc(FeRsvSlotExceptionPO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvSlotExceptionConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvSlotException> listByServiceId(Long serviceId) {
        if (serviceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvSlotExceptionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotExceptionPO::getServiceId, serviceId)
                .eq(FeRsvSlotExceptionPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FeRsvSlotExceptionPO::getExceptionDate)
                .orderByAsc(FeRsvSlotExceptionPO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvSlotExceptionConverter::toDomain).toList();
    }

    @Override
    public FeRsvSlotException selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvSlotExceptionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotExceptionPO::getId, id)
                .eq(FeRsvSlotExceptionPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvSlotExceptionConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public int insert(FeRsvSlotException exception) {
        return mapper.insert(FeRsvSlotExceptionConverter.toPO(exception));
    }

    @Override
    public int update(FeRsvSlotException exception) {
        return mapper.updateById(FeRsvSlotExceptionConverter.toPO(exception));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvSlotExceptionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvSlotExceptionPO::getId, id)
                .eq(FeRsvSlotExceptionPO::getDelFlag, NOT_DELETED)
                .set(FeRsvSlotExceptionPO::getDelFlag, DELETED)
                .set(FeRsvSlotExceptionPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvSlotExceptionConverter.toPO(null), wrapper);
    }

    @Override
    public PageResult<FeRsvSlotException> selectPage(int pageNum, int pageSize, String keyword) {
        LambdaQueryWrapper<FeRsvSlotExceptionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotExceptionPO::getDelFlag, NOT_DELETED)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvSlotExceptionPO::getReason, keyword)
                        .or().like(FeRsvSlotExceptionPO::getExceptionType, keyword))
                .orderByDesc(FeRsvSlotExceptionPO::getExceptionDate)
                .orderByAsc(FeRsvSlotExceptionPO::getId);
        Page<FeRsvSlotExceptionPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvSlotExceptionConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }
}
