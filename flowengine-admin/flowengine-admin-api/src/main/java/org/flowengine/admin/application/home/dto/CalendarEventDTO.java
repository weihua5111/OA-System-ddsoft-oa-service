package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 日历日程DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "日历日程DTO")
public class CalendarEventDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "事件ID")
    private String id;

    @Schema(description = "事件标题")
    private String title;

    @Schema(description = "开始时间")
    private String startTime;

    @Schema(description = "结束时间")
    private String endTime;

    @Schema(description = "全天事件: 0-否, 1-是")
    private String isAllDay;

    @Schema(description = "事件类型: 1-日程, 2-会议, 3-任务截止, 4-生日, 5-节假日")
    private Integer eventType;

    @Schema(description = "事件类型名称")
    private String eventTypeName;

    @Schema(description = "地点")
    private String location;

    @Schema(description = "参与人")
    private String participants;

    @Schema(description = "参与人ID列表")
    private String participantIds;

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

    @Schema(description = "创建人ID")
    private Long createBy;

    @Schema(description = "创建人名称")
    private String createByName;

    @Schema(description = "所属项目ID")
    private String projectId;

    @Schema(description = "关联任务ID")
    private String taskId;
}
