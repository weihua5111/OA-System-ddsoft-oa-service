package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.service.SysMenuTypeCopyService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 菜单类型复制Controller
 * 
 * <p>
 * 提供菜单类型复制相关API接口
 */
@Slf4j
@Validated
@Tag(name = "菜单类型复制API")
@RestController("feSysMenuTypeCopyController")
@RequestMapping("/fe/admin/sys/menu/type")
@RequiredArgsConstructor
public class SysMenuTypeCopyController {

    private final SysMenuTypeCopyService menuTypeCopyService;

    /**
     * 复制菜单类型
     */
    @Operation(summary = "复制菜单类型", description = "复制指定菜单类型及其所有菜单")
    @PostMapping("/copy/{typeId}")
    @SaCheckPermission("system:menuTypeCopy:add")
    public Long copyMenuType(
            @Parameter(description = "源菜单类型ID") @PathVariable Long typeId,
            @Parameter(description = "新菜单类型名称") @RequestParam @NotBlank(message = "菜单类型名称不能为空") String newTypeName,
            @Parameter(hidden = true) Long userId) {
        
        log.info("复制菜单类型, sourceTypeId={}, newTypeName={}, userId={}", typeId, newTypeName, userId);
        return menuTypeCopyService.copyMenuType(typeId, newTypeName, String.valueOf(userId));
    }
}
