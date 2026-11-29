package org.flowengine.admin.application.service;


import org.flowengine.common.redis.utils.RedisUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.entity.SysContextMenu;
import org.flowengine.admin.domain.entity.SysContextMenuItem;
import org.flowengine.admin.infrastructure.mapper.SysContextMenuMapper;
import org.flowengine.admin.infrastructure.mapper.SysContextMenuItemMapper;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * 右键菜单服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysContextMenuService {

    private final SysContextMenuMapper contextMenuMapper;
    private final SysContextMenuItemMapper contextMenuItemMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    
    private static final String CONTEXT_MENU_CACHE_PREFIX = "menu:context:";
    
    /**
     * 获取右键菜单详情
     */
    public SysContextMenu getContextMenu(Long menuId) {
        // 1. 查询菜单绑定的右键菜单
        String cacheKey = CONTEXT_MENU_CACHE_PREFIX + "menu:" + menuId;
        SysContextMenu cached = (SysContextMenu) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }
        
        // 2. 查询菜单扩展配置获取右键菜单ID
        SysContextMenu menu = contextMenuMapper.selectByMenuId(menuId);
        if (menu == null) {
            return null;
        }
        
        // 3. 查询菜单项
        List<SysContextMenuItem> items = contextMenuItemMapper.selectEnabledByContextMenuId(menu.getId());
        menu.setItems(items);
        
        // 4. 写入缓存
        redisTemplate.opsForValue().set(cacheKey, menu, Duration.ofMinutes(30));
        
        return menu;
    }
    
    /**
     * 批量获取右键菜单
     */
    public Map<Long, SysContextMenu> batchGetContextMenu(List<Long> menuIds) {
        Map<Long, SysContextMenu> result = new ConcurrentHashMap<>();
        
        if (menuIds == null || menuIds.isEmpty()) {
            return result;
        }
        
        // 1. 批量查询缓存
        List<String> cacheKeys = menuIds.stream().map(id -> CONTEXT_MENU_CACHE_PREFIX + "menu:" + id).toList();
        List<Object> cached = redisTemplate.opsForValue().multiGet(cacheKeys);
        
        List<Long> missIds = new CopyOnWriteArrayList<>();
        for (int i = 0; i < menuIds.size(); i++) {
            Long menuId = menuIds.get(i);
            Object value = cached != null && i < cached.size() ? cached.get(i) : null;
            if (value != null) {
                result.put(menuId, (SysContextMenu) value);
            } else {
                missIds.add(menuId);
            }
        }
        
        if (missIds.isEmpty()) {
            return result;
        }
        
        // 2. 批量查询未命中
        List<SysContextMenu> menus = contextMenuMapper.selectEnabledByMenuIds(missIds);
        if (menus == null || menus.isEmpty()) {
            return result;
        }
        
        // 3. 批量查询菜单项
        List<Long> contextMenuIds = menus.stream().map(SysContextMenu::getId).distinct().toList();
        List<SysContextMenuItem> allItems = contextMenuItemMapper.selectByContextMenuIds(contextMenuIds);
        
        Map<Long, List<SysContextMenuItem>> itemsMap = allItems.stream()
                .collect(Collectors.groupingBy(SysContextMenuItem::getContextMenuId));
        
        for (SysContextMenu menu : menus) {
            List<SysContextMenuItem> menuItems = itemsMap.get(menu.getId());
            menu.setItems(menuItems != null ? menuItems : List.of());
        }
        
        // 4. 写入缓存
        for (SysContextMenu menu : menus) {
            String cacheKey = CONTEXT_MENU_CACHE_PREFIX + "menu:" + menu.getMenuIds();
            redisTemplate.opsForValue().set(cacheKey, menu, Duration.ofMinutes(30));
        }
        
        return result;
    }
    
    /**
     * 创建右键菜单
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createContextMenu(SysContextMenu menu, List<SysContextMenuItem> items) {
        contextMenuMapper.insert(menu);
        
        if (items != null && !items.isEmpty()) {
            for (SysContextMenuItem item : items) {
                item.setContextMenuId(menu.getId());
                contextMenuItemMapper.insert(item);
            }
        }
        
        clearCacheByMenuType(menu.getId());
        
        return menu.getId();
    }
    
    /**
     * 更新右键菜单
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateContextMenu(SysContextMenu menu, List<SysContextMenuItem> items) {
        contextMenuMapper.updateById(menu);
        
        if (items != null) {
            contextMenuItemMapper.deleteByContextMenuId(menu.getId());
            
            for (SysContextMenuItem item : items) {
                item.setContextMenuId(menu.getId());
                contextMenuItemMapper.insert(item);
            }
        }
        
        clearCacheByMenuType(menu.getId());
    }
    
    /**
     * 删除右键菜单
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteContextMenu(Long id) {
        contextMenuItemMapper.deleteByContextMenuId(id);
        contextMenuMapper.deleteById(id);
        
        clearCacheByMenuType(id);
    }
    
    /**
     * 获取所有启用的右键菜单
     */
    public List<SysContextMenu> listEnabledContextMenus() {
        List<SysContextMenu> menus = contextMenuMapper.selectList(null);
        
        if (menus != null && !menus.isEmpty()) {
            List<Long> ids = menus.stream().map(SysContextMenu::getId).toList();
            List<SysContextMenuItem> allItems = contextMenuItemMapper.selectByContextMenuIds(ids);
            
            Map<Long, List<SysContextMenuItem>> itemsMap = allItems.stream()
                    .collect(Collectors.groupingBy(SysContextMenuItem::getContextMenuId));
            
            for (SysContextMenu menu : menus) {
                List<SysContextMenuItem> menuItems = itemsMap.get(menu.getId());
                menu.setItems(menuItems != null ? menuItems : List.of());
            }
        }
        
        return menus;
    }
    
    /**
     * 清除右键菜单缓存
     */
    public void clearCacheByMenuType(Long contextMenuId) {
        String pattern = CONTEXT_MENU_CACHE_PREFIX + "*";
        Set<String> keys = RedisUtils.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }
}
