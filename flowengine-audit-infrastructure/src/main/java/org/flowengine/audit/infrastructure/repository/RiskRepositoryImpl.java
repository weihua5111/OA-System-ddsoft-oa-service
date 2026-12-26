package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.Risk;
import org.flowengine.audit.domain.model.entity.RiskAssessment;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.RiskQuery;
import org.flowengine.audit.domain.model.stat.CountGroup;
import org.flowengine.audit.domain.model.stat.HeatmapCell;
import org.flowengine.audit.domain.model.stat.RiskBrief;
import org.flowengine.audit.domain.repository.RiskRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditRiskAssessDO;
import org.flowengine.audit.infrastructure.dataobject.AuditRiskDO;
import org.flowengine.audit.infrastructure.mapper.AuditRiskAssessMapper;
import org.flowengine.audit.infrastructure.mapper.AuditRiskMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 风险库 + 评估记录仓储实现。 */
@Repository("auditriskRepositoryImpl")
@RequiredArgsConstructor
public class RiskRepositoryImpl implements RiskRepository {

    private static final int MAX_PAGE_SIZE = 200;

    private static final String CANCELLED = "CANCELLED";

    private final AuditRiskMapper riskMapper;

    private final AuditRiskAssessMapper assessMapper;

    @Override
    public PageData<Risk> page(RiskQuery query) {
        LambdaQueryWrapper<AuditRiskDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditRiskDO::getIsDeleted, 0);
        if (query.getCategoryIds() != null && !query.getCategoryIds().isEmpty()) {
            qw.in(AuditRiskDO::getCategoryId, query.getCategoryIds());
        }
        if (hasText(query.getDimension())) {
            qw.eq(AuditRiskDO::getDimension, query.getDimension());
        }
        if (hasText(query.getRiskLevel())) {
            qw.eq(AuditRiskDO::getRiskLevel, query.getRiskLevel());
        }
        if (hasText(query.getStatus())) {
            qw.eq(AuditRiskDO::getStatus, query.getStatus());
        }
        if (query.getIsKey() != null) {
            qw.eq(AuditRiskDO::getIsKey, query.getIsKey());
        }
        if (hasText(query.getOwnerName())) {
            qw.like(AuditRiskDO::getOwnerName, query.getOwnerName().trim());
        }
        if (hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            qw.and(w -> w.like(AuditRiskDO::getCode, kw).or()
                    .like(AuditRiskDO::getName, kw).or()
                    .like(AuditRiskDO::getCategoryName, kw).or()
                    .like(AuditRiskDO::getOwnerName, kw));
        }
        qw.orderByDesc(AuditRiskDO::getResidualScore).orderByDesc(AuditRiskDO::getUpdatedAt);
        Page<AuditRiskDO> page = riskMapper.selectPage(new Page<>(pageNum(query.getPageNum()), pageSize(query.getPageSize())), qw);
        List<Risk> rows = page.getRecords().stream().map(RiskRepositoryImpl::toEntity).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public Risk findById(String id) {
        AuditRiskDO row = riskMapper.selectOne(Wrappers.<AuditRiskDO>lambdaQuery()
                .eq(AuditRiskDO::getId, id)
                .eq(AuditRiskDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public Risk findByCode(String code) {
        AuditRiskDO row = riskMapper.selectOne(Wrappers.<AuditRiskDO>lambdaQuery()
                .eq(AuditRiskDO::getCode, code)
                .eq(AuditRiskDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public void insert(Risk risk) {
        AuditRiskDO row = toDO(risk);
        row.setIsDeleted(0);
        riskMapper.insert(row);
    }

    @Override
    public void update(Risk risk) {
        AuditRiskDO row = toDO(risk);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((risk.getVersion() == null ? 1 : risk.getVersion()) + 1);
        riskMapper.updateById(row);
    }

    @Override
    public void softDelete(String id) {
        riskMapper.update(null, Wrappers.<AuditRiskDO>lambdaUpdate()
                .set(AuditRiskDO::getIsDeleted, 1)
                .set(AuditRiskDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditRiskDO::getId, id)
                .eq(AuditRiskDO::getIsDeleted, 0));
    }

    @Override
    public long countByCategory(String categoryId) {
        Long cnt = riskMapper.selectCount(Wrappers.<AuditRiskDO>lambdaQuery()
                .eq(AuditRiskDO::getIsDeleted, 0)
                .eq(AuditRiskDO::getCategoryId, categoryId)
                .ne(AuditRiskDO::getStatus, CANCELLED));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public long countAll() {
        Long cnt = riskMapper.selectCount(Wrappers.<AuditRiskDO>lambdaQuery()
                .eq(AuditRiskDO::getIsDeleted, 0)
                .ne(AuditRiskDO::getStatus, CANCELLED));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public long countKey() {
        Long cnt = riskMapper.selectCount(Wrappers.<AuditRiskDO>lambdaQuery()
                .eq(AuditRiskDO::getIsDeleted, 0)
                .ne(AuditRiskDO::getStatus, CANCELLED)
                .eq(AuditRiskDO::getIsKey, 1));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public long countByStatus(String status) {
        Long cnt = riskMapper.selectCount(Wrappers.<AuditRiskDO>lambdaQuery()
                .eq(AuditRiskDO::getIsDeleted, 0)
                .eq(AuditRiskDO::getStatus, status));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public List<CountGroup> countByDimension() {
        return riskMapper.countByDimension();
    }

    @Override
    public List<CountGroup> countByLevel() {
        return riskMapper.countByLevel();
    }

    @Override
    public List<HeatmapCell> heatmap() {
        return riskMapper.heatmap();
    }

    @Override
    public List<Risk> listTop(int limit) {
        int size = Math.max(1, Math.min(limit, MAX_PAGE_SIZE));
        Page<AuditRiskDO> page = riskMapper.selectPage(new Page<>(1, size, false),
                Wrappers.<AuditRiskDO>lambdaQuery()
                        .eq(AuditRiskDO::getIsDeleted, 0)
                        .ne(AuditRiskDO::getStatus, CANCELLED)
                        .orderByDesc(AuditRiskDO::getResidualScore)
                        .orderByDesc(AuditRiskDO::getUpdatedAt));
        return page.getRecords().stream().map(RiskRepositoryImpl::toEntity).toList();
    }

    @Override
    public List<RiskBrief> listBriefs() {
        List<AuditRiskDO> rows = riskMapper.selectList(Wrappers.<AuditRiskDO>lambdaQuery()
                .select(AuditRiskDO::getId, AuditRiskDO::getCode, AuditRiskDO::getName, AuditRiskDO::getDimension,
                        AuditRiskDO::getRiskLevel, AuditRiskDO::getIsKey, AuditRiskDO::getStatus)
                .eq(AuditRiskDO::getIsDeleted, 0)
                .ne(AuditRiskDO::getStatus, CANCELLED)
                .orderByAsc(AuditRiskDO::getCode));
        return rows.stream().map(row -> {
            RiskBrief brief = new RiskBrief();
            BeanUtils.copyProperties(row, brief);
            return brief;
        }).toList();
    }

    @Override
    public void insertAssessment(RiskAssessment assessment) {
        AuditRiskAssessDO row = new AuditRiskAssessDO();
        BeanUtils.copyProperties(assessment, row);
        row.setIsDeleted(0);
        assessMapper.insert(row);
    }

    @Override
    public List<RiskAssessment> listAssessments(String riskId, int limit) {
        int size = Math.max(1, Math.min(limit, MAX_PAGE_SIZE));
        Page<AuditRiskAssessDO> page = assessMapper.selectPage(new Page<>(1, size, false),
                Wrappers.<AuditRiskAssessDO>lambdaQuery()
                        .eq(AuditRiskAssessDO::getIsDeleted, 0)
                        .eq(AuditRiskAssessDO::getRiskId, riskId)
                        .orderByDesc(AuditRiskAssessDO::getAssessedAt));
        return page.getRecords().stream().map(RiskRepositoryImpl::toAssessmentEntity).toList();
    }

    @Override
    public long countAssessments() {
        Long cnt = assessMapper.selectCount(Wrappers.<AuditRiskAssessDO>lambdaQuery()
                .eq(AuditRiskAssessDO::getIsDeleted, 0));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public List<RiskAssessment> listRecentAssessments(int limit) {
        int size = Math.max(1, Math.min(limit, MAX_PAGE_SIZE));
        Page<AuditRiskAssessDO> page = assessMapper.selectPage(new Page<>(1, size, false),
                Wrappers.<AuditRiskAssessDO>lambdaQuery()
                        .eq(AuditRiskAssessDO::getIsDeleted, 0)
                        .orderByDesc(AuditRiskAssessDO::getAssessedAt));
        return page.getRecords().stream().map(RiskRepositoryImpl::toAssessmentEntity).toList();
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

    private static Risk toEntity(AuditRiskDO row) {
        Risk entity = new Risk();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static AuditRiskDO toDO(Risk entity) {
        AuditRiskDO row = new AuditRiskDO();
        BeanUtils.copyProperties(entity, row);
        return row;
    }

    private static RiskAssessment toAssessmentEntity(AuditRiskAssessDO row) {
        RiskAssessment entity = new RiskAssessment();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }
}