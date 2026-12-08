package org.flowengine.im.domain.model.row;

import java.time.LocalDateTime;

/**
 * 应用层与基础设施层之间的行结构契约；PO 实现本接口，字段与 MyBatis 映射保持不变。
 */
public interface ImMessageSearchHistory {
    String getId();
    void setId(String value);

    String getUserId();
    void setUserId(String value);

    String getKeyword();
    void setKeyword(String value);

    Integer getSearchCount();
    void setSearchCount(Integer value);

    LocalDateTime getLastSearchTime();
    void setLastSearchTime(LocalDateTime value);

    LocalDateTime getCreateTime();
    void setCreateTime(LocalDateTime value);
}
