package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmIssueMapper;
import org.flowengine.infrastructure.pm.persistence.PmIssuePO;
import org.flowengine.infrastructure.pm.persistence.converter.PmIssueConverter;
import org.flowengine.pm.domain.model.entity.PmIssue;
import org.flowengine.pm.domain.repository.PmIssueRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_issue 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmIssueRepositoryImpl implements PmIssueRepository {

    private final PmIssueMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmIssue selectById(Long id) {
        LambdaQueryWrapper<PmIssuePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(::getId, id);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmIssueConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmIssue> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmIssuePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(::getId, ids);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmIssueConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmIssue> selectList(LambdaQueryWrapper<PmIssuePO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmIssueConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public IPage<PmIssue> selectPage(IPage<PmIssue> page, LambdaQueryWrapper<PmIssuePO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmIssuePO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmIssue entity) {
        PmIssuePO po = PmIssueConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateWithVersion(PmIssue patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmIssuePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(::getId, patch.getId());
        wrapper.eq(::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, ::getProjectId, patch.getProjectId())
               .set(patch.getIssueCode() != null, ::getIssueCode, patch.getIssueCode())
               .set(patch.getTitle() != null, ::getTitle, patch.getTitle())
               .set(patch.getDescription() != null, ::getDescription, patch.getDescription())
               .set(patch.getIssueType() != null, ::getIssueType, patch.getIssueType())
               .set(patch.getPriority() != null, ::getPriority, patch.getPriority())
               .set(patch.getReporterId() != null, ::getReporterId, patch.getReporterId())
               .set(patch.getReporterName() != null, ::getReporterName, patch.getReporterName())
               .set(patch.getOwnerId() != null, ::getOwnerId, patch.getOwnerId())
               .set(patch.getOwnerName() != null, ::getOwnerName, patch.getOwnerName())
               .set(patch.getTargetDate() != null, ::getTargetDate, patch.getTargetDate())
               .set(patch.getEscalationPath() != null, ::getEscalationPath, patch.getEscalationPath())
               .set(patch.getStatus() != null, ::getStatus, patch.getStatus())
               .set(patch.getRiskId() != null, ::getRiskId, patch.getRiskId())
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
        LambdaUpdateWrapper<PmIssuePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(::getId, ids)
               .eq(::getDelFlag, NOT_DELETED)
               .set(::getDelFlag, DELETED)
               .set(::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmIssue> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmIssuePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(::getProjectId, projectId);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmIssueConverter.toDomainList(mapper.selectList(wrapper));
    }
}
