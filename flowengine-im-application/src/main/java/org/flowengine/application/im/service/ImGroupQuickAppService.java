package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.GroupQuickAppCommand;
import org.flowengine.application.im.dto.GroupQuickAppDTO;
import org.flowengine.im.domain.model.row.ImGroupQuickApp;
import org.flowengine.im.domain.repository.ImGroupQuickAppRepository;
import org.flowengine.im.domain.repository.ImMultiLevelCachePort;
import org.flowengine.infrastructure.im.config.ImCaffeineCacheConfig;
import org.flowengine.infrastructure.im.config.ImRedisConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.CompletableFuture;

/**
 * IM群组快速应用服务
 *
 * ：快速应用功能
 */
@Service
public class ImGroupQuickAppService {
    private static final Logger log = LoggerFactory.getLogger(ImGroupQuickAppService.class);

    /** 第二十波 im9 R6-9：数据访问改走 domain 端口，适配器逐字委托原 Mapper。 */
    private final ImGroupQuickAppRepository quickAppRepository;
    private final ImMultiLevelCachePort cacheService;
    private final Executor cacheRefreshExecutor;

    public ImGroupQuickAppService(
            ImGroupQuickAppRepository quickAppRepository,
            ImMultiLevelCachePort cacheService,
            @Qualifier("imCacheRefreshVirtualThreadPool") Executor cacheRefreshExecutor) {
        this.quickAppRepository = quickAppRepository;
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
        List<ImGroupQuickApp> apps = quickAppRepository.selectEnabledByGroupId(groupId);
        return apps.stream()
                .map(this::convertToDTO)
                .toList();
    }

    /**
     * 创建快速应用
     */
    @Transactional
    public GroupQuickAppDTO createQuickApp(GroupQuickAppCommand command, String userId) {
        int count = quickAppRepository.checkAppExists(command.groupId(), command.appName());
        if (count > 0) {
            throw new IllegalStateException("该应用已存在: " + command.appName());
        }

        // 第二十波 im9 R6-9：实体经端口 create() 工厂构造（第十四批同口径），
        // 应用层不再引用 infra PO 类型，MyBatis-Plus 映射语义由适配器返回的同一实例保留。
        ImGroupQuickApp app = quickAppRepository.create();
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

        quickAppRepository.insert(app);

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
        ImGroupQuickApp app = quickAppRepository.selectById(quickAppId);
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

        quickAppRepository.updateById(app);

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
        ImGroupQuickApp app = quickAppRepository.selectById(quickAppId);
        if (app == null) {
            throw new IllegalArgumentException("快速应用不存在: " + quickAppId);
        }

        quickAppRepository.deleteById(quickAppId);

        clearGroupQuickAppCache(app.getGroupId());

        log.info("[IM-QuickApp] 删除快速应用: quickAppId={}, userId={}", quickAppId, userId);
    }

    /**
     * 启用/禁用快速应用
     */
    @Transactional
    public GroupQuickAppDTO toggleQuickApp(String quickAppId, boolean enabled, String userId) {
        ImGroupQuickApp app = quickAppRepository.selectById(quickAppId);
        if (app == null) {
            throw new IllegalArgumentException("快速应用不存在: " + quickAppId);
        }

        app.setIsEnabled(enabled ? 1 : 0);
        app.setUpdateBy(userId);

        quickAppRepository.updateById(app);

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
        // 排序是全量覆盖场景：原本逐个 selectById 会按条目数线性打库。
        // 改为一次取回后按 id 建索引；写入仍逐条 updateById，保留原有的「仅更新本群应用」过滤。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        List<Long> appIds = new ArrayList<>(quickAppIds.size());
        for (String id : quickAppIds) {
            Long parsed = parseQuickAppId(id);
            if (parsed != null) {
                appIds.add(parsed);
            }
        }
        Map<Long, ImGroupQuickApp> appById = new HashMap<>();
        if (!appIds.isEmpty()) {
            List<ImGroupQuickApp> apps = quickAppRepository.selectBatchIds(appIds);
            if (apps != null) {
                for (ImGroupQuickApp app : apps) {
                    if (app != null && app.getId() != null) {
                        appById.put(app.getId(), app);
                    }
                }
            }
        }

        for (int i = 0; i < quickAppIds.size(); i++) {
            Long appId = parseQuickAppId(quickAppIds.get(i));
            ImGroupQuickApp app = appId == null ? null : appById.get(appId);
            if (app != null && app.getGroupId().equals(groupId)) {
                app.setDisplayOrder(i);
                app.setUpdateBy(userId);
                quickAppRepository.updateById(app);
            }
        }

        clearGroupQuickAppCache(groupId);

        log.info("[IM-QuickApp] 更新排序: groupId={}, count={}, userId={}",
                groupId, quickAppIds.size(), userId);
    }

    /**
     * 把外部传入的应用ID转成表主键类型。
     * 表上是 bigint，先在这里转 Long，避免让数据库把字符串隐式转成数字。
     *
     * @param id 外部传入的应用ID，允许为空
     * @return 合法则返回 Long，空值或非法数字返回 null（调用方按「跳过」处理）
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private Long parseQuickAppId(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(id.trim());
        } catch (NumberFormatException e) {
            log.info("[IM-QuickApp] 跳过非法应用ID: {}", id);
            return null;
        }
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
    private GroupQuickAppDTO convertToDTO(ImGroupQuickApp po) {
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
