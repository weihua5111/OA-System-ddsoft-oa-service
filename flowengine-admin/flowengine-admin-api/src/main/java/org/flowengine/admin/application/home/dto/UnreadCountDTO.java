package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 未读消息数量DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "未读消息数量DTO")
public class UnreadCountDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "未读总数")
    private Integer totalCount;

    @Schema(description = "系统通知未读数")
    private Integer systemCount;

    @Schema(description = "流程通知未读数")
    private Integer flowCount;

    @Schema(description = "任务通知未读数")
    private Integer taskCount;

    @Schema(description = "会议通知未读数")
    private Integer meetingCount;

    @Schema(description = "新闻公告未读数")
    private Integer newsCount;
}
