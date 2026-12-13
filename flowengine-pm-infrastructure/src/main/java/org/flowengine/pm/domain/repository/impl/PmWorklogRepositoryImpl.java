package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmWorklogMapper;
import org.flowengine.infrastructure.pm.persistence.PmWorklogPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmWorklogConverter;
import org.flowengine.pm.domain.model.entity.PmWorklog;
import org.flowengine.pm.domain.repository.PmWorklogRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_worklog 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmWorklogRepositoryImpl implements PmWorklogRepository {

    private final PmWorklogMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmWorklog selectById(Long id) {
        LambdaQueryWrapper<PmWorklogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(::getId, id);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmWorklogConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmWorklog> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmWorklogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(::getId, ids);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmWorklogConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmWorklog> selectList(LambdaQueryWrapper<PmWorklogPO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmWorklogConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public IPage<PmWorklog> selectPage(IPage<PmWorklog> page, LambdaQueryWrapper<PmWorklogPO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmWorklogPO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmWorklog entity) {
        PmWorklogPO po = PmWorklogConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateWithVersion(PmWorklog patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmWorklogPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(::getId, patch.getId());
        wrapper.eq(::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, ::getProjectId, patch.getProjectId())
               .set(patch.getTaskId() != null, ::getTaskId, patch.getTaskId())
               .set(patch.getUserId() != null, ::getUserId, patch.getUserId())
               .set(patch.getUserName() != null, ::getUserName, patch.getUserName())
               .set(patch.getWorkDate() != null, ::getWorkDate, patch.getWorkDate())
               .set(patch.getHours() != null, ::getHours, patch.getHours())
               .set(patch.getWorkType() != null, ::getWorkType, patch.getWorkType())
               .set(patch.getRemark() != null, ::getRemark, patch.getRemark())
               .set(patch.getStatus() != null, ::getStatus, patch.getStatus())
               .set(patch.getApproverId() != null, ::getApproverId, patch.getApproverId())
               .set(patch.getApproverName() != null, ::getApproverName, patch.getApproverName())
               .set(patch.getApprovedAt() != null, ::getApprovedAt, patch.getApprovedAt())
               .set(patch.getRejectReason() != null, ::getRejectReason, patch.getRejectReason())
               .set(patch.getRedFlushOf() != null, ::getRedFlushOf, patch.getRedFlushOf())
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
        LambdaUpdateWrapper<PmWorklogPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(::getId, ids)
               .eq(::getDelFlag, NOT_DELETED)
               .set(::getDelFlag, DELETED)
               .set(::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmWorklog> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmWorklogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(::getProjectId, projectId);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmWorklogConverter.toDomainList(mapper.selectList(wrapper));
    }
}
