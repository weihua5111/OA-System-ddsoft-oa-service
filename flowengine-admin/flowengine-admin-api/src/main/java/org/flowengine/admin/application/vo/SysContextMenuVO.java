package org.flowengine.admin.application.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 右键菜单VO
 */
@Schema(description = "右键菜单")
public class SysContextMenuVO {

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "右键菜单名称")
    private String name;

    @Schema(description = "右键菜单编码")
    private String code;

    @Schema(description = "绑定的菜单ID列表")
    private String menuIds;

    @Schema(description = "状态")
    private Integer status;

    @Schema(description = "创建人")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新人")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "菜单项列表")
    private List<SysContextMenuItemVO> items;

    public SysContextMenuVO() {}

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

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }

    public List<SysContextMenuItemVO> getItems() { return items; }
    public void setItems(List<SysContextMenuItemVO> items) { this.items = items; }

    @Schema(description = "右键菜单项")
    public static class SysContextMenuItemVO {
        @Schema(description = "主键ID")
        private Long id;

        @Schema(description = "菜单项名称")
        private String name;

        @Schema(description = "图标")
        private String icon;

        @Schema(description = "动作类型")
        private String actionType;

        @Schema(description = "动作值")
        private String actionValue;

        @Schema(description = "排序")
        private Integer sort;

        @Schema(description = "状态")
        private Integer status;

        public SysContextMenuItemVO() {}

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