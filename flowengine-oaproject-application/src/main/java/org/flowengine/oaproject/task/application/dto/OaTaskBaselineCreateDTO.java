package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 保存基线入参（B-P2-05）
 *
 * @param name      基线名称（版本名）
 * @param projectId 关联项目（可空=全局范围）
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskBaselineCreateDTO(
        @NotBlank(message = "基线名称不能为空") String name,
        Long projectId
) {
}