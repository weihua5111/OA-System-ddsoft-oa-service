package org.flowengine.admin.application.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 快捷方式保存DTO
 */
@Data
public class PortalShortcutSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 快捷方式ID（更新时传入） */
    private String id;

    /** 用户ID */
    @NotNull(message = "用户ID不能为空")
    private Long userId;

    /** 快捷方式名称 */
    @NotBlank(message = "快捷方式名称不能为空")
    @Size(max = 50, message = "快捷方式名称长度不能超过50")
    private String name;

    /** 快捷方式图标 */
    private String icon;

    /** 快捷方式URL */
    @NotBlank(message = "URL不能为空")
    private String url;

    /** 快捷方式类型 */
    private String shortcutType;

    /** 外部应用标识 */
    private String externalApp;

    /** 排序号 */
    private Integer sortNo;

    /** 状态 */
    private String status;
}
