package org.flowengine.meeting.domain.model.meeting.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会议域审计字段基类。
 * 抽取原因：10 张表共有同一套审计列，逐实体重复会放大改动面。
 */
@Data
public abstract class MeetingBaseEntity {

    private Long id;
    private String tenantId;
    private String delFlag;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
