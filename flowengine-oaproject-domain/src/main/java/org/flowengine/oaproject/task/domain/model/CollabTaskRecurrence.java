package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CollabTaskRecurrence 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskRecurrence {

    Long getId();

    void setId(Long value);

    Long getTaskId();

    void setTaskId(Long value);

    String getFreq();

    void setFreq(String value);

    Integer getIntervalNum();

    void setIntervalNum(Integer value);

    String getDayOfWeek();

    void setDayOfWeek(String value);

    Integer getDayOfMonth();

    void setDayOfMonth(Integer value);

    LocalDate getStartDate();

    void setStartDate(LocalDate value);

    LocalDate getEndDate();

    void setEndDate(LocalDate value);

    String getRuleJson();

    void setRuleJson(String value);

    Integer getEnabled();

    void setEnabled(Integer value);

    LocalDate getLastGenDate();

    void setLastGenDate(LocalDate value);

    Long getCreateBy();

    void setCreateBy(Long value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);
}
