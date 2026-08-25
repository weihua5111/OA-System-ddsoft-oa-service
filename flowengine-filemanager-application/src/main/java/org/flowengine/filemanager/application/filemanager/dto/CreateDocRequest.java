package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 20260428-创建Office文档请求DTO
 */
@Data
@Schema(description = "创建Office文档请求")
public class CreateDocRequest {

    @Schema(description = "文件名(不含后缀)", example = "新建文档")
    @NotBlank(message = "文件名不能为空")
    private String fileName;

    @Schema(description = "父目录ID")
    private Long parentId;

    @Schema(description = "文件类型: docx/xlsx/pptx/txt", example = "docx")
    @NotBlank(message = "文件类型不能为空")
    @Pattern(regexp = "^(docx|xlsx|pptx|txt)$", message = "不支持的文件类型，仅支持docx/xlsx/pptx/txt")
    private String fileType;

    @Schema(description = "UEditor模板内容(可选)")
    private String ueditorTemplateContent;
}
