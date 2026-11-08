package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 日历事件PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_calendar_event")
public class CalendarEventPO extends OaBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableField("user_id")
    private Long userId;

    @TableField("title")
    private String title;

    @TableField("content")
    private String content;

    @TableField("start_time")
    private LocalDateTime startTime;

    @TableField("end_time")
    private LocalDateTime endTime;

    @TableField("event_type")
    private String eventType;

    @TableField("remind_minutes")
    private Integer remindMinutes;

    @TableField("location")
    private String location;

    @TableField("color")
    private String color;

    @TableField("all_day")
    private Boolean allDay;

    @TableField("recurrence_rule")
    private String recurrenceRule;

    /** 20261107 新增：日程内容（富文本 HTML，TEXT 列） */
    @TableField("rich_content")
    private String richContent;

    /** 20261107 新增：日程附件 JSON 文本 [{"ossId","name","url"}] */
    @TableField("attach_json")
    private String attachJson;

    /** 20261107 新增：重复明细 JSON 文本（每周/每月/每年联动选择结果） */
    @TableField("recurrence_detail")
    private String recurrenceDetail;

    @TableField("source_id")
    private Long sourceId;

    @TableField("source_type")
    private String sourceType;
}
