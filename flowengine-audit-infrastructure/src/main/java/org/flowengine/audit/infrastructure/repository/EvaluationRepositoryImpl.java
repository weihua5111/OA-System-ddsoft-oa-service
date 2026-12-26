package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.EvaluationReport;
import org.flowengine.audit.domain.model.entity.EvaluationSection;
import org.flowengine.audit.domain.model.query.EvaluationQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.repository.EvaluationRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditEvaluationReportDO;
import org.flowengine.audit.infrastructure.dataobject.AuditEvaluationSectionDO;
import org.flowengine.audit.infrastructure.mapper.AuditEvaluationReportMapper;
import org.flowengine.audit.infrastructure.mapper.AuditEvaluationSectionMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** 评价报告 + 章节仓储实现。 */
@Repository("auditEvaluationRepositoryImpl")
@RequiredArgsConstructor
public class EvaluationRepositoryImpl implements EvaluationRepository {

    private static final int MAX_PAGE_SIZE = 200;

    private final AuditEvaluationReportMapper reportMapper;

    private final AuditEvaluationSectionMapper sectionMapper;

    @Override
    public PageData<EvaluationReport> page(EvaluationQuery query) {
        EvaluationQuery q = query == null ? new EvaluationQuery() : query;
        LambdaQueryWrapper<AuditEvaluationReportDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditEvaluationReportDO::getIsDeleted, 0);
        if (q.getEvalYear() != null) {
            qw.eq(AuditEvaluationReportDO::getEvalYear, q.getEvalYear());
        }
        if (hasText(q.getStatus())) {
            qw.eq(AuditEvaluationReportDO::getStatus, q.getStatus());
        }
        if (hasText(q.getConclusion())) {
            qw.eq(AuditEvaluationReportDO::getConclusion, q.getConclusion());
        }
        if (hasText(q.getOrgId())) {
            qw.eq(AuditEvaluationReportDO::getOrgId, q.getOrgId());
        }
        if (hasText(q.getKeyword())) {
            String kw = q.getKeyword().trim();
            qw.and(w -> w.like(AuditEvaluationReportDO::getReportCode, kw).or()
                    .like(AuditEvaluationReportDO::getReportName, kw));
        }
        qw.orderByDesc(AuditEvaluationReportDO::getEvalYear).orderByDesc(AuditEvaluationReportDO::getUpdatedAt);
        Page<AuditEvaluationReportDO> page = reportMapper.selectPage(
                new Page<>(pageNum(q.getPageNum()), pageSize(q.getPageSize())), qw);
        List<EvaluationReport> rows = page.getRecords().stream().map(EvaluationRepositoryImpl::toEntity).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public EvaluationReport findById(String id) {
        AuditEvaluationReportDO row = reportMapper.selectOne(Wrappers.<AuditEvaluationReportDO>lambdaQuery()
                .eq(AuditEvaluationReportDO::getId, id).eq(AuditEvaluationReportDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public EvaluationReport findByCode(String code) {
        AuditEvaluationReportDO row = reportMapper.selectOne(Wrappers.<AuditEvaluationReportDO>lambdaQuery()
                .eq(AuditEvaluationReportDO::getReportCode, code).eq(AuditEvaluationReportDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public void insert(EvaluationReport report) {
        AuditEvaluationReportDO row = new AuditEvaluationReportDO();
        BeanUtils.copyProperties(report, row);
        row.setIsDeleted(0);
        reportMapper.insert(row);
    }

    @Override
    public void update(EvaluationReport report) {
        AuditEvaluationReportDO row = new AuditEvaluationReportDO();
        BeanUtils.copyProperties(report, row);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((report.getVersion() == null ? 1 : report.getVersion()) + 1);
        reportMapper.updateById(row);
    }

    @Override
    public void softDelete(String id) {
        reportMapper.update(null, Wrappers.<AuditEvaluationReportDO>lambdaUpdate()
                .set(AuditEvaluationReportDO::getIsDeleted, 1)
                .set(AuditEvaluationReportDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditEvaluationReportDO::getId, id)
                .eq(AuditEvaluationReportDO::getIsDeleted, 0));
    }

    @Override
    public List<EvaluationSection> listSections(String reportId) {
        List<AuditEvaluationSectionDO> rows = sectionMapper.selectList(Wrappers.<AuditEvaluationSectionDO>lambdaQuery()
                .eq(AuditEvaluationSectionDO::getIsDeleted, 0)
                .eq(AuditEvaluationSectionDO::getReportId, reportId)
                .orderByAsc(AuditEvaluationSectionDO::getSort));
        return rows.stream().map(EvaluationRepositoryImpl::toSectionEntity).toList();
    }

    @Override
    public EvaluationSection findSectionById(String sectionId) {
        AuditEvaluationSectionDO row = sectionMapper.selectOne(Wrappers.<AuditEvaluationSectionDO>lambdaQuery()
                .eq(AuditEvaluationSectionDO::getId, sectionId)
                .eq(AuditEvaluationSectionDO::getIsDeleted, 0));
        return row == null ? null : toSectionEntity(row);
    }

    @Override
    public void insertSection(EvaluationSection section) {
        AuditEvaluationSectionDO row = new AuditEvaluationSectionDO();
        BeanUtils.copyProperties(section, row);
        row.setIsDeleted(0);
        sectionMapper.insert(row);
    }

    @Override
    public void updateSection(EvaluationSection section) {
        AuditEvaluationSectionDO row = new AuditEvaluationSectionDO();
        BeanUtils.copyProperties(section, row);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((section.getVersion() == null ? 1 : section.getVersion()) + 1);
        sectionMapper.updateById(row);
    }

    @Override
    public void softDeleteSection(String sectionId) {
        sectionMapper.update(null, Wrappers.<AuditEvaluationSectionDO>lambdaUpdate()
                .set(AuditEvaluationSectionDO::getIsDeleted, 1)
                .set(AuditEvaluationSectionDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditEvaluationSectionDO::getId, sectionId)
                .eq(AuditEvaluationSectionDO::getIsDeleted, 0));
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

    private static EvaluationReport toEntity(AuditEvaluationReportDO row) {
        EvaluationReport entity = new EvaluationReport();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static EvaluationSection toSectionEntity(AuditEvaluationSectionDO row) {
        EvaluationSection entity = new EvaluationSection();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }
}
