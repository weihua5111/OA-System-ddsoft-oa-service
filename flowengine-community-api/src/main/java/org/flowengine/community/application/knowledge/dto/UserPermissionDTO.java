package org.flowengine.community.application.knowledge.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户权限 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "用户权限DTO")
public class UserPermissionDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "用户名")
    private String userName;

    @Schema(description = "权限类型: view-查看, edit-编辑, manage-管理")
    private String permissionType;

    @Schema(description = "是否有效")
    private Boolean isValid;
}
