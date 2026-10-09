package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvServiceArea;
import org.flowengine.reservation.domain.repository.FeRsvServiceAreaRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvServiceAreaMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.FeRsvServiceAreaPO;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvServiceAreaConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

/**
 * 服务范围（地理围栏）仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同门户配置仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvServiceAreaRepositoryImpl implements FeRsvServiceAreaRepository {

    private final FeRsvServiceAreaMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    /** 启用 */
    private static final String STATUS_ENABLED = "0";

    @Override
    public FeRsvServiceArea selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvServiceAreaPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceAreaPO::getId, id)
                .eq(FeRsvServiceAreaPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvServiceAreaConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvServiceArea> listEnabled() {
        LambdaQueryWrapper<FeRsvServiceAreaPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceAreaPO::getDelFlag, NOT_DELETED)
                .eq(FeRsvServiceAreaPO::getStatus, STATUS_ENABLED)
                .orderByAsc(FeRsvServiceAreaPO::getName);
        return mapper.selectList(wrapper).stream().map(FeRsvServiceAreaConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvServiceArea> listAll() {
        LambdaQueryWrapper<FeRsvServiceAreaPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceAreaPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeRsvServiceAreaPO::getName);
        return mapper.selectList(wrapper).stream().map(FeRsvServiceAreaConverter::toDomain).toList();
    }

    @Override
    public Long insert(FeRsvServiceArea area) {
        FeRsvServiceAreaPO _po = FeRsvServiceAreaConverter.toPO(area);
        mapper.insert(_po);
        area.setId(_po.getId());
        return area.getId();
    }

    @Override
    public int update(FeRsvServiceArea area) {
        return mapper.updateById(FeRsvServiceAreaConverter.toPO(area));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvServiceAreaPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvServiceAreaPO::getId, id)
                .eq(FeRsvServiceAreaPO::getDelFlag, NOT_DELETED)
                .set(FeRsvServiceAreaPO::getDelFlag, DELETED)
                .set(FeRsvServiceAreaPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvServiceAreaConverter.toPO(null), wrapper);
    }

    @Override
    public PageResult<FeRsvServiceArea> selectPage(int pageNum, int pageSize, String keyword) {
        LambdaQueryWrapper<FeRsvServiceAreaPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceAreaPO::getDelFlag, NOT_DELETED)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvServiceAreaPO::getName, keyword)
                        .or().like(FeRsvServiceAreaPO::getDistrictCodes, keyword)
                        .or().like(FeRsvServiceAreaPO::getRemark, keyword))
                .orderByDesc(FeRsvServiceAreaPO::getUpdateTime)
                .orderByAsc(FeRsvServiceAreaPO::getId);
        Page<FeRsvServiceAreaPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvServiceAreaConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }
}
