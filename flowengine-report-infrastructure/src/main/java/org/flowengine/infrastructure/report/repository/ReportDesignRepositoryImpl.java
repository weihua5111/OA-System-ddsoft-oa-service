package org.flowengine.infrastructure.report.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.report.entity.ReportDesign;
import org.flowengine.domain.repository.report.ReportDesignRepository;
import org.flowengine.infrastructure.report.persistence.converter.ReportDesignConverter;
import org.flowengine.infrastructure.report.persistence.mapper.ReportDesignMapper;
import org.flowengine.infrastructure.report.persistence.po.ReportDesignPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 报表设计仓储实现
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ReportDesignRepositoryImpl implements ReportDesignRepository {

    private final ReportDesignMapper reportDesignMapper;
    private final ReportDesignConverter converter;

    @Override
    public Optional<ReportDesign> findById(Long reportId) {
        ReportDesignPO po = reportDesignMapper.selectById(reportId);
        return Optional.ofNullable(po).map(converter::toDomain);
    }

    @Override
    public Optional<ReportDesign> findByCode(String reportCode) {
        ReportDesignPO po = reportDesignMapper.selectByCode(reportCode);
        return Optional.ofNullable(po).map(converter::toDomain);
    }

    @Override
    public Optional<ReportDesign> findByName(String reportName) {
        ReportDesignPO po = reportDesignMapper.selectByName(reportName);
        return Optional.ofNullable(po).map(converter::toDomain);
    }

    @Override
    public List<ReportDesign> findByCategoryId(Long categoryId) {
        IPage<ReportDesignPO> page = reportDesignMapper.selectByPage(
                new Page<>(1, 1000), categoryId, null, null);
        return converter.toDomainList(page.getRecords());
    }

    @Override
    public List<ReportDesign> findByCreateBy(Long createBy) {
        IPage<ReportDesignPO> page = reportDesignMapper.selectByCreateBy(
                new Page<>(1, 1000), createBy);
        return converter.toDomainList(page.getRecords());
    }

    @Override
    public List<ReportDesign> findAll() {
        List<ReportDesignPO> poList = reportDesignMapper.selectList(null);
        return converter.toDomainList(poList);
    }

    @Override
    public List<ReportDesign> findByPage(int page, int pageSize, Long categoryId, String keyword) {
        IPage<ReportDesignPO> pageResult = reportDesignMapper.selectByPage(
                new Page<>(page, pageSize), categoryId, keyword, null);
        return converter.toDomainList(pageResult.getRecords());
    }

    @Override
    public long countByCategoryId(Long categoryId) {
        return reportDesignMapper.countByCategoryId(categoryId);
    }

    @Override
    public ReportDesign save(ReportDesign reportDesign) {
        ReportDesignPO po = converter.toPO(reportDesign);
        reportDesignMapper.insert(po);
        log.debug("保存报表成功: id={}", po.getReportId());
        return converter.toDomain(po);
    }

    @Override
    public List<ReportDesign> saveAll(List<ReportDesign> reportDesigns) {
        for (ReportDesign reportDesign : reportDesigns) {
            ReportDesignPO po = converter.toPO(reportDesign);
            reportDesignMapper.insert(po);
        }
        return reportDesigns;
    }

    @Override
    public ReportDesign update(ReportDesign reportDesign) {
        ReportDesignPO po = converter.toPO(reportDesign);
        reportDesignMapper.updateById(po);
        log.debug("更新报表成功: id={}", po.getReportId());
        return converter.toDomain(po);
    }

    @Override
    public boolean deleteById(Long reportId) {
        int rows = reportDesignMapper.deleteById(reportId);
        log.debug("删除报表: id={}, rows={}", reportId, rows);
        return rows > 0;
    }

    @Override
    public int deleteByIds(List<Long> reportIds) {
        int rows = reportDesignMapper.deleteBatchIds(reportIds);
        log.debug("批量删除报表: ids={}, rows={}", reportIds, rows);
        return rows;
    }

    @Override
    public boolean existsByName(String reportName, Long excludeId) {
        int count = reportDesignMapper.existsByName(reportName, excludeId);
        return count > 0;
    }

    @Override
    public boolean existsByCode(String reportCode, Long excludeId) {
        int count = reportDesignMapper.existsByCode(reportCode, excludeId);
        return count > 0;
    }

    @Override
    public void incrementViewCount(Long reportId) {
        ReportDesignPO po = reportDesignMapper.selectById(reportId);
        if (po != null) {
            po.setViewCount(po.getViewCount() == null ? 1L : po.getViewCount() + 1);
            reportDesignMapper.updateById(po);
        }
    }

    @Override
    public List<ReportDesign> findPublicReports(int page, int pageSize) {
        IPage<ReportDesignPO> pageResult = reportDesignMapper.selectPublicReports(
                new Page<>(page, pageSize));
        return converter.toDomainList(pageResult.getRecords());
    }
}