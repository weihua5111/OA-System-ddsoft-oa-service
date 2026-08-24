package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20260330-文件管理-最近访问请求 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "最近访问请求")
public record FeFileRecentAccessDTO(
    @Schema(description = "文件ID")
    Long fileId
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
