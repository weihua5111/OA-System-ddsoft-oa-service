package org.flowengine.oaproject.task.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CollabTaskMetricDaily 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskMetricDaily {

    Long getId();

    void setId(Long value);

    LocalDate getStatDate();

    void setStatDate(LocalDate value);

    Long getProjectId();

    void setProjectId(Long value);

    Integer getTotal();

    void setTotal(Integer value);

    Integer getDone();

    void setDone(Integer value);

    Integer getInProgress();

    void setInProgress(Integer value);

    Integer getOverdue();

    void setOverdue(Integer value);

    Integer getCreated();

    void setCreated(Integer value);

    BigDecimal getRemainingHours();

    void setRemainingHours(BigDecimal value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);

    String getTenantId();

    void setTenantId(String value);
}
