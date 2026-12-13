package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmChangeMapper;
import org.flowengine.infrastructure.pm.persistence.PmChangePO;
import org.flowengine.infrastructure.pm.persistence.converter.PmChangeConverter;
import org.flowengine.pm.domain.model.entity.PmChange;
import org.flowengine.pm.domain.repository.PmChangeRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_change 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmChangeRepositoryImpl implements PmChangeRepository {

    private final PmChangeMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmChange selectById(Long id) {
        LambdaQueryWrapper<PmChangePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(::getId, id);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmChangeConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmChange> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmChangePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(::getId, ids);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmChangeConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmChange> selectList(LambdaQueryWrapper<PmChangePO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmChangeConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public IPage<PmChange> selectPage(IPage<PmChange> page, LambdaQueryWrapper<PmChangePO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmChangePO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmChange entity) {
        PmChangePO po = PmChangeConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateWithVersion(PmChange patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmChangePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(::getId, patch.getId());
        wrapper.eq(::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, ::getProjectId, patch.getProjectId())
               .set(patch.getChangeCode() != null, ::getChangeCode, patch.getChangeCode())
               .set(patch.getTitle() != null, ::getTitle, patch.getTitle())
               .set(patch.getSource() != null, ::getSource, patch.getSource())
               .set(patch.getDescription() != null, ::getDescription, patch.getDescription())
               .set(patch.getReason() != null, ::getReason, patch.getReason())
               .set(patch.getImpactScope() != null, ::getImpactScope, patch.getImpactScope())
               .set(patch.getImpactDays() != null, ::getImpactDays, patch.getImpactDays())
               .set(patch.getImpactCost() != null, ::getImpactCost, patch.getImpactCost())
               .set(patch.getImpactResource() != null, ::getImpactResource, patch.getImpactResource())
               .set(patch.getImpactRisk() != null, ::getImpactRisk, patch.getImpactRisk())
               .set(patch.getStatus() != null, ::getStatus, patch.getStatus())
               .set(patch.getDecidedId() != null, ::getDecidedId, patch.getDecidedId())
               .set(patch.getDecidedName() != null, ::getDecidedName, patch.getDecidedName())
               .set(patch.getDecidedAt() != null, ::getDecidedAt, patch.getDecidedAt())
               .set(patch.getDecisionNote() != null, ::getDecisionNote, patch.getDecisionNote())
               .set(patch.getImplementTaskId() != null, ::getImplementTaskId, patch.getImplementTaskId())
               .set(patch.getBaselineId() != null, ::getBaselineId, patch.getBaselineId())
               .set(::getUpdateBy, patch.getUpdateBy())
               .set(::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmChangePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(::getId, ids)
               .eq(::getDelFlag, NOT_DELETED)
               .set(::getDelFlag, DELETED)
               .set(::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmChange> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmChangePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(::getProjectId, projectId);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmChangeConverter.toDomainList(mapper.selectList(wrapper));
    }
}
