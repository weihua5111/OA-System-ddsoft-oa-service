package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 菜单保存/更新DTO
 */
@Data
@Schema(description = "菜单保存/更新DTO")
public class SysMenuSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long menuId;

    @NotBlank(message = "菜单名称不能为空")
    @Size(min = 1, max = 50, message = "菜单名称长度必须在1-50之间")
    private String menuName;

    private Long parentId;
    private Integer sort;
    private String path;
    private String component;
    private String routeName;
    private String isFrame;
    private String isCache;
    private String menuType;
    private String visible;
    private String status;
    private String perms;
    private String icon;
    private String href;
    private String target;
    private Long topMenuId;
    private String appIcon;
    private String isFolding;
    private Integer foldingType;
    private String menuAddress;
    private String menuCategory;
    private String isShow;
    private String selectedColor;
    private Integer selectedFontSize;
    private List<Long> useUserIds;
    private List<Long> useOfficeIds;
    private List<Long> useRoleIds;
    private String remark;
}