package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * ct_notify 领域实体（ct 重构 T0-07）
 */
@Data
public class Notify {

    private Long id;
    private Long userId;
    private String channel;
    private Integer level;
    private String bizType;
    private Long bizId;
    private String title;
    private String content;
    private String mergeKey;
    private Integer readFlag;
    private LocalDateTime readTime;
    private LocalDateTime createTime;
    private String tenantId;
}
