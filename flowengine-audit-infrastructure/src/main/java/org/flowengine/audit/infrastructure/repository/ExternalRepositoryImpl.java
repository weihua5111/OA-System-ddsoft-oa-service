package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.ExternalAccess;
import org.flowengine.audit.domain.model.entity.ExternalFinding;
import org.flowengine.audit.domain.model.entity.ExternalRequest;
import org.flowengine.audit.domain.model.query.ExternalAccessQuery;
import org.flowengine.audit.domain.model.query.ExternalFindingQuery;
import org.flowengine.audit.domain.model.query.ExternalRequestQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.repository.ExternalRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditExternalAccessDO;
import org.flowengine.audit.infrastructure.dataobject.AuditExternalFindingDO;
import org.flowengine.audit.infrastructure.dataobject.AuditExternalRequestDO;
import org.flowengine.audit.infrastructure.mapper.AuditExternalAccessMapper;
import org.flowengine.audit.infrastructure.mapper.AuditExternalFindingMapper;
import org.flowengine.audit.infrastructure.mapper.AuditExternalRequestMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** 外部审计协同仓储实现：授权 / PBC 需求 / 外审发现。 */
@Repository("auditExternalRepositoryImpl")
@RequiredArgsConstructor
public class ExternalRepositoryImpl implements ExternalRepository {

    private static final int MAX_PAGE_SIZE = 200;

    private final AuditExternalAccessMapper accessMapper;

    private final AuditExternalRequestMapper requestMapper;

    private final AuditExternalFindingMapper findingMapper;

    @Override
    public PageData<ExternalAccess> accessPage(ExternalAccessQuery query) {
        ExternalAccessQuery q = query == null ? new ExternalAccessQuery() : query;
        LambdaQueryWrapper<AuditExternalAccessDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditExternalAccessDO::getIsDeleted, 0);
        if (hasText(q.getStatus())) {
            qw.eq(AuditExternalAccessDO::getStatus, q.getStatus());
        }
        if (hasText(q.getOrgId())) {
            qw.eq(AuditExternalAccessDO::getOrgId, q.getOrgId());
        }
        if (hasText(q.getKeyword())) {
            String kw = q.getKeyword().trim();
            qw.and(w -> w.like(AuditExternalAccessDO::getAccountName, kw).or()
                    .like(AuditExternalAccessDO::getApplicantName, kw).or()
                    .like(AuditExternalAccessDO::getAgencyName, kw));
        }
        qw.orderByDesc(AuditExternalAccessDO::getUpdatedAt);
        Page<AuditExternalAccessDO> page = accessMapper.selectPage(
                new Page<>(pageNum(q.getPageNum()), pageSize(q.getPageSize())), qw);
        List<ExternalAccess> rows = page.getRecords().stream().map(ExternalRepositoryImpl::toAccessEntity).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public ExternalAccess findAccessById(String id) {
        AuditExternalAccessDO row = accessMapper.selectOne(Wrappers.<AuditExternalAccessDO>lambdaQuery()
                .eq(AuditExternalAccessDO::getId, id).eq(AuditExternalAccessDO::getIsDeleted, 0));
        return row == null ? null : toAccessEntity(row);
    }

    @Override
    public void insertAccess(ExternalAccess access) {
        AuditExternalAccessDO row = new AuditExternalAccessDO();
        BeanUtils.copyProperties(access, row);
        row.setIsDeleted(0);
        accessMapper.insert(row);
    }

    @Override
    public void updateAccess(ExternalAccess access) {
        AuditExternalAccessDO row = new AuditExternalAccessDO();
        BeanUtils.copyProperties(access, row);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((access.getVersion() == null ? 1 : access.getVersion()) + 1);
        accessMapper.updateById(row);
    }

    @Override
    public void softDeleteAccess(String id) {
        accessMapper.update(null, Wrappers.<AuditExternalAccessDO>lambdaUpdate()
                .set(AuditExternalAccessDO::getIsDeleted, 1)
                .set(AuditExternalAccessDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditExternalAccessDO::getId, id)
                .eq(AuditExternalAccessDO::getIsDeleted, 0));
    }

    @Override
    public List<ExternalAccess> listActiveAccess() {
        List<AuditExternalAccessDO> rows = accessMapper.selectList(Wrappers.<AuditExternalAccessDO>lambdaQuery()
                .eq(AuditExternalAccessDO::getIsDeleted, 0)
                .eq(AuditExternalAccessDO::getStatus, "ACTIVE"));
        return rows.stream().map(ExternalRepositoryImpl::toAccessEntity).toList();
    }

    @Override
    public PageData<ExternalRequest> requestPage(ExternalRequestQuery query) {
        ExternalRequestQuery q = query == null ? new ExternalRequestQuery() : query;
        LambdaQueryWrapper<AuditExternalRequestDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditExternalRequestDO::getIsDeleted, 0);
        if (hasText(q.getStatus())) {
            qw.eq(AuditExternalRequestDO::getStatus, q.getStatus());
        }
        if (hasText(q.getCategory())) {
            qw.eq(AuditExternalRequestDO::getCategory, q.getCategory());
        }
        if (hasText(q.getOrgId())) {
            qw.eq(AuditExternalRequestDO::getOrgId, q.getOrgId());
        }
        if (q.getOverdue() != null && q.getOverdue() == 1) {
            qw.eq(AuditExternalRequestDO::getIsOverdue, 1);
        }
        if (hasText(q.getKeyword())) {
            String kw = q.getKeyword().trim();
            qw.and(w -> w.like(AuditExternalRequestDO::getRequestCode, kw).or()
                    .like(AuditExternalRequestDO::getTitle, kw));
        }
        qw.orderByDesc(AuditExternalRequestDO::getDeadline);
        Page<AuditExternalRequestDO> page = requestMapper.selectPage(
                new Page<>(pageNum(q.getPageNum()), pageSize(q.getPageSize())), qw);
        List<ExternalRequest> rows = page.getRecords().stream().map(ExternalRepositoryImpl::toRequestEntity).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public ExternalRequest findRequestById(String id) {
        AuditExternalRequestDO row = requestMapper.selectOne(Wrappers.<AuditExternalRequestDO>lambdaQuery()
                .eq(AuditExternalRequestDO::getId, id).eq(AuditExternalRequestDO::getIsDeleted, 0));
        return row == null ? null : toRequestEntity(row);
    }

    @Override
    public void insertRequest(ExternalRequest request) {
        AuditExternalRequestDO row = new AuditExternalRequestDO();
        BeanUtils.copyProperties(request, row);
        row.setIsDeleted(0);
        requestMapper.insert(row);
    }

    @Override
    public void updateRequest(ExternalRequest request) {
        AuditExternalRequestDO row = new AuditExternalRequestDO();
        BeanUtils.copyProperties(request, row);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((request.getVersion() == null ? 1 : request.getVersion()) + 1);
        requestMapper.updateById(row);
    }

    @Override
    public PageData<ExternalFinding> findingPage(ExternalFindingQuery query) {
        ExternalFindingQuery q = query == null ? new ExternalFindingQuery() : query;
        LambdaQueryWrapper<AuditExternalFindingDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditExternalFindingDO::getIsDeleted, 0);
        if (hasText(q.getStatus())) {
            qw.eq(AuditExternalFindingDO::getStatus, q.getStatus());
        }
        if (hasText(q.getSourceType())) {
            qw.eq(AuditExternalFindingDO::getSourceType, q.getSourceType());
        }
        if (hasText(q.getToIssueStatus())) {
            qw.eq(AuditExternalFindingDO::getToIssueStatus, q.getToIssueStatus());
        }
        if (hasText(q.getOrgId())) {
            qw.eq(AuditExternalFindingDO::getOrgId, q.getOrgId());
        }
        if (hasText(q.getKeyword())) {
            String kw = q.getKeyword().trim();
            qw.and(w -> w.like(AuditExternalFindingDO::getFindingCode, kw).or()
                    .like(AuditExternalFindingDO::getTitle, kw));
        }
        qw.orderByDesc(AuditExternalFindingDO::getCreatedAt);
        Page<AuditExternalFindingDO> page = findingMapper.selectPage(
                new Page<>(pageNum(q.getPageNum()), pageSize(q.getPageSize())), qw);
        List<ExternalFinding> rows = page.getRecords().stream().map(ExternalRepositoryImpl::toFindingEntity).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public ExternalFinding findFindingById(String id) {
        AuditExternalFindingDO row = findingMapper.selectOne(Wrappers.<AuditExternalFindingDO>lambdaQuery()
                .eq(AuditExternalFindingDO::getId, id).eq(AuditExternalFindingDO::getIsDeleted, 0));
        return row == null ? null : toFindingEntity(row);
    }

    @Override
    public void insertFinding(ExternalFinding finding) {
        AuditExternalFindingDO row = new AuditExternalFindingDO();
        BeanUtils.copyProperties(finding, row);
        row.setIsDeleted(0);
        findingMapper.insert(row);
    }

    @Override
    public void updateFinding(ExternalFinding finding) {
        AuditExternalFindingDO row = new AuditExternalFindingDO();
        BeanUtils.copyProperties(finding, row);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((finding.getVersion() == null ? 1 : finding.getVersion()) + 1);
        findingMapper.updateById(row);
    }

    private static int pageNum(Integer value) {
        return value == null || value < 1 ? 1 : value;
    }

    private static int pageSize(Integer value) {
        if (value == null || value < 1) {
            return 20;
        }
        return Math.min(value, MAX_PAGE_SIZE);
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static ExternalAccess toAccessEntity(AuditExternalAccessDO row) {
        ExternalAccess entity = new ExternalAccess();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static ExternalRequest toRequestEntity(AuditExternalRequestDO row) {
        ExternalRequest entity = new ExternalRequest();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static ExternalFinding toFindingEntity(AuditExternalFindingDO row) {
        ExternalFinding entity = new ExternalFinding();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }
}
