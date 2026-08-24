package org.flowengine.workflow.application.workflow.dto;

import lombok.Data;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 操作日志查询DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class OperateLogQueryDTO {

    private static final DateTimeFormatter DATETIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 流程实例ID */
    private String instId;

    /** 步骤ID */
    private String stepId;

    /** 任务ID */
    private String taskId;

    /** 操作人ID */
    private String operator;

    /** 操作类型 */
    private String operateType;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 开始时间（字符串格式，用于兼容旧接口） */
    private String startTimeStr;

    /** 结束时间（字符串格式，用于兼容旧接口） */
    private String endTimeStr;

    /** 页码 */
    private int pageNum = 1;

    /** 每页数量 */
    private int pageSize = 20;

    /**
     * 获取开始时间（优先使用字符串格式）
     */
    public LocalDateTime getStartTime() {
        if (startTime != null) {
            return startTime;
        }
        if (startTimeStr != null && !startTimeStr.isBlank()) {
            return parseDateTime(startTimeStr);
        }
        return null;
    }

    /**
     * 获取结束时间（优先使用字符串格式）
     */
    public LocalDateTime getEndTime() {
        if (endTime != null) {
            return endTime;
        }
        if (endTimeStr != null && !endTimeStr.isBlank()) {
            return parseDateTime(endTimeStr);
        }
        return null;
    }

    /**
     * 解析日期时间字符串
     */
    private LocalDateTime parseDateTime(String dateTimeStr) {
        if (dateTimeStr == null || dateTimeStr.isBlank()) {
            return null;
        }
        try {
            // 尝试完整格式
            return LocalDateTime.parse(dateTimeStr, DATETIME_FORMATTER);
        } catch (Exception e) {
            try {
                // 尝试日期格式，添加默认时间
                return LocalDateTime.parse(dateTimeStr + " 00:00:00", DATETIME_FORMATTER);
            } catch (Exception ex) {
                return null;
            }
        }
    }
}
