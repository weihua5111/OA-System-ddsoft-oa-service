package org.flowengine.adapter.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 通知查询 DTO
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Data
@Schema(description = "通知查询条件")
public class NotificationQueryDTO {

    @Schema(description = "模块编码")
    private String moduleCode;

    @Schema(description = "功能编码")
    private String functionCode;

    @Schema(description = "是否已读 (0-未读 1-已读 null-全部)")
    private String readFlag;

    @Schema(description = "搜索关键字")
    private String content;

    @Schema(description = "操作类型")
    private String optionType;
}