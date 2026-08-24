package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;

/**
 * 自定义报表定义视图（B-P4-01）
 *
 * @param id               报表ID
 * @param name             报表名称
 * @param configJson       报表配置JSON
 * @param scope            作用域
 * @param projectId        关联项目
 * @param creatorId        创建人
 * @param scheduleCron     订阅调度cron
 * @param enabled          是否启用 1/0
 * @param lastGenerateTime 最近生成时间
 * @param createTime       创建时间
 * @param updateTime       更新时间
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskReportDefVO(
        Long id,
        String name,
        String configJson,
        String scope,
        Long projectId,
        Long creatorId,
        String scheduleCron,
        Integer enabled,
        LocalDateTime lastGenerateTime,
        LocalDateTime createTime,
        LocalDateTime updateTime
) {
}