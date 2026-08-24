package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20260330-文件管理-预览请求 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "预览请求")
public record FeFilePreviewDTO(
    @NotBlank(message = "文件ID不能为空")
    @Schema(description = "文件ID")
    String fileId,

    @Schema(description = "页码范围，如 \"1-20\"")
    String pageRange
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
