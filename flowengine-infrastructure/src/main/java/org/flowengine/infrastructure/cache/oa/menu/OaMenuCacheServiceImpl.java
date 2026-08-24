package org.flowengine.infrastructure.cache.oa.menu;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.oa.menu.aggregate.OaMenu;
import org.flowengine.domain.model.oa.menu.aggregate.OaMenuType;
import org.flowengine.domain.service.oa.menu.OaMenuCacheService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * OA菜单缓存服务实现（基础设施层）
 * <p>
 * 实现领域接口 {@link OaMenuCacheService}，
 * 通过 Spring AutoConfiguration 自动注册 Bean，遵循 DDD 依赖倒置原则。
 *
 * <p>
 * 缓存策略：L1 Caffeine（本地缓存）+ L2 Redis（分布式缓存）
 * - L1 Caffeine：毫秒级访问，用于热点数据
 * - L2 Redis：分布式缓存，用于多实例共享
 *
 * @author ChenWeihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaMenuCacheServiceImpl implements OaMenuCacheService {

    private final OaMenuCaffeineCache caffeineCache;
    private final OaMenuRedisCache redisCache;

    // ==================== 菜单缓存操作 ====================

    /**
     * 获取菜单（多级缓存）
     * 1. 先查 L1 Caffeine
     * 2. L1 未命中，查询 L2 Redis
     * 3. L2 命中，回填 L1
     */
    @Override
    public Optional<OaMenu> getMenu(Long menuId) {
        // L1 Caffeine
        Optional<OaMenu> l1Result = caffeineCache.getMenu(menuId);
        if (l1Result.isPresent()) {
            return l1Result;
        }

        // L2 Redis
        Optional<OaMenu> l2Result = redisCache.getMenu(menuId);
        if (l2Result.isPresent()) {
            // 回填 L1
            caffeineCache.putMenu(l2Result.get());
            return l2Result;
        }

        return Optional.empty();
    }

    /**
     * 缓存菜单（双写 L1 和 L2）
     */
    @Override
    public void putMenu(OaMenu menu) {
        caffeineCache.putMenu(menu);
        redisCache.putMenu(menu);
    }

    /**
     * 删除菜单缓存
     */
    @Override
    public void evictMenu(Long menuId) {
        caffeineCache.evictMenu(menuId);
        redisCache.evictMenu(menuId);
    }

    /**
     * 获取菜单树（多级缓存）
     */
    @Override
    public Optional<List<OaMenu>> getMenuTree(Long menuTypeId) {
        // L1 Caffeine
        Optional<List<OaMenu>> l1Result = caffeineCache.getMenuTree(menuTypeId);
        if (l1Result.isPresent()) {
            return l1Result;
        }

        // L2 Redis
        Optional<List<OaMenu>> l2Result = redisCache.getMenuTree(menuTypeId);
        if (l2Result.isPresent()) {
            // 回填 L1
            caffeineCache.putMenuTree(menuTypeId, l2Result.get());
            return l2Result;
        }

        return Optional.empty();
    }

    /**
     * 缓存菜单树
     */
    @Override
    public void putMenuTree(Long menuTypeId, List<OaMenu> tree) {
        caffeineCache.putMenuTree(menuTypeId, tree);
        redisCache.putMenuTree(menuTypeId, tree);
    }

    /**
     * 删除菜单类型树缓存
     */
    @Override
    public void evictMenuTree(Long menuTypeId) {
        caffeineCache.evictMenuTree(menuTypeId);
        redisCache.evictMenuTreeByType(menuTypeId);
    }

    /**
     * 批量获取菜单（L1 + L2 多级缓存）
     */
    @Override
    public Map<Long, OaMenu> getMenus(Iterable<Long> menuIds) {
        Map<Long, OaMenu> result = new java.util.HashMap<>();

        // 收集所有待查 ID
        List<Long> allIds = new java.util.ArrayList<>();
        for (Long id : menuIds) {
            allIds.add(id);
        }

        // L1 Caffeine 批量查询
        Map<Long, OaMenu> l1Result = caffeineCache.getMenus(allIds);
        result.putAll(l1Result);

        // 找出 L1 未命中的 ID
        List<Long> missIds = allIds.stream()
                .filter(id -> !result.containsKey(id))
                .collect(java.util.stream.Collectors.toList());

        // 从 L2 获取未命中的
        if (!missIds.isEmpty()) {
            Map<Long, OaMenu> l2Result = redisCache.getMenus(missIds);
            result.putAll(l2Result);

            // 回填 L1
            if (!l2Result.isEmpty()) {
                caffeineCache.putMenus(new java.util.ArrayList<>(l2Result.values()));
            }
        }

        return result;
    }

    /**
     * 批量缓存菜单
     */
    @Override
    public void putMenus(List<OaMenu> menus) {
        if (menus != null && !menus.isEmpty()) {
            caffeineCache.putMenus(menus);
            redisCache.putMenus(menus);
        }
    }

    // ==================== 菜单类型缓存操作 ====================

    /**
     * 获取菜单类型（多级缓存）
     */
    @Override
    public Optional<OaMenuType> getMenuType(Long typeId) {
        // L1 Caffeine
        Optional<OaMenuType> l1Result = caffeineCache.getMenuType(typeId);
        if (l1Result.isPresent()) {
            return l1Result;
        }

        // L2 Redis
        Optional<OaMenuType> l2Result = redisCache.getMenuType(typeId);
        if (l2Result.isPresent()) {
            // 回填 L1
            caffeineCache.putMenuType(l2Result.get());
            return l2Result;
        }

        return Optional.empty();
    }

    /**
     * 缓存菜单类型
     */
    @Override
    public void putMenuType(OaMenuType menuType) {
        caffeineCache.putMenuType(menuType);
        redisCache.putMenuType(menuType);
    }

    /**
     * 删除菜单类型缓存
     */
    @Override
    public void evictMenuType(Long typeId) {
        caffeineCache.evictMenuType(typeId);
        redisCache.evictMenuType(typeId);
    }

    /**
     * 获取所有菜单类型（多级缓存）
     */
    @Override
    public Optional<List<OaMenuType>> getAllMenuTypes() {
        // L1 Caffeine
        Optional<List<OaMenuType>> l1Result = caffeineCache.getAllMenuTypes();
        if (l1Result.isPresent()) {
            return l1Result;
        }

        // L2 Redis
        Optional<List<OaMenuType>> l2Result = redisCache.getAllMenuTypes();
        if (l2Result.isPresent()) {
            // 回填 L1
            caffeineCache.putAllMenuTypes(l2Result.get());
            return l2Result;
        }

        return Optional.empty();
    }

    /**
     * 缓存所有菜单类型
     */
    @Override
    public void putAllMenuTypes(List<OaMenuType> types) {
        if (types != null && !types.isEmpty()) {
            caffeineCache.putAllMenuTypes(types);
            redisCache.putAllMenuTypes(types);
        }
    }

    // ==================== 缓存管理 ====================

    /**
     * 清除所有缓存
     */
    @Override
    public void clearAll() {
        caffeineCache.clearAll();
        redisCache.clearAllMenuCache();
    }
}
