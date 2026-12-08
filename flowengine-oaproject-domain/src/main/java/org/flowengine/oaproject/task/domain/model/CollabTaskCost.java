package org.flowengine.oaproject.task.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CollabTaskCost 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskCost {

    Long getId();

    void setId(Long value);

    Long getTaskId();

    void setTaskId(Long value);

    String getCostType();

    void setCostType(String value);

    BigDecimal getAmount();

    void setAmount(BigDecimal value);

    BigDecimal getEstAmount();

    void setEstAmount(BigDecimal value);

    String getCurrency();

    void setCurrency(String value);

    String getDescription();

    void setDescription(String value);

    LocalDate getCostDate();

    void setCostDate(LocalDate value);

    Long getCreateBy();

    void setCreateBy(Long value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);

    Integer getDelFlag();

    void setDelFlag(Integer value);
}
