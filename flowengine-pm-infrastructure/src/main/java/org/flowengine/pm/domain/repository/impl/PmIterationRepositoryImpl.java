package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmIterationMapper;
import org.flowengine.pm.domain.model.entity.PmIteration;
import org.flowengine.infrastructure.pm.persistence.PmIterationPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmIterationConverter;
import org.flowengine.pm.domain.repository.PmIterationRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_iteration 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmIterationRepositoryImpl implements PmIterationRepository {

    private final PmIterationMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmIteration selectById(Long id) {
        LambdaQueryWrapper<PmIterationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmIterationPO::getId, id);
        wrapper.eq(PmIterationPO::getDelFlag, NOT_DELETED);
        return PmIterationConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmIteration> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmIterationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmIterationPO::getId, ids);
        wrapper.eq(PmIterationPO::getDelFlag, NOT_DELETED);
        return PmIterationConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmIteration> selectByProjectIdOrdered(Long projectId) {
        LambdaQueryWrapper<PmIterationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmIterationPO::getProjectId, projectId);
        wrapper.orderByAsc(PmIterationPO::getStartDate).orderByAsc(PmIterationPO::getCreateTime);
        wrapper.eq(PmIterationPO::getDelFlag, NOT_DELETED);
        return PmIterationConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public long countByProjectIdAndStatus(Long projectId, String status) {
        LambdaQueryWrapper<PmIterationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmIterationPO::getProjectId, projectId).eq(PmIterationPO::getStatus, status);
        wrapper.eq(PmIterationPO::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public List<PmIteration> selectByProjectIdAndStatus(Long projectId, String status) {
        LambdaQueryWrapper<PmIterationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmIterationPO::getProjectId, projectId).eq(PmIterationPO::getStatus, status);
        wrapper.eq(PmIterationPO::getDelFlag, NOT_DELETED);
        return PmIterationConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmIteration> selectLatestClosedTop3ByProjectId(Long projectId) {
        LambdaQueryWrapper<PmIterationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmIterationPO::getProjectId, projectId).eq(PmIterationPO::getStatus, "closed");
        wrapper.orderByDesc(PmIterationPO::getUpdateTime);
        wrapper.last("LIMIT 3");
        wrapper.eq(PmIterationPO::getDelFlag, NOT_DELETED);
        return PmIterationConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmIteration entity) {
        PmIterationPO po = PmIterationConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateWithVersion(PmIteration patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmIterationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmIterationPO::getId, patch.getId());
        wrapper.eq(PmIterationPO::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmIterationPO::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmIterationPO::getProjectId, patch.getProjectId())
               .set(patch.getName() != null, PmIterationPO::getName, patch.getName())
               .set(patch.getGoal() != null, PmIterationPO::getGoal, patch.getGoal())
               .set(patch.getStartDate() != null, PmIterationPO::getStartDate, patch.getStartDate())
               .set(patch.getEndDate() != null, PmIterationPO::getEndDate, patch.getEndDate())
               .set(patch.getCapacityPoints() != null, PmIterationPO::getCapacityPoints, patch.getCapacityPoints())
               .set(patch.getCapacityHours() != null, PmIterationPO::getCapacityHours, patch.getCapacityHours())
               .set(patch.getStatus() != null, PmIterationPO::getStatus, patch.getStatus())
               .set(PmIterationPO::getUpdateBy, patch.getUpdateBy())
               .set(PmIterationPO::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmIterationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmIterationPO::getId, ids)
               .eq(PmIterationPO::getDelFlag, NOT_DELETED)
               .set(PmIterationPO::getDelFlag, DELETED)
               .set(PmIterationPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmIteration> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmIterationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmIterationPO::getProjectId, projectId);
        wrapper.eq(PmIterationPO::getDelFlag, NOT_DELETED);
        return PmIterationConverter.toDomainList(mapper.selectList(wrapper));
    }
}
