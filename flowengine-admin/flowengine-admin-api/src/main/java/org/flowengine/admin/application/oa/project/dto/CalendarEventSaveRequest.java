package org.flowengine.admin.application.oa.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20261106-chenweihua-个人日历保存请求
 *
 * <p>创建与编辑共用：编辑时 id 由路径传入，请求体不重复携带。
 * 时间统一使用本地时间字符串（yyyy-MM-dd HH:mm:ss），不引入时区换算。</p>
 */
@Data
@Schema(description = "个人日历保存请求")
public class CalendarEventSaveRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "事件标题")
    private String title;

    @Schema(description = "开始时间 yyyy-MM-dd HH:mm:ss")
    private String startTime;

    @Schema(description = "结束时间 yyyy-MM-dd HH:mm:ss；为空表示瞬时事件")
    private String endTime;

    @Schema(description = "是否全天事件")
    private Boolean allDay;

    @Schema(description = "事件类型 personal/meeting/task/birthday/holiday")
    private String eventType;

    @Schema(description = "地点")
    private String location;

    @Schema(description = "颜色（#RRGGBB）")
    private String color;

    @Schema(description = "提前提醒分钟数")
    private Integer remindMinutes;

    @Schema(description = "重复规则 NONE/DAILY/WEEKLY/MONTHLY/YEARLY")
    private String recurrenceRule;

    @Schema(description = "事件描述")
    private String content;
}
