package org.flowengine.domain.model.report.entity;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import java.time.LocalDateTime;

/**
 * 报表导出记录实体
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReportExportRecord {

    private Long exportId;

    private Long reportId;

    private String reportName;

    private String exportFormat;

    private String filePath;

    private String fileName;

    private Long fileSize;

    private String exportParams;

    private String exportStatus;

    private String errorMessage;

    private Long duration;

    private Long userId;

    private String userName;

    private String ipAddress;

    private String userAgent;

    private LocalDateTime createTime;

    private LocalDateTime finishTime;

    private Boolean delFlag;

    public boolean isSuccess() {
        return "SUCCESS".equals(exportStatus);
    }

    public boolean isFailed() {
        return "FAILED".equals(exportStatus);
    }

    public String getFileSizeDesc() {
        if (fileSize == null) {
            return "0 B";
        }
        if (fileSize < 1024) {
            return fileSize + " B";
        }
        if (fileSize < 1024 * 1024) {
            return String.format("%.2f KB", fileSize / 1024.0);
        }
        return String.format("%.2f MB", fileSize / (1024.0 * 1024.0));
    }
}