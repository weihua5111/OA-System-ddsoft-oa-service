package org.flowengine.admin.application.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户布局保存DTO
 */
@Data
public class PortalUserLayoutSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 布局ID（更新时传入） */
    private String id;

    /** 用户ID */
    private Long userId;

    /** 布局名称 */
    @NotBlank(message = "布局名称不能为空")
    @Size(max = 100, message = "布局名称长度不能超过100")
    private String layoutName;

    /** 布局类型 */
    private String layoutType;

    /** 布局配置JSON */
    @NotBlank(message = "布局配置不能为空")
    private String layoutConfig;

    /** 是否默认布局 */
    private String isDefault;

    /** 状态 */
    private String status;

    /** 排序号 */
    private Integer sortNo;

    /** 备注 */
    private String remark;
}
