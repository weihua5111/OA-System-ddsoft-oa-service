package org.flowengine.community.application.knowledge.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 知识栏目用户权限保存请求 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record KnowledgeColumnUserSaveRequest(
        String userId,

        String userName,

        @NotNull(message = "权限类型不能为空")
        Integer type
) {
}
