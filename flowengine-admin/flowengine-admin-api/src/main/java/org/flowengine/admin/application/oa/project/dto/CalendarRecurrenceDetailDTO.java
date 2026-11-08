package org.flowengine.admin.application.oa.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 20261107-chenweihua-重复明细（联动选择结果）
 *
 * <p>数字口径与前端 rili-calendar/utils/recurrence.ts 固定一致：</p>
 * <ul>
 *   <li>weekday：0=周日 … 6=周六（JS getDay 口径，前后端零转换）；</li>
 *   <li>month：1-12；quarter：1-4；dayOfQuarter：1-92（1/4 季 92 天、2/3 季 91 天）；</li>
 *   <li>weekOfMonth / weekOrdinal：1-5，其中 5 读作「最后一个」。</li>
 * </ul>
 *
 * <p>byType 决定哪组字段有效：monthDay 用 dayOfMonth（每年再加 month）；
 * weekDay 用 weekOfMonth/weekOrdinal + weekday（每年再加 month）；
 * quarterDay 用 quarter + dayOfQuarter。无效组字段服务端忽略，不做互斥校验失败处理。</p>
 */
@Data
@Schema(description = "重复明细")
public class CalendarRecurrenceDetailDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "每周：勾选的星期集合（0=周日…6=周六）")
    private List<Integer> weekdays;

    @Schema(description = "每月/每年定位方式：monthDay / weekDay / quarterDay")
    private String byType;

    @Schema(description = "按日定位：几号（1-31）")
    private Integer dayOfMonth;

    @Schema(description = "每月按周定位：第几周（1-5，5=最后一个）")
    private Integer weekOfMonth;

    @Schema(description = "每年按周/按月日定位：几月（1-12）")
    private Integer month;

    @Schema(description = "每年按周定位：第几周（1-5，5=最后一个）")
    private Integer weekOrdinal;

    @Schema(description = "按周定位：星期（0-6）")
    private Integer weekday;

    @Schema(description = "每年按季度定位：季度（1-4）")
    private Integer quarter;

    @Schema(description = "每年按季度定位：季度内第几天（1-92）")
    private Integer dayOfQuarter;
}
