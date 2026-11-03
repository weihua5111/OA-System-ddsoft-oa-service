package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmBlessingHoliday;
import org.flowengine.crm.domain.query.BlessingHolidayQuery;
import org.flowengine.crm.domain.repository.FeCrmBlessingHolidayRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmBlessingHolidayMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmBlessingHolidayPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmBlessingHolidayConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20261102-chenweihua
 * 节假日清单仓储实现（BP-07）。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmBlessingHolidayRepositoryImpl implements FeCrmBlessingHolidayRepository {

    private final FeCrmBlessingHolidayMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限 */
    private static final int LIST_LIMIT = 1000;

    @Override
    public FeCrmBlessingHoliday selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmBlessingHolidayPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmBlessingHolidayPO::getId, id)
                .eq(FeCrmBlessingHolidayPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmBlessingHolidayConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeCrmBlessingHoliday> selectPage(int pageNum, int pageSize, BlessingHolidayQuery query) {
        LambdaQueryWrapper<FeCrmBlessingHolidayPO> wrapper = buildWrapper(query);
        Page<FeCrmBlessingHolidayPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmBlessingHolidayConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmBlessingHoliday> selectList(BlessingHolidayQuery query) {
        LambdaQueryWrapper<FeCrmBlessingHolidayPO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmBlessingHolidayConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmBlessingHoliday entity) {
        FeCrmBlessingHolidayPO po = FeCrmBlessingHolidayConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmBlessingHoliday entity) {
        return mapper.updateById(FeCrmBlessingHolidayConverter.toPO(entity));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmBlessingHolidayPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmBlessingHolidayPO::getId, id)
                .eq(FeCrmBlessingHolidayPO::getDelFlag, NOT_DELETED)
                .set(FeCrmBlessingHolidayPO::getDelFlag, DELETED)
                .set(FeCrmBlessingHolidayPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /** 查询条件拼装：查询条件为 null 时只保留未删除条件 */
    private LambdaQueryWrapper<FeCrmBlessingHolidayPO> buildWrapper(BlessingHolidayQuery query) {
        LambdaQueryWrapper<FeCrmBlessingHolidayPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmBlessingHolidayPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByAsc(FeCrmBlessingHolidayPO::getSortOrder)
                    .orderByAsc(FeCrmBlessingHolidayPO::getId);
        }
        wrapper.eq(StringUtils.isNotBlank(query.getDateType()),
                FeCrmBlessingHolidayPO::getDateType, query.getDateType())
                .eq(StringUtils.isNotBlank(query.getSmsEnabled()),
                        FeCrmBlessingHolidayPO::getSmsEnabled, query.getSmsEnabled())
                .eq(StringUtils.isNotBlank(query.getEmailEnabled()),
                        FeCrmBlessingHolidayPO::getEmailEnabled, query.getEmailEnabled());
        if (StringUtils.isNotBlank(query.getKeyword())) {
            wrapper.like(FeCrmBlessingHolidayPO::getHolidayName, query.getKeyword());
        }
        return wrapper.orderByAsc(FeCrmBlessingHolidayPO::getSortOrder)
                .orderByAsc(FeCrmBlessingHolidayPO::getId);
    }
}
