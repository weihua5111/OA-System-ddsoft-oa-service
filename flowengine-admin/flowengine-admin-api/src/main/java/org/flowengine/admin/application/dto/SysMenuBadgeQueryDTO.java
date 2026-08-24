package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * 菜单徽章查询分页DTO
 */
@Schema(description = "菜单徽章查询分页")
public class SysMenuBadgeQueryDTO {

    @Schema(description = "菜单ID列表")
    @NotEmpty(message = "菜单ID列表不能为空")
    private List<Long> menuIds;

    public SysMenuBadgeQueryDTO() {}

    public SysMenuBadgeQueryDTO(List<Long> menuIds) {
        this.menuIds = menuIds;
    }

    public List<Long> getMenuIds() { return menuIds; }
    public void setMenuIds(List<Long> menuIds) { this.menuIds = menuIds; }
}