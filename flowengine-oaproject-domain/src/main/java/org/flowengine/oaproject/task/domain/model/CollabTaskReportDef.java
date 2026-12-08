package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDateTime;

/**
 * CollabTaskReportDef 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskReportDef {

    Long getId();

    void setId(Long value);

    String getName();

    void setName(String value);

    String getConfigJson();

    void setConfigJson(String value);

    String getScope();

    void setScope(String value);

    Long getProjectId();

    void setProjectId(Long value);

    Long getCreatorId();

    void setCreatorId(Long value);

    String getScheduleCron();

    void setScheduleCron(String value);

    Integer getEnabled();

    void setEnabled(Integer value);

    LocalDateTime getLastGenerateTime();

    void setLastGenerateTime(LocalDateTime value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);

    LocalDateTime getUpdateTime();

    void setUpdateTime(LocalDateTime value);

    Integer getDelFlag();

    void setDelFlag(Integer value);
}
