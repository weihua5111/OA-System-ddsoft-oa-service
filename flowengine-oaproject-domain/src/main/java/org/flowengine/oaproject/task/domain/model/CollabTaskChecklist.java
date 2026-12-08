package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CollabTaskChecklist 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskChecklist {

    Long getId();

    void setId(Long value);

    Long getTaskId();

    void setTaskId(Long value);

    String getTitle();

    void setTitle(String value);

    Integer getChecked();

    void setChecked(Integer value);

    Integer getSortOrder();

    void setSortOrder(Integer value);

    Long getSubTaskId();

    void setSubTaskId(Long value);

    String getCheckCycle();

    void setCheckCycle(String value);

    LocalDate getNextCheckDate();

    void setNextCheckDate(LocalDate value);

    LocalDate getDueDate();

    void setDueDate(LocalDate value);

    Long getAssigneeId();

    void setAssigneeId(Long value);

    Long getCreateBy();

    void setCreateBy(Long value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);

    Integer getDelFlag();

    void setDelFlag(Integer value);
}
