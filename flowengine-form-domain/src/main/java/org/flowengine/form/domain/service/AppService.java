package org.flowengine.form.domain.service;

import java.util.List;
import java.util.Map;
import org.flowengine.common.core.domain.R;

/**
 * 20260402-应用服务接口
 * 定义应用相关的业务用例
 */
public interface AppService {

    /**
     * 根据ID列表查询应用
     */
    List<Map<String, Object>> findByIds(List<String> ids);

    /**
     * 查询应用列表
     */
    List<Map<String, Object>> findList(String appName, String appGroup, Integer appShowStatus, String order);

    /**
     * 分页查询应用
     */
    Map<String, Object> findPage(String appName, String appGroup, Integer appShowStatus,
                                 String appType, String appIndustry, Integer pageNo, Integer pageSize,
                                 String order);

    /**
     * 查询单个应用
     */
    Map<String, Object> findOne(String id);

    /**
     * 保存应用
     */
    R<String> save(Map<String, Object> data, String userId, String userName);

    /**
     * 删除应用
     */
    boolean delete(String... id);

    /**
     * 获取角标数量
     */
    Map<String, Integer> getBatchBadgeCount(String appIds);

    /**
     * 查询最近使用的应用
     */
    Map<String, Object> findUsedApplication(String source, String userId);

    /**
     * 记录应用使用
     */
    void insertUsedApplication(String appId, String userId, String source);

    /**
     * 查询带角标的应用列表
     */
    Map<String, Object> findSubscriptAppList(String id, String appName, String appGroup,
                                              String source, String order, String userId);
}
