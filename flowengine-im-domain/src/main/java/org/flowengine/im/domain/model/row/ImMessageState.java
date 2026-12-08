package org.flowengine.im.domain.model.row;

import java.time.LocalDateTime;

/**
 * 应用层与基础设施层之间的行结构契约；PO 实现本接口，字段与 MyBatis 映射保持不变。
 */
public interface ImMessageState {
    String getId();
    void setId(String value);

    String getMsgId();
    void setMsgId(String value);

    String getState();
    void setState(String value);

    LocalDateTime getStateTime();
    void setStateTime(LocalDateTime value);

    String getDeviceId();
    void setDeviceId(String value);

    Long getUserId();
    void setUserId(Long value);

    String getInstanceId();
    void setInstanceId(String value);

    String getExtraData();
    void setExtraData(String value);

    LocalDateTime getCreateTime();
    void setCreateTime(LocalDateTime value);
}
