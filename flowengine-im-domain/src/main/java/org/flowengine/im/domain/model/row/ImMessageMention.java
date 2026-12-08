package org.flowengine.im.domain.model.row;

import java.time.LocalDateTime;

/**
 * 应用层与基础设施层之间的行结构契约；PO 实现本接口，字段与 MyBatis 映射保持不变。
 */
public interface ImMessageMention {
    String getId();
    void setId(String value);

    String getMessageId();
    void setMessageId(String value);

    String getSessionId();
    void setSessionId(String value);

    String getGroupId();
    void setGroupId(String value);

    String getChatType();
    void setChatType(String value);

    Long getUserId();
    void setUserId(Long value);

    Long getFromUserId();
    void setFromUserId(Long value);

    String getFromUserName();
    void setFromUserName(String value);

    String getMentionType();
    void setMentionType(String value);

    String getIsRead();
    void setIsRead(String value);

    LocalDateTime getReadTime();
    void setReadTime(LocalDateTime value);

    LocalDateTime getCreateTime();
    void setCreateTime(LocalDateTime value);
}
