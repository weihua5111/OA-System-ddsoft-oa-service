package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.SodConflict;
import org.flowengine.audit.domain.model.entity.SodDemoGrant;
import org.flowengine.audit.domain.model.entity.SodRolePair;
import org.flowengine.audit.domain.model.entity.SodRule;
import org.flowengine.audit.domain.model.entity.SodScanLog;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.SodConflictQuery;
import org.flowengine.audit.domain.model.query.SodRuleQuery;
import org.flowengine.audit.domain.model.query.SodScanLogQuery;
import org.flowengine.audit.domain.repository.SodRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditSodConflictDO;
import org.flowengine.audit.infrastructure.dataobject.AuditSodDemoGrantDO;
import org.flowengine.audit.infrastructure.dataobject.AuditSodRolePairDO;
import org.flowengine.audit.infrastructure.dataobject.AuditSodRuleDO;
import org.flowengine.audit.infrastructure.dataobject.AuditSodScanLogDO;
import org.flowengine.audit.infrastructure.mapper.AuditSodConflictMapper;
import org.flowengine.audit.infrastructure.mapper.AuditSodDemoGrantMapper;
import org.flowengine.audit.infrastructure.mapper.AuditSodRolePairMapper;
import org.flowengine.audit.infrastructure.mapper.AuditSodRuleMapper;
import org.flowengine.audit.infrastructure.mapper.AuditSodScanLogMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** 职责分离（SoD）仓储实现：规则、互斥对、冲突记录、扫描日志、演示授权名册。 */
@Repository("auditSodRepositoryImpl")
@RequiredArgsConstructor
public class SodRepositoryImpl implements SodRepository {

    private static final int MAX_PAGE_SIZE = 200;

    private final AuditSodRuleMapper ruleMapper;

    private final AuditSodRolePairMapper pairMapper;

    private final AuditSodConflictMapper conflictMapper;

    private final AuditSodScanLogMapper scanLogMapper;

    private final AuditSodDemoGrantMapper grantMapper;

    @Override
    public PageData<SodRule> rulePage(SodRuleQuery query) {
        LambdaQueryWrapper<AuditSodRuleDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditSodRuleDO::getIsDeleted, 0);
        if (hasText(query.getStatus())) {
            qw.eq(AuditSodRuleDO::getStatus, query.getStatus().trim());
        }
        if (hasText(query.getRiskLevel())) {
            qw.eq(AuditSodRuleDO::getRiskLevel, query.getRiskLevel().trim());
        }
        if (hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            qw.and(w -> w.like(AuditSodRuleDO::getCode, kw).or().like(AuditSodRuleDO::getName, kw));
        }
        qw.orderByAsc(AuditSodRuleDO::getCode);
        Page<AuditSodRuleDO> page = ruleMapper.selectPage(
                new Page<>(pageNum(query.getPageNum()), pageSize(query.getPageSize())), qw);
        List<SodRule> rows = page.getRecords().stream().map(SodRepositoryImpl::toRule).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public SodRule findRuleById(String id) {
        AuditSodRuleDO row = ruleMapper.selectOne(Wrappers.<AuditSodRuleDO>lambdaQuery()
                .eq(AuditSodRuleDO::getId, id).eq(AuditSodRuleDO::getIsDeleted, 0));
        return row == null ? null : toRule(row);
    }

    @Override
    public SodRule findRuleByCode(String code) {
        AuditSodRuleDO row = ruleMapper.selectOne(Wrappers.<AuditSodRuleDO>lambdaQuery()
                .eq(AuditSodRuleDO::getCode, code).eq(AuditSodRuleDO::getIsDeleted, 0));
        return row == null ? null : toRule(row);
    }

    @Override
    public void insertRule(SodRule rule) {
        AuditSodRuleDO row = toRuleDO(rule);
        row.setIsDeleted(0);
        ruleMapper.insert(row);
    }

    @Override
    public void updateRule(SodRule rule) {
        AuditSodRuleDO row = toRuleDO(rule);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((rule.getVersion() == null ? 1 : rule.getVersion()) + 1);
        ruleMapper.updateById(row);
    }

    @Override
    public void softDeleteRule(String id) {
        ruleMapper.update(null, Wrappers.<AuditSodRuleDO>lambdaUpdate()
                .set(AuditSodRuleDO::getIsDeleted, 1)
                .set(AuditSodRuleDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditSodRuleDO::getId, id).eq(AuditSodRuleDO::getIsDeleted, 0));
    }

    @Override
    public List<SodRolePair> listPairs(String ruleId) {
        List<AuditSodRolePairDO> rows = pairMapper.selectList(
                Wrappers.<AuditSodRolePairDO>lambdaQuery()
                        .eq(AuditSodRolePairDO::getIsDeleted, 0)
                        .eq(AuditSodRolePairDO::getRuleId, ruleId)
                        .orderByAsc(AuditSodRolePairDO::getSort));
        return rows.stream().map(SodRepositoryImpl::toPair).toList();
    }

    @Override
    public List<SodRolePair> listAllPairs() {
        List<AuditSodRolePairDO> rows = pairMapper.selectList(
                Wrappers.<AuditSodRolePairDO>lambdaQuery().eq(AuditSodRolePairDO::getIsDeleted, 0));
        return rows.stream().map(SodRepositoryImpl::toPair).toList();
    }

    @Override
    public void replacePairs(String ruleId, List<SodRolePair> pairs) {
        pairMapper.update(null, Wrappers.<AuditSodRolePairDO>lambdaUpdate()
                .set(AuditSodRolePairDO::getIsDeleted, 1)
                .set(AuditSodRolePairDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditSodRolePairDO::getRuleId, ruleId)
                .eq(AuditSodRolePairDO::getIsDeleted, 0));
        LocalDateTime now = LocalDateTime.now();
        for (SodRolePair pair : pairs) {
            AuditSodRolePairDO row = new AuditSodRolePairDO();
            BeanUtils.copyProperties(pair, row);
            row.setId(pair.getId() == null ? java.util.UUID.randomUUID().toString().replace("-", "") : pair.getId());
            row.setRuleId(ruleId);
            row.setIsDeleted(0);
            if (row.getCreatedAt() == null) {
                row.setCreatedAt(now);
            }
            row.setUpdatedAt(now);
            pairMapper.insert(row);
        }
    }

    @Override
    public PageData<SodConflict> conflictPage(SodConflictQuery query) {
        LambdaQueryWrapper<AuditSodConflictDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditSodConflictDO::getIsDeleted, 0);
        if (hasText(query.getStatus())) {
            qw.eq(AuditSodConflictDO::getStatus, query.getStatus().trim());
        }
        if (hasText(query.getRiskLevel())) {
            qw.eq(AuditSodConflictDO::getRiskLevel, query.getRiskLevel().trim());
        }
        if (hasText(query.getRuleId())) {
            qw.eq(AuditSodConflictDO::getRuleId, query.getRuleId().trim());
        }
        if (hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            qw.and(w -> w.like(AuditSodConflictDO::getUserName, kw).or()
                    .like(AuditSodConflictDO::getRoleA, kw).or().like(AuditSodConflictDO::getRoleB, kw));
        }
        qw.orderByDesc(AuditSodConflictDO::getCreatedAt);
        Page<AuditSodConflictDO> page = conflictMapper.selectPage(
                new Page<>(pageNum(query.getPageNum()), pageSize(query.getPageSize())), qw);
        List<SodConflict> rows = page.getRecords().stream().map(SodRepositoryImpl::toConflict).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public SodConflict findConflictById(String id) {
        AuditSodConflictDO row = conflictMapper.selectOne(Wrappers.<AuditSodConflictDO>lambdaQuery()
                .eq(AuditSodConflictDO::getId, id).eq(AuditSodConflictDO::getIsDeleted, 0));
        return row == null ? null : toConflict(row);
    }

    @Override
    public void insertConflict(SodConflict conflict) {
        AuditSodConflictDO row = new AuditSodConflictDO();
        BeanUtils.copyProperties(conflict, row);
        row.setIsDeleted(0);
        conflictMapper.insert(row);
    }

    @Override
    public void updateConflict(SodConflict conflict) {
        AuditSodConflictDO row = new AuditSodConflictDO();
        BeanUtils.copyProperties(conflict, row);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((conflict.getVersion() == null ? 1 : conflict.getVersion()) + 1);
        conflictMapper.updateById(row);
    }

    @Override
    public List<SodConflict> listConflictsByRule(String ruleId) {
        List<AuditSodConflictDO> rows = conflictMapper.selectList(
                Wrappers.<AuditSodConflictDO>lambdaQuery()
                        .eq(AuditSodConflictDO::getIsDeleted, 0)
                        .eq(AuditSodConflictDO::getRuleId, ruleId)
                        .orderByDesc(AuditSodConflictDO::getCreatedAt));
        return rows.stream().map(SodRepositoryImpl::toConflict).toList();
    }

    @Override
    public PageData<SodScanLog> scanLogPage(SodScanLogQuery query) {
        Page<AuditSodScanLogDO> page = scanLogMapper.selectPage(
                new Page<>(pageNum(query.getPageNum()), pageSize(query.getPageSize())),
                Wrappers.<AuditSodScanLogDO>lambdaQuery()
                        .eq(AuditSodScanLogDO::getIsDeleted, 0)
                        .orderByDesc(AuditSodScanLogDO::getStartedAt));
        List<SodScanLog> rows = page.getRecords().stream().map(SodRepositoryImpl::toScanLog).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public void insertScanLog(SodScanLog log) {
        AuditSodScanLogDO row = new AuditSodScanLogDO();
        BeanUtils.copyProperties(log, row);
        row.setIsDeleted(0);
        scanLogMapper.insert(row);
    }

    @Override
    public List<SodDemoGrant> listDemoGrants() {
        List<AuditSodDemoGrantDO> rows = grantMapper.selectList(
                Wrappers.<AuditSodDemoGrantDO>lambdaQuery().eq(AuditSodDemoGrantDO::getIsDeleted, 0));
        return rows.stream().map(SodRepositoryImpl::toGrant).toList();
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

    private static SodRule toRule(AuditSodRuleDO row) {
        SodRule entity = new SodRule();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static AuditSodRuleDO toRuleDO(SodRule entity) {
        AuditSodRuleDO row = new AuditSodRuleDO();
        BeanUtils.copyProperties(entity, row);
        return row;
    }

    private static SodRolePair toPair(AuditSodRolePairDO row) {
        SodRolePair entity = new SodRolePair();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static SodConflict toConflict(AuditSodConflictDO row) {
        SodConflict entity = new SodConflict();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static SodScanLog toScanLog(AuditSodScanLogDO row) {
        SodScanLog entity = new SodScanLog();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static SodDemoGrant toGrant(AuditSodDemoGrantDO row) {
        SodDemoGrant entity = new SodDemoGrant();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }
}
