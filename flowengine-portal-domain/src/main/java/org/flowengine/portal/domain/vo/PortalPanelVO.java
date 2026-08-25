package org.flowengine.portal.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 面板配置VO
 *
 * @author 陈伟华
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PortalPanelVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "面板ID")
    private String id;

    @Schema(description = "面板编码")
    private String panelCode;

    @Schema(description = "面板名称")
    private String panelName;

    @Schema(description = "面板类型")
    private String panelType;

    @Schema(description = "分类")
    private String category;

    @Schema(description = "图标")
    private String icon;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "配置JSON")
    private String configJson;

    @Schema(description = "数据API")
    private String dataApi;

    @Schema(description = "组件路径")
    private String componentPath;

    @Schema(description = "排序号")
    private Integer sortNo;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "用户可配置")
    private String userConfigurable;

    @Schema(description = "默认宽度")
    private Integer defaultSpan;

    @Schema(description = "默认高度")
    private Integer defaultHeight;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
