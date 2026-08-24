package org.flowengine.domain.service.oa.menu;

import org.flowengine.domain.model.oa.menu.aggregate.OaMenu;
import org.flowengine.domain.model.oa.menu.aggregate.OaMenuType;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * OA菜单缓存服务接口（领域服务）
 * <p>
 * 定义在领域层，实现在基础设施层（flowengine-infrastructure）。
 * 遵循 DDD 依赖倒置原则：Application 层只依赖领域接口，不直接依赖 Infrastructure 实现。
 *
 * <p>
 * 缓存策略：L1 Caffeine（本地缓存）+ L2 Redis（分布式缓存）
 * - L1 Caffeine：毫秒级访问，用于热点数据
 * - L2 Redis：分布式缓存，用于多实例共享
 *
 * @author 陈伟华
 */
public interface OaMenuCacheService {

    // ==================== 菜单缓存操作 ====================

    /**
     * 获取菜单（多级缓存）
     * 1. 先查 L1 Caffeine
     * 2. L1 未命中，查询 L2 Redis
     * 3. L2 命中，回填 L1
     */
    Optional<OaMenu> getMenu(Long menuId);

    /**
     * 缓存菜单（双写 L1 和 L2）
     */
    void putMenu(OaMenu menu);

    /**
     * 删除菜单缓存
     */
    void evictMenu(Long menuId);

    /**
     * 获取菜单树（多级缓存）
     */
    Optional<List<OaMenu>> getMenuTree(Long menuTypeId);

    /**
     * 缓存菜单树
     */
    void putMenuTree(Long menuTypeId, List<OaMenu> tree);

    /**
     * 删除菜单类型树缓存
     */
    void evictMenuTree(Long menuTypeId);

    /**
     * 批量获取菜单（L1 + L2 多级缓存）
     */
    Map<Long, OaMenu> getMenus(Iterable<Long> menuIds);

    /**
     * 批量缓存菜单
     */
    void putMenus(List<OaMenu> menus);

    // ==================== 菜单类型缓存操作 ====================

    /**
     * 获取菜单类型（多级缓存）
     */
    Optional<OaMenuType> getMenuType(Long typeId);

    /**
     * 缓存菜单类型
     */
    void putMenuType(OaMenuType menuType);

    /**
     * 删除菜单类型缓存
     */
    void evictMenuType(Long typeId);

    /**
     * 获取所有菜单类型（多级缓存）
     */
    Optional<List<OaMenuType>> getAllMenuTypes();

    /**
     * 缓存所有菜单类型
     */
    void putAllMenuTypes(List<OaMenuType> types);

    // ==================== 缓存管理 ====================

    /**
     * 清除所有缓存
     */
    void clearAll();
}
