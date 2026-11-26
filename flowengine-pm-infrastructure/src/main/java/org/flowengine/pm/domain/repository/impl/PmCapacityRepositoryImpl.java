package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmCapacityMapper;
import org.flowengine.pm.domain.model.entity.PmCapacity;
import org.flowengine.pm.domain.repository.PmCapacityRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_capacity 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmCapacityRepositoryImpl implements PmCapacityRepository {

    private final PmCapacityMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmCapacity selectById(Long id) {
        LambdaQueryWrapper<PmCapacity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmCapacity::getId, id);
        wrapper.eq(PmCapacity::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmCapacity> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmCapacity> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmCapacity::getId, ids);
        wrapper.eq(PmCapacity::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmCapacity> selectList(LambdaQueryWrapper<PmCapacity> wrapper) {
        wrapper.eq(PmCapacity::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmCapacity> selectPage(IPage<PmCapacity> page, LambdaQueryWrapper<PmCapacity> wrapper) {
        wrapper.eq(PmCapacity::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmCapacity> wrapper) {
        wrapper.eq(PmCapacity::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmCapacity entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmCapacity patch) {
        LambdaUpdateWrapper<PmCapacity> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmCapacity::getId, patch.getId());
        wrapper.eq(PmCapacity::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getUserId() != null, PmCapacity::getUserId, patch.getUserId())
               .set(patch.getUserName() != null, PmCapacity::getUserName, patch.getUserName())
               .set(patch.getWeeklyHours() != null, PmCapacity::getWeeklyHours, patch.getWeeklyHours())
               .set(PmCapacity::getUpdateBy, patch.getUpdateBy())
               .set(PmCapacity::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmCapacity> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmCapacity::getId, ids)
               .eq(PmCapacity::getDelFlag, NOT_DELETED)
               .set(PmCapacity::getDelFlag, DELETED)
               .set(PmCapacity::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
