package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

/**
 * 右键菜单保存DTO
 */
@Schema(description = "右键菜单保存DTO")
public class SysContextMenuSaveDTO {

    @Schema(description = "菜单ID")
    private Long id;

    @Schema(description = "右键菜单类型")
    @NotBlank(message = "右键菜单类型不能为空")
    private String name;

    @Schema(description = "右键菜单编码")
    @NotBlank(message = "右键菜单编码不能为空")
    private String code;

    @Schema(description = "所属菜单ID列表")
    private String menuIds;

    @Schema(description = "状态")
    private Integer status;

    @Schema(description = "右键菜单项列表")
    private List<SysContextMenuItemDTO> items;

    public SysContextMenuSaveDTO() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getMenuIds() { return menuIds; }
    public void setMenuIds(String menuIds) { this.menuIds = menuIds; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public List<SysContextMenuItemDTO> getItems() { return items; }
    public void setItems(List<SysContextMenuItemDTO> items) { this.items = items; }

    @Schema(description = "右键菜单项DTO")
    public static class SysContextMenuItemDTO {
        @Schema(description = "菜单项ID")
        private Long id;

        @Schema(description = "菜单项名称")
        private String name;

        @Schema(description = "图标")
        private String icon;

        @Schema(description = "操作类型")
        private String actionType;

        @Schema(description = "操作值")
        private String actionValue;

        @Schema(description = "排序")
        private Integer sort;

        @Schema(description = "状态")
        private Integer status;

        public SysContextMenuItemDTO() {}

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public String getIcon() { return icon; }
        public void setIcon(String icon) { this.icon = icon; }

        public String getActionType() { return actionType; }
        public void setActionType(String actionType) { this.actionType = actionType; }

        public String getActionValue() { return actionValue; }
        public void setActionValue(String actionValue) { this.actionValue = actionValue; }

        public Integer getSort() { return sort; }
        public void setSort(Integer sort) { this.sort = sort; }

        public Integer getStatus() { return status; }
        public void setStatus(Integer status) { this.status = status; }
    }
}