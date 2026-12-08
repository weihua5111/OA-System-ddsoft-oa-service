package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDateTime;

/**
 * CollabCalendarEvent 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabCalendarEvent {

    Long getId();

    void setId(Long value);

    Long getUserId();

    void setUserId(Long value);

    String getTitle();

    void setTitle(String value);

    String getContent();

    void setContent(String value);

    LocalDateTime getStartTime();

    void setStartTime(LocalDateTime value);

    LocalDateTime getEndTime();

    void setEndTime(LocalDateTime value);

    String getEventType();

    void setEventType(String value);

    Integer getRemindMinutes();

    void setRemindMinutes(Integer value);

    Boolean getAllDay();

    void setAllDay(Boolean value);

    Long getSourceId();

    void setSourceId(Long value);

    String getSourceType();

    void setSourceType(String value);

    String getCreateBy();

    void setCreateBy(String value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);

    String getUpdateBy();

    void setUpdateBy(String value);

    LocalDateTime getUpdateTime();

    void setUpdateTime(LocalDateTime value);

    String getDelFlag();

    void setDelFlag(String value);

    String getTenantId();

    void setTenantId(String value);
}
