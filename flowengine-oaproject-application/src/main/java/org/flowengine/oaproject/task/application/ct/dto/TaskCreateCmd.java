package org.flowengine.oaproject.task.application.ct.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 20261116-chenweihua：任务创建命令（ct 重构 T0-05）
 * 操作人/租户不由客户端传入，服务端登录态装配。
 */
@Data
public class TaskCreateCmd {

    private String title;
    private String description;
    private String typeCode;
    private Integer priority;
    private Long ownerId;
    private Long setId;
    private Long projectId;
    private Long parentId;
    private LocalDateTime planStart;
    private LocalDateTime planEnd;
    private LocalDateTime dueDate;
    private BigDecimal estHours;
    private Integer weight;
    private String progressMode;
    private String customFields;
    private List<Long> participantIds;
    private List<Long> ccIds;
    private List<Long> tagIds;
}