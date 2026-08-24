package org.flowengine.community.application.knowledge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 知识栏目 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record KnowledgeColumnDTO(
        Long id,

        String parentId,

        @NotBlank(message = "模块ID不能为空")
        String moduleId,

        @NotBlank(message = "栏目名称不能为空")
        @Size(max = 64, message = "栏目名称不能超过64个字符")
        String name,

        @NotNull(message = "排序号不能为空")
        @Positive(message = "排序号必须为正数")
        Integer sort,

        String managerAuth,

        Integer backgroundType,

        String backgroundColor,

        String backgroundImage,

        @Size(max = 500, message = "简介不能超过500个字符")
        String description,

        String logo,

        String application,

        String title,

        String fontSize,

        String fontColor,

        Integer visibility,

        String createBy,

        LocalDateTime createTime,

        String updateBy,

        LocalDateTime updateTime,

        List<KnowledgeColumnUserDTO> userList
) {

    /**
     * 可见性枚举
     */
    public static final class Visibility {
        public static final int PUBLIC = 0;    // 公开
        public static final int PRIVATE = 1;   // 私有
        public static final int SPECIFIED = 2; // 指定用户
    }

    /**
     * 权限类型枚举
     */
    public static final class AuthType {
        public static final int PUBLISH = 1;    // 可发布
        public static final int VIEW = 2;       // 可查看
        public static final int ADMIN = 3;      // 管理员
        public static final int APPROVER = 4;   // 审批人员
    }
}
