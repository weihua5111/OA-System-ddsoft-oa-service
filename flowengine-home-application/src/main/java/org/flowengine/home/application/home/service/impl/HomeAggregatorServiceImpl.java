package org.flowengine.home.application.home.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.monitor.resilience.ResilienceExecutor;
import org.flowengine.home.application.home.service.HomeAggregatorService;
import org.flowengine.home.application.home.service.HomePanelService;
import org.flowengine.home.application.home.service.UserFavoriteService;
import org.flowengine.home.application.home.service.UserGroupService;
import org.flowengine.home.application.home.service.UserOftenService;
import org.flowengine.home.application.home.service.UserSelectorService;
import org.flowengine.home.application.home.vo.CacheStatsVO;
import org.flowengine.home.application.home.vo.HomeDashboardVO;
import org.flowengine.home.application.home.vo.UserInitVO;
import org.flowengine.home.domain.model.home.aggregate.HomePanel;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 首页聚合服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HomeAggregatorServiceImpl implements HomeAggregatorService {

    private final HomePanelService panelService;
    private final UserGroupService userGroupService;
    private final UserOftenService userOftenService;
    private final UserFavoriteService userFavoriteService;
    private final UserSelectorService userSelectorService;

    @Override
    public HomeDashboardVO getUserHomeDashboard(String userId, String panelId) {
        long startTime = System.currentTimeMillis();

        List<Supplier<Map<String, Object>>> panelTasks = List.of(() -> fetchPanelData(userId, panelId));
        List<Supplier<List<Map<String, Object>>>> listTasks = List.of(
            () -> fetchGroupData(userId),
            () -> fetchOftenUsers(userId)
        );
        List<Supplier<Integer>> intTasks = List.of(() -> fetchUnreadCount(userId));

        List<Map<String, Object>> panelResults = ResilienceExecutor.executeWithTimeout(
            panelTasks, 2, Collections.emptyMap(), "HomeAggregator"
        );
        List<List<Map<String, Object>>> listResults = ResilienceExecutor.executeWithTimeout(
            listTasks, 2, Collections.emptyList(), "HomeAggregator"
        );
        List<Integer> intResults = ResilienceExecutor.executeWithTimeout(
            intTasks, 2, 0, "HomeAggregator"
        );

        Map<String, Object> panel = panelResults.isEmpty() ? Collections.emptyMap() : panelResults.get(0);
        List<Map<String, Object>> groups = listResults.size() > 1 ? listResults.get(0) : Collections.emptyList();
        List<Map<String, Object>> oftenUsers = listResults.size() > 1 ? listResults.get(1) : Collections.emptyList();
        Integer unreadCount = intResults.isEmpty() ? 0 : intResults.get(0);

        long executionTime = System.currentTimeMillis() - startTime;
        log.debug("[HomeAggregator] 仪表盘聚合完成 userId={}, 执行时间={}ms", userId, executionTime);

        return HomeDashboardVO.builder()
            .panel(panel)
            .groups(groups)
            .oftenUsers(oftenUsers)
            .unreadCount(unreadCount)
            .executionTimeMs(executionTime)
            .build();
    }

    @Override
    public Map<String, Object> getHomeModules(String userId, List<String> modules) {
        Map<String, Object> result = new HashMap<>();
        for (String module : modules) {
            switch (module.trim().toLowerCase()) {
                case "panel" -> result.put("panel", fetchPanelData(userId, null));
                case "groups" -> result.put("groups", fetchGroupData(userId));
                case "often" -> result.put("oftenUsers", fetchOftenUsers(userId));
                case "unread" -> result.put("unreadCount", fetchUnreadCount(userId));
                default -> log.warn("[HomeAggregator] 未知模块类型: {}", module);
            }
        }
        return result;
    }

    private Map<String, Object> fetchPanelData(String userId, String panelId) {
        try {
            HomePanel panel = (panelId != null && !panelId.isEmpty())
                ? panelService.getPanelByCode(panelId, userId)
                : panelService.getDefaultPanel();
            if (panel != null) {
                Map<String, Object> data = new HashMap<>();
                data.put("panelId", panel.getId());
                data.put("panelCode", panel.getPanelCode());
                data.put("panelName", panel.getPanelName());
                data.put("panelConfig", panel.getPanelConfig());
                return data;
            }
        } catch (Exception e) {
            log.error("[HomeAggregator] 获取面板配置失败", e);
        }
        Map<String, Object> defaultPanel = new HashMap<>();
        defaultPanel.put("panelId", null);
        defaultPanel.put("panelCode", "default");
        defaultPanel.put("panelName", "默认面板");
        defaultPanel.put("widgets", List.of(
            Map.of("type", "notice", "title", "通知公告"),
            Map.of("type", "quick", "title", "快捷入口"),
            Map.of("type", "stats", "title", "数据统计")
        ));
        return defaultPanel;
    }

    private List<Map<String, Object>> fetchGroupData(String userId) {
        try {
            return userGroupService.getGroupListWithCount(userId);
        } catch (Exception e) {
            log.error("[HomeAggregator] 获取收藏分组失败", e);
            return new ArrayList<>();
        }
    }

    private List<Map<String, Object>> fetchOftenUsers(String userId) {
        try {
            Map<String, Object> result = userOftenService.getOftenUsers(userId, null, 1, 20);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> list = (List<Map<String, Object>>) result.get("list");
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            log.error("[HomeAggregator] 获取常用联系人失败", e);
            return new ArrayList<>();
        }
    }

    private Integer fetchUnreadCount(String userId) {
        return 0;
    }

    @Override
    public UserInitVO getUserInitData(String userId) {
        try {
            List<Map<String, Object>> groups = userGroupService.getGroupListWithCount(userId);
            Map<String, Object> oftenUsers = userOftenService.getOftenUsers(userId, null, 1, 20);
            Map<String, Object> favorites = userFavoriteService.getFavorites(userId, null, 1, 20);

            Map<String, Object> config = new HashMap<>();
            config.put("maxOftenUsers", 20);
            config.put("maxFavorites", 100);
            config.put("maxGroups", 10);

            return UserInitVO.builder()
                .groups(groups)
                .oftenUsers(oftenUsers)
                .favorites(favorites)
                .config(config)
                .build();
        } catch (Exception e) {
            log.error("[HomeAggregator] 用户初始化失败 userId={}", userId, e);
            return UserInitVO.builder()
                .groups(new ArrayList<>())
                .oftenUsers(new HashMap<>())
                .favorites(new HashMap<>())
                .config(Map.of())
                .build();
        }
    }

    @Override
    public List<Map<String, Object>> getSelectorDeptTree(String userId) {
        try {
            return userSelectorService.getDeptTree(userId);
        } catch (Exception e) {
            log.error("[HomeAggregator] 获取部门树失败", e);
            return new ArrayList<>();
        }
    }

    @Override
    public Map<String, Object> getSelectorUserList(String userId, String type, String keyword, int pageNo, int pageSize) {
        try {
            return userSelectorService.getUserList(userId, type, keyword, pageNo, pageSize);
        } catch (Exception e) {
            log.error("[HomeAggregator] 获取用户列表失败", e);
            Map<String, Object> result = new HashMap<>();
            result.put("list", new ArrayList<>());
            result.put("pageNo", pageNo);
            result.put("pageSize", pageSize);
            return result;
        }
    }

    @Override
    public Map<String, Object> getOnlineStats() {
        return userSelectorService.getOnlineStats();
    }

    @Override
    public CacheStatsVO getCacheStats(String userId) {
        try {
            return CacheStatsVO.builder()
                .oftenCount(userOftenService.getOftenCount(userId))
                .favoriteCount(userFavoriteService.getFavoriteCount(userId))
                .groupCount(userGroupService.getGroupList(userId).size())
                .panelCount(panelService.getPanels(userId).size())
                .build();
        } catch (Exception e) {
            log.error("[HomeAggregator] 获取缓存统计失败", e);
            return CacheStatsVO.builder()
                .oftenCount(0)
                .favoriteCount(0)
                .groupCount(0)
                .panelCount(0)
                .build();
        }
    }

    @Override
    public void savePanel(String userId, String panelCode, String panelName, String panelConfig, boolean isDefault) {
        panelService.savePanel(userId, panelCode, panelName, panelConfig, isDefault);
    }

    @Override
    public Long createGroup(String userId, String groupName, Integer sortOrder) {
        return userGroupService.createGroup(userId, groupName, sortOrder);
    }

    @Override
    public boolean updateGroup(Long groupId, String userId, String groupName, Integer sortOrder) {
        return userGroupService.updateGroup(groupId, userId, groupName, sortOrder);
    }

    @Override
    public boolean deleteGroup(Long groupId, String userId) {
        return userGroupService.deleteGroup(groupId, userId);
    }

    @Override
    public boolean addFavorite(String userId, String favoriteUserId, String favoriteUserName) {
        return userFavoriteService.addFavorite(userId, favoriteUserId, favoriteUserName, userId);
    }

    @Override
    public boolean removeFavorite(String userId, String favoriteUserId) {
        return userFavoriteService.removeFavorite(userId, favoriteUserId);
    }

    @Override
    public boolean setOftenUsers(String userId, List<String> userIds) {
        return userOftenService.setOftenUsers(userId, userIds, userId);
    }

    @Override
    public boolean addOftenUser(String userId, String oftenUserId, String oftenUserName) {
        return userOftenService.addOftenUser(userId, oftenUserId, oftenUserName, userId);
    }

    @Override
    public boolean removeOftenUser(String userId, String oftenUserId) {
        return userOftenService.removeOftenUser(userId, oftenUserId);
    }
}
