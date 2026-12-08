package org.flowengine.im.domain.model.row;

import java.time.LocalDateTime;

/**
 * 应用层与基础设施层之间的行结构契约；PO 实现本接口，字段与 MyBatis 映射保持不变。
 */
public interface ImSession {
    String getId();
    void setId(String value);

    String getSessionType();
    void setSessionType(String value);

    String getSessionName();
    void setSessionName(String value);

    String getAvatar();
    void setAvatar(String value);

    Long getOwnerId();
    void setOwnerId(Long value);

    String getTargetUserId();
    void setTargetUserId(String value);

    String getGroupId();
    void setGroupId(String value);

    String getLastMessageId();
    void setLastMessageId(String value);

    String getLastMessageContent();
    void setLastMessageContent(String value);

    String getLastMessageType();
    void setLastMessageType(String value);

    LocalDateTime getLastMessageTime();
    void setLastMessageTime(LocalDateTime value);

    Integer getUnreadCount();
    void setUnreadCount(Integer value);

    Integer getMentionUnread();
    void setMentionUnread(Integer value);

    LocalDateTime getClearTime();
    void setClearTime(LocalDateTime value);

    String getIsTop();
    void setIsTop(String value);

    String getIsMuted();
    void setIsMuted(String value);

    String getStatus();
    void setStatus(String value);

    String getExtData();
    void setExtData(String value);

    String getDelFlag();
    void setDelFlag(String value);

    String getCreateBy();
    void setCreateBy(String value);

    LocalDateTime getCreateTime();
    void setCreateTime(LocalDateTime value);

    String getUpdateBy();
    void setUpdateBy(String value);

    LocalDateTime getUpdateTime();
    void setUpdateTime(LocalDateTime value);

    String getRemark();
    void setRemark(String value);
}
