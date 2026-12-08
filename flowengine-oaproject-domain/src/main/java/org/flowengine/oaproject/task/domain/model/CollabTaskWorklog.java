package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CollabTaskWorklog 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskWorklog {

    Long getId();

    void setId(Long value);

    Long getTaskId();

    void setTaskId(Long value);

    LocalDate getWorkDate();

    void setWorkDate(LocalDate value);

    Integer getHours();

    void setHours(Integer value);

    String getContent();

    void setContent(String value);

    Integer getStatus();

    void setStatus(Integer value);

    Integer getAbnormalFlag();

    void setAbnormalFlag(Integer value);

    Long getAuditUserId();

    void setAuditUserId(Long value);

    String getAuditUserName();

    void setAuditUserName(String value);

    String getAuditComment();

    void setAuditComment(String value);

    LocalDateTime getAuditTime();

    void setAuditTime(LocalDateTime value);

    Long getCreateBy();

    void setCreateBy(Long value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);
}
