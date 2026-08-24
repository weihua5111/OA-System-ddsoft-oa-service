package org.flowengine.admin.application.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 面板保存DTO
 */
@Data
public class PortalPanelSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 面板ID（更新时传入） */
    private String id;

    /** 面板编码 */
    @NotBlank(message = "面板编码不能为空")
    @Size(max = 50, message = "面板编码长度不能超过50")
    private String panelCode;

    /** 面板名称 */
    @NotBlank(message = "面板名称不能为空")
    @Size(max = 100, message = "面板名称长度不能超过100")
    private String panelName;

    /** 面板类型 */
    private String panelType;

    /** 分类 */
    private String category;

    /** 图标 */
    private String icon;

    /** 描述 */
    private String description;

    /** 配置JSON */
    private String configJson;

    /** 数据API */
    private String dataApi;

    /** 组件路径 */
    private String componentPath;

    /** 排序号 */
    private Integer sortNo;

    /** 状态 */
    private String status;

    /** 是否用户可配置 */
    private String userConfigurable;

    /** 默认宽度 */
    private Integer defaultSpan;

    /** 默认高度 */
    private Integer defaultHeight;
}
