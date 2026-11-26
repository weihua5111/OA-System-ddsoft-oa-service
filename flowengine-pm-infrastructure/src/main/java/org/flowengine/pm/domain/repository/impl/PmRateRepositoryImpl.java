package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmRateMapper;
import org.flowengine.pm.domain.model.entity.PmRate;
import org.flowengine.pm.domain.repository.PmRateRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_rate 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmRateRepositoryImpl implements PmRateRepository {

    private final PmRateMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmRate selectById(Long id) {
        LambdaQueryWrapper<PmRate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRate::getId, id);
        wrapper.eq(PmRate::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmRate> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmRate> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmRate::getId, ids);
        wrapper.eq(PmRate::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmRate> selectList(LambdaQueryWrapper<PmRate> wrapper) {
        wrapper.eq(PmRate::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmRate> selectPage(IPage<PmRate> page, LambdaQueryWrapper<PmRate> wrapper) {
        wrapper.eq(PmRate::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmRate> wrapper) {
        wrapper.eq(PmRate::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmRate entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmRate patch) {
        LambdaUpdateWrapper<PmRate> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmRate::getId, patch.getId());
        wrapper.eq(PmRate::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getUserId() != null, PmRate::getUserId, patch.getUserId())
               .set(patch.getUserName() != null, PmRate::getUserName, patch.getUserName())
               .set(patch.getRoleCode() != null, PmRate::getRoleCode, patch.getRoleCode())
               .set(patch.getRate() != null, PmRate::getRate, patch.getRate())
               .set(patch.getEffectiveFrom() != null, PmRate::getEffectiveFrom, patch.getEffectiveFrom())
               .set(PmRate::getUpdateBy, patch.getUpdateBy())
               .set(PmRate::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmRate> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmRate::getId, ids)
               .eq(PmRate::getDelFlag, NOT_DELETED)
               .set(PmRate::getDelFlag, DELETED)
               .set(PmRate::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
