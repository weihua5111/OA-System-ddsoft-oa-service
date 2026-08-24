package org.flowengine.home.application.home.service;

import org.flowengine.home.application.home.vo.CacheStatsVO;
import org.flowengine.home.application.home.vo.HomeDashboardVO;
import org.flowengine.home.application.home.vo.UserInitVO;

import java.util.List;
import java.util.Map;

/**
 * 首页聚合服务接口。
 */
public interface HomeAggregatorService {

    HomeDashboardVO getUserHomeDashboard(String userId, String panelId);

    Map<String, Object> getHomeModules(String userId, List<String> modules);

    UserInitVO getUserInitData(String userId);

    List<Map<String, Object>> getSelectorDeptTree(String userId);

    Map<String, Object> getSelectorUserList(String userId, String type, String keyword, int pageNo, int pageSize);

    Map<String, Object> getOnlineStats();

    CacheStatsVO getCacheStats(String userId);

    void savePanel(String userId, String panelCode, String panelName, String panelConfig, boolean isDefault);

    Long createGroup(String userId, String groupName, Integer sortOrder);

    boolean updateGroup(Long groupId, String userId, String groupName, Integer sortOrder);

    boolean deleteGroup(Long groupId, String userId);

    boolean addFavorite(String userId, String favoriteUserId, String favoriteUserName);

    boolean removeFavorite(String userId, String favoriteUserId);

    boolean setOftenUsers(String userId, List<String> userIds);

    boolean addOftenUser(String userId, String oftenUserId, String oftenUserName);

    boolean removeOftenUser(String userId, String oftenUserId);
}
