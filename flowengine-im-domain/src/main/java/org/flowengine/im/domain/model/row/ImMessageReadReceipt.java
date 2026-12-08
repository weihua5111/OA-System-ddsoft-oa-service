package org.flowengine.im.domain.model.row;

import java.time.LocalDateTime;

/**
 * 应用层与基础设施层之间的行结构契约；PO 实现本接口，字段与 MyBatis 映射保持不变。
 */
public interface ImMessageReadReceipt {
    Long getId();
    void setId(Long value);

    String getMsgId();
    void setMsgId(String value);

    Long getUserId();
    void setUserId(Long value);

    String getUserName();
    void setUserName(String value);

    String getUserAvatar();
    void setUserAvatar(String value);

    LocalDateTime getReadTime();
    void setReadTime(LocalDateTime value);

    LocalDateTime getCreateTime();
    void setCreateTime(LocalDateTime value);
}
