package org.flowengine.community.application.knowledge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 知识栏目用户权限 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record KnowledgeColumnUserDTO(
        Long id,

        @NotBlank(message = "栏目ID不能为空")
        String columnId,

        @NotBlank(message = "用户ID不能为空")
        String userId,

        String userName,

        @NotNull(message = "权限类型不能为空")
        Integer type,

        String typeName
) {

    /**
     * 权限类型枚举
     */
    public static final class Type {
        public static final int PUBLISH = 1;    // 可发布
        public static final int VIEW = 2;        // 可查看
        public static final int ADMIN = 3;       // 管理员
        public static final int APPROVER = 4;    // 审批人员
    }
}
