package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.service.SysMenuTypeService;
import org.flowengine.admin.domain.entity.SysMenuType;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 个人设置 - 菜单类型管理控制器
 * 路径：/system/menuType/*
 * 参照oa-jees… MenuController - getMenuType/getV2MenuType实现
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feMenuTypeAdminController")
@RequiredArgsConstructor
@Tag(name = "个人设置-菜单类型管理", description = "菜单类型管理相关接口")
@RequestMapping("/system/menuType")
public class MenuTypeAdminController {

    private final SysMenuTypeService menuTypeService;

    /**
     * 获取菜单类型列表
     * 参照旧：MenuController - POST /sys/menu/getMenuType
     * 参照旧：MenuController - POST /sys/menu/v2/getMenuType
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "获取菜单类型列表")
    public R<List<SysMenuType>> list() {
        log.info("获取菜单类型列表");
        // 默认返回已选择的菜单类型（choose=1）
        return R.ok(menuTypeService.getNormalMenuTypes());
    }
}
