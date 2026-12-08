package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * CollabTaskNotifyRule 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskNotifyRule {

    Long getId();

    void setId(Long value);

    Long getUserId();

    void setUserId(Long value);

    String getChannel();

    void setChannel(String value);

    LocalTime getDndStart();

    void setDndStart(LocalTime value);

    LocalTime getDndEnd();

    void setDndEnd(LocalTime value);

    Integer getAdvanceDays();

    void setAdvanceDays(Integer value);

    Integer getMergeFlag();

    void setMergeFlag(Integer value);

    Integer getEnabled();

    void setEnabled(Integer value);

    Long getCreateBy();

    void setCreateBy(Long value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);
}
