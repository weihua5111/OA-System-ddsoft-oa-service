package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.PolicyDoc;
import org.flowengine.audit.domain.model.entity.PolicyProcess;
import org.flowengine.audit.domain.model.enums.PolicyStatus;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.PolicyQuery;
import org.flowengine.audit.domain.repository.PolicyRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditPolicyDocDO;
import org.flowengine.audit.infrastructure.dataobject.AuditPolicyProcessDO;
import org.flowengine.audit.infrastructure.mapper.AuditPolicyDocMapper;
import org.flowengine.audit.infrastructure.mapper.AuditPolicyProcessMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 制度库仓储实现（主档 + 制度-流程关联）。 */
@Repository("auditPolicyRepositoryImpl")
@RequiredArgsConstructor
public class PolicyRepositoryImpl implements PolicyRepository {

    private static final int MAX_PAGE_SIZE = 200;

    private final AuditPolicyDocMapper policyMapper;

    private final AuditPolicyProcessMapper policyProcessMapper;

    @Override
    public PageData<PolicyDoc> page(PolicyQuery query) {
        LambdaQueryWrapper<AuditPolicyDocDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditPolicyDocDO::getIsDeleted, 0);
        if (hasText(query.getCategory())) {
            qw.eq(AuditPolicyDocDO::getCategory, query.getCategory().trim());
        }
        if (hasText(query.getStatus())) {
            qw.eq(AuditPolicyDocDO::getStatus, query.getStatus().trim());
        }
        if (hasText(query.getOwnerName())) {
            qw.like(AuditPolicyDocDO::getOwnerName, query.getOwnerName().trim());
        }
        if (hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            qw.and(w -> w.like(AuditPolicyDocDO::getCode, kw).or()
                    .like(AuditPolicyDocDO::getName, kw).or().like(AuditPolicyDocDO::getOwnerName, kw));
        }
        qw.orderByAsc(AuditPolicyDocDO::getExpireDate).orderByAsc(AuditPolicyDocDO::getCode);
        Page<AuditPolicyDocDO> page = policyMapper.selectPage(
                new Page<>(pageNum(query.getPageNum()), pageSize(query.getPageSize())), qw);
        List<PolicyDoc> rows = page.getRecords().stream().map(PolicyRepositoryImpl::toPolicy).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public PolicyDoc findById(String id) {
        AuditPolicyDocDO row = policyMapper.selectOne(Wrappers.<AuditPolicyDocDO>lambdaQuery()
                .eq(AuditPolicyDocDO::getId, id).eq(AuditPolicyDocDO::getIsDeleted, 0));
        return row == null ? null : toPolicy(row);
    }

    @Override
    public PolicyDoc findByCode(String code) {
        AuditPolicyDocDO row = policyMapper.selectOne(Wrappers.<AuditPolicyDocDO>lambdaQuery()
                .eq(AuditPolicyDocDO::getCode, code).eq(AuditPolicyDocDO::getIsDeleted, 0));
        return row == null ? null : toPolicy(row);
    }

    @Override
    public void insert(PolicyDoc policy) {
        AuditPolicyDocDO row = toPolicyDO(policy);
        row.setIsDeleted(0);
        policyMapper.insert(row);
    }

    @Override
    public void update(PolicyDoc policy) {
        AuditPolicyDocDO row = toPolicyDO(policy);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((policy.getVersion() == null ? 1 : policy.getVersion()) + 1);
        policyMapper.updateById(row);
    }

    @Override
    public void softDelete(String id) {
        policyMapper.update(null, Wrappers.<AuditPolicyDocDO>lambdaUpdate()
                .set(AuditPolicyDocDO::getIsDeleted, 1)
                .set(AuditPolicyDocDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditPolicyDocDO::getId, id).eq(AuditPolicyDocDO::getIsDeleted, 0));
    }

    @Override
    public List<PolicyDoc> listExpiring(int days) {
        LocalDate today = LocalDate.now();
        LocalDate deadline = today.plusDays(days);
        LambdaQueryWrapper<AuditPolicyDocDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditPolicyDocDO::getIsDeleted, 0)
                .eq(AuditPolicyDocDO::getStatus, PolicyStatus.EFFECTIVE.getCode())
                .and(w -> w.lt(AuditPolicyDocDO::getExpireDate, today)
                        .or().between(AuditPolicyDocDO::getExpireDate, today, deadline))
                .orderByAsc(AuditPolicyDocDO::getExpireDate);
        return policyMapper.selectList(qw).stream().map(PolicyRepositoryImpl::toPolicy).toList();
    }

    @Override
    public List<PolicyProcess> listLinks(String policyId) {
        List<AuditPolicyProcessDO> rows = policyProcessMapper.selectList(
                Wrappers.<AuditPolicyProcessDO>lambdaQuery()
                        .eq(AuditPolicyProcessDO::getIsDeleted, 0)
                        .eq(AuditPolicyProcessDO::getPolicyId, policyId)
                        .orderByAsc(AuditPolicyProcessDO::getSort));
        return rows.stream().map(PolicyRepositoryImpl::toPolicyProcess).toList();
    }

    @Override
    public void replaceLinks(String policyId, List<PolicyProcess> links) {
        policyProcessMapper.update(null, Wrappers.<AuditPolicyProcessDO>lambdaUpdate()
                .set(AuditPolicyProcessDO::getIsDeleted, 1)
                .set(AuditPolicyProcessDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditPolicyProcessDO::getPolicyId, policyId)
                .eq(AuditPolicyProcessDO::getIsDeleted, 0));
        LocalDateTime now = LocalDateTime.now();
        for (PolicyProcess link : links) {
            AuditPolicyProcessDO row = new AuditPolicyProcessDO();
            BeanUtils.copyProperties(link, row);
            row.setId(link.getId() == null ? java.util.UUID.randomUUID().toString().replace("-", "") : link.getId());
            row.setPolicyId(policyId);
            row.setIsDeleted(0);
            if (row.getCreatedAt() == null) {
                row.setCreatedAt(now);
            }
            row.setUpdatedAt(now);
            policyProcessMapper.insert(row);
        }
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

    private static PolicyDoc toPolicy(AuditPolicyDocDO row) {
        PolicyDoc entity = new PolicyDoc();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static AuditPolicyDocDO toPolicyDO(PolicyDoc entity) {
        AuditPolicyDocDO row = new AuditPolicyDocDO();
        BeanUtils.copyProperties(entity, row);
        return row;
    }

    private static PolicyProcess toPolicyProcess(AuditPolicyProcessDO row) {
        PolicyProcess entity = new PolicyProcess();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }
}
