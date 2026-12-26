package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.audit.domain.model.entity.Deficiency;
import org.flowengine.audit.domain.model.entity.DeficiencyAction;
import org.flowengine.audit.domain.model.query.DeficiencyQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.stat.DeficiencyCandidate;
import org.flowengine.audit.domain.repository.DeficiencyRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditDeficiencyActionDO;
import org.flowengine.audit.infrastructure.dataobject.AuditDeficiencyDO;
import org.flowengine.audit.infrastructure.mapper.AuditCandidateMapper;
import org.flowengine.audit.infrastructure.mapper.AuditDeficiencyActionMapper;
import org.flowengine.audit.infrastructure.mapper.AuditDeficiencyMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** 缺陷主档 + 整改措施仓储实现。 */
@Slf4j
@Repository("auditDeficiencyRepositoryImpl")
@RequiredArgsConstructor
public class DeficiencyRepositoryImpl implements DeficiencyRepository {

    private static final int MAX_PAGE_SIZE = 200;

    private final AuditDeficiencyMapper deficiencyMapper;

    private final AuditDeficiencyActionMapper actionMapper;

    private final AuditCandidateMapper candidateMapper;

    @Override
    public PageData<Deficiency> page(DeficiencyQuery query) {
        DeficiencyQuery q = query == null ? new DeficiencyQuery() : query;
        LambdaQueryWrapper<AuditDeficiencyDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditDeficiencyDO::getIsDeleted, 0);
        if (hasText(q.getLevel())) {
            qw.eq(AuditDeficiencyDO::getLevel, q.getLevel());
        }
        if (hasText(q.getSource())) {
            qw.eq(AuditDeficiencyDO::getSource, q.getSource());
        }
        if (hasText(q.getStatus())) {
            qw.eq(AuditDeficiencyDO::getStatus, q.getStatus());
        }
        if (hasText(q.getOrgId())) {
            qw.eq(AuditDeficiencyDO::getOrgId, q.getOrgId());
        }
        if (hasText(q.getOwnerName())) {
            qw.like(AuditDeficiencyDO::getOwnerName, q.getOwnerName().trim());
        }
        if (q.getOverdue() != null && q.getOverdue() == 1) {
            qw.eq(AuditDeficiencyDO::getIsOverdue, 1);
        }
        if (hasText(q.getKeyword())) {
            String kw = q.getKeyword().trim();
            qw.and(w -> w.like(AuditDeficiencyDO::getCode, kw).or()
                    .like(AuditDeficiencyDO::getTitle, kw).or()
                    .like(AuditDeficiencyDO::getControlName, kw).or()
                    .like(AuditDeficiencyDO::getRiskName, kw));
        }
        qw.orderByDesc(AuditDeficiencyDO::getGradeScore).orderByDesc(AuditDeficiencyDO::getUpdatedAt);
        Page<AuditDeficiencyDO> page = deficiencyMapper.selectPage(
                new Page<>(pageNum(q.getPageNum()), pageSize(q.getPageSize())), qw);
        List<Deficiency> rows = page.getRecords().stream().map(DeficiencyRepositoryImpl::toEntity).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public Deficiency findById(String id) {
        AuditDeficiencyDO row = deficiencyMapper.selectOne(Wrappers.<AuditDeficiencyDO>lambdaQuery()
                .eq(AuditDeficiencyDO::getId, id).eq(AuditDeficiencyDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public Deficiency findByCode(String code) {
        AuditDeficiencyDO row = deficiencyMapper.selectOne(Wrappers.<AuditDeficiencyDO>lambdaQuery()
                .eq(AuditDeficiencyDO::getCode, code).eq(AuditDeficiencyDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public void insert(Deficiency deficiency) {
        AuditDeficiencyDO row = toDO(deficiency);
        row.setIsDeleted(0);
        deficiencyMapper.insert(row);
    }

    @Override
    public void update(Deficiency deficiency) {
        AuditDeficiencyDO row = toDO(deficiency);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((deficiency.getVersion() == null ? 1 : deficiency.getVersion()) + 1);
        deficiencyMapper.updateById(row);
    }

    @Override
    public void softDelete(String id) {
        deficiencyMapper.update(null, Wrappers.<AuditDeficiencyDO>lambdaUpdate()
                .set(AuditDeficiencyDO::getIsDeleted, 1)
                .set(AuditDeficiencyDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditDeficiencyDO::getId, id)
                .eq(AuditDeficiencyDO::getIsDeleted, 0));
    }

    @Override
    public List<DeficiencyAction> listActions(String deficiencyId) {
        List<AuditDeficiencyActionDO> rows = actionMapper.selectList(Wrappers.<AuditDeficiencyActionDO>lambdaQuery()
                .eq(AuditDeficiencyActionDO::getIsDeleted, 0)
                .eq(AuditDeficiencyActionDO::getDeficiencyId, deficiencyId)
                .orderByAsc(AuditDeficiencyActionDO::getSort));
        return rows.stream().map(DeficiencyRepositoryImpl::toActionEntity).toList();
    }

    @Override
    public DeficiencyAction findActionById(String actionId) {
        AuditDeficiencyActionDO row = actionMapper.selectOne(Wrappers.<AuditDeficiencyActionDO>lambdaQuery()
                .eq(AuditDeficiencyActionDO::getId, actionId)
                .eq(AuditDeficiencyActionDO::getIsDeleted, 0));
        return row == null ? null : toActionEntity(row);
    }

    @Override
    public void insertAction(DeficiencyAction action) {
        AuditDeficiencyActionDO row = new AuditDeficiencyActionDO();
        BeanUtils.copyProperties(action, row);
        row.setIsDeleted(0);
        actionMapper.insert(row);
    }

    @Override
    public void updateAction(DeficiencyAction action) {
        AuditDeficiencyActionDO row = new AuditDeficiencyActionDO();
        BeanUtils.copyProperties(action, row);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((action.getVersion() == null ? 1 : action.getVersion()) + 1);
        actionMapper.updateById(row);
    }

    @Override
    public void softDeleteAction(String actionId) {
        actionMapper.update(null, Wrappers.<AuditDeficiencyActionDO>lambdaUpdate()
                .set(AuditDeficiencyActionDO::getIsDeleted, 1)
                .set(AuditDeficiencyActionDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditDeficiencyActionDO::getId, actionId)
                .eq(AuditDeficiencyActionDO::getIsDeleted, 0));
    }

    @Override
    public List<Deficiency> listAllActive() {
        List<AuditDeficiencyDO> rows = deficiencyMapper.selectList(Wrappers.<AuditDeficiencyDO>lambdaQuery()
                .eq(AuditDeficiencyDO::getIsDeleted, 0)
                .orderByDesc(AuditDeficiencyDO::getGradeScore));
        return rows.stream().map(DeficiencyRepositoryImpl::toEntity).toList();
    }

    @Override
    public long countByLevel(String level) {
        Long cnt = deficiencyMapper.selectCount(Wrappers.<AuditDeficiencyDO>lambdaQuery()
                .eq(AuditDeficiencyDO::getIsDeleted, 0)
                .eq(AuditDeficiencyDO::getLevel, level));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public List<DeficiencyCandidate> listTestCandidates() {
        try {
            return candidateMapper.selectTestCandidates();
        } catch (Exception e) {
            log.warn("audit_control_test unavailable, return empty test candidates: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public List<DeficiencyCandidate> listCsaCandidates() {
        try {
            return candidateMapper.selectCsaCandidates();
        } catch (Exception e) {
            log.warn("audit_csa_item unavailable, return empty CSA candidates: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public void markTestConverted(String testId, String deficiencyId) {
        try {
            candidateMapper.markTestConverted(testId, deficiencyId);
        } catch (Exception e) {
            log.warn("mark test converted skipped, audit_control_test unavailable: {}", e.getMessage());
        }
    }

    @Override
    public void markCsaConverted(String csaItemId, String deficiencyId) {
        try {
            candidateMapper.markCsaConverted(csaItemId, deficiencyId);
        } catch (Exception e) {
            log.warn("mark CSA converted skipped, audit_csa_item unavailable: {}", e.getMessage());
        }
    }

    @Override
    public long countTestAll() {
        try {
            Long cnt = candidateMapper.countTestAll();
            return cnt == null ? 0L : cnt;
        } catch (Exception e) {
            log.warn("count audit_control_test skipped: {}", e.getMessage());
            return 0L;
        }
    }

    @Override
    public long countCsaAll() {
        try {
            Long cnt = candidateMapper.countCsaAll();
            return cnt == null ? 0L : cnt;
        } catch (Exception e) {
            log.warn("count audit_csa_item skipped: {}", e.getMessage());
            return 0L;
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

    private static Deficiency toEntity(AuditDeficiencyDO row) {
        Deficiency entity = new Deficiency();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static AuditDeficiencyDO toDO(Deficiency entity) {
        AuditDeficiencyDO row = new AuditDeficiencyDO();
        BeanUtils.copyProperties(entity, row);
        return row;
    }

    private static DeficiencyAction toActionEntity(AuditDeficiencyActionDO row) {
        DeficiencyAction entity = new DeficiencyAction();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }
}
