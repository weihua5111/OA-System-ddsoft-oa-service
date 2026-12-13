package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.Collection;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmBudgetItemMapper;
import org.flowengine.pm.domain.model.entity.PmBudgetItem;
import org.flowengine.infrastructure.pm.persistence.PmBudgetItemPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmBudgetItemConverter;
import org.flowengine.pm.domain.repository.PmBudgetItemRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_budget_item 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmBudgetItemRepositoryImpl implements PmBudgetItemRepository {

    private final PmBudgetItemMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmBudgetItem selectById(Long id) {
        LambdaQueryWrapper<PmBudgetItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmBudgetItemPO::getId, id);
        wrapper.eq(PmBudgetItemPO::getDelFlag, NOT_DELETED);
        return PmBudgetItemConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmBudgetItem> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmBudgetItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmBudgetItemPO::getId, ids);
        wrapper.eq(PmBudgetItemPO::getDelFlag, NOT_DELETED);
        return PmBudgetItemConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmBudgetItem> selectByProjectIdOrderCreateTime(Long projectId) {
        LambdaQueryWrapper<PmBudgetItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmBudgetItemPO::getProjectId, projectId);
        wrapper.orderByAsc(PmBudgetItemPO::getCreateTime);
        wrapper.eq(PmBudgetItemPO::getDelFlag, NOT_DELETED);
        return PmBudgetItemConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmBudgetItem> selectPlannedAmountByProjectIds(Collection<Long> projectIds) {
        if (projectIds == null || projectIds.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmBudgetItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(PmBudgetItemPO::getProjectId, PmBudgetItemPO::getPlannedAmount);
        wrapper.in(PmBudgetItemPO::getProjectId, projectIds);
        wrapper.eq(PmBudgetItemPO::getDelFlag, NOT_DELETED);
        return PmBudgetItemConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmBudgetItem entity) {
        PmBudgetItemPO po = PmBudgetItemConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateWithVersion(PmBudgetItem patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmBudgetItemPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmBudgetItemPO::getId, patch.getId());
        wrapper.eq(PmBudgetItemPO::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmBudgetItemPO::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmBudgetItemPO::getProjectId, patch.getProjectId())
               .set(patch.getSubject() != null, PmBudgetItemPO::getSubject, patch.getSubject())
               .set(patch.getStageId() != null, PmBudgetItemPO::getStageId, patch.getStageId())
               .set(patch.getName() != null, PmBudgetItemPO::getName, patch.getName())
               .set(patch.getPlannedAmount() != null, PmBudgetItemPO::getPlannedAmount, patch.getPlannedAmount())
               .set(patch.getCommittedAmount() != null, PmBudgetItemPO::getCommittedAmount, patch.getCommittedAmount())
               .set(patch.getRemark() != null, PmBudgetItemPO::getRemark, patch.getRemark())
               .set(PmBudgetItemPO::getUpdateBy, patch.getUpdateBy())
               .set(PmBudgetItemPO::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmBudgetItemPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmBudgetItemPO::getId, ids)
               .eq(PmBudgetItemPO::getDelFlag, NOT_DELETED)
               .set(PmBudgetItemPO::getDelFlag, DELETED)
               .set(PmBudgetItemPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmBudgetItem> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmBudgetItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmBudgetItemPO::getProjectId, projectId);
        wrapper.eq(PmBudgetItemPO::getDelFlag, NOT_DELETED);
        return PmBudgetItemConverter.toDomainList(mapper.selectList(wrapper));
    }
}
