package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDateTime;

/**
 * CollabTaskShare 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskShare {

    Long getId();

    void setId(Long value);

    Long getTaskId();

    void setTaskId(Long value);

    String getToken();

    void setToken(String value);

    Long getCreatorId();

    void setCreatorId(Long value);

    String getPermission();

    void setPermission(String value);

    String getPassword();

    void setPassword(String value);

    LocalDateTime getExpireTime();

    void setExpireTime(LocalDateTime value);

    Integer getWatermark();

    void setWatermark(Integer value);

    Integer getStatus();

    void setStatus(Integer value);

    Integer getViewCount();

    void setViewCount(Integer value);

    Long getCreateBy();

    void setCreateBy(Long value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);

    Integer getDelFlag();

    void setDelFlag(Integer value);
}
