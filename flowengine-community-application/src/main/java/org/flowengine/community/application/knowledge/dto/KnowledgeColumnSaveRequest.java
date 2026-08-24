package org.flowengine.community.application.knowledge.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 知识栏目保存请求 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record KnowledgeColumnSaveRequest(
        Long id,

        String parentId,

        @NotNull(message = "模块ID不能为空")
        String moduleId,

        @NotNull(message = "栏目名称不能为空")
        String name,

        @NotNull(message = "排序号不能为空")
        Integer sort,

        String managerAuth,

        Integer backgroundType,

        String backgroundColor,

        String backgroundImage,

        String description,

        String logo,

        String application,

        String title,

        String fontSize,

        String fontColor,

        Integer visibility,

        List<KnowledgeColumnUserSaveRequest> users
) {
}
