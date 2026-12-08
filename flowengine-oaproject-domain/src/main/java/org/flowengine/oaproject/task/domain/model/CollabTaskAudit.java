package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDateTime;

/**
 * CollabTaskAudit 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskAudit {

    Long getId();

    void setId(Long value);

    Long getTaskId();

    void setTaskId(Long value);

    String getSubmitNote();

    void setSubmitNote(String value);

    String getDeliverableList();

    void setDeliverableList(String value);

    Integer getCheckResult();

    void setCheckResult(Integer value);

    String getCheckDetail();

    void setCheckDetail(String value);

    String getSnapshot();

    void setSnapshot(String value);

    String getAuditTrajectory();

    void setAuditTrajectory(String value);

    Long getSubmitterId();

    void setSubmitterId(Long value);

    String getSubmitterName();

    void setSubmitterName(String value);

    LocalDateTime getSubmitTime();

    void setSubmitTime(LocalDateTime value);
}
