package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 菜单树查询控制器
 * <p>
 * 20261125：老设计器（yft-design，/menu/saveDesignPage、/menu/getDesignPage、
 * /menu/savePageVersion、/menu/getPageVersionList、/menu/deletePageVersion、
 * /menu/deleteDesignPage）已整体下线，相关接口与依赖一并移除。
 * 仅保留 Studio 综合设计工具仍在调用的菜单类型 / 菜单树查询。
 */
@Slf4j
@RequiredArgsConstructor
@Tag(description = "DesignMenuController", name = "菜单树查询API")
@RestController
@RequestMapping("/menu")
public class DesignMenuController {

    @Operation(summary = "获取菜单类型列表")
    @GetMapping("/findMenuType")
    @SaCheckLogin
    public R<List<Map<String, Object>>> findMenuType() {
        List<Map<String, Object>> types = new ArrayList<>();
        Map<String, Object> defaultType = new LinkedHashMap<>();
        defaultType.put("id", "biz-container");
        defaultType.put("name", "业务容器");
        defaultType.put("choose", "1");
        types.add(defaultType);
        return R.ok(types);
    }

    @Operation(summary = "获取指定类型的菜单树")
    @GetMapping("/getMenuByMenuType")
    @SaCheckLogin
    public R<Map<String, Object>> getMenuByMenuType(
            @RequestParam(required = false, defaultValue = "biz-container") String type,
            @RequestParam(required = false, defaultValue = "0") String parentId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("menuType", type);
        result.put("menuList", new ArrayList<>());
        result.put("bizContainerMenus", new ArrayList<>());
        return R.ok(result);
    }
}
