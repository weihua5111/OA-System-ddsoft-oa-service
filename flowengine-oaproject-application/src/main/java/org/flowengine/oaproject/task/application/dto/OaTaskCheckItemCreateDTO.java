package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 检查事项创建/更新入参
 *
 * <p>20261023-chenweihua：新增 subTaskId（关联直接子任务）与检查周期字段。
 * subTaskId 不加 @NotNull 是因为本 DTO 同时被 update/reorder 复用（它们只读 content），
 * 由 addCheckItem 在服务层做必填 + 父子关系校验，返回可读的业务错误而不是 400。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskCheckItemCreateDTO(
        @NotNull Long taskId,
        @NotBlank String content,
        /** 关联的直接子任务 id，新建时必填 */
        Long subTaskId,
        /** 检查周期 ONCE/DAILY/WEEKLY/BIWEEKLY/MONTHLY，为空默认 WEEKLY */
        String checkCycle,
        /** 首次/下次检查日期 yyyy-MM-dd */
        String nextCheckDate,
        /** 事项截止日期 yyyy-MM-dd */
        String dueDate,
        /** 责任人 id */
        Long assigneeId
) {
}
