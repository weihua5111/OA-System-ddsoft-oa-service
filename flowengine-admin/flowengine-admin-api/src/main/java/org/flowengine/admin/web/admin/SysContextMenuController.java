package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.dto.SysContextMenuSaveDTO;
import org.flowengine.admin.application.service.SysContextMenuService;
import org.flowengine.admin.application.vo.SysContextMenuVO;
import org.flowengine.admin.domain.entity.SysContextMenu;
import org.flowengine.admin.domain.entity.SysContextMenuItem;
import org.flowengine.admin.infrastructure.mapper.SysContextMenuMapper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

/**
 * 右键菜单Controller
 * 
 * <p>
 * 提供右键菜单相关API接口
 */
@Slf4j
@Validated
@Tag(name = "右键菜单API")
@RestController("feSysContextMenuController")
@RequestMapping("/fe/admin/sys/menu/context-menu")
@RequiredArgsConstructor
public class SysContextMenuController {

    private final SysContextMenuService contextMenuService;
    private final SysContextMenuMapper contextMenuMapper;

    /**
     * 获取右键菜单列表
     */
    @Operation(summary = "获取右键菜单列表", description = "获取所有启用的右键菜单")
    @GetMapping("/list")
    public List<SysContextMenuVO> listContextMenus() {
        
        List<SysContextMenu> menus = contextMenuService.listEnabledContextMenus();
        return convertToVOList(menus);
    }

    /**
     * 获取右键菜单详情
     */
    @Operation(summary = "获取右键菜单详情", description = "根据菜单ID获取绑定的右键菜单")
    @GetMapping("/{menuId}")
    public SysContextMenuVO getContextMenu(
            @Parameter(description = "菜单ID") @PathVariable Long menuId) {
        
        SysContextMenu menu = contextMenuService.getContextMenu(menuId);
        return convertToVO(menu);
    }

    /**
     * 创建右键菜单
     */
    @Operation(summary = "创建右键菜单", description = "创建新的右键菜单")
    @PostMapping
    @SaCheckPermission("system:contextMenu:add")
    public Long createContextMenu(@Validated @RequestBody SysContextMenuSaveDTO dto) {
        
        log.info("创建右键菜单, name={}, code={}", dto.getName(), dto.getCode());
        
        SysContextMenu menu = new SysContextMenu();
        menu.setName(dto.getName());
        menu.setCode(dto.getCode());
        menu.setMenuIds(dto.getMenuIds());
        menu.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
        
        List<SysContextMenuItem> items = convertItems(dto.getItems());
        
        return contextMenuService.createContextMenu(menu, items);
    }

    /**
     * 更新右键菜单
     */
    @Operation(summary = "更新右键菜单", description = "更新右键菜单信息")
    @PutMapping("/{id}")
    @SaCheckPermission("system:contextMenu:edit")
    public Boolean updateContextMenu(
            @Parameter(description = "右键菜单ID") @PathVariable Long id,
            @Validated @RequestBody SysContextMenuSaveDTO dto) {
        
        log.info("更新右键菜单, id={}", id);
        
        SysContextMenu menu = new SysContextMenu();
        menu.setId(id);
        menu.setName(dto.getName());
        menu.setCode(dto.getCode());
        menu.setMenuIds(dto.getMenuIds());
        menu.setStatus(dto.getStatus());
        
        List<SysContextMenuItem> items = convertItems(dto.getItems());
        
        contextMenuService.updateContextMenu(menu, items);
        return true;
    }

    /**
     * 删除右键菜单
     */
    @Operation(summary = "删除右键菜单", description = "删除右键菜单")
    @DeleteMapping("/{id}")
    @SaCheckPermission("system:contextMenu:remove")
    public Boolean deleteContextMenu(
            @Parameter(description = "右键菜单ID") @PathVariable Long id) {
        
        log.info("删除右键菜单, id={}", id);
        contextMenuService.deleteContextMenu(id);
        return true;
    }

    /**
     * 获取右键菜单详情
     */
    @Operation(summary = "获取右键菜单详情", description = "根据右键菜单ID获取菜单详情")
    @GetMapping("/{id}/items")
    public List<SysContextMenuVO.SysContextMenuItemVO> getContextMenuItems(
            @Parameter(description = "右键菜单ID") @PathVariable Long id) {

        SysContextMenu menu = contextMenuMapper.selectById(id);
        if (menu == null) {
            return new ArrayList<>();
        }

        SysContextMenu contextMenu = contextMenuService.getContextMenu(id);
        if (contextMenu == null || contextMenu.getItems() == null) {
            return new ArrayList<>();
        }

        return convertToVO(contextMenu).getItems();
    }

    /**
     * 转换为VO列表
     */
    private List<SysContextMenuVO> convertToVOList(List<SysContextMenu> menus) {
        List<SysContextMenuVO> voList = new ArrayList<>();
        for (SysContextMenu menu : menus) {
            voList.add(convertToVO(menu));
        }
        return voList;
    }

    /**
     * 转换为VO
     */
    private SysContextMenuVO convertToVO(SysContextMenu menu) {
        if (menu == null) {
            return null;
        }
        
        SysContextMenuVO vo = new SysContextMenuVO();
        vo.setId(menu.getId());
        vo.setName(menu.getName());
        vo.setCode(menu.getCode());
        vo.setMenuIds(menu.getMenuIds());
        vo.setStatus(menu.getStatus());
        vo.setCreateBy(menu.getCreateBy());
        vo.setCreateTime(menu.getCreateTime());
        vo.setUpdateBy(menu.getUpdateBy());
        vo.setUpdateTime(menu.getUpdateTime());
        
        if (menu.getItems() != null) {
            List<SysContextMenuVO.SysContextMenuItemVO> itemVOs = new ArrayList<>();
            for (SysContextMenuItem item : menu.getItems()) {
                SysContextMenuVO.SysContextMenuItemVO itemVO = new SysContextMenuVO.SysContextMenuItemVO();
                itemVO.setId(item.getId());
                itemVO.setName(item.getName());
                itemVO.setIcon(item.getIcon());
                itemVO.setActionType(item.getActionType());
                itemVO.setActionValue(item.getActionValue());
                itemVO.setSort(item.getSort());
                itemVO.setStatus(item.getStatus());
                itemVOs.add(itemVO);
            }
            vo.setItems(itemVOs);
        }
        
        return vo;
    }

    /**
     * 转换为实体列表
     */
    private List<SysContextMenuItem> convertItems(List<SysContextMenuSaveDTO.SysContextMenuItemDTO> dtos) {
        if (dtos == null) {
            return new ArrayList<>();
        }
        
        List<SysContextMenuItem> items = new ArrayList<>();
        for (SysContextMenuSaveDTO.SysContextMenuItemDTO dto : dtos) {
            SysContextMenuItem item = new SysContextMenuItem();
            item.setId(dto.getId());
            item.setName(dto.getName());
            item.setIcon(dto.getIcon());
            item.setActionType(dto.getActionType());
            item.setActionValue(dto.getActionValue());
            item.setSort(dto.getSort());
            item.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
            items.add(item);
        }
        return items;
    }
}
