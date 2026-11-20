package org.flowengine.oaproject.task.application.ct.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 20261116-chenweihua：任务更新命令（ct 重构 T0-05）
 * null 字段=不修改（patch 语义）；状态/负责人不在此改（走状态机/转派专用入口）。
 */
@Data
public class TaskUpdateCmd {

    private Long id;
    private String title;
    private String description;
    private Integer priority;
    private Long setId;
    private Long projectId;
    private LocalDateTime planStart;
    private LocalDateTime planEnd;
    private LocalDateTime dueDate;
    private BigDecimal estHours;
    private Integer weight;
    private String progressMode;
    private String customFields;
    private Integer sortOrder;
    /** 乐观锁版本（客户端携带读取时的版本） */
    private Integer version;
}