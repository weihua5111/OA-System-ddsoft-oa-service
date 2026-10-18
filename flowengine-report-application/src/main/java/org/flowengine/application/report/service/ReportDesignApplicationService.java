package org.flowengine.application.report.service;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.domain.model.report.entity.ReportDesign;
import org.flowengine.domain.model.report.valueobject.ReportStatusEnum;
import org.flowengine.domain.service.report.ReportDomainService;
import org.flowengine.domain.repository.report.ReportDesignRepository;
import org.flowengine.domain.repository.report.ReportCategoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.report.dto.ReportDesignRequestDTO;
import org.flowengine.application.report.dto.ReportDesignResponseDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 报表设计应用服务
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportDesignApplicationService {

    private final ReportDesignRepository reportDesignRepository;
    private final ReportCategoryRepository reportCategoryRepository;
    private final ReportDomainService reportDomainService;

    /**
     * 创建报表
     */
    @Transactional(rollbackFor = Exception.class)
    public ReportDesignResponseDTO createReport(ReportDesignRequestDTO request, Long createBy) {
        log.info("创建报表: name={}, categoryId={}", request.getReportName(), request.getCategoryId());

        ReportDesign reportDesign = toEntity(request);
        ReportDesign created = reportDomainService.createReport(reportDesign, createBy);

        return toResponseDTO(created);
    }

    /**
     * 更新报表
     */
    @Transactional(rollbackFor = Exception.class)
    public ReportDesignResponseDTO updateReport(ReportDesignRequestDTO request, Long updateBy) {
        log.info("更新报表: id={}, name={}", request.getReportId(), request.getReportName());

        // R2-F-12：写路径归属校验——仅报表创建人或管理员可修改（公开仅代表可读）
        ReportDesign existing = reportDesignRepository.findById(request.getReportId())
                .orElseThrow(() -> new IllegalArgumentException("报表不存在"));
        assertWritable(existing, updateBy);

        ReportDesign reportDesign = toEntity(request);
        reportDesign.setReportId(request.getReportId());
        ReportDesign updated = reportDomainService.updateReport(reportDesign, updateBy);

        return toResponseDTO(updated);
    }

    /**
     * 根据ID查询报表
     */
    public ReportDesignResponseDTO getById(Long reportId) {
        ReportDesign report = reportDesignRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("报表不存在"));
        return toResponseDTO(report);
    }

    /**
     * 根据编码查询报表
     */
    public ReportDesignResponseDTO getByCode(String reportCode) {
        ReportDesign report = reportDesignRepository.findByCode(reportCode)
                .orElseThrow(() -> new IllegalArgumentException("报表不存在"));
        return toResponseDTO(report);
    }

    /**
     * 分页查询报表列表
     */
    public List<ReportDesignResponseDTO> queryByPage(int page, int pageSize, Long categoryId, String keyword) {
        List<ReportDesign> reports = reportDesignRepository.findByPage(page, pageSize, categoryId, keyword);
        return reports.stream().map(this::toResponseDTO).collect(Collectors.toList());
    }

    /**
     * 查询用户创建的报表
     */
    public List<ReportDesignResponseDTO> queryByCreateBy(Long createBy) {
        List<ReportDesign> reports = reportDesignRepository.findByCreateBy(createBy);
        return reports.stream().map(this::toResponseDTO).collect(Collectors.toList());
    }

    /**
     * 查询公开报表列表
     */
    public List<ReportDesignResponseDTO> queryPublicReports(int page, int pageSize) {
        List<ReportDesign> reports = reportDesignRepository.findPublicReports(page, pageSize);
        return reports.stream().map(this::toResponseDTO).collect(Collectors.toList());
    }

    /**
     * 发布报表
     */
    @Transactional(rollbackFor = Exception.class)
    public ReportDesignResponseDTO publishReport(Long reportId, Long publishBy) {
        log.info("发布报表: id={}", reportId);
        // R2-F-12：仅创建人或管理员可发布
        ReportDesign report = reportDesignRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("报表不存在"));
        assertWritable(report, publishBy);
        ReportDesign published = reportDomainService.publishReport(reportId, publishBy);
        return toResponseDTO(published);
    }

    /**
     * 归档报表
     */
    @Transactional(rollbackFor = Exception.class)
    public ReportDesignResponseDTO archiveReport(Long reportId, Long archiveBy) {
        log.info("归档报表: id={}", reportId);
        // R2-F-12：仅创建人或管理员可归档
        ReportDesign report = reportDesignRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("报表不存在"));
        assertWritable(report, archiveBy);
        ReportDesign archived = reportDomainService.archiveReport(reportId, archiveBy);
        return toResponseDTO(archived);
    }

    /**
     * 删除报表
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteReport(Long reportId, Long currentUserId) {
        log.info("删除报表: id={}", reportId);
        // R2-F-12：仅创建人或管理员可删除
        ReportDesign report = reportDesignRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("报表不存在"));
        assertWritable(report, currentUserId);
        return reportDomainService.deleteReport(reportId);
    }

    /**
     * 批量删除报表
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteReports(List<Long> reportIds, Long currentUserId) {
        log.info("批量删除报表: ids={}", reportIds);
        // R2-F-12：逐条归属校验，仅创建人或管理员可删除自己的报表
        for (Long reportId : reportIds) {
            ReportDesign report = reportDesignRepository.findById(reportId)
                    .orElseThrow(() -> new IllegalArgumentException("报表不存在: " + reportId));
            assertWritable(report, currentUserId);
        }
        return reportDesignRepository.deleteByIds(reportIds);
    }

    /**
     * 复制报表
     */
    @Transactional(rollbackFor = Exception.class)
    public ReportDesignResponseDTO copyReport(Long sourceReportId, String newName, Long createBy) {
        log.info("复制报表: sourceId={}, newName={}", sourceReportId, newName);
        ReportDesign copied = reportDomainService.copyReport(sourceReportId, newName, createBy);
        return toResponseDTO(copied);
    }

    /**
     * 访问报表
     */
    public void accessReport(Long reportId) {
        reportDomainService.accessReport(reportId);
    }

    /**
     * 检查报表名称是否存在
     */
    public boolean existsByName(String reportName, Long excludeId) {
        return reportDesignRepository.existsByName(reportName, excludeId);
    }

    /**
     * 检查报表编码是否存在
     */
    public boolean existsByCode(String reportCode, Long excludeId) {
        return reportDesignRepository.existsByCode(reportCode, excludeId);
    }

    /**
     * 检查用户是否有权限访问报表
     */
    public boolean hasAccessPermission(Long reportId, Long userId, boolean isAdmin) {
        return reportDomainService.hasAccessPermission(reportId, userId, isAdmin);
    }

    /**
     * R2-F-12：报表写路径归属校验——创建人本人或管理员放行，否则拒绝（公开报表仅代表可读，不授予写权限）
     */
    private void assertWritable(ReportDesign report, Long currentUserId) {
        if (LoginHelper.isAdmin()) {
            return;
        }
        if (currentUserId != null && currentUserId.equals(report.getCreateBy())) {
            return;
        }
        throw new IllegalArgumentException("无权操作该报表");
    }

    /**
     * DTO 转实体
     */
    private ReportDesign toEntity(ReportDesignRequestDTO dto) {
        return ReportDesign.builder()
                .reportName(dto.getReportName())
                .reportCode(dto.getReportCode())
                .categoryId(dto.getCategoryId())
                .reportType(dto.getReportType())
                .description(dto.getDescription())
                .content(dto.getContent())
                .templatePath(dto.getTemplatePath())
                .datasourceId(dto.getDatasourceId())
                .datasourceType(dto.getDatasourceType())
                .datasourceConfig(dto.getDatasourceConfig())
                .coverImage(dto.getCoverImage())
                .isPublic(dto.getIsPublic())
                .permissionConfig(dto.getPermissionConfig())
                .designerVersion(dto.getDesignerVersion())
                .extendConfig(dto.getExtendConfig())
                .sortOrder(dto.getSortOrder())
                .status(ReportStatusEnum.DRAFT.getCode())
                .viewCount(0L)
                .delFlag(false)
                .createTime(LocalDateTime.now())
                .build();
    }

    /**
     * 实体转DTO
     */
    private ReportDesignResponseDTO toResponseDTO(ReportDesign entity) {
        ReportDesignResponseDTO dto = new ReportDesignResponseDTO();
        dto.setReportId(entity.getReportId());
        dto.setReportName(entity.getReportName());
        dto.setReportCode(entity.getReportCode());
        dto.setCategoryId(entity.getCategoryId());
        dto.setReportType(entity.getReportType());
        dto.setDescription(entity.getDescription());
        dto.setContent(entity.getContent());
        dto.setTemplatePath(entity.getTemplatePath());
        dto.setDatasourceId(entity.getDatasourceId());
        dto.setDatasourceType(entity.getDatasourceType());
        dto.setCoverImage(entity.getCoverImage());
        dto.setStatus(entity.getStatus());
        dto.setIsPublic(entity.getIsPublic());
        dto.setViewCount(entity.getViewCount());
        dto.setLastViewTime(entity.getLastViewTime());
        dto.setDesignerVersion(entity.getDesignerVersion());
        dto.setSortOrder(entity.getSortOrder());
        dto.setCreateBy(entity.getCreateBy());
        dto.setCreateTime(entity.getCreateTime());
        dto.setUpdateBy(entity.getUpdateBy());
        dto.setUpdateTime(entity.getUpdateTime());

        // 设置类型描述
        if (entity.getReportType() != null) {
            dto.setReportTypeDesc(getReportTypeDesc(entity.getReportType()));
        }
        // 设置状态描述
        if (entity.getStatus() != null) {
            dto.setStatusDesc(getReportStatusDesc(entity.getStatus()));
        }

        return dto;
    }

    private String getReportTypeDesc(String type) {
        return switch (type) {
            case "TABLE" -> "表格报表";
            case "CHART" -> "图表报表";
            case "MIXED" -> "混合报表";
            default -> type;
        };
    }

    private String getReportStatusDesc(String status) {
        return switch (status) {
            case "DRAFT" -> "草稿";
            case "PUBLISHED" -> "已发布";
            case "ARCHIVED" -> "已归档";
            default -> status;
        };
    }
}