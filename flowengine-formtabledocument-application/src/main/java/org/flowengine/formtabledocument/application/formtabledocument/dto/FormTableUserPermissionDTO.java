package org.flowengine.formtabledocument.application.formtabledocument.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 表格文档用户权限 DTO
 */
@Data
@Schema(description = "用户权限DTO")
public class FormTableUserPermissionDTO {

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "编辑权限（1-有权限）")
    private String editPermission;

    @Schema(description = "只读权限（1-有权限）")
    private String readPermission;
}
