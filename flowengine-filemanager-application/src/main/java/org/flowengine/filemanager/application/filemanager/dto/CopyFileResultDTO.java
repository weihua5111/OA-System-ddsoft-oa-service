package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 20260428-文件复制结果DTO
 */
@Data
@Schema(description = "文件复制结果")
public class CopyFileResultDTO {

    @Schema(description = "新文件ID")
    private Long newFileId;

    @Schema(description = "新文件名")
    private String newFileName;

    @Schema(description = "文件类型")
    private String fileType;

    @Schema(description = "文件大小")
    private Long fileSize;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "是否成功")
    private Boolean success;

    @Schema(description = "错误信息")
    private String errorMessage;

    @Schema(description = "源文件ID")
    private Long sourceFileId;
}
