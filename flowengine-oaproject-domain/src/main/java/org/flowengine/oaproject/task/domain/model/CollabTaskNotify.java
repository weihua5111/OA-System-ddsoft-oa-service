package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDateTime;

/**
 * CollabTaskNotify 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskNotify {

    Long getId();

    void setId(Long value);

    Long getUserId();

    void setUserId(Long value);

    Long getTaskId();

    void setTaskId(Long value);

    String getChannel();

    void setChannel(String value);

    String getTitle();

    void setTitle(String value);

    String getContent();

    void setContent(String value);

    Integer getLevel();

    void setLevel(Integer value);

    String getBizType();

    void setBizType(String value);

    Long getBizId();

    void setBizId(Long value);

    String getMergeKey();

    void setMergeKey(String value);

    Integer getReadFlag();

    void setReadFlag(Integer value);

    LocalDateTime getReadTime();

    void setReadTime(LocalDateTime value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);

    Integer getDelFlag();

    void setDelFlag(Integer value);
}
