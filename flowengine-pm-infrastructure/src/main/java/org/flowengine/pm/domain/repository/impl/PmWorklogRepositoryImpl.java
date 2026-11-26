package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmWorklogMapper;
import org.flowengine.pm.domain.model.entity.PmWorklog;
import org.flowengine.pm.domain.repository.PmWorklogRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_worklog 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmWorklogRepositoryImpl implements PmWorklogRepository {

    private final PmWorklogMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmWorklog selectById(Long id) {
        LambdaQueryWrapper<PmWorklog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmWorklog::getId, id);
        wrapper.eq(PmWorklog::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmWorklog> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmWorklog> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmWorklog::getId, ids);
        wrapper.eq(PmWorklog::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmWorklog> selectList(LambdaQueryWrapper<PmWorklog> wrapper) {
        wrapper.eq(PmWorklog::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmWorklog> selectPage(IPage<PmWorklog> page, LambdaQueryWrapper<PmWorklog> wrapper) {
        wrapper.eq(PmWorklog::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmWorklog> wrapper) {
        wrapper.eq(PmWorklog::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmWorklog entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateWithVersion(PmWorklog patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmWorklog> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmWorklog::getId, patch.getId());
        wrapper.eq(PmWorklog::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmWorklog::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmWorklog::getProjectId, patch.getProjectId())
               .set(patch.getTaskId() != null, PmWorklog::getTaskId, patch.getTaskId())
               .set(patch.getUserId() != null, PmWorklog::getUserId, patch.getUserId())
               .set(patch.getUserName() != null, PmWorklog::getUserName, patch.getUserName())
               .set(patch.getWorkDate() != null, PmWorklog::getWorkDate, patch.getWorkDate())
               .set(patch.getHours() != null, PmWorklog::getHours, patch.getHours())
               .set(patch.getWorkType() != null, PmWorklog::getWorkType, patch.getWorkType())
               .set(patch.getRemark() != null, PmWorklog::getRemark, patch.getRemark())
               .set(patch.getStatus() != null, PmWorklog::getStatus, patch.getStatus())
               .set(patch.getApproverId() != null, PmWorklog::getApproverId, patch.getApproverId())
               .set(patch.getApproverName() != null, PmWorklog::getApproverName, patch.getApproverName())
               .set(patch.getApprovedAt() != null, PmWorklog::getApprovedAt, patch.getApprovedAt())
               .set(patch.getRejectReason() != null, PmWorklog::getRejectReason, patch.getRejectReason())
               .set(patch.getRedFlushOf() != null, PmWorklog::getRedFlushOf, patch.getRedFlushOf())
               .set(PmWorklog::getUpdateBy, patch.getUpdateBy())
               .set(PmWorklog::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmWorklog> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmWorklog::getId, ids)
               .eq(PmWorklog::getDelFlag, NOT_DELETED)
               .set(PmWorklog::getDelFlag, DELETED)
               .set(PmWorklog::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmWorklog> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmWorklog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmWorklog::getProjectId, projectId);
        wrapper.eq(PmWorklog::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
