package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.pm.mapper.PmMilestoneMapper;
import org.flowengine.infrastructure.pm.persistence.PmMilestonePO;
import org.flowengine.infrastructure.pm.persistence.converter.PmMilestoneConverter;
import org.flowengine.pm.domain.model.entity.PmMilestone;
import org.flowengine.pm.domain.repository.PmMilestoneRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** pm_milestone 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE；M4 pm P3：查询拼装自应用层逐字下沉） */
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
        wrapper.eq(PmMilestonePO::getId, id);
        wrapper.eq(PmMilestonePO::getDelFlag, NOT_DELETED);
        return PmMilestoneConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmMilestone> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmMilestonePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmMilestonePO::getId, ids);
        wrapper.eq(PmMilestonePO::getDelFlag, NOT_DELETED);
        return PmMilestoneConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public PageResult<PmMilestone> selectPageByProject(int pageNum, int pageSize, Long projectId) {
        LambdaQueryWrapper<PmMilestonePO> wrapper = new LambdaQueryWrapper<>();
        // 列表不带 description 大字段（列集与原应用层拼装逐字一致）
        wrapper.select(PmMilestonePO::getId, PmMilestonePO::getProjectId, PmMilestonePO::getName,
                PmMilestonePO::getPlannedDate, PmMilestonePO::getActualDate, PmMilestonePO::getOwnerId,
                PmMilestonePO::getOwnerName, PmMilestonePO::getDeliverable, PmMilestonePO::getAcceptorId,
                PmMilestonePO::getAcceptorName, PmMilestonePO::getAcceptanceStatus, PmMilestonePO::getTaskId,
                PmMilestonePO::getVersion, PmMilestonePO::getCreateTime);
        wrapper.eq(PmMilestonePO::getProjectId, projectId).orderByAsc(PmMilestonePO::getPlannedDate);
        wrapper.eq(PmMilestonePO::getDelFlag, NOT_DELETED);
        Page<PmMilestonePO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(PmMilestoneConverter.toDomainList(page.getRecords()), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<PmMilestone> selectUpcomingWithin(Collection<Long> projectIds, LocalDate from, LocalDate to) {
        if (projectIds == null || projectIds.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmMilestonePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmMilestonePO::getProjectId, projectIds);
        wrapper.ge(PmMilestonePO::getPlannedDate, from).le(PmMilestonePO::getPlannedDate, to);
        wrapper.isNull(PmMilestonePO::getActualDate);
        wrapper.orderByAsc(PmMilestonePO::getPlannedDate);
        wrapper.eq(PmMilestonePO::getDelFlag, NOT_DELETED);
        return PmMilestoneConverter.toDomainList(mapper.selectList(wrapper));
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
        wrapper.eq(PmMilestonePO::getId, patch.getId());
        wrapper.eq(PmMilestonePO::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmMilestonePO::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmMilestonePO::getProjectId, patch.getProjectId())
               .set(patch.getName() != null, PmMilestonePO::getName, patch.getName())
               .set(patch.getPlannedDate() != null, PmMilestonePO::getPlannedDate, patch.getPlannedDate())
               .set(patch.getActualDate() != null, PmMilestonePO::getActualDate, patch.getActualDate())
               .set(patch.getOwnerId() != null, PmMilestonePO::getOwnerId, patch.getOwnerId())
               .set(patch.getOwnerName() != null, PmMilestonePO::getOwnerName, patch.getOwnerName())
               .set(patch.getDeliverable() != null, PmMilestonePO::getDeliverable, patch.getDeliverable())
               .set(patch.getAcceptorId() != null, PmMilestonePO::getAcceptorId, patch.getAcceptorId())
               .set(patch.getAcceptorName() != null, PmMilestonePO::getAcceptorName, patch.getAcceptorName())
               .set(patch.getAcceptanceStatus() != null, PmMilestonePO::getAcceptanceStatus, patch.getAcceptanceStatus())
               .set(patch.getTaskId() != null, PmMilestonePO::getTaskId, patch.getTaskId())
               .set(patch.getDescription() != null, PmMilestonePO::getDescription, patch.getDescription())
               .set(PmMilestonePO::getUpdateBy, patch.getUpdateBy())
               .set(PmMilestonePO::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmMilestonePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmMilestonePO::getId, ids)
               .eq(PmMilestonePO::getDelFlag, NOT_DELETED)
               .set(PmMilestonePO::getDelFlag, DELETED)
               .set(PmMilestonePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmMilestone> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmMilestonePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmMilestonePO::getProjectId, projectId);
        wrapper.eq(PmMilestonePO::getDelFlag, NOT_DELETED);
        return PmMilestoneConverter.toDomainList(mapper.selectList(wrapper));
    }
}
