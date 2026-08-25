package org.flowengine.configuration.application.configuration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20260328-陈伟华-首页设置VO
 */
@Data
@Schema(description = "首页设置")
public class IndexSettingVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "ID")
    private Long id;

    @Schema(description = "布局类型")
    private String layoutType;

    @Schema(description = "类型值")
    private String typeValue;

    @Schema(description = "内容")
    private String content;

    @Schema(description = "专题类型")
    private String thematicType;

    @Schema(description = "专题栏目")
    private String thematicColumn;

    @Schema(description = "专题")
    private String thematic;
}
