package org.flowengine.domain.service.report;

import org.flowengine.domain.model.report.entity.ReportDesign;
import org.flowengine.domain.model.report.entity.ReportCategory;
import org.flowengine.domain.model.report.entity.ReportDatasource;
import org.flowengine.domain.model.report.valueobject.ReportStatusEnum;
import org.flowengine.domain.repository.report.ReportDesignRepository;
import org.flowengine.domain.repository.report.ReportCategoryRepository;
import org.flowengine.domain.repository.report.ReportDatasourceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 报表领域服务
 * 处理报表相关的领域逻辑
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Slf4j
@RequiredArgsConstructor
public class ReportDomainService {

    private final ReportDesignRepository reportDesignRepository;
    private final ReportCategoryRepository reportCategoryRepository;
    private final ReportDatasourceRepository reportDatasourceRepository;

    /**
     * 创建报表
     *
     * @param reportDesign 报表实体
     * @param createBy 创建者ID
     * @return 创建后的报表
     */
    public ReportDesign createReport(ReportDesign reportDesign, Long createBy) {
        validateReportName(reportDesign.getReportName(), null);
        validateReportCode(reportDesign.getReportCode(), null);
        validateCategory(reportDesign.getCategoryId());

        reportDesign.setCreateBy(createBy);
        reportDesign.setCreateTime(LocalDateTime.now());
        reportDesign.setStatus(ReportStatusEnum.DRAFT.getCode());
        reportDesign.setViewCount(0L);
        reportDesign.setSortOrder(0);
        reportDesign.setDelFlag(false);
        reportDesign.setIsPublic(false);

        ReportDesign savedReport = reportDesignRepository.save(reportDesign);
        updateCategoryReportCount(reportDesign.getCategoryId());
        
        log.info("创建报表成功: id={}, name={}", savedReport.getReportId(), savedReport.getReportName());
        return savedReport;
    }

    /**
     * 更新报表
     *
     * @param reportDesign 报表实体
     * @param updateBy 更新者ID
     * @return 更新后的报表
     */
    public ReportDesign updateReport(ReportDesign reportDesign, Long updateBy) {
        ReportDesign existingReport = reportDesignRepository.findById(reportDesign.getReportId())
                .orElseThrow(() -> new IllegalArgumentException("报表不存在"));

        if (!existingReport.canEdit()) {
            throw new IllegalStateException("当前状态不允许编辑报表");
        }

        validateReportName(reportDesign.getReportName(), reportDesign.getReportId());
        validateReportCode(reportDesign.getReportCode(), reportDesign.getReportId());

        Long oldCategoryId = existingReport.getCategoryId();
        Long newCategoryId = reportDesign.getCategoryId();

        reportDesign.setUpdateBy(updateBy);
        reportDesign.setUpdateTime(LocalDateTime.now());

        ReportDesign updatedReport = reportDesignRepository.update(reportDesign);

        if (!oldCategoryId.equals(newCategoryId)) {
            updateCategoryReportCount(oldCategoryId);
            updateCategoryReportCount(newCategoryId);
        }

        log.info("更新报表成功: id={}, name={}", updatedReport.getReportId(), updatedReport.getReportName());
        return updatedReport;
    }

    /**
     * 发布报表
     *
     * @param reportId 报表ID
     * @param publishBy 发布者ID
     * @return 发布后的报表
     */
    public ReportDesign publishReport(Long reportId, Long publishBy) {
        ReportDesign report = reportDesignRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("报表不存在"));

        if (!ReportStatusEnum.DRAFT.getCode().equals(report.getStatus())) {
            throw new IllegalStateException("只有草稿状态的报表可以发布");
        }

        if (report.getContent() == null || report.getContent().isEmpty()) {
            throw new IllegalStateException("报表内容不能为空");
        }

        report.setStatus(ReportStatusEnum.PUBLISHED.getCode());
        report.setUpdateBy(publishBy);
        report.setUpdateTime(LocalDateTime.now());

        ReportDesign publishedReport = reportDesignRepository.update(report);
        log.info("发布报表成功: id={}, name={}", publishedReport.getReportId(), publishedReport.getReportName());
        
        return publishedReport;
    }

    /**
     * 归档报表
     *
     * @param reportId 报表ID
     * @param archiveBy 归档者ID
     * @return 归档后的报表
     */
    public ReportDesign archiveReport(Long reportId, Long archiveBy) {
        ReportDesign report = reportDesignRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("报表不存在"));

        if (!ReportStatusEnum.PUBLISHED.getCode().equals(report.getStatus())) {
            throw new IllegalStateException("只有已发布的报表可以归档");
        }

        report.setStatus(ReportStatusEnum.ARCHIVED.getCode());
        report.setUpdateBy(archiveBy);
        report.setUpdateTime(LocalDateTime.now());

        ReportDesign archivedReport = reportDesignRepository.update(report);
        log.info("归档报表成功: id={}, name={}", archivedReport.getReportId(), archivedReport.getReportName());
        
        return archivedReport;
    }

    /**
     * 删除报表
     *
     * @param reportId 报表ID
     * @return 是否删除成功
     */
    public boolean deleteReport(Long reportId) {
        ReportDesign report = reportDesignRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("报表不存在"));

        boolean deleted = reportDesignRepository.deleteById(reportId);
        if (deleted) {
            updateCategoryReportCount(report.getCategoryId());
            log.info("删除报表成功: id={}", reportId);
        }
        
        return deleted;
    }

    /**
     * 复制报表
     *
     * @param sourceReportId 源报表ID
     * @param newName 新报表名称
     * @param createBy 创建者ID
     * @return 复制后的报表
     */
    public ReportDesign copyReport(Long sourceReportId, String newName, Long createBy) {
        ReportDesign sourceReport = reportDesignRepository.findById(sourceReportId)
                .orElseThrow(() -> new IllegalArgumentException("源报表不存在"));

        validateReportName(newName, null);

        ReportDesign newReport = ReportDesign.builder()
                .reportName(newName)
                .reportCode(generateReportCode(newName))
                .categoryId(sourceReport.getCategoryId())
                .reportType(sourceReport.getReportType())
                .description(sourceReport.getDescription())
                .content(sourceReport.getContent())
                .templatePath(sourceReport.getTemplatePath())
                .datasourceId(sourceReport.getDatasourceId())
                .datasourceType(sourceReport.getDatasourceType())
                .datasourceConfig(sourceReport.getDatasourceConfig())
                .coverImage(sourceReport.getCoverImage())
                .status(ReportStatusEnum.DRAFT.getCode())
                .isPublic(false)
                .viewCount(0L)
                .sortOrder(0)
                .createBy(createBy)
                .createTime(LocalDateTime.now())
                .delFlag(false)
                .tenantId(sourceReport.getTenantId())
                .build();

        ReportDesign copiedReport = reportDesignRepository.save(newReport);
        updateCategoryReportCount(sourceReport.getCategoryId());
        
        log.info("复制报表成功: sourceId={}, newId={}, name={}", sourceReportId, copiedReport.getReportId(), newName);
        return copiedReport;
    }

    /**
     * 访问报表（增加访问次数）
     *
     * @param reportId 报表ID
     */
    public void accessReport(Long reportId) {
        reportDesignRepository.incrementViewCount(reportId);
        ReportDesign report = reportDesignRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("报表不存在"));
        report.setLastViewTime(LocalDateTime.now());
        reportDesignRepository.update(report);
    }

    /**
     * 验证报表名称
     */
    private void validateReportName(String reportName, Long excludeId) {
        if (reportName == null || reportName.trim().isEmpty()) {
            throw new IllegalArgumentException("报表名称不能为空");
        }
        if (reportDesignRepository.existsByName(reportName.trim(), excludeId)) {
            throw new IllegalArgumentException("报表名称已存在");
        }
    }

    /**
     * 验证报表编码
     */
    private void validateReportCode(String reportCode, Long excludeId) {
        if (reportCode == null || reportCode.trim().isEmpty()) {
            throw new IllegalArgumentException("报表编码不能为空");
        }
        if (reportDesignRepository.existsByCode(reportCode.trim(), excludeId)) {
            throw new IllegalArgumentException("报表编码已存在");
        }
    }

    /**
     * 验证分类
     */
    private void validateCategory(Long categoryId) {
        reportCategoryRepository.findById(categoryId)
                .orElseThrow(() -> new IllegalArgumentException("报表分类不存在"));
    }

    /**
     * 生成报表编码
     */
    private String generateReportCode(String reportName) {
        return "RPT_" + System.currentTimeMillis();
    }

    /**
     * 更新分类下的报表数量
     */
    private void updateCategoryReportCount(Long categoryId) {
        long count = reportDesignRepository.countByCategoryId(categoryId);
        reportCategoryRepository.updateReportCount(categoryId, (int) count);
    }

    /**
     * 查询用户可访问的报表
     *
     * @param userId 用户ID
     * @param isAdmin 是否为管理员
     * @param page 页码
     * @param pageSize 每页数量
     * @return 报表列表
     */
    public List<ReportDesign> queryAccessibleReports(Long userId, boolean isAdmin, int page, int pageSize) {
        if (isAdmin) {
            return reportDesignRepository.findByPage(page, pageSize, null, null);
        }
        return reportDesignRepository.findByPage(page, pageSize, null, null);
    }

    /**
     * 检查用户是否有权限访问报表
     *
     * @param reportId 报表ID
     * @param userId 用户ID
     * @param isAdmin 是否为管理员
     * @return 是否有权限
     */
    public boolean hasAccessPermission(Long reportId, Long userId, boolean isAdmin) {
        ReportDesign report = reportDesignRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("报表不存在"));

        if (isAdmin) {
            return true;
        }

        if (Boolean.TRUE.equals(report.getIsPublic())) {
            return true;
        }

        return report.getCreateBy().equals(userId);
    }
}