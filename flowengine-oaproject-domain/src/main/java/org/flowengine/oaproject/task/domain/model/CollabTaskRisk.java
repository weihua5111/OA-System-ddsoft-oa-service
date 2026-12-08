package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDateTime;

/**
 * CollabTaskRisk 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskRisk {

    Long getId();

    void setId(Long value);

    Long getTaskId();

    void setTaskId(Long value);

    String getTaskTitle();

    void setTaskTitle(String value);

    Long getRootId();

    void setRootId(Long value);

    String getRiskType();

    void setRiskType(String value);

    Integer getRiskLevel();

    void setRiskLevel(Integer value);

    String getDescription();

    void setDescription(String value);

    Integer getStatus();

    void setStatus(Integer value);

    Integer getOverdueDays();

    void setOverdueDays(Integer value);

    LocalDateTime getScanTime();

    void setScanTime(LocalDateTime value);

    Long getUrgeBy();

    void setUrgeBy(Long value);

    String getUrgeName();

    void setUrgeName(String value);

    String getUrgeComment();

    void setUrgeComment(String value);

    LocalDateTime getUrgeTime();

    void setUrgeTime(LocalDateTime value);

    Long getSolveBy();

    void setSolveBy(Long value);

    LocalDateTime getSolveTime();

    void setSolveTime(LocalDateTime value);

    Long getCreateBy();

    void setCreateBy(Long value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);

    Integer getDelFlag();

    void setDelFlag(Integer value);
}
