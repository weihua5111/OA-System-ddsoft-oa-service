package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmStakeholderMapper;
import org.flowengine.pm.domain.model.entity.PmStakeholder;
import org.flowengine.pm.domain.repository.PmStakeholderRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_stakeholder 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmStakeholderRepositoryImpl implements PmStakeholderRepository {

    private final PmStakeholderMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmStakeholder selectById(Long id) {
        LambdaQueryWrapper<PmStakeholder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmStakeholder::getId, id);
        wrapper.eq(PmStakeholder::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmStakeholder> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmStakeholder> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmStakeholder::getId, ids);
        wrapper.eq(PmStakeholder::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmStakeholder> selectList(LambdaQueryWrapper<PmStakeholder> wrapper) {
        wrapper.eq(PmStakeholder::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmStakeholder> selectPage(IPage<PmStakeholder> page, LambdaQueryWrapper<PmStakeholder> wrapper) {
        wrapper.eq(PmStakeholder::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmStakeholder> wrapper) {
        wrapper.eq(PmStakeholder::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmStakeholder entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmStakeholder patch) {
        LambdaUpdateWrapper<PmStakeholder> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmStakeholder::getId, patch.getId());
        wrapper.eq(PmStakeholder::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmStakeholder::getProjectId, patch.getProjectId())
               .set(patch.getName() != null, PmStakeholder::getName, patch.getName())
               .set(patch.getDept() != null, PmStakeholder::getDept, patch.getDept())
               .set(patch.getRole() != null, PmStakeholder::getRole, patch.getRole())
               .set(patch.getInfluence() != null, PmStakeholder::getInfluence, patch.getInfluence())
               .set(patch.getInterest() != null, PmStakeholder::getInterest, patch.getInterest())
               .set(patch.getStrategy() != null, PmStakeholder::getStrategy, patch.getStrategy())
               .set(patch.getExpectation() != null, PmStakeholder::getExpectation, patch.getExpectation())
               .set(patch.getUserId() != null, PmStakeholder::getUserId, patch.getUserId())
               .set(PmStakeholder::getUpdateBy, patch.getUpdateBy())
               .set(PmStakeholder::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmStakeholder> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmStakeholder::getId, ids)
               .eq(PmStakeholder::getDelFlag, NOT_DELETED)
               .set(PmStakeholder::getDelFlag, DELETED)
               .set(PmStakeholder::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmStakeholder> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmStakeholder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmStakeholder::getProjectId, projectId);
        wrapper.eq(PmStakeholder::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
