package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDateTime;

/**
 * CollabTaskComment 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskComment {

    Long getId();

    void setId(Long value);

    Long getTaskId();

    void setTaskId(Long value);

    Long getParentId();

    void setParentId(Long value);

    String getType();

    void setType(String value);

    String getScope();

    void setScope(String value);

    String getContent();

    void setContent(String value);

    String getAtUsers();

    void setAtUsers(String value);

    Integer getLikeCount();

    void setLikeCount(Integer value);

    Long getUserId();

    void setUserId(Long value);

    String getUserName();

    void setUserName(String value);

    String getUserPhoto();

    void setUserPhoto(String value);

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
}
