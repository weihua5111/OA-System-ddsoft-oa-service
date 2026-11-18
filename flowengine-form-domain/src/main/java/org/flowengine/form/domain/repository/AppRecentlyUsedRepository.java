package org.flowengine.form.domain.repository;

import java.util.List;

/**
 * 最近使用应用仓储接口
 *
 * @author 陈伟华
 */
public interface AppRecentlyUsedRepository {

    /**
     * 根据用户ID查询最近使用的应用
     */
    List<String> findByUserId(String userId);

    /**
     * 根据用户ID和应用ID查询
     */
    Object findByUserIdAndAppId(String userId, String appId);

    /**
     * 更新点击次数
     */
    int updateClickNums(String userId, String appId, Integer clickNums);

    /**
     * 根据用户ID删除所有记录
     */
    int deleteByUserId(String userId);

    /**
     * 插入最近使用记录
     */
    void insert(String appId, String userId, String source);

    /**
     * 20261118-chenweihua：记录一次应用点击（无则插入、有则次数+1，单条 SQL 原子完成）
     */
    void recordClick(String userId, String appId, String source);
}
