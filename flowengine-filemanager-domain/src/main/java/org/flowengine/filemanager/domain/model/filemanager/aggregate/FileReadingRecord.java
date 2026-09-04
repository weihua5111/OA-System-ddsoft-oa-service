package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 文件阅读记录领域模型
 * 
 * 开发时间：2026-09-04
 * 职责：表示用户的文件阅读记录信息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileReadingRecord {
    
    private Long id;
    private Long fileId;
    private String fileName;
    private String fileType;
    private String userId;
    private String userName;
    private LocalDateTime readStartTime;
    private LocalDateTime readEndTime;
    private Integer readDuration;
    private String ipAddress;
    private String deviceType;
    private String readStatus;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
    
    public static final String STATUS_START = "1";
    public static final String STATUS_PAUSE = "2";
    public static final String STATUS_COMPLETE = "3";
    
    /**
     * 判断是否正在阅读
     */
    public boolean isReading() {
        return STATUS_START.equals(readStatus);
    }
    
    /**
     * 判断是否已完成阅读
     */
    public boolean isCompleted() {
        return STATUS_COMPLETE.equals(readStatus);
    }
    
    /**
     * 计算阅读时长（秒）
     */
    public int calculateDuration() {
        if (readStartTime == null || readEndTime == null) {
            return 0;
        }
        return (int) java.time.Duration.between(readStartTime, readEndTime).getSeconds();
    }
}