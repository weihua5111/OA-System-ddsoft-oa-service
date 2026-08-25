package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20260330-文件管理-收藏请求 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "收藏请求")
public record FeFileFavoriteDTO(
    @Schema(description = "文件ID")
    Long fileId,

    @Schema(description = "操作类型：1-收藏 2-取消收藏")
    Integer type
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // Java record 默认生成 fileId() 和 type() 方法，此处添加 getXxx() 风格别名以兼容外部调用
    public Long getFileId() { return fileId; }
    public Integer getType() { return type; }
}
