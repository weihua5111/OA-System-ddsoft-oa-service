package org.flowengine.admin.application.oa.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20261106-chenweihua-个人日历查询条件
 *
 * <p>startTime / endTime 均为本地时间字符串（yyyy-MM-dd HH:mm:ss），闭区间语义，
 * 与前端日历可见窗口一致；不传时按「当前自然月」兜底。</p>
 */
@Data
@Schema(description = "个人日历查询条件")
public class CalendarEventQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "窗口开始时间 yyyy-MM-dd HH:mm:ss")
    private String startTime;

    @Schema(description = "窗口结束时间 yyyy-MM-dd HH:mm:ss")
    private String endTime;

    @Schema(description = "标题/地点/备注关键词")
    private String keyword;

    @Schema(description = "事件类型 personal/meeting/task/birthday/holiday")
    private String eventType;
}
