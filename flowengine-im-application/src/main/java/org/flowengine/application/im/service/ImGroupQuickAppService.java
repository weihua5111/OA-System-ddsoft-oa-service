package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.GroupQuickAppCommand;
import org.flowengine.application.im.dto.GroupQuickAppDTO;
import org.flowengine.infrastructure.im.cache.ImMultiLevelCacheService;
import org.flowengine.infrastructure.im.config.ImCaffeineCacheConfig;
import org.flowengine.infrastructure.im.config.ImRedisConfig;
import org.flowengine.infrastructure.im.mapper.ImGroupQuickAppMapper;
import org.flowengine.infrastructure.im.po.ImGroupQuickAppPO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.CompletableFuture;

/**
 * IM群组快速应用服务
 *
 * @author 陈伟华
 * @note 20260401-陈伟华-新增：快速应用功能
 */
@Service
public class ImGroupQuickAppService {
    private static final Logger log = LoggerFactory.getLogger(ImGroupQuickAppService.class);

    private final ImGroupQuickAppMapper quickAppMapper;
    private final ImMultiLevelCacheService cacheService;
    private final Executor cacheRefreshExecutor;

    public ImGroupQuickAppService(
            ImGroupQuickAppMapper quickAppMapper,
            ImMultiLevelCacheService cacheService,
            @Qualifier("imCacheRefreshVirtualThreadPool") Executor cacheRefreshExecutor) {
        this.quickAppMapper = quickAppMapper;
        this.cacheService = cacheService;
        this.cacheRefreshExecutor = cacheRefreshExecutor;
    }

    /**
     * 获取群组的快速应用列表
     */
    public List<GroupQuickAppDTO> getGroupQuickApps(String groupId) {
        String cacheKey = "group:" + groupId;

        List<GroupQuickAppDTO> cached = cacheService.get(
                ImCaffeineCacheConfig.CACHE_GROUP_INFO,
                cacheKey,
                List.class,
                () -> loadGroupQuickApps(groupId),
                ImRedisConfig.SESSION_TTL_SECONDS
        );

        if (cached != null) {
            return cached.stream()
                    .filter(app -> Boolean.TRUE.equals(app.isEnabled()))
                    .sorted((a, b) -> a.displayOrder().compareTo(b.displayOrder()))
                    .toList();
        }

        return List.of();
    }

    /**
     * 从数据库加载群组快速应用
     */
    private List<GroupQuickAppDTO> loadGroupQuickApps(String groupId) {
        List<ImGroupQuickAppPO> apps = quickAppMapper.selectEnabledByGroupId(groupId);
        return apps.stream()
                .map(this::convertToDTO)
                .toList();
    }

    /**
     * 创建快速应用
     */
    @Transactional
    public GroupQuickAppDTO createQuickApp(GroupQuickAppCommand command, String userId) {
        int count = quickAppMapper.checkAppExists(command.groupId(), command.appName());
        if (count > 0) {
            throw new IllegalStateException("该应用已存在: " + command.appName());
        }

        ImGroupQuickAppPO app = new ImGroupQuickAppPO();
        app.setQuickAppId(java.util.UUID.randomUUID().toString());
        app.setGroupId(command.groupId());
        app.setAppName(command.appName());
        app.setAppIcon(command.appIcon());
        app.setAppUrl(command.appUrl());
        app.setAppType(command.appType());
        app.setAppConfig(command.appConfig());
        app.setDisplayOrder(command.displayOrder());
        app.setIsEnabled(1);
        app.setCreateBy(userId);

        quickAppMapper.insert(app);

        clearGroupQuickAppCache(command.groupId());

        log.info("[IM-QuickApp] 创建快速应用: groupId={}, appName={}, userId={}",
                command.groupId(), command.appName(), userId);

        return convertToDTO(app);
    }

    /**
     * 更新快速应用
     */
    @Transactional
    public GroupQuickAppDTO updateQuickApp(String quickAppId, GroupQuickAppCommand command, String userId) {
        ImGroupQuickAppPO app = quickAppMapper.selectById(quickAppId);
        if (app == null) {
            throw new IllegalArgumentException("快速应用不存在: " + quickAppId);
        }

        app.setAppName(command.appName());
        app.setAppIcon(command.appIcon());
        app.setAppUrl(command.appUrl());
        app.setAppType(command.appType());
        app.setAppConfig(command.appConfig());
        app.setDisplayOrder(command.displayOrder());
        app.setUpdateBy(userId);

        quickAppMapper.updateById(app);

        clearGroupQuickAppCache(app.getGroupId());

        log.info("[IM-QuickApp] 更新快速应用: quickAppId={}, appName={}, userId={}",
                quickAppId, command.appName(), userId);

        return convertToDTO(app);
    }

    /**
     * 删除快速应用
     */
    @Transactional
    public void deleteQuickApp(String quickAppId, String userId) {
        ImGroupQuickAppPO app = quickAppMapper.selectById(quickAppId);
        if (app == null) {
            throw new IllegalArgumentException("快速应用不存在: " + quickAppId);
        }

        quickAppMapper.deleteById(quickAppId);

        clearGroupQuickAppCache(app.getGroupId());

        log.info("[IM-QuickApp] 删除快速应用: quickAppId={}, userId={}", quickAppId, userId);
    }

    /**
     * 启用/禁用快速应用
     */
    @Transactional
    public GroupQuickAppDTO toggleQuickApp(String quickAppId, boolean enabled, String userId) {
        ImGroupQuickAppPO app = quickAppMapper.selectById(quickAppId);
        if (app == null) {
            throw new IllegalArgumentException("快速应用不存在: " + quickAppId);
        }

        app.setIsEnabled(enabled ? 1 : 0);
        app.setUpdateBy(userId);

        quickAppMapper.updateById(app);

        clearGroupQuickAppCache(app.getGroupId());

        log.info("[IM-QuickApp] {}快速应用: quickAppId={}, userId={}",
                enabled ? "启用" : "禁用", quickAppId, userId);

        return convertToDTO(app);
    }

    /**
     * 批量更新排序
     */
    @Transactional
    public void updateDisplayOrder(String groupId, List<String> quickAppIds, String userId) {
        for (int i = 0; i < quickAppIds.size(); i++) {
            ImGroupQuickAppPO app = quickAppMapper.selectById(quickAppIds.get(i));
            if (app != null && app.getGroupId().equals(groupId)) {
                app.setDisplayOrder(i);
                app.setUpdateBy(userId);
                quickAppMapper.updateById(app);
            }
        }

        clearGroupQuickAppCache(groupId);

        log.info("[IM-QuickApp] 更新排序: groupId={}, count={}, userId={}",
                groupId, quickAppIds.size(), userId);
    }

    /**
     * 清除群组快速应用缓存
     */
    private void clearGroupQuickAppCache(String groupId) {
        CompletableFuture.runAsync(() -> {
            cacheService.evict(ImCaffeineCacheConfig.CACHE_GROUP_INFO, "group:" + groupId);
        }, cacheRefreshExecutor);
    }

    /**
     * 转换为DTO
     */
    private GroupQuickAppDTO convertToDTO(ImGroupQuickAppPO po) {
        return new GroupQuickAppDTO(
                po.getQuickAppId(),
                po.getGroupId(),
                po.getAppName(),
                po.getAppIcon(),
                po.getAppUrl(),
                po.getAppType(),
                po.getAppConfig(),
                po.getDisplayOrder(),
                po.getIsEnabled() == 1
        );
    }
}
