package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDateTime;

/**
 * CollabTaskTemplate 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskTemplate {

    Long getId();

    void setId(Long value);

    String getName();

    void setName(String value);

    String getDescription();

    void setDescription(String value);

    Long getProjectId();

    void setProjectId(Long value);

    String getSnapshot();

    void setSnapshot(String value);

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
