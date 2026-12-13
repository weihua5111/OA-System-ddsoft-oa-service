package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.pm.mapper.PmIssueMapper;
import org.flowengine.infrastructure.pm.persistence.PmIssuePO;
import org.flowengine.infrastructure.pm.persistence.converter.PmIssueConverter;
import org.flowengine.pm.domain.model.entity.PmIssue;
import org.flowengine.pm.domain.repository.PmIssueRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** pm_issue 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE；M4 pm P3：查询拼装自应用层逐字下沉） */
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
        wrapper.eq(PmIssuePO::getId, id);
        wrapper.eq(PmIssuePO::getDelFlag, NOT_DELETED);
        return PmIssueConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmIssue> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmIssuePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmIssuePO::getId, ids);
        wrapper.eq(PmIssuePO::getDelFlag, NOT_DELETED);
        return PmIssueConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public PageResult<PmIssue> selectPageByProject(int pageNum, int pageSize, Long projectId, String status, String priority) {
        LambdaQueryWrapper<PmIssuePO> wrapper = new LambdaQueryWrapper<>();
        // 列表排除 description 大字段，详情再取全文（列集与原应用层拼装逐字一致）
        wrapper.select(PmIssuePO::getId, PmIssuePO::getProjectId, PmIssuePO::getIssueCode, PmIssuePO::getTitle,
                PmIssuePO::getIssueType, PmIssuePO::getPriority, PmIssuePO::getReporterId, PmIssuePO::getReporterName,
                PmIssuePO::getOwnerId, PmIssuePO::getOwnerName, PmIssuePO::getTargetDate, PmIssuePO::getEscalationPath,
                PmIssuePO::getStatus, PmIssuePO::getRiskId, PmIssuePO::getVersion, PmIssuePO::getCreateTime);
        wrapper.eq(PmIssuePO::getProjectId, projectId);
        wrapper.eq(StringUtils.isNotBlank(status), PmIssuePO::getStatus, status);
        wrapper.eq(StringUtils.isNotBlank(priority), PmIssuePO::getPriority, priority);
        wrapper.orderByDesc(PmIssuePO::getCreateTime);
        wrapper.eq(PmIssuePO::getDelFlag, NOT_DELETED);
        Page<PmIssuePO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(PmIssueConverter.toDomainList(page.getRecords()), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<PmIssue> selectCreatedBetweenByProject(Long projectId, LocalDateTime from, LocalDateTime to) {
        LambdaQueryWrapper<PmIssuePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmIssuePO::getProjectId, projectId).ge(PmIssuePO::getCreateTime, from).lt(PmIssuePO::getCreateTime, to);
        wrapper.eq(PmIssuePO::getDelFlag, NOT_DELETED);
        return PmIssueConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmIssue> selectOverdueUnfinished(LocalDate today) {
        LambdaQueryWrapper<PmIssuePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmIssuePO::getStatus, List.of("open", "in_progress"))
               .isNotNull(PmIssuePO::getTargetDate)
               .lt(PmIssuePO::getTargetDate, today);
        wrapper.eq(PmIssuePO::getDelFlag, NOT_DELETED);
        return PmIssueConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmIssue> searchTopByKeywords(Collection<Long> projectIds, String keyword, int limit) {
        if (projectIds == null || projectIds.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmIssuePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(PmIssuePO::getId, PmIssuePO::getProjectId, PmIssuePO::getIssueCode, PmIssuePO::getTitle,
                PmIssuePO::getStatus, PmIssuePO::getDescription, PmIssuePO::getUpdateTime);
        wrapper.in(PmIssuePO::getProjectId, projectIds);
        wrapper.and(k -> k.like(PmIssuePO::getTitle, keyword).or().like(PmIssuePO::getDescription, keyword));
        wrapper.orderByDesc(PmIssuePO::getUpdateTime);
        wrapper.eq(PmIssuePO::getDelFlag, NOT_DELETED);
        // 与原口径一致：Page(1, limit, false) 不查 count
        Page<PmIssuePO> page = mapper.selectPage(new Page<>(1, limit, false), wrapper);
        return PmIssueConverter.toDomainList(page.getRecords());
    }

    @Override
    public long countByKeywords(Collection<Long> projectIds, String keyword) {
        if (projectIds == null || projectIds.isEmpty()) {
            return 0L;
        }
        LambdaQueryWrapper<PmIssuePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmIssuePO::getProjectId, projectIds);
        wrapper.and(k -> k.like(PmIssuePO::getTitle, keyword).or().like(PmIssuePO::getDescription, keyword));
        wrapper.eq(PmIssuePO::getDelFlag, NOT_DELETED);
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
        wrapper.eq(PmIssuePO::getId, patch.getId());
        wrapper.eq(PmIssuePO::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmIssuePO::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmIssuePO::getProjectId, patch.getProjectId())
               .set(patch.getIssueCode() != null, PmIssuePO::getIssueCode, patch.getIssueCode())
               .set(patch.getTitle() != null, PmIssuePO::getTitle, patch.getTitle())
               .set(patch.getDescription() != null, PmIssuePO::getDescription, patch.getDescription())
               .set(patch.getIssueType() != null, PmIssuePO::getIssueType, patch.getIssueType())
               .set(patch.getPriority() != null, PmIssuePO::getPriority, patch.getPriority())
               .set(patch.getReporterId() != null, PmIssuePO::getReporterId, patch.getReporterId())
               .set(patch.getReporterName() != null, PmIssuePO::getReporterName, patch.getReporterName())
               .set(patch.getOwnerId() != null, PmIssuePO::getOwnerId, patch.getOwnerId())
               .set(patch.getOwnerName() != null, PmIssuePO::getOwnerName, patch.getOwnerName())
               .set(patch.getTargetDate() != null, PmIssuePO::getTargetDate, patch.getTargetDate())
               .set(patch.getEscalationPath() != null, PmIssuePO::getEscalationPath, patch.getEscalationPath())
               .set(patch.getStatus() != null, PmIssuePO::getStatus, patch.getStatus())
               .set(patch.getRiskId() != null, PmIssuePO::getRiskId, patch.getRiskId())
               .set(PmIssuePO::getUpdateBy, patch.getUpdateBy())
               .set(PmIssuePO::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmIssuePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmIssuePO::getId, ids)
               .eq(PmIssuePO::getDelFlag, NOT_DELETED)
               .set(PmIssuePO::getDelFlag, DELETED)
               .set(PmIssuePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmIssue> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmIssuePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmIssuePO::getProjectId, projectId);
        wrapper.eq(PmIssuePO::getDelFlag, NOT_DELETED);
        return PmIssueConverter.toDomainList(mapper.selectList(wrapper));
    }
}
