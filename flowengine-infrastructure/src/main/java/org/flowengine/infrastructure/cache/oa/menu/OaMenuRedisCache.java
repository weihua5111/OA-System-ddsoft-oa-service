package org.flowengine.infrastructure.cache.oa.menu;


import org.flowengine.common.redis.utils.RedisUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.oa.menu.aggregate.OaMenu;
import org.flowengine.domain.model.oa.menu.aggregate.OaMenuType;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * OA菜单Redis分布式缓存（L2缓存）
 * <p>
 * 基于 Redis Hash 和 String 实现菜单数据的分布式缓存。
 * Key 命名规范：oa:menu:{type}:{id}
 * <ul>
 *   <li>单条菜单：oa:menu:item:{menuId}</li>
 *   <li>菜单树：oa:menu:tree:{menuTypeId}</li>
 *   <li>菜单类型：oa:menu:type:{typeId}</li>
 *   <li>所有菜单类型：oa:menu:types:all</li>
 * </ul>
 *
 * @author ChenWeihua
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OaMenuRedisCache {

    private static final String MENU_KEY_PREFIX = "oa:menu:item:";
    private static final String MENU_TREE_KEY_PREFIX = "oa:menu:tree:";
    private static final String MENU_TYPE_KEY_PREFIX = "oa:menu:type:";
    private static final String ALL_MENU_TYPES_KEY = "oa:menu:types:all";

    /** 菜单缓存默认TTL：30分钟 */
    private static final long DEFAULT_MENU_TTL_MINUTES = 30L;

    /** 菜单树缓存默认TTL：10分钟 */
    private static final long DEFAULT_MENU_TREE_TTL_MINUTES = 10L;

    private final RedisTemplate<String, Object> redisTemplate;

    // ==================== 菜单缓存操作 ====================

    /**
     * 获取菜单（L2缓存）
     */
    public Optional<OaMenu> getMenu(Long menuId) {
        if (menuId == null) {
            return Optional.empty();
        }
        try {
            String key = MENU_KEY_PREFIX + menuId;
            Object value = redisTemplate.opsForValue().get(key);
            if (value instanceof OaMenu menu) {
                log.debug("Redis缓存命中菜单: menuId={}", menuId);
                return Optional.of(menu);
            }
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Redis获取菜单缓存异常: menuId={}", menuId, e);
            return Optional.empty();
        }
    }

    /**
     * 缓存菜单（L2缓存）
     */
    public void putMenu(OaMenu menu) {
        if (menu == null || menu.getMenuId() == null) {
            return;
        }
        try {
            String key = MENU_KEY_PREFIX + menu.getMenuId();
            redisTemplate.opsForValue().set(key, menu, Duration.ofMinutes(DEFAULT_MENU_TTL_MINUTES));
            log.debug("Redis缓存菜单: menuId={}", menu.getMenuId());
        } catch (Exception e) {
            log.warn("Redis缓存菜单异常: menuId={}", menu.getMenuId(), e);
        }
    }

    /**
     * 删除菜单缓存（L2缓存）
     */
    public void evictMenu(Long menuId) {
        if (menuId == null) {
            return;
        }
        try {
            String key = MENU_KEY_PREFIX + menuId;
            redisTemplate.delete(key);
            log.debug("Redis删除菜单缓存: menuId={}", menuId);
        } catch (Exception e) {
            log.warn("Redis删除菜单缓存异常: menuId={}", menuId, e);
        }
    }

    /**
     * 获取菜单树（L2缓存）
     */
    public Optional<List<OaMenu>> getMenuTree(Long menuTypeId) {
        if (menuTypeId == null) {
            return Optional.empty();
        }
        try {
            String key = MENU_TREE_KEY_PREFIX + menuTypeId;
            Object value = redisTemplate.opsForValue().get(key);
            if (value instanceof List<?> list) {
                @SuppressWarnings("unchecked")
                List<OaMenu> tree = (List<OaMenu>) list;
                log.debug("Redis缓存命中菜单树: menuTypeId={}, size={}", menuTypeId, tree.size());
                return Optional.of(tree);
            }
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Redis获取菜单树缓存异常: menuTypeId={}", menuTypeId, e);
            return Optional.empty();
        }
    }

    /**
     * 缓存菜单树（L2缓存）
     */
    public void putMenuTree(Long menuTypeId, List<OaMenu> tree) {
        if (menuTypeId == null || tree == null) {
            return;
        }
        try {
            String key = MENU_TREE_KEY_PREFIX + menuTypeId;
            redisTemplate.opsForValue().set(key, tree, Duration.ofMinutes(DEFAULT_MENU_TREE_TTL_MINUTES));
            log.debug("Redis缓存菜单树: menuTypeId={}, size={}", menuTypeId, tree.size());
        } catch (Exception e) {
            log.warn("Redis缓存菜单树异常: menuTypeId={}", menuTypeId, e);
        }
    }

    /**
     * 删除菜单类型树缓存（L2缓存）
     */
    public void evictMenuTreeByType(Long menuTypeId) {
        if (menuTypeId == null) {
            return;
        }
        try {
            String key = MENU_TREE_KEY_PREFIX + menuTypeId;
            redisTemplate.delete(key);
            log.debug("Redis删除菜单树缓存: menuTypeId={}", menuTypeId);
        } catch (Exception e) {
            log.warn("Redis删除菜单树缓存异常: menuTypeId={}", menuTypeId, e);
        }
    }

    /**
     * 批量获取菜单（L2缓存）
     */
    public Map<Long, OaMenu> getMenus(Iterable<Long> menuIds) {
        Map<Long, OaMenu> result = new java.util.HashMap<>();
        for (Long menuId : menuIds) {
            getMenu(menuId).ifPresent(menu -> result.put(menuId, menu));
        }
        return result;
    }

    /**
     * 批量缓存菜单（L2缓存）
     */
    public void putMenus(List<OaMenu> menus) {
        if (menus == null || menus.isEmpty()) {
            return;
        }
        for (OaMenu menu : menus) {
            putMenu(menu);
        }
        log.debug("Redis批量缓存菜单: size={}", menus.size());
    }

    // ==================== 菜单类型缓存操作 ====================

    /**
     * 获取菜单类型（L2缓存）
     */
    public Optional<OaMenuType> getMenuType(Long typeId) {
        if (typeId == null) {
            return Optional.empty();
        }
        try {
            String key = MENU_TYPE_KEY_PREFIX + typeId;
            Object value = redisTemplate.opsForValue().get(key);
            if (value instanceof OaMenuType menuType) {
                log.debug("Redis缓存命中菜单类型: typeId={}", typeId);
                return Optional.of(menuType);
            }
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Redis获取菜单类型缓存异常: typeId={}", typeId, e);
            return Optional.empty();
        }
    }

    /**
     * 缓存菜单类型（L2缓存）
     */
    public void putMenuType(OaMenuType menuType) {
        if (menuType == null || menuType.getTypeId() == null) {
            return;
        }
        try {
            String key = MENU_TYPE_KEY_PREFIX + menuType.getTypeId();
            redisTemplate.opsForValue().set(key, menuType, Duration.ofMinutes(DEFAULT_MENU_TTL_MINUTES));
            log.debug("Redis缓存菜单类型: typeId={}", menuType.getTypeId());
        } catch (Exception e) {
            log.warn("Redis缓存菜单类型异常: typeId={}", menuType.getTypeId(), e);
        }
    }

    /**
     * 删除菜单类型缓存（L2缓存）
     */
    public void evictMenuType(Long typeId) {
        if (typeId == null) {
            return;
        }
        try {
            String key = MENU_TYPE_KEY_PREFIX + typeId;
            redisTemplate.delete(key);
            log.debug("Redis删除菜单类型缓存: typeId={}", typeId);
        } catch (Exception e) {
            log.warn("Redis删除菜单类型缓存异常: typeId={}", typeId, e);
        }
    }

    /**
     * 获取所有菜单类型（L2缓存）
     */
    public Optional<List<OaMenuType>> getAllMenuTypes() {
        try {
            Object value = redisTemplate.opsForValue().get(ALL_MENU_TYPES_KEY);
            if (value instanceof List<?> list) {
                @SuppressWarnings("unchecked")
                List<OaMenuType> types = (List<OaMenuType>) list;
                log.debug("Redis缓存命中所有菜单类型: size={}", types.size());
                return Optional.of(types);
            }
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Redis获取所有菜单类型缓存异常", e);
            return Optional.empty();
        }
    }

    /**
     * 缓存所有菜单类型（L2缓存）
     */
    public void putAllMenuTypes(List<OaMenuType> types) {
        if (types == null || types.isEmpty()) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(ALL_MENU_TYPES_KEY, types, Duration.ofMinutes(DEFAULT_MENU_TTL_MINUTES));
            log.debug("Redis缓存所有菜单类型: size={}", types.size());
        } catch (Exception e) {
            log.warn("Redis缓存所有菜单类型异常", e);
        }
    }

    // ==================== 缓存管理 ====================

    /**
     * 清除所有菜单缓存
     */
    public void clearAllMenuCache() {
        try {
            // 清除菜单相关Key（使用模式匹配）
            clearKeysByPattern(MENU_KEY_PREFIX + "*");
            clearKeysByPattern(MENU_TREE_KEY_PREFIX + "*");
            clearKeysByPattern(MENU_TYPE_KEY_PREFIX + "*");
            redisTemplate.delete(ALL_MENU_TYPES_KEY);
            log.info("Redis清除所有OA菜单缓存");
        } catch (Exception e) {
            log.warn("Redis清除所有菜单缓存异常", e);
        }
    }

    private void clearKeysByPattern(String pattern) {
        try {
            var keys = RedisUtils.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
        } catch (Exception e) {
            log.warn("Redis清除Key模式异常: pattern={}", pattern, e);
        }
    }
}
