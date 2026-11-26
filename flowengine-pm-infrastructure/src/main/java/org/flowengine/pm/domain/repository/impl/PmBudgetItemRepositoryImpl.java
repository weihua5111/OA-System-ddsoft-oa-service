package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmBudgetItemMapper;
import org.flowengine.pm.domain.model.entity.PmBudgetItem;
import org.flowengine.pm.domain.repository.PmBudgetItemRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_budget_item 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmBudgetItemRepositoryImpl implements PmBudgetItemRepository {

    private final PmBudgetItemMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmBudgetItem selectById(Long id) {
        LambdaQueryWrapper<PmBudgetItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmBudgetItem::getId, id);
        wrapper.eq(PmBudgetItem::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmBudgetItem> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmBudgetItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmBudgetItem::getId, ids);
        wrapper.eq(PmBudgetItem::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmBudgetItem> selectList(LambdaQueryWrapper<PmBudgetItem> wrapper) {
        wrapper.eq(PmBudgetItem::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmBudgetItem> selectPage(IPage<PmBudgetItem> page, LambdaQueryWrapper<PmBudgetItem> wrapper) {
        wrapper.eq(PmBudgetItem::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmBudgetItem> wrapper) {
        wrapper.eq(PmBudgetItem::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmBudgetItem entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateWithVersion(PmBudgetItem patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmBudgetItem> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmBudgetItem::getId, patch.getId());
        wrapper.eq(PmBudgetItem::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmBudgetItem::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmBudgetItem::getProjectId, patch.getProjectId())
               .set(patch.getSubject() != null, PmBudgetItem::getSubject, patch.getSubject())
               .set(patch.getStageId() != null, PmBudgetItem::getStageId, patch.getStageId())
               .set(patch.getName() != null, PmBudgetItem::getName, patch.getName())
               .set(patch.getPlannedAmount() != null, PmBudgetItem::getPlannedAmount, patch.getPlannedAmount())
               .set(patch.getCommittedAmount() != null, PmBudgetItem::getCommittedAmount, patch.getCommittedAmount())
               .set(patch.getRemark() != null, PmBudgetItem::getRemark, patch.getRemark())
               .set(PmBudgetItem::getUpdateBy, patch.getUpdateBy())
               .set(PmBudgetItem::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmBudgetItem> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmBudgetItem::getId, ids)
               .eq(PmBudgetItem::getDelFlag, NOT_DELETED)
               .set(PmBudgetItem::getDelFlag, DELETED)
               .set(PmBudgetItem::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmBudgetItem> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmBudgetItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmBudgetItem::getProjectId, projectId);
        wrapper.eq(PmBudgetItem::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
