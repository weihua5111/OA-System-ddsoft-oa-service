package org.flowengine.community.application.knowledge.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 知识栏目权限请求
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "知识栏目权限请求")
public class KnowledgeColumnPermissionRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "栏目ID不能为空")
    @Schema(description = "栏目ID")
    private Long columnId;

    @Schema(description = "可见角色列表")
    private List<String> visibleRoles;

    @Schema(description = "可编辑角色列表")
    private List<String> editableRoles;

    @Schema(description = "可删除角色列表")
    private List<String> deletableRoles;

    @Schema(description = "可管理角色列表（包含所有权限）")
    private List<String> manageableRoles;

    @Schema(description = "用户权限列表")
    private List<UserPermissionDTO> users;

    /**
     * 获取用户列表（record风格的访问器）
     */
    public List<UserPermissionDTO> users() {
        return users;
    }

    public KnowledgeColumnPermissionRequest(Long columnId, List<UserPermissionDTO> users) {
        this.columnId = columnId;
        this.users = users;
    }
}
