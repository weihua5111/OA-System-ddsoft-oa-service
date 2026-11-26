package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmIssueMapper;
import org.flowengine.pm.domain.model.entity.PmIssue;
import org.flowengine.pm.domain.repository.PmIssueRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_issue 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmIssueRepositoryImpl implements PmIssueRepository {

    private final PmIssueMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmIssue selectById(Long id) {
        LambdaQueryWrapper<PmIssue> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmIssue::getId, id);
        wrapper.eq(PmIssue::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmIssue> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmIssue> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmIssue::getId, ids);
        wrapper.eq(PmIssue::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmIssue> selectList(LambdaQueryWrapper<PmIssue> wrapper) {
        wrapper.eq(PmIssue::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmIssue> selectPage(IPage<PmIssue> page, LambdaQueryWrapper<PmIssue> wrapper) {
        wrapper.eq(PmIssue::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmIssue> wrapper) {
        wrapper.eq(PmIssue::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmIssue entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateWithVersion(PmIssue patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmIssue> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmIssue::getId, patch.getId());
        wrapper.eq(PmIssue::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmIssue::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmIssue::getProjectId, patch.getProjectId())
               .set(patch.getIssueCode() != null, PmIssue::getIssueCode, patch.getIssueCode())
               .set(patch.getTitle() != null, PmIssue::getTitle, patch.getTitle())
               .set(patch.getDescription() != null, PmIssue::getDescription, patch.getDescription())
               .set(patch.getIssueType() != null, PmIssue::getIssueType, patch.getIssueType())
               .set(patch.getPriority() != null, PmIssue::getPriority, patch.getPriority())
               .set(patch.getReporterId() != null, PmIssue::getReporterId, patch.getReporterId())
               .set(patch.getReporterName() != null, PmIssue::getReporterName, patch.getReporterName())
               .set(patch.getOwnerId() != null, PmIssue::getOwnerId, patch.getOwnerId())
               .set(patch.getOwnerName() != null, PmIssue::getOwnerName, patch.getOwnerName())
               .set(patch.getTargetDate() != null, PmIssue::getTargetDate, patch.getTargetDate())
               .set(patch.getEscalationPath() != null, PmIssue::getEscalationPath, patch.getEscalationPath())
               .set(patch.getStatus() != null, PmIssue::getStatus, patch.getStatus())
               .set(patch.getRiskId() != null, PmIssue::getRiskId, patch.getRiskId())
               .set(PmIssue::getUpdateBy, patch.getUpdateBy())
               .set(PmIssue::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmIssue> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmIssue::getId, ids)
               .eq(PmIssue::getDelFlag, NOT_DELETED)
               .set(PmIssue::getDelFlag, DELETED)
               .set(PmIssue::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmIssue> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmIssue> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmIssue::getProjectId, projectId);
        wrapper.eq(PmIssue::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
