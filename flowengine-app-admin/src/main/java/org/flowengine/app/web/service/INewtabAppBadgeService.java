package org.flowengine.app.web.service;

import java.util.Map;
import java.util.List;

/**
 * 应用角标Service接口
 * 应用角标业务逻辑层
 *
 */
public interface INewtabAppBadgeService {

    /**
     * 批量获取应用角标
     * 使用虚拟线程并行查询，提升性能
     *
     * @param appIds 应用ID列表
     * @return 应用ID -> 角标数量的映射
     */
    Map<Long, Integer> getBatchBadge(List<Long> appIds);

    /**
     * 获取单个应用角标
     * 实时查询单个应用的角标数量
     *
     * @param appId 应用ID
     * @return 角标数量
     */
    Integer getSingleBadge(Long appId);
}
