package org.flowengine.im.domain.model.row;

import java.time.LocalDateTime;

/**
 * 应用层与基础设施层之间的行结构契约；PO 实现本接口，字段与 MyBatis 映射保持不变。
 */
public interface ImMessageFavorite {
    String getId();
    void setId(String value);

    String getUserId();
    void setUserId(String value);

    String getMsgId();
    void setMsgId(String value);

    String getSessionId();
    void setSessionId(String value);

    String getSessionType();
    void setSessionType(String value);

    String getSessionName();
    void setSessionName(String value);

    String getContent();
    void setContent(String value);

    String getContentType();
    void setContentType(String value);

    String getSenderId();
    void setSenderId(String value);

    String getSenderName();
    void setSenderName(String value);

    String getSenderAvatar();
    void setSenderAvatar(String value);

    String getRemark();
    void setRemark(String value);

    LocalDateTime getFavoriteTime();
    void setFavoriteTime(LocalDateTime value);

    LocalDateTime getCreateTime();
    void setCreateTime(LocalDateTime value);
}
