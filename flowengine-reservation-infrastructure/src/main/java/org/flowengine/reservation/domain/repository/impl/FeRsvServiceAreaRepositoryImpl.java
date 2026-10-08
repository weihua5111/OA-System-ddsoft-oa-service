package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvServiceArea;
import org.flowengine.reservation.domain.repository.FeRsvServiceAreaRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvServiceAreaMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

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
        LambdaQueryWrapper<FeRsvServiceArea> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceArea::getId, id)
                .eq(FeRsvServiceArea::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<FeRsvServiceArea> listEnabled() {
        LambdaQueryWrapper<FeRsvServiceArea> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceArea::getDelFlag, NOT_DELETED)
                .eq(FeRsvServiceArea::getStatus, STATUS_ENABLED)
                .orderByAsc(FeRsvServiceArea::getName);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<FeRsvServiceArea> listAll() {
        LambdaQueryWrapper<FeRsvServiceArea> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceArea::getDelFlag, NOT_DELETED)
                .orderByAsc(FeRsvServiceArea::getName);
        return mapper.selectList(wrapper);
    }

    @Override
    public Long insert(FeRsvServiceArea area) {
        mapper.insert(area);
        return area.getId();
    }

    @Override
    public int update(FeRsvServiceArea area) {
        return mapper.updateById(area);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvServiceArea> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvServiceArea::getId, id)
                .eq(FeRsvServiceArea::getDelFlag, NOT_DELETED)
                .set(FeRsvServiceArea::getDelFlag, DELETED)
                .set(FeRsvServiceArea::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public IPage<FeRsvServiceArea> selectPage(IPage<FeRsvServiceArea> page, String keyword) {
        LambdaQueryWrapper<FeRsvServiceArea> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceArea::getDelFlag, NOT_DELETED)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvServiceArea::getName, keyword)
                        .or().like(FeRsvServiceArea::getDistrictCodes, keyword)
                        .or().like(FeRsvServiceArea::getRemark, keyword))
                .orderByDesc(FeRsvServiceArea::getUpdateTime)
                .orderByAsc(FeRsvServiceArea::getId);
        return mapper.selectPage(page, wrapper);
    }
}