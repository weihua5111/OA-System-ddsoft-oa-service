package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 日历事件DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "日历事件DTO")
public class CalendarEventDTO {
    @Schema(description = "事件ID") private String id;
    @Schema(description = "事件标题") private String title;
    @Schema(description = "开始时间") private String start;
    @Schema(description = "结束时间") private String end;
    @Schema(description = "事件类型") private String type;
    @Schema(description = "关联ID") private String relatedId;
    @Schema(description = "背景色") private String backgroundColor;
}