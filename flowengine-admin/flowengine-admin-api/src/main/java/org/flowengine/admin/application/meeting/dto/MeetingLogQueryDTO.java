package org.flowengine.admin.application.meeting.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 会议日志查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议日志查询DTO")
public class MeetingLogQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "关联表ID")
    private String tableId;

    @Schema(description = "页码", example = "1")
    private Integer pageNo = 1;

    @Schema(description = "每页数量", example = "10")
    private Integer pageSize = 10;
}
