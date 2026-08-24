package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 保存日程请求DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "保存日程请求DTO")
public class SaveCalendarEventRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "事件ID(编辑时传入)")
    private String id;

    @NotBlank(message = "事件标题不能为空")
    @Schema(description = "事件标题", required = true)
    private String title;

    @NotBlank(message = "开始时间不能为空")
    @Schema(description = "开始时间", required = true)
    private String startTime;

    @NotBlank(message = "结束时间不能为空")
    @Schema(description = "结束时间", required = true)
    private String endTime;

    @Schema(description = "全天事件: 0-否, 1-是")
    private String isAllDay;

    @Schema(description = "事件类型: 1-日程, 2-会议, 3-任务截止, 4-生日, 5-节假日")
    private Integer eventType;

    @Schema(description = "地点")
    private String location;

    @Schema(description = "参与人ID列表")
    private List<Long> participantIds;

    @Schema(description = "颜色标记")
    private String color;

    @Schema(description = "提醒时间(分钟)")
    private Integer remindMinutes;

    @Schema(description = "是否重复: 0-否, 1-是")
    private String isRepeat;

    @Schema(description = "重复规则")
    private String repeatRule;

    @Schema(description = "事件描述")
    private String description;

    @Schema(description = "所属项目ID")
    private String projectId;
}
