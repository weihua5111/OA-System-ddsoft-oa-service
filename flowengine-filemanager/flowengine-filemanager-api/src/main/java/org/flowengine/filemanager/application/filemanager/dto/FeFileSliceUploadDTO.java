package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20260330-文件管理-分片上传 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "分片上传")
public record FeFileSliceUploadDTO(
    @NotBlank(message = "上传批次ID不能为空")
    @Schema(description = "上传批次ID")
    String uploadId,

    @NotNull(message = "分片索引不能为空")
    @Schema(description = "分片索引")
    Integer sliceIndex,

    @Schema(description = "分片大小")
    Long sliceSize,

    @Schema(description = "分片MD5")
    String sliceHash
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
