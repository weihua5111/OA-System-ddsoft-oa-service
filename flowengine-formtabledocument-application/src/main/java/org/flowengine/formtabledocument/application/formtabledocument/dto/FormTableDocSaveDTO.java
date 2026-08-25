package org.flowengine.formtabledocument.application.formtabledocument.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

/**
 * 表格文档保存 DTO
 */
@Data
@Schema(description = "表格文档保存DTO")
public class FormTableDocSaveDTO {

    @Schema(description = "文档ID（null表示新建）")
    private Long docId;

    @NotBlank(message = "文档名称不能为空")
    @Schema(description = "文档名称")
    private String docName;

    @Schema(description = "文档类型")
    private String docType;

    @Schema(description = "用户权限列表")
    private List<FormTableUserPermissionDTO> permissions;
}
