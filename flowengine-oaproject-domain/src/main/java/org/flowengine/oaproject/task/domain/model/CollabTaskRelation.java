package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDateTime;

/**
 * CollabTaskRelation 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskRelation {

    Long getId();

    void setId(Long value);

    Long getTaskId();

    void setTaskId(Long value);

    Long getTargetTaskId();

    void setTargetTaskId(Long value);

    String getTargetType();

    void setTargetType(String value);

    String getExternalNo();

    void setExternalNo(String value);

    String getExternalType();

    void setExternalType(String value);

    String getRelationType();

    void setRelationType(String value);

    String getRemark();

    void setRemark(String value);

    Long getCreateBy();

    void setCreateBy(Long value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);

    Integer getDelFlag();

    void setDelFlag(Integer value);
}
