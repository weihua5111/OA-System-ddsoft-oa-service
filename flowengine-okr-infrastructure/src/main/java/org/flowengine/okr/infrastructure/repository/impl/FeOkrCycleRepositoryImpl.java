package org.flowengine.okr.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.infrastructure.mapper.FeOkrCycleMapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrCyclePO;
import org.flowengine.okr.infrastructure.persistence.converter.FeOkrCycleConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 周期仓储实现。
 * 20261010-chenweihua：显式 del_flag 条件与显式逻辑删除 —— 不加 @TableLogic，
 * 因为 @TableLogic 会让「查已删除数据」这类运维查询无处安放，而删周期后确实需要查。
 */
@RequiredArgsConstructor
@Repository
public class FeOkrCycleRepositoryImpl implements FeOkrCycleRepository {

    private final FeOkrCycleMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    private static final String CURRENT_FLAG = "1";
    private static final String NOT_CURRENT_FLAG = "0";

    @Override
    public FeOkrCycle selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeOkrCyclePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrCyclePO::getId, id)
                .eq(FeOkrCyclePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeOkrCycleConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FeOkrCycle selectCurrent() {
        LambdaQueryWrapper<FeOkrCyclePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrCyclePO::getIsCurrent, CURRENT_FLAG)
                .eq(FeOkrCyclePO::getDelFlag, NOT_DELETED)
                .orderByDesc(FeOkrCyclePO::getStartDate)
                .last("LIMIT 1");
        return FeOkrCycleConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeOkrCycle> selectPage(int pageNum, int pageSize, String status, String keyword) {
        LambdaQueryWrapper<FeOkrCyclePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrCyclePO::getDelFlag, NOT_DELETED)
                .eq(StringUtils.isNotBlank(status), FeOkrCyclePO::getStatus, status)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeOkrCyclePO::getCycleName, keyword)
                        .or().like(FeOkrCyclePO::getCycleCode, keyword))
                .orderByDesc(FeOkrCyclePO::getStartDate)
                .orderByAsc(FeOkrCyclePO::getId);
        Page<FeOkrCyclePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeOkrCycleConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeOkrCycle> selectAll() {
        LambdaQueryWrapper<FeOkrCyclePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrCyclePO::getDelFlag, NOT_DELETED)
                .orderByDesc(FeOkrCyclePO::getStartDate);
        return mapper.selectList(wrapper).stream().map(FeOkrCycleConverter::toDomain).toList();
    }

    @Override
    public Long insert(FeOkrCycle cycle) {
        FeOkrCyclePO po = FeOkrCycleConverter.toPO(cycle);
        mapper.insert(po);
        cycle.setId(po.getId());
        return cycle.getId();
    }

    @Override
    public int update(FeOkrCycle cycle) {
        return mapper.updateById(FeOkrCycleConverter.toPO(cycle));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeOkrCyclePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrCyclePO::getId, id)
                .eq(FeOkrCyclePO::getDelFlag, NOT_DELETED)
                .set(FeOkrCyclePO::getDelFlag, DELETED)
                .set(FeOkrCyclePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int clearCurrentExcept(Long keepId) {
        LambdaUpdateWrapper<FeOkrCyclePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrCyclePO::getDelFlag, NOT_DELETED)
                .eq(FeOkrCyclePO::getIsCurrent, CURRENT_FLAG)
                .set(FeOkrCyclePO::getIsCurrent, NOT_CURRENT_FLAG)
                .set(FeOkrCyclePO::getUpdateTime, LocalDateTime.now());
        // keepId 为 null 时清空全部当前标记（用于取消当前周期），不能加 ne 条件
        if (keepId != null) {
            wrapper.ne(FeOkrCyclePO::getId, keepId);
        }
        return mapper.update(null, wrapper);
    }
}
