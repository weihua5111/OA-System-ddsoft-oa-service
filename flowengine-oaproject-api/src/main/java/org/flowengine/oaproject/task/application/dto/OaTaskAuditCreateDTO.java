package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * 任务提交审计创建入参（B-P1-02）
 *
 * @param taskId          任务ID
 * @param submitNote      提交说明(交付说明)
 * @param deliverableList 交付物清单（必填交付物名称）
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskAuditCreateDTO(
        @NotNull Long taskId,
        @NotEmpty String submitNote,
        java.util.List<String> deliverableList
) {
}