package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDateTime;

/**
 * CollabTaskShareLog 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskShareLog {

    Long getId();

    void setId(Long value);

    Long getShareId();

    void setShareId(Long value);

    String getVisitorName();

    void setVisitorName(String value);

    String getVisitorIp();

    void setVisitorIp(String value);

    String getVisitorUa();

    void setVisitorUa(String value);

    String getAction();

    void setAction(String value);

    LocalDateTime getAccessTime();

    void setAccessTime(LocalDateTime value);
}
