package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDateTime;

/**
 * CollabTaskAutomationLog 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskAutomationLog {

    Long getId();

    void setId(Long value);

    Long getRuleId();

    void setRuleId(Long value);

    Long getTaskId();

    void setTaskId(Long value);

    String getResult();

    void setResult(String value);

    String getMessage();

    void setMessage(String value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);

    String getTenantId();

    void setTenantId(String value);
}
