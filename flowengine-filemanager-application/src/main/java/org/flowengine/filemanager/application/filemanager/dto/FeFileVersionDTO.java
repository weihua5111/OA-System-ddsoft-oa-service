package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20260330-文件管理-版本请求 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "版本请求")
public record FeFileVersionDTO(
    @NotNull(message = "文件ID不能为空")
    @Schema(description = "文件ID")
    Long fileId,

    @Schema(description = "变更说明")
    String changeDesc,

    @Schema(description = "版本类型：manual-手动上传 update-更新覆盖")
    String versionType,

    @Schema(description = "历史版本ID（用于预览/恢复）")
    Long historyVersionId
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // Java record 默认生成 historyVersionId() 方法，此处添加 getXxx() 风格别名以兼容外部调用
    public Long getHistoryVersionId() { return historyVersionId; }
}
