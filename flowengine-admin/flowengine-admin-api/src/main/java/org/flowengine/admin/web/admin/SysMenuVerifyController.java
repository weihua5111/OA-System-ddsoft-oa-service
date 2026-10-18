package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.dto.SysMenuExtendSaveDTO;
import org.flowengine.admin.application.dto.SysMenuVerifyDTO;
import org.flowengine.admin.application.service.SysMenuVerifyService;
import org.flowengine.admin.application.vo.SysMenuVerifyResultVO;
import org.flowengine.admin.domain.entity.SysMenuExtend;
import org.flowengine.admin.infrastructure.mapper.SysMenuExtendMapper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 菜单验证Controller
 * 
 * <p>
 * 提供菜单验证相关API接口
 */
@Slf4j
@Validated
@Tag(name = "菜单验证API")
@RestController("feSysMenuVerifyController")
@RequestMapping("/fe/admin/sys/menu/verify")
@RequiredArgsConstructor
public class SysMenuVerifyController {

    private final SysMenuVerifyService menuVerifyService;
    private final SysMenuExtendMapper menuExtendMapper;

    /**
     * 密码验证
     */
    @Operation(summary = "密码验证", description = "验证访问菜单的密码")
    @PostMapping("/password")
    public SysMenuVerifyResultVO verifyByPassword(
            @Validated @RequestBody SysMenuVerifyDTO dto,
            @Parameter(hidden = true) Long userId) {
        
        log.info("密码验证请求, menuId={}, userId={}", dto.getMenuId(), userId);
        
        boolean verified = menuVerifyService.verifyByPassword(dto.getMenuId(), dto.getPassword(), userId);
        
        SysMenuVerifyResultVO result = new SysMenuVerifyResultVO();
        result.setMenuId(dto.getMenuId());
        result.setVerified(verified);
        result.setMessage(verified ? "验证通过" : "密码错误");
        result.setNeedVerify(true);
        
        return result;
    }

    /**
     * 获取验证状态
     */
    @Operation(summary = "获取验证状态", description = "获取菜单的验证状态")
    @GetMapping("/status/{menuId}")
    public SysMenuVerifyResultVO getVerifyStatus(
            @Parameter(description = "菜单ID") @PathVariable Long menuId,
            @Parameter(hidden = true) Long userId,
            @Parameter(hidden = true) Long deptId,
            @Parameter(hidden = true) java.util.List<Long> roleIds) {

        SysMenuVerifyService.VerifyStatusVO vo = menuVerifyService.getVerifyStatus(menuId, userId, deptId, roleIds);
        SysMenuVerifyResultVO result = new SysMenuVerifyResultVO();
        result.setMenuId(vo.getMenuId());
        result.setNeedVerify(vo.getNeedVerify());
        result.setVerifyType(vo.getVerifyType());
        result.setVerified(vo.getVerified());
        return result;
    }

    /**
     * 批量获取验证状态
     */
    @Operation(summary = "批量获取验证状态", description = "批量获取多个菜单的验证状态")
    @PostMapping("/batch-status")
    public Map<Long, Boolean> batchGetVerifyStatus(
            @RequestBody java.util.List<Long> menuIds,
            @Parameter(hidden = true) Long userId,
            @Parameter(hidden = true) Long deptId,
            @Parameter(hidden = true) java.util.List<Long> roleIds) {
        
        return menuVerifyService.batchVerifyStatus(menuIds, userId, deptId, roleIds);
    }

    /**
     * 清除验证缓存
     */
    @Operation(summary = "清除验证缓存", description = "清除菜单的验证缓存")
    @DeleteMapping("/cache/{menuId}")
    public Boolean clearVerifyCache(
            @Parameter(description = "菜单ID") @PathVariable Long menuId,
            @Parameter(hidden = true) Long userId) {
        
        menuVerifyService.clearVerifyCache(menuId, userId);
        return true;
    }

    /**
     * 清除所有验证缓存
     */
    @Operation(summary = "清除所有验证缓存", description = "清除所有菜单的验证缓存")
    @DeleteMapping("/cache-all")
    public Boolean clearAllVerifyCache() {
        menuVerifyService.clearAllVerifyCache();
        return true;
    }

    /**
     * 获取菜单扩展配置
     */
    @Operation(summary = "获取菜单扩展配置", description = "获取菜单的扩展配置信息")
    @GetMapping("/config/{menuId}")
    public SysMenuExtend getMenuExtend(
            @Parameter(description = "菜单ID") @PathVariable Long menuId) {
        
        return menuExtendMapper.selectByMenuId(menuId);
    }

    /**
     * 保存菜单扩展配置
     */
    @Operation(summary = "保存菜单扩展配置", description = "保存菜单的扩展配置信息")
    @PostMapping("/config")
    @SaCheckPermission("system:menuVerify:edit")
    public Boolean saveMenuExtend(@Validated @RequestBody SysMenuExtendSaveDTO dto) {
        
        SysMenuExtend extend = new SysMenuExtend();
        extend.setMenuId(dto.getMenuId());
        extend.setVerifyType(dto.getVerifyType());
        extend.setVerifyPassword(dto.getVerifyPassword());
        extend.setVerifyCacheMinutes(dto.getVerifyCacheMinutes());
        extend.setVerifyUserIds(dto.getVerifyUserIds());
        extend.setVerifyDeptIds(dto.getVerifyDeptIds());
        extend.setVerifyRoleIds(dto.getVerifyRoleIds());
        extend.setSelectedColor(dto.getSelectedColor());
        extend.setSelectedFontSize(dto.getSelectedFontSize());
        extend.setSelectedFontWeight(dto.getSelectedFontWeight());
        extend.setBackgroundColor(dto.getBackgroundColor());
        extend.setFontSize(dto.getFontSize());
        extend.setIconType(dto.getIconType());
        extend.setMicroscale(dto.getMicroscale());
        extend.setMicroscaleUrl(dto.getMicroscaleUrl());
        extend.setMicroscaleMethod(dto.getMicroscaleMethod());
        extend.setMicroscaleInterval(dto.getMicroscaleInterval());
        extend.setBadgeFormat(dto.getBadgeFormat());
        extend.setBadgePosition(dto.getBadgePosition());
        extend.setContextMenuId(dto.getContextMenuId());
        extend.setMoreType(dto.getMoreType());
        extend.setMoreUrl(dto.getMoreUrl());
        extend.setMoreCss(dto.getMoreCss());
        extend.setExtData(dto.getExtData());
        
        Long count = menuExtendMapper.selectCount(null);
        if (count != null && count > 0) {
            menuExtendMapper.updateById(extend);
        } else {
            menuExtendMapper.insert(extend);
        }
        
        return true;
    }
}
