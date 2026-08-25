package org.flowengine.oaproject.task.application.dto;

/**
 * 自定义报表定义保存入参（B-P4-01）
 *
 * @param id          报表ID（空=新增）
 * @param name        报表名称
 * @param configJson  报表配置JSON
 * @param scope       作用域 all/my/dept/project
 * @param projectId   关联项目（scope=project）
 * @param scheduleCron 订阅调度cron（空=不订阅）
 * @param enabled     是否启用 1/0
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskReportDefDTO(
        Long id,
        String name,
        String configJson,
        String scope,
        Long projectId,
        String scheduleCron,
        Integer enabled
) {
}