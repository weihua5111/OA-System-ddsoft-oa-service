package org.flowengine.admin.web.admin;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.dto.SysMenuBadgeQueryDTO;
import org.flowengine.admin.application.service.SysMenuBadgeService;
import org.flowengine.admin.application.service.SysMenuVerifyService;
import org.flowengine.admin.application.vo.SysMenuBadgeResultVO;
import org.flowengine.system.menu.domain.SysMenuExtend;
import org.flowengine.system.menu.mapper.SysMenuExtendMapper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 菜单徽标Controller
 * 
 * <p>
 * 提供菜单徽标相关API接口
 */
@Slf4j
@Validated
@Tag(name = "菜单徽标API")
@RestController("feSysMenuBadgeController")
@RequestMapping("/fe/admin/sys/menu/badge")
@RequiredArgsConstructor
@SaCheckLogin
public class SysMenuBadgeController {

    private final SysMenuBadgeService menuBadgeService;
    private final SysMenuExtendMapper menuExtendMapper;
    private final SysMenuVerifyService menuVerifyService;

    /**
     * 批量获取徽标数量
     */
    @Operation(summary = "批量获取徽标数量", description = "批量获取多个菜单的徽标数量")
    @PostMapping("/count")
    public SysMenuBadgeResultVO batchGetBadgeCount(@Validated @RequestBody SysMenuBadgeQueryDTO dto) {
        
        log.info("批量获取徽标数量请求, menuIds={}", dto.getMenuIds());

        // 查询徽标URL配置
        List<SysMenuExtend> extendList = menuExtendMapper.selectByMenuIds(dto.getMenuIds());
        Map<Long, String> badgeUrls = new HashMap<>();

        for (SysMenuExtend ext : extendList) {
            if (ext != null && "on".equals(ext.getMicroscale()) && ext.getMicroscaleUrl() != null) {
                badgeUrls.put(ext.getMenuId(), ext.getMicroscaleUrl());
            }
        }

        // 获取徽标数量
        Map<Long, Integer> badgeCounts = menuBadgeService.batchGetBadgeCount(dto.getMenuIds(), badgeUrls);

        SysMenuBadgeResultVO result = new SysMenuBadgeResultVO();
        result.setBadgeCounts(badgeCounts);
        result.setSuccessCount((int) badgeCounts.values().stream().filter(v -> v > 0).count());
        result.setFailCount(dto.getMenuIds().size() - result.getSuccessCount());
        result.setTotalCount(dto.getMenuIds().size());

        return result;
    }

    /**
     * 刷新单个徽标
     */
    @Operation(summary = "刷新徽标", description = "刷新指定菜单的徽标数量")
    @PostMapping("/refresh/{menuId}")
    public Boolean refreshBadge(@Parameter(description = "菜单ID") @PathVariable Long menuId) {

        SysMenuExtend ext = menuExtendMapper.selectByMenuId(menuId);
        if (ext != null && "on".equals(ext.getMicroscale()) && ext.getMicroscaleUrl() != null) {
            menuBadgeService.asyncRefreshBadge(menuId, ext.getMicroscaleUrl());
        }

        return true;
    }

    /**
     * 批量刷新徽标
     */
    @Operation(summary = "批量刷新徽标", description = "批量刷新多个菜单的徽标数量")
    @PostMapping("/refresh-batch")
    public Boolean batchRefreshBadge(@Validated @RequestBody SysMenuBadgeQueryDTO dto) {

        List<SysMenuExtend> extBatchList = menuExtendMapper.selectByMenuIds(dto.getMenuIds());
        Map<Long, String> badgeUrls = new HashMap<>();

        for (SysMenuExtend ext : extBatchList) {
            if (ext != null && "on".equals(ext.getMicroscale()) && ext.getMicroscaleUrl() != null) {
                badgeUrls.put(ext.getMenuId(), ext.getMicroscaleUrl());
            }
        }
        
        menuBadgeService.batchRefreshBadge(badgeUrls);
        
        return true;
    }

    /**
     * 清除徽标缓存
     */
    @Operation(summary = "清除徽标缓存", description = "清除指定菜单的徽标缓存")
    @DeleteMapping("/cache/{menuId}")
    public Boolean clearBadgeCache(@Parameter(description = "菜单ID") @PathVariable Long menuId) {
        menuBadgeService.clearBadgeCache(menuId);
        return true;
    }

    /**
     * 清除所有徽标缓存
     */
    @Operation(summary = "清除所有徽标缓存", description = "清除所有菜单的徽标缓存")
    @DeleteMapping("/cache-all")
    public Boolean clearAllBadgeCache() {
        menuBadgeService.clearAllBadgeCache();
        return true;
    }
}
