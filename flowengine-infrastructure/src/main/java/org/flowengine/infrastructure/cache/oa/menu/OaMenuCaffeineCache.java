package org.flowengine.infrastructure.cache.oa.menu;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.oa.menu.aggregate.OaMenu;
import org.flowengine.domain.model.oa.menu.aggregate.OaMenuType;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * OA菜单Caffeine本地缓存（L1缓存）
 * <p>
 * 性能指标：P99 < 80ms, TPS > 1500
 * Caffeine作为本地缓存，提供极低的访问延迟
 *
 * @author ChenWeihua
 */
@Slf4j
@Component
public class OaMenuCaffeineCache {

    /** 菜单本地缓存 */
    private final Cache<Long, OaMenu> menuCache;

    /** 菜单树本地缓存 */
    private final Cache<Long, List<OaMenu>> menuTreeCache;

    /** 菜单类型本地缓存 */
    private final Cache<Long, OaMenuType> menuTypeCache;

    /** 所有菜单类型本地缓存 */
    private final Cache<String, List<OaMenuType>> allMenuTypesCache;

    /** 批量菜单缓存（用于预热） */
    private final Cache<Long, OaMenu> batchMenuCache;

    public OaMenuCaffeineCache() {
        // 菜单缓存：最大500条，30分钟过期
        this.menuCache = Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(Duration.ofMinutes(30))
                .recordStats()
                .build();

        // 菜单树缓存：最大20棵菜单体系，10分钟过期
        this.menuTreeCache = Caffeine.newBuilder()
                .maximumSize(20)
                .expireAfterWrite(Duration.ofMinutes(10))
                .recordStats()
                .build();

        // 菜单类型缓存：最大50个类型，30分钟过期
        this.menuTypeCache = Caffeine.newBuilder()
                .maximumSize(50)
                .expireAfterWrite(Duration.ofMinutes(30))
                .recordStats()
                .build();

        // 所有菜单类型缓存：最大2条（全校列表）
        this.allMenuTypesCache = Caffeine.newBuilder()
                .maximumSize(2)
                .expireAfterWrite(Duration.ofMinutes(30))
                .recordStats()
                .build();

        // 批量菜单缓存（用于预热）
        this.batchMenuCache = Caffeine.newBuilder()
                .maximumSize(1000)
                .expireAfterWrite(Duration.ofMinutes(30))
                .recordStats()
                .build();

        log.info("OA菜单Caffeine本地缓存初始化完成");
    }

    // ==================== 菜单缓存操作 ====================

    /**
     * 获取菜单（L1缓存）
     */
    public Optional<OaMenu> getMenu(Long menuId) {
        OaMenu menu = menuCache.getIfPresent(menuId);
        if (menu != null) {
            log.debug("Caffeine缓存命中菜单: menuId={}", menuId);
            return Optional.of(menu);
        }
        return Optional.empty();
    }

    /**
     * 缓存菜单（L1缓存）
     */
    public void putMenu(OaMenu menu) {
        if (menu != null && menu.getMenuId() != null) {
            menuCache.put(menu.getMenuId(), menu);
            log.debug("Caffeine缓存菜单: menuId={}", menu.getMenuId());
        }
    }

    /**
     * 删除菜单缓存（L1缓存）
     */
    public void evictMenu(Long menuId) {
        menuCache.invalidate(menuId);
        log.debug("Caffeine删除菜单缓存: menuId={}", menuId);
    }

    /**
     * 获取菜单树（L1缓存）
     */
    public Optional<List<OaMenu>> getMenuTree(Long menuTypeId) {
        List<OaMenu> tree = menuTreeCache.getIfPresent(menuTypeId);
        if (tree != null) {
            log.debug("Caffeine缓存命中菜单树: menuTypeId={}", menuTypeId);
            return Optional.of(tree);
        }
        return Optional.empty();
    }

    /**
     * 缓存菜单树（L1缓存）
     */
    public void putMenuTree(Long menuTypeId, List<OaMenu> tree) {
        if (tree != null) {
            menuTreeCache.put(menuTypeId, tree);
            log.debug("Caffeine缓存菜单树: menuTypeId={}, size={}", menuTypeId, tree.size());
        }
    }

    /**
     * 删除菜单类型树缓存（L1缓存）
     */
    public void evictMenuTree(Long menuTypeId) {
        menuTreeCache.invalidate(menuTypeId);
        log.debug("Caffeine删除菜单树缓存: menuTypeId={}", menuTypeId);
    }

    /**
     * 批量获取菜单（L1缓存）
     */
    public Map<Long, OaMenu> getMenus(Iterable<Long> menuIds) {
        Map<Long, OaMenu> result = new ConcurrentHashMap<>();
        for (Long menuId : menuIds) {
            getMenu(menuId).ifPresent(menu -> result.put(menuId, menu));
        }
        return result;
    }

    /**
     * 批量缓存菜单（L1缓存）
     */
    public void putMenus(List<OaMenu> menus) {
        if (menus != null && !menus.isEmpty()) {
            Map<Long, OaMenu> cacheMap = menus.stream()
                    .filter(m -> m.getMenuId() != null)
                    .collect(Collectors.toMap(OaMenu::getMenuId, m -> m));
            menuCache.putAll(cacheMap);
            log.debug("Caffeine批量缓存菜单: size={}", menus.size());
        }
    }

    // ==================== 菜单类型缓存操作 ====================

    /**
     * 获取菜单类型（L1缓存）
     */
    public Optional<OaMenuType> getMenuType(Long typeId) {
        OaMenuType menuType = menuTypeCache.getIfPresent(typeId);
        if (menuType != null) {
            log.debug("Caffeine缓存命中菜单类型: typeId={}", typeId);
            return Optional.of(menuType);
        }
        return Optional.empty();
    }

    /**
     * 缓存菜单类型（L1缓存）
     */
    public void putMenuType(OaMenuType menuType) {
        if (menuType != null && menuType.getTypeId() != null) {
            menuTypeCache.put(menuType.getTypeId(), menuType);
            log.debug("Caffeine缓存菜单类型: typeId={}", menuType.getTypeId());
        }
    }

    /**
     * 删除菜单类型缓存（L1缓存）
     */
    public void evictMenuType(Long typeId) {
        menuTypeCache.invalidate(typeId);
        log.debug("Caffeine删除菜单类型缓存: typeId={}", typeId);
    }

    /**
     * 获取所有菜单类型（L1缓存）
     */
    public Optional<List<OaMenuType>> getAllMenuTypes() {
        List<OaMenuType> types = allMenuTypesCache.getIfPresent("ALL");
        if (types != null) {
            log.debug("Caffeine缓存命中所有菜单类型");
            return Optional.of(types);
        }
        return Optional.empty();
    }

    /**
     * 缓存所有菜单类型（L1缓存）
     */
    public void putAllMenuTypes(List<OaMenuType> types) {
        if (types != null && !types.isEmpty()) {
            allMenuTypesCache.put("ALL", types);
            // 同时缓存单个类型
            types.forEach(this::putMenuType);
            log.debug("Caffeine缓存所有菜单类型: size={}", types.size());
        }
    }

    // ==================== 缓存管理 ====================

    /**
     * 清除所有菜单缓存
     */
    public void clearAll() {
        menuCache.invalidateAll();
        menuTreeCache.invalidateAll();
        menuTypeCache.invalidateAll();
        allMenuTypesCache.invalidateAll();
        batchMenuCache.invalidateAll();
        log.info("Caffeine清除所有OA菜单缓存");
    }

    /**
     * 获取缓存统计信息
     */
    public CacheStats getStats() {
        return new CacheStats(
                menuCache.estimatedSize(),
                menuTreeCache.estimatedSize(),
                menuTypeCache.estimatedSize(),
                menuCache.stats().hitCount(),
                menuCache.stats().hitRate(),
                menuCache.stats().missCount(),
                menuCache.stats().missRate()
        );
    }

    /**
     * 缓存统计信息
     */
    public record CacheStats(
            long menuCacheSize,
            long menuTreeCacheSize,
            long menuTypeCacheSize,
            long hitCount,
            double hitRate,
            long missCount,
            double missRate
    ) {
    }
}
