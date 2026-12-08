package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDateTime;

/**
 * CollabTaskStatusConfig 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskStatusConfig {

    Long getId();

    void setId(Long value);

    Long getProjectId();

    void setProjectId(Long value);

    Integer getStatusCode();

    void setStatusCode(Integer value);

    String getStatusName();

    void setStatusName(String value);

    Integer getSortOrder();

    void setSortOrder(Integer value);

    String getTransitions();

    void setTransitions(String value);

    Integer getEnabled();

    void setEnabled(Integer value);

    Long getCreateBy();

    void setCreateBy(Long value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);

    Long getUpdateBy();

    void setUpdateBy(Long value);

    LocalDateTime getUpdateTime();

    void setUpdateTime(LocalDateTime value);

    Integer getDelFlag();

    void setDelFlag(Integer value);

    String getTenantId();

    void setTenantId(String value);
}
