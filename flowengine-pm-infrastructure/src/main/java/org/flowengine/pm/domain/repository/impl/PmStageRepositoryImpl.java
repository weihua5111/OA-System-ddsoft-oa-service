package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmStageMapper;
import org.flowengine.infrastructure.pm.persistence.PmStagePO;
import org.flowengine.infrastructure.pm.persistence.converter.PmStageConverter;
import org.flowengine.pm.domain.model.entity.PmStage;
import org.flowengine.pm.domain.repository.PmStageRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_stage 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE。M4 pm P1：Mapper 挂钩 PO，域实体经转换器出入）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmStageRepositoryImpl implements PmStageRepository {

    private final PmStageMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmStage selectById(Long id) {
        LambdaQueryWrapper<PmStagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmStagePO::getId, id);
        wrapper.eq(PmStagePO::getDelFlag, NOT_DELETED);
        return PmStageConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmStage> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmStagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmStagePO::getId, ids);
        wrapper.eq(PmStagePO::getDelFlag, NOT_DELETED);
        return PmStageConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmStage> selectByProjectIdOrderBySortNo(Long projectId) {
        LambdaQueryWrapper<PmStagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmStagePO::getProjectId, projectId).orderByAsc(PmStagePO::getSortNo);
        wrapper.eq(PmStagePO::getDelFlag, NOT_DELETED);
        return PmStageConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmStage entity) {
        PmStagePO po = PmStageConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateWithVersion(PmStage patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmStagePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmStagePO::getId, patch.getId());
        wrapper.eq(PmStagePO::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmStagePO::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmStagePO::getProjectId, patch.getProjectId())
               .set(patch.getName() != null, PmStagePO::getName, patch.getName())
               .set(patch.getSortNo() != null, PmStagePO::getSortNo, patch.getSortNo())
               .set(patch.getPlannedStart() != null, PmStagePO::getPlannedStart, patch.getPlannedStart())
               .set(patch.getPlannedEnd() != null, PmStagePO::getPlannedEnd, patch.getPlannedEnd())
               .set(patch.getActualStart() != null, PmStagePO::getActualStart, patch.getActualStart())
               .set(patch.getActualEnd() != null, PmStagePO::getActualEnd, patch.getActualEnd())
               .set(patch.getGateChecklistJson() != null, PmStagePO::getGateChecklistJson, patch.getGateChecklistJson())
               .set(patch.getGateResult() != null, PmStagePO::getGateResult, patch.getGateResult())
               .set(patch.getGateBy() != null, PmStagePO::getGateBy, patch.getGateBy())
               .set(patch.getGateAt() != null, PmStagePO::getGateAt, patch.getGateAt())
               .set(patch.getStatus() != null, PmStagePO::getStatus, patch.getStatus())
               .set(PmStagePO::getUpdateBy, patch.getUpdateBy())
               .set(PmStagePO::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmStagePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmStagePO::getId, ids)
               .eq(PmStagePO::getDelFlag, NOT_DELETED)
               .set(PmStagePO::getDelFlag, DELETED)
               .set(PmStagePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmStage> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmStagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmStagePO::getProjectId, projectId);
        wrapper.eq(PmStagePO::getDelFlag, NOT_DELETED);
        return PmStageConverter.toDomainList(mapper.selectList(wrapper));
    }
}
