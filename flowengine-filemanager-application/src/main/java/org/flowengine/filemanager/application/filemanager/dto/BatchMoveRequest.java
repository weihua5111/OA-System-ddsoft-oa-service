package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 20261115-chenweihua：P3-10 批量移动请求DTO。
 * 前端原先用 Promise.all 逐个调 /move，N 个请求各自独立事务，
 * 部分成功部分失败时无法整体回滚；改为单请求体交由后端整体事务处理。
 */
@Data
@Schema(description = "批量移动请求")
public class BatchMoveRequest {

    @Schema(description = "待移动文件ID列表", example = "[1, 2, 3]")
    @NotEmpty(message = "文件ID列表不能为空")
    private List<Long> fileIds;

    @Schema(description = "目标父目录ID（空 = 移动到根目录，与 /move 口径一致）")
    private Long targetParentId;
}