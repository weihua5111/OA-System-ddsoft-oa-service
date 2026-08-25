package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 20260428-文件复制请求DTO
 */
@Data
@Schema(description = "文件复制请求")
public class CopyFileRequest {

    @Schema(description = "源文件ID列表", example = "[1, 2, 3]")
    @NotEmpty(message = "源文件ID列表不能为空")
    private List<Long> sourceIds;

    @Schema(description = "目标父目录ID")
    @NotNull(message = "目标父目录ID不能为空")
    private Long targetParentId;
}
