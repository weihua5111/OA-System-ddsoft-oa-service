package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serial;
import java.io.Serializable;

/**
 * 最近访问请求 DTO
 *
 */
@Schema(description = "最近访问请求")
public record FeFileRecentAccessDTO(
    @Schema(description = "文件ID")
    Long fileId
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
