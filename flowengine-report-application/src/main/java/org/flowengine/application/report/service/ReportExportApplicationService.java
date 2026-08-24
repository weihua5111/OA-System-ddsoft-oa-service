package org.flowengine.application.report.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.report.entity.ReportExportRecord;
import org.flowengine.domain.repository.report.ReportDesignRepository;
import org.flowengine.application.report.dto.ReportExportRequestDTO;
import org.flowengine.application.report.dto.ReportExportResponseDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 报表导出应用服务
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportExportApplicationService {

    private final ReportDesignRepository reportDesignRepository;

    // 模拟导出记录存储（生产环境应使用数据库）
    private final ConcurrentHashMap<Long, ReportExportRecord> exportRecordStore = new ConcurrentHashMap<>();
    private final AtomicLong exportIdGenerator = new AtomicLong(1);

    /**
     * 创建导出任务
     */
    @Transactional(rollbackFor = Exception.class)
    public ReportExportResponseDTO createExportTask(ReportExportRequestDTO request, Long userId, String userName) {
        log.info("创建导出任务: reportId={}, format={}, user={}", request.getReportId(), request.getExportFormat(), userName);

        // 验证报表是否存在
        reportDesignRepository.findById(request.getReportId())
                .orElseThrow(() -> new IllegalArgumentException("报表不存在"));

        ReportExportRecord record = ReportExportRecord.builder()
                .exportId(exportIdGenerator.getAndIncrement())
                .reportId(request.getReportId())
                .exportFormat(request.getExportFormat())
                .exportParams(request.getExportParams())
                .fileName(request.getFileName())
                .exportStatus("PENDING")
                .userId(userId)
                .userName(userName)
                .createTime(LocalDateTime.now())
                .delFlag(false)
                .build();

        exportRecordStore.put(record.getExportId(), record);

        return toResponseDTO(record);
    }

    /**
     * 查询导出状态
     */
    public ReportExportResponseDTO getExportStatus(Long exportId) {
        ReportExportRecord record = exportRecordStore.get(exportId);
        if (record == null) {
            throw new IllegalArgumentException("导出记录不存在");
        }
        return toResponseDTO(record);
    }

    /**
     * 更新导出状态
     */
    public void updateExportStatus(Long exportId, String status, String filePath, Long fileSize, String errorMessage) {
        ReportExportRecord record = exportRecordStore.get(exportId);
        if (record != null) {
            record.setExportStatus(status);
            record.setFilePath(filePath);
            record.setFileSize(fileSize);
            record.setErrorMessage(errorMessage);
            if ("SUCCESS".equals(status) || "FAILED".equals(status)) {
                record.setFinishTime(LocalDateTime.now());
                if (record.getCreateTime() != null && record.getFinishTime() != null) {
                    record.setDuration(
                        java.time.Duration.between(record.getCreateTime(), record.getFinishTime()).toMillis()
                    );
                }
            }
            exportRecordStore.put(exportId, record);
        }
    }

    /**
     * 模拟执行导出
     */
    public void executeExport(Long exportId) {
        ReportExportRecord record = exportRecordStore.get(exportId);
        if (record == null) {
            return;
        }

        try {
            record.setExportStatus("PROCESSING");
            exportRecordStore.put(exportId, record);

            // 模拟导出处理
            Thread.sleep(1000);

            // 生成模拟文件路径
            String filePath = "/exports/" + record.getReportId() + "/" + record.getExportId() + getFileExtension(record.getExportFormat());
            long fileSize = 1024L * 1024; // 模拟1MB

            updateExportStatus(exportId, "SUCCESS", filePath, fileSize, null);
            log.info("导出完成: exportId={}, filePath={}", exportId, filePath);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            updateExportStatus(exportId, "FAILED", null, null, "导出被中断");
        } catch (Exception e) {
            log.error("导出失败: exportId={}", exportId, e);
            updateExportStatus(exportId, "FAILED", null, null, e.getMessage());
        }
    }

    /**
     * 获取导出文件下载URL
     */
    public String getDownloadUrl(Long exportId) {
        ReportExportRecord record = exportRecordStore.get(exportId);
        if (record == null || !"SUCCESS".equals(record.getExportStatus())) {
            return null;
        }
        return "/api/report/export/download/" + exportId;
    }

    /**
     * 获取文件扩展名
     */
    private String getFileExtension(String format) {
        return switch (format) {
            case "PDF" -> ".pdf";
            case "EXCEL" -> ".xlsx";
            case "WORD" -> ".docx";
            case "HTML" -> ".html";
            default -> "";
        };
    }

    /**
     * 实体转DTO
     */
    private ReportExportResponseDTO toResponseDTO(ReportExportRecord entity) {
        ReportExportResponseDTO dto = new ReportExportResponseDTO();
        dto.setExportId(entity.getExportId());
        dto.setReportId(entity.getReportId());
        dto.setReportName(entity.getReportName());
        dto.setExportFormat(entity.getExportFormat());
        dto.setFileName(entity.getFileName());
        dto.setFileSize(entity.getFileSize() != null ? entity.getFileSizeDesc() : "0 B");
        dto.setExportStatus(entity.getExportStatus());
        dto.setDuration(entity.getDuration());
        dto.setCreateTime(entity.getCreateTime() != null ? entity.getCreateTime().toString() : null);

        // 设置状态描述
        dto.setStatusDesc(getStatusDesc(entity.getExportStatus()));

        // 设置下载URL
        if ("SUCCESS".equals(entity.getExportStatus()) && entity.getFilePath() != null) {
            dto.setDownloadUrl(getDownloadUrl(entity.getExportId()));
        }

        return dto;
    }

    private String getStatusDesc(String status) {
        return switch (status) {
            case "PENDING" -> "等待中";
            case "PROCESSING" -> "处理中";
            case "SUCCESS" -> "已完成";
            case "FAILED" -> "失败";
            default -> status;
        };
    }
}