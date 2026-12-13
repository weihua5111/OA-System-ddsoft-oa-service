package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmMilestoneMapper;
import org.flowengine.infrastructure.pm.persistence.PmMilestonePO;
import org.flowengine.infrastructure.pm.persistence.converter.PmMilestoneConverter;
import org.flowengine.pm.domain.model.entity.PmMilestone;
import org.flowengine.pm.domain.repository.PmMilestoneRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_milestone 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmMilestoneRepositoryImpl implements PmMilestoneRepository {

    private final PmMilestoneMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmMilestone selectById(Long id) {
        LambdaQueryWrapper<PmMilestonePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(::getId, id);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmMilestoneConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmMilestone> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmMilestonePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(::getId, ids);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmMilestoneConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmMilestone> selectList(LambdaQueryWrapper<PmMilestonePO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmMilestoneConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public IPage<PmMilestone> selectPage(IPage<PmMilestone> page, LambdaQueryWrapper<PmMilestonePO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmMilestonePO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmMilestone entity) {
        PmMilestonePO po = PmMilestoneConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateWithVersion(PmMilestone patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmMilestonePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(::getId, patch.getId());
        wrapper.eq(::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, ::getProjectId, patch.getProjectId())
               .set(patch.getName() != null, ::getName, patch.getName())
               .set(patch.getPlannedDate() != null, ::getPlannedDate, patch.getPlannedDate())
               .set(patch.getActualDate() != null, ::getActualDate, patch.getActualDate())
               .set(patch.getOwnerId() != null, ::getOwnerId, patch.getOwnerId())
               .set(patch.getOwnerName() != null, ::getOwnerName, patch.getOwnerName())
               .set(patch.getDeliverable() != null, ::getDeliverable, patch.getDeliverable())
               .set(patch.getAcceptorId() != null, ::getAcceptorId, patch.getAcceptorId())
               .set(patch.getAcceptorName() != null, ::getAcceptorName, patch.getAcceptorName())
               .set(patch.getAcceptanceStatus() != null, ::getAcceptanceStatus, patch.getAcceptanceStatus())
               .set(patch.getTaskId() != null, ::getTaskId, patch.getTaskId())
               .set(patch.getDescription() != null, ::getDescription, patch.getDescription())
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
        LambdaUpdateWrapper<PmMilestonePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(::getId, ids)
               .eq(::getDelFlag, NOT_DELETED)
               .set(::getDelFlag, DELETED)
               .set(::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmMilestone> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmMilestonePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(::getProjectId, projectId);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmMilestoneConverter.toDomainList(mapper.selectList(wrapper));
    }
}
