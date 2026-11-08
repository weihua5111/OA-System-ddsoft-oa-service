package org.flowengine.community.domain.model.oa.calendar;

import java.time.LocalDateTime;

/**
 * 日历事件聚合根
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class CalendarEvent {

    private Long id;
    private Long userId;
    private String title;
    private String content;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String eventType;
    private Integer remindMinutes;
    private String location;
    private String color;
    private Boolean allDay;
    private String recurrenceRule;
    /** 20261107 新增：日程内容（富文本 HTML，展示端需净化） */
    private String richContent;
    /** 20261107 新增：日程附件 JSON：[{"ossId","name","url"}] */
    private String attachJson;
    /** 20261107 新增：重复明细 JSON（每周星期/每月按日或第几周周几/每年按月日、周几、季度日） */
    private String recurrenceDetail;
    private Long sourceId;
    private String sourceType;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;

    public CalendarEvent() {
    }

    public CalendarEvent(Long id) {
        this.id = id;
    }

    public static CalendarEvent create(Long userId, String title, LocalDateTime startTime,
                                        LocalDateTime endTime, String eventType) {
        CalendarEvent event = new CalendarEvent();
        event.userId = userId;
        event.title = title;
        event.startTime = startTime;
        event.endTime = endTime;
        event.eventType = eventType;
        event.allDay = false;
        return event;
    }

    public void updateReminder(Integer remindMinutes) {
        this.remindMinutes = remindMinutes;
    }

    public void reschedule(LocalDateTime startTime, LocalDateTime endTime) {
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public Integer getRemindMinutes() { return remindMinutes; }
    public void setRemindMinutes(Integer remindMinutes) { this.remindMinutes = remindMinutes; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public Boolean getAllDay() { return allDay; }
    public void setAllDay(Boolean allDay) { this.allDay = allDay; }
    public String getRecurrenceRule() { return recurrenceRule; }
    public void setRecurrenceRule(String recurrenceRule) { this.recurrenceRule = recurrenceRule; }
    public String getRichContent() { return richContent; }
    public void setRichContent(String richContent) { this.richContent = richContent; }
    public String getAttachJson() { return attachJson; }
    public void setAttachJson(String attachJson) { this.attachJson = attachJson; }
    public String getRecurrenceDetail() { return recurrenceDetail; }
    public void setRecurrenceDetail(String recurrenceDetail) { this.recurrenceDetail = recurrenceDetail; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
