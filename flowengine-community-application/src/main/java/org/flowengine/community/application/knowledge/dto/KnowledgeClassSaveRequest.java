package org.flowengine.community.application.knowledge.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 知识分类保存请求 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record KnowledgeClassSaveRequest(
        Long id,

        @NotNull(message = "模块ID不能为空")
        String moduleId,

        @NotNull(message = "栏目ID不能为空")
        String columnId,

        @NotNull(message = "分类名称不能为空")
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

        List<KnowledgeColumnUserSaveRequest> users
) {
}
