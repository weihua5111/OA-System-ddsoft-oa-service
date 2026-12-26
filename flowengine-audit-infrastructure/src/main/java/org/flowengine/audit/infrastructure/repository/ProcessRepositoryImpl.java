package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.OrgProcess;
import org.flowengine.audit.domain.model.entity.PolicyProcess;
import org.flowengine.audit.domain.model.entity.ProcessNarrative;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.ProcessQuery;
import org.flowengine.audit.domain.repository.ProcessRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditOrgProcessDO;
import org.flowengine.audit.infrastructure.dataobject.AuditPolicyProcessDO;
import org.flowengine.audit.infrastructure.dataobject.AuditProcessNarrativeDO;
import org.flowengine.audit.infrastructure.mapper.AuditOrgProcessMapper;
import org.flowengine.audit.infrastructure.mapper.AuditPolicyProcessMapper;
import org.flowengine.audit.infrastructure.mapper.AuditProcessNarrativeMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** 流程库仓储实现（主档 + 叙述 + 制度关联）。 */
@Repository("auditOrgProcessRepositoryImpl")
@RequiredArgsConstructor
public class ProcessRepositoryImpl implements ProcessRepository {

    private static final int MAX_PAGE_SIZE = 200;

    private final AuditOrgProcessMapper processMapper;

    private final AuditProcessNarrativeMapper narrativeMapper;

    private final AuditPolicyProcessMapper policyProcessMapper;

    @Override
    public PageData<OrgProcess> page(ProcessQuery query) {
        LambdaQueryWrapper<AuditOrgProcessDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditOrgProcessDO::getIsDeleted, 0);
        if (hasText(query.getBusinessLine())) {
            qw.eq(AuditOrgProcessDO::getBusinessLine, query.getBusinessLine().trim());
        }
        if (hasText(query.getStatus())) {
            qw.eq(AuditOrgProcessDO::getStatus, query.getStatus().trim());
        }
        if (hasText(query.getOwnerName())) {
            qw.like(AuditOrgProcessDO::getOwnerName, query.getOwnerName().trim());
        }
        if (hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            qw.and(w -> w.like(AuditOrgProcessDO::getCode, kw).or()
                    .like(AuditOrgProcessDO::getName, kw).or().like(AuditOrgProcessDO::getOwnerName, kw));
        }
        qw.orderByAsc(AuditOrgProcessDO::getCode).orderByDesc(AuditOrgProcessDO::getUpdatedAt);
        Page<AuditOrgProcessDO> page = processMapper.selectPage(
                new Page<>(pageNum(query.getPageNum()), pageSize(query.getPageSize())), qw);
        List<OrgProcess> rows = page.getRecords().stream().map(ProcessRepositoryImpl::toProcess).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public OrgProcess findById(String id) {
        AuditOrgProcessDO row = processMapper.selectOne(Wrappers.<AuditOrgProcessDO>lambdaQuery()
                .eq(AuditOrgProcessDO::getId, id).eq(AuditOrgProcessDO::getIsDeleted, 0));
        return row == null ? null : toProcess(row);
    }

    @Override
    public OrgProcess findByCode(String code) {
        AuditOrgProcessDO row = processMapper.selectOne(Wrappers.<AuditOrgProcessDO>lambdaQuery()
                .eq(AuditOrgProcessDO::getCode, code).eq(AuditOrgProcessDO::getIsDeleted, 0));
        return row == null ? null : toProcess(row);
    }

    @Override
    public void insert(OrgProcess process) {
        AuditOrgProcessDO row = toProcessDO(process);
        row.setIsDeleted(0);
        processMapper.insert(row);
    }

    @Override
    public void update(OrgProcess process) {
        AuditOrgProcessDO row = toProcessDO(process);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((process.getVersion() == null ? 1 : process.getVersion()) + 1);
        processMapper.updateById(row);
    }

    @Override
    public void softDelete(String id) {
        processMapper.update(null, Wrappers.<AuditOrgProcessDO>lambdaUpdate()
                .set(AuditOrgProcessDO::getIsDeleted, 1)
                .set(AuditOrgProcessDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditOrgProcessDO::getId, id).eq(AuditOrgProcessDO::getIsDeleted, 0));
    }

    @Override
    public List<OrgProcess> listOptions() {
        List<AuditOrgProcessDO> rows = processMapper.selectList(Wrappers.<AuditOrgProcessDO>lambdaQuery()
                .select(AuditOrgProcessDO::getId, AuditOrgProcessDO::getCode, AuditOrgProcessDO::getName,
                        AuditOrgProcessDO::getBusinessLine, AuditOrgProcessDO::getStatus, AuditOrgProcessDO::getOwnerName)
                .eq(AuditOrgProcessDO::getIsDeleted, 0)
                .orderByAsc(AuditOrgProcessDO::getCode));
        return rows.stream().map(ProcessRepositoryImpl::toProcess).toList();
    }

    @Override
    public List<ProcessNarrative> listNarratives(String processId) {
        List<AuditProcessNarrativeDO> rows = narrativeMapper.selectList(
                Wrappers.<AuditProcessNarrativeDO>lambdaQuery()
                        .eq(AuditProcessNarrativeDO::getIsDeleted, 0)
                        .eq(AuditProcessNarrativeDO::getProcessId, processId)
                        .orderByAsc(AuditProcessNarrativeDO::getSeq));
        return rows.stream().map(ProcessRepositoryImpl::toNarrative).toList();
    }

    @Override
    public void replaceNarratives(String processId, List<ProcessNarrative> narratives) {
        narrativeMapper.update(null, Wrappers.<AuditProcessNarrativeDO>lambdaUpdate()
                .set(AuditProcessNarrativeDO::getIsDeleted, 1)
                .set(AuditProcessNarrativeDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditProcessNarrativeDO::getProcessId, processId)
                .eq(AuditProcessNarrativeDO::getIsDeleted, 0));
        LocalDateTime now = LocalDateTime.now();
        for (ProcessNarrative narrative : narratives) {
            AuditProcessNarrativeDO row = new AuditProcessNarrativeDO();
            BeanUtils.copyProperties(narrative, row);
            row.setId(narrative.getId() == null ? java.util.UUID.randomUUID().toString().replace("-", "") : narrative.getId());
            row.setProcessId(processId);
            row.setIsDeleted(0);
            if (row.getCreatedAt() == null) {
                row.setCreatedAt(now);
            }
            row.setUpdatedAt(now);
            narrativeMapper.insert(row);
        }
    }

    @Override
    public List<PolicyProcess> listPolicyLinks(String processId) {
        List<AuditPolicyProcessDO> rows = policyProcessMapper.selectList(
                Wrappers.<AuditPolicyProcessDO>lambdaQuery()
                        .eq(AuditPolicyProcessDO::getIsDeleted, 0)
                        .eq(AuditPolicyProcessDO::getProcessId, processId)
                        .orderByAsc(AuditPolicyProcessDO::getSort));
        return rows.stream().map(ProcessRepositoryImpl::toPolicyProcess).toList();
    }

    @Override
    public List<PolicyProcess> listProcessLinksByPolicy(String policyId) {
        List<AuditPolicyProcessDO> rows = policyProcessMapper.selectList(
                Wrappers.<AuditPolicyProcessDO>lambdaQuery()
                        .eq(AuditPolicyProcessDO::getIsDeleted, 0)
                        .eq(AuditPolicyProcessDO::getPolicyId, policyId)
                        .orderByAsc(AuditPolicyProcessDO::getSort));
        return rows.stream().map(ProcessRepositoryImpl::toPolicyProcess).toList();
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

    private static OrgProcess toProcess(AuditOrgProcessDO row) {
        OrgProcess entity = new OrgProcess();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static AuditOrgProcessDO toProcessDO(OrgProcess entity) {
        AuditOrgProcessDO row = new AuditOrgProcessDO();
        BeanUtils.copyProperties(entity, row);
        return row;
    }

    private static ProcessNarrative toNarrative(AuditProcessNarrativeDO row) {
        ProcessNarrative entity = new ProcessNarrative();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static PolicyProcess toPolicyProcess(AuditPolicyProcessDO row) {
        PolicyProcess entity = new PolicyProcess();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }
}
