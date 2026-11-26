package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmRuleMapper;
import org.flowengine.pm.domain.model.entity.PmRule;
import org.flowengine.pm.domain.repository.PmRuleRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_rule 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmRuleRepositoryImpl implements PmRuleRepository {

    private final PmRuleMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmRule selectById(Long id) {
        LambdaQueryWrapper<PmRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRule::getId, id);
        wrapper.eq(PmRule::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmRule> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmRule::getId, ids);
        wrapper.eq(PmRule::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmRule> selectList(LambdaQueryWrapper<PmRule> wrapper) {
        wrapper.eq(PmRule::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmRule> selectPage(IPage<PmRule> page, LambdaQueryWrapper<PmRule> wrapper) {
        wrapper.eq(PmRule::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmRule> wrapper) {
        wrapper.eq(PmRule::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmRule entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateWithVersion(PmRule patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmRule> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmRule::getId, patch.getId());
        wrapper.eq(PmRule::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmRule::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmRule::getProjectId, patch.getProjectId())
               .set(patch.getName() != null, PmRule::getName, patch.getName())
               .set(patch.getTriggerType() != null, PmRule::getTriggerType, patch.getTriggerType())
               .set(patch.getTriggerConfigJson() != null, PmRule::getTriggerConfigJson, patch.getTriggerConfigJson())
               .set(patch.getConditionJson() != null, PmRule::getConditionJson, patch.getConditionJson())
               .set(patch.getActionsJson() != null, PmRule::getActionsJson, patch.getActionsJson())
               .set(patch.getEnabled() != null, PmRule::getEnabled, patch.getEnabled())
               .set(PmRule::getUpdateBy, patch.getUpdateBy())
               .set(PmRule::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmRule> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmRule::getId, ids)
               .eq(PmRule::getDelFlag, NOT_DELETED)
               .set(PmRule::getDelFlag, DELETED)
               .set(PmRule::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmRule> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRule::getProjectId, projectId);
        wrapper.eq(PmRule::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
